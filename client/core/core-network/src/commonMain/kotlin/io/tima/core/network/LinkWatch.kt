package io.tima.core.network

import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.update

/** Кто подал голос — и заодно слово для журнала. */
enum class LinkVoice(val word: String) {
    /** Прошёл обычный запрос. */
    Reply("запрос"),

    /** Дошёл или ушёл файл. */
    File("файл"),

    /** Соединился разговор LiveKit. */
    Call("разговор"),

    /** Человек вернулся в приложение. */
    Return("возврат в приложение"),

    /** Проснулись: часы ушли дальше, чем мы досчитали. */
    Wake("пробуждение"),

    /** Канал молчит слишком долго. */
    Silence("долгая тишина"),
}

/**
 * Просьба к каналу. [sure] — канал точно мёртв или стоит в паузе: поднимать, не спрашивая; иначе — сперва спросить, слышит ли.
 */
data class LinkAsk(val voice: LinkVoice, val sure: Boolean)

/**
 * Взаимный подъём соединений — ПЛАН-(СВ) §2 (заказчик 2026-12-18: «использовать разные каналы - потоки для подъёма другого»).
 *
 * Соединений у приложения несколько: канал событий, запросы, файлы, разговор. Канал умирает молча, и сам он этого не видит;
 * остальные при этом работают и знают больше него. Здесь одно место, куда каждое говорит «я слышал сервер», а отсюда уходит
 * просьба проверить или поднять канал ([asks]) и очереди — не ждать срока ([alive]).
 *
 * ── ЧЕГО ЗДЕСЬ НЕТ ──────────────────────────────────────────────────────────
 *
 * Ни таймеров, ни сокетов, ни корутин: всё — ответ на событие, которое уже случилось, и телефон этим не будится. Время
 * приходит снаружи ([now] — часы, которые идут и во сне), поэтому каждое правило проверяется тестом.
 *
 * ── ЗАЩИТА ОТ ШКВАЛА ────────────────────────────────────────────────────────
 *
 * 2026-09-30 механизм «отказали — обнови и повтори» дал 12 231 попытку за 17 минут. Поэтому между подъёмами по чужому слову
 * не меньше [FIRST_GAP_MS], и каждый следующий вдвое реже, до [LAST_GAP_MS]. Счёт обнуляют смена сети, возврат в приложение
 * ([fresh]) и [CALM_MS] без единой нужды поднимать. Удачный запрос — не обнуляет: бывает сеть, где запросы проходят, а `/ws`
 * закрыт, и там он приходил бы вместе с каждой неудачей.
 */
class LinkWatch(private val now: () -> Long) {

    private data class State(
        val open: Boolean = false,
        val openedAtMs: Long = 0,
        val heardAtMs: Long = 0,
        val raisedAtMs: Long? = null,
        val gapMs: Long = FIRST_GAP_MS,
        val callsTop: Long = 0,
        val heardBy: Map<LinkVoice, Long> = emptyMap(),
    )

    private val state = MutableStateFlow(State())

    private val _asks = MutableSharedFlow<LinkAsk>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)

    /** Просьбы каналу. Без повтора: просьба, которую некому услышать — канал уже поднимается, — забывается. */
    val asks: SharedFlow<LinkAsk> = _asks.asSharedFlow()

    private val _alive = MutableSharedFlow<Unit>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)

    /** Канал поднялся — сервер точно слышит: очереди сообщений и файлов срока не ждут. */
    val alive: SharedFlow<Unit> = _alive.asSharedFlow()

    private val _calls = MutableSharedFlow<Long>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)

    /** Номер ленты звонков из ответа сервера — больше прежнего: там может быть вызов, который звонит прямо сейчас. */
    val calls: SharedFlow<Long> = _calls.asSharedFlow()

    // ── Канал о себе ────────────────────────────────────────────────────────

    fun channelOpened() {
        val at = now()
        state.update { it.copy(open = true, openedAtMs = at, heardAtMs = at) }
        _alive.tryEmit(Unit)
    }

    fun channelHeard() {
        val at = now()
        state.update { it.copy(heardAtMs = at) }
    }

    fun channelClosed() = state.update { it.copy(open = false) }

    // ── Остальные о себе ────────────────────────────────────────────────────

    /**
     * Прошёл запрос. [none] — сервер говорит, что канала у этого устройства нет; [callsTop] — вершина ленты звонков.
     *
     * Канал, открытый только что, под подозрение не попадает: ответ мог быть собран сервером раньше, чем канал встал.
     */
    fun replied(none: Boolean, callsTop: Long? = null) {
        val at = now()
        val s = voice(LinkVoice.Reply, at)
        if (callsTop != null && callsTop > s.callsTop) {
            state.update { it.copy(callsTop = maxOf(it.callsTop, callsTop)) }
            // Ноль — звонков не было никогда, забирать нечего.
            _calls.tryEmit(callsTop)
        }
        when {
            !s.open -> raise(LinkVoice.Reply, at)
            none && at - s.openedAtMs > JUST_OPENED_MS -> raise(LinkVoice.Reply, at)
        }
    }

    /** Дошёл или ушёл файл, соединился разговор: сеть есть. Канал стоит — поднять; жив, но давно молчит — спросить. */
    fun heard(by: LinkVoice) {
        val at = now()
        val s = voice(by, at)
        when {
            !s.open -> raise(by, at)
            at - s.heardAtMs > QUIET_MS -> probe(by, at)
        }
    }

    // ── Человек, сеть и часы ────────────────────────────────────────────────

    /** Вернулся человек: он уже смотрит на экран, и ждать нечего. Пределов нет, счёт — заново. */
    fun returned() {
        fresh()
        _asks.tryEmit(LinkAsk(LinkVoice.Return, sure = false))
    }

    /** Сеть сменилась или канал пожил: прежние неудачи — про другое. */
    fun fresh() = state.update { it.copy(raisedAtMs = null, gapMs = FIRST_GAP_MS) }

    /**
     * Канал жив и смотрит на часы: прошло [realMs] настоящего времени, а досчитали мы только до [countedMs] — остальное телефон
     * спал. Проснулись — канал под подозрением. То же, если он молчит [SILENCE_MS].
     */
    fun checkClock(realMs: Long, countedMs: Long) {
        val at = now()
        val s = state.value
        if (!s.open) return
        when {
            realMs - countedMs > SLEPT_MS -> _asks.tryEmit(LinkAsk(LinkVoice.Wake, sure = false))
            at - s.heardAtMs > SILENCE_MS -> {
                // Спросили — до ответа не переспрашиваем: ответ сдвинет «слышали», а его отсутствие канал порвёт сам.
                state.update { it.copy(heardAtMs = at) }
                _asks.tryEmit(LinkAsk(LinkVoice.Silence, sure = false))
            }
        }
    }

    /** Сколько назад слышали сервер: канал — `null`, если он закрыт; остальные — кто подавал голос. Для шапки отчёта. */
    fun lastHeard(): LinkHeard {
        val at = now()
        val s = state.value
        return LinkHeard(if (s.open) at - s.heardAtMs else null, s.heardBy.mapValues { at - it.value })
    }

    // ── Внутри ──────────────────────────────────────────────────────────────

    private fun voice(by: LinkVoice, at: Long): State {
        val before = state.value
        state.update { it.copy(heardBy = it.heardBy + (by to at)) }
        return before
    }

    /** Спросить канал — не чаще раза в [QUIET_MS]: голосов от файлов бывает десяток в секунду. */
    private fun probe(by: LinkVoice, at: Long) {
        state.update { it.copy(heardAtMs = at) }
        _asks.tryEmit(LinkAsk(by, sure = false))
    }

    private fun raise(by: LinkVoice, at: Long) {
        while (true) {
            val s = state.value
            val last = s.raisedAtMs
            val since = last?.let { at - it }
            if (since != null && since < s.gapMs) return
            val gap = if (since == null || since > CALM_MS) FIRST_GAP_MS else minOf(s.gapMs * 2, LAST_GAP_MS)
            if (state.compareAndSet(s, s.copy(raisedAtMs = at, gapMs = gap))) break
        }
        _asks.tryEmit(LinkAsk(by, sure = true))
    }

    companion object {
        /** Реже раза в столько канал по чужому слову не поднимается; потом — вдвое реже. */
        const val FIRST_GAP_MS = 10_000L
        const val LAST_GAP_MS = 120_000L

        /** Столько подъёмов не было нужно — прежние забыты. */
        const val CALM_MS = 10 * 60_000L

        /** Ответ, пришедший сразу после открытия канала, мог быть собран до него. */
        const val JUST_OPENED_MS = 5_000L

        /** Живой канал молчит дольше двух переклич — голос соседа повод его спросить. */
        const val QUIET_MS = 60_000L

        /** Столько тишины — повод спросить и без соседей; так же делает Telegram. */
        const val SILENCE_MS = 15 * 60_000L

        /** Разница часов больше этой — телефон спал, а не занялся другим. */
        const val SLEPT_MS = 45_000L
    }
}

/** Когда слышали сервер, мс назад: [channelMs] — канал, `null` — закрыт; [others] — остальные соединения. */
data class LinkHeard(val channelMs: Long?, val others: Map<LinkVoice, Long>)
