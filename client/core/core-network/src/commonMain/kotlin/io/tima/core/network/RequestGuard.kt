package io.tima.core.network

import io.tima.core.diag.Journal
import io.tima.core.diag.LogCode
import io.tima.core.diag.ProcessLock

/**
 * Страж запросов — ПЛАН-(ЗШ) (заказчик 2026-12-18: «добиться стабильности и не допустить массовых запросов по ошибке»).
 *
 * Запросы за связь не борются: само поднимается только соединение событий. Здесь — правила, без сети и без своих часов:
 *
 * - **Отказ и неудача растят паузу** — своя у каждого запроса: третий подряд уже ждёт 5 с, дальше вдвое, до минуты. Пока она
 *   идёт, приложению отдаётся тот же самый ответ, что дал сервер, а сервер ничего не слышит.
 * - **Срок, названный сервером, главнее** нашей лестницы. Предел на всё устройство (`X-Tima-Limit`) останавливает всё, кроме
 *   звонков и сообщений.
 * - **Общий темп** — ведро на [BURST] запросов, [PER_SECOND] в секунду: самая занятая минута человека — 144 запроса, предел
 *   сервера — 300. Опоздавший ждёт очереди, а дольше [LONGEST_MS] — получает отказ.
 * - **Связь вернулась или что-то удалось изменить — паузы забыты**: прежний отказ был про прежнее положение.
 *
 * Кто звонит и кто шлёт сообщение ([urgent]) — вне очереди и без пауз; отказ одному и тому же такому запросу больше
 * [FREE_URGENT] раз подряд — уже ошибка, и она ждёт, как все.
 */
class RequestGuard(private val now: () -> Long) {

    private val lock = ProcessLock()
    private val refused = mutableMapOf<String, Refusal>()
    private var tokens = BURST.toDouble()
    private var filledAtMs = now()
    private var quietUntilMs = 0L
    private var stormTold = false

    private class Refusal(var times: Int, var untilMs: Long, var held: Int, var answer: Any?)

    /** Что делать с запросом. */
    sealed interface Pass {
        /** Идти — через [waitMs]. */
        data class Go(val waitMs: Long) : Pass

        /** Не идти: вот прошлый ответ (то, что положили в [failed]); `null` — темп исчерпан. */
        data class Hold(val answer: Any?) : Pass
    }

    fun enter(key: String, path: String, urgent: Boolean): Pass = sync {
        val at = now()
        val r = refused[key]
        if (r != null && at < r.untilMs && (!urgent || r.times > FREE_URGENT)) {
            r.held++
            return@sync Pass.Hold(r.answer)
        }
        if (urgent) return@sync Pass.Go(0)
        if (at < quietUntilMs) return@sync Pass.Hold(quietAnswer)
        tokens = minOf(BURST.toDouble(), tokens + (at - filledAtMs) / 1000.0 * PER_SECOND)
        filledAtMs = at
        val wait = if (tokens >= 1) 0 else ((1 - tokens) / PER_SECOND * 1000).toLong()
        if (wait > LONGEST_MS) {
            tell(path)
            return@sync Pass.Hold(null)
        }
        if (wait > 0) tell(path) else if (tokens > BURST / 2) stormTold = false
        tokens -= 1
        Pass.Go(wait)
    }

    private var quietAnswer: Any? = null

    /** Одной строкой на шквал: сам он должен остаться виден, а журнал — читаться. */
    private fun tell(path: String) {
        if (stormTold) return
        stormTold = true
        Journal.trouble(LogCode.NET_HELD, "запросов слишком много — придерживаю", "путь" to path, "разом" to BURST)
    }

    /**
     * Не вышло: сервер отказал или до него не дошли. [answer] — что отдавать, пока идёт пауза; [serverWaitMs] — срок из ответа;
     * [everything] — отказ всему устройству сразу.
     */
    fun failed(key: String, path: String, answer: Any?, serverWaitMs: Long? = null, everything: Boolean = false) = sync {
        val at = now()
        if (everything) {
            quietUntilMs = at + (serverWaitMs ?: LAST_PAUSE_MS).coerceAtMost(LONGEST_QUIET_MS)
            quietAnswer = answer
            Journal.trouble(LogCode.NET_HELD, "сервер остановил устройство: слишком много запросов", "путь" to path, "пауза" to quietUntilMs - at)
            return@sync
        }
        forget(at)
        val r = refused.getOrPut(key) { Refusal(0, 0, 0, null) }
        r.times++
        r.answer = answer
        val pause = serverWaitMs ?: pauseAfter(r.times)
        r.untilMs = at + pause
        if (r.times == FREE + 1) Journal.note(LogCode.NET_HELD, "запрос не проходит — повторы реже", "путь" to path, "подряд" to r.times, "пауза" to pause)
    }

    /** Удалось. [changed] — запрос что-то менял на сервере: прежние отказы могли быть как раз про это. */
    fun passed(key: String, changed: Boolean) = sync { if (changed) refused.clear() else refused.remove(key) }

    /** По каналу пришло событие: положение на сервере могло перемениться, и прежний отказ — уже не ответ. */
    fun changed() = sync { if (refused.isNotEmpty()) refused.clear() }

    /** Канал поднялся или сменилась сеть: неудачи были про прежнюю связь. Отказ всему устройству остаётся — он не про связь. */
    fun linkBack() = sync {
        val held = refused.values.sumOf { it.held }
        refused.clear()
        if (held > 0) Journal.note(LogCode.NET_HELD, "связь вернулась — паузы сняты", "придержано" to held)
    }

    /** Давно не повторявшиеся — забыть: разных запросов за сутки тысячи. */
    private fun forget(at: Long) {
        if (refused.size > REMEMBER) refused.entries.removeAll { at - it.value.untilMs > LAST_PAUSE_MS }
    }

    private fun <T> sync(block: () -> T): T = lock.hold(block)

    companion object {
        /** Столько раз подряд — без паузы: человек нажал ещё раз, или моргнула сеть. */
        const val FREE = 2
        const val FREE_URGENT = 10
        const val FIRST_PAUSE_MS = 5_000L
        const val LAST_PAUSE_MS = 60_000L

        /** Разом и в секунду: за первую минуту не больше 290 — меньше предела сервера. */
        const val BURST = 80
        const val PER_SECOND = 3.5

        /** Дольше в очереди не держим: экран с «загружается» хуже честного отказа. */
        const val LONGEST_MS = 10_000L
        const val LONGEST_QUIET_MS = 120_000L
        private const val REMEMBER = 500

        fun pauseAfter(times: Int): Long =
            if (times <= FREE) 0 else minOf(FIRST_PAUSE_MS shl (times - FREE - 1).coerceAtMost(10), LAST_PAUSE_MS)

        /** Звонок, отправка сообщения и то, без чего его не зашифровать, — тот же список, что на сервере (`device_pace.go`). */
        fun urgent(method: String, path: String): Boolean {
            val p = path.removePrefix("/api/v1/")
            return when {
                path == "/ws" || p == "auth/device/token" -> true
                p == "calls" || p.startsWith("calls/") -> true
                method == "POST" -> p == "messages" || p.endsWith("/messages")
                method == "GET" -> p == "keys/devices" || p == "escrow/key" || p.startsWith("groups/") && p.endsWith("/keys")
                else -> false
            }
        }

        /** Спрашивают, а не меняют, хотя и `POST`: список номеров длинный и в адрес не помещается. */
        private val ASKING = setOf(
            "entities/about", "entities/counts", "entities/avatars", "entities/show-members", "users/names", "users/identities",
        )

        fun asks(method: String, path: String): Boolean = method == "GET" || method == "POST" && path.removePrefix("/api/v1/") in ASKING
    }
}
