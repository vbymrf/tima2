package io.tima.shared

import io.tima.core.network.NetworkState
import io.tima.core.network.NetworkWatch
import io.tima.core.network.LinkAsk
import io.tima.core.network.LinkVoice
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Сколько ждать перед новым подъёмом канала — и можно ли не ждать вовсе (У17).
 *
 * ── ТРИ СЛУЧАЯ ──────────────────────────────────────────────────────────────
 *
 * ```
 * сети нет              →  не пробуем вовсе; ждём, пока появится
 * сеть появилась         →  пробуем СРАЗУ, не дожидаясь паузы
 * сеть есть, упал канал  →  пауза по LinkState, как и было
 * ```
 *
 * Первые два — ровно то, что ADR-0016 §4 обещал с июля и чего не было: «просыпаемся на
 * смену сети, а не по таймеру». Третий — третье состояние того же ADR: сеть есть, а
 * сервер недоступен. Его система не видит, и здесь по-прежнему решает `LinkState`.
 *
 * ── ПОТОЛОК ДАЖЕ ТАМ, ГДЕ «ЖДЁМ СЕТИ» ───────────────────────────────────────
 *
 * Пока сети нет, мы ждём события, а не таймера. Но ждём не бесконечно, а не дольше
 * [ceilingMs]. Прошивки бывают разные, и та, что однажды не пришлёт `onAvailable`,
 * оставила бы канал мёртвым навсегда. Раз в минуту без сети — это страховка, а не опрос:
 * одна попытка против тридцати, что были до У11.
 *
 * @return что разбудило. Сеть ([RetryWake.Network]) — счёт неудач надо сбросить, потому что
 *   прежние неудачи были про прежнюю сеть.
 */
internal suspend fun waitBeforeRetry(
    watch: NetworkWatch,
    pauseMs: Long,
    ceilingMs: Long,
    /** Другое соединение услышало сервер или вернулся человек ([LinkWatch.asks]) — пробуем сразу: сеть есть. */
    asks: Flow<LinkAsk> = emptyFlow(),
    /**
     * Часы, которые идут и во сне телефона; `null` — мерить одной корутиной (проверки). Пауза в пять секунд, пережившая сон,
     * досчитывалась после него: 2026-12-17 Redmi поднял канал через шесть минут вместо пяти секунд.
     */
    clock: (() -> Long)? = null,
): RetryWake {
    val noNetwork = watch.state.value == NetworkState.LOST
    val limit = if (noNetwork) ceilingMs else pauseMs
    return coroutineScope {
        val woke = async(start = CoroutineStart.UNDISPATCHED) {
            merge(
                watch.switched.map { RetryWake.Network },
                // `drop(1)`: нынешнее значение — не событие. Будит только ПЕРЕХОД в «есть».
                watch.state.drop(1).filter { it == NetworkState.AVAILABLE }.map { RetryWake.Network },
                asks.map { RetryWake.Asked(it.voice) },
            ).first()
        }
        val from = clock?.invoke() ?: 0
        var left = limit
        var result: RetryWake? = null
        while (result == null && left > 0) {
            val step = if (clock == null) left else minOf(left, SLEEP_STEP_MS)
            result = withTimeoutOrNull(step) { woke.await() }
            left = if (clock == null) 0 else limit - (clock() - from)
        }
        woke.cancel()
        result ?: RetryWake.Time
    }
}

/**
 * Темп подъёмов канала (ПЛАН-(ЗШ), «Г»): не больше [limit] за [windowMs], по какой бы причине ни поднимали. Паузы у каждой
 * причины свои, а «сеть сменилась», «токен обновлён» и «канал глух» поднимают сразу — и ошибка в любой из них без общего
 * предела крутилась бы без остановки.
 */
internal class RaisePace(private val limit: Int = 10, private val windowMs: Long = 60_000) {
    private val at = ArrayDeque<Long>()

    /** Отметить подъём и сказать, сколько подождать перед ним. */
    fun next(now: Long): Long {
        while (at.isNotEmpty() && now - at.first() >= windowMs) at.removeFirst()
        val wait = if (at.size < limit) 0 else windowMs - (now - at[at.size - limit])
        at.addLast(now + wait)
        return wait
    }
}

/** Что кончило паузу перед подъёмом канала. */
internal sealed interface RetryWake {
    /** Вышел срок. */
    data object Time : RetryWake

    /** Сеть появилась или сменилась: прежние неудачи — про прежнюю, счёт заново. */
    data object Network : RetryWake

    /** Попросило другое соединение или вернулся человек. */
    data class Asked(val by: LinkVoice) : RetryWake
}

/** Как часто сверяться с часами, которые идут во сне: проснувшийся телефон заметит пропущенный срок за столько. */
internal const val SLEEP_STEP_MS = 15_000L

/**
 * Рвать ли живой канал прямо сейчас — У17.
 *
 * Канал может «жить», будучи мёртвым: после смены сети сокет остаётся привязан к
 * прежней и полуоткрыт. Закрывать его некому — пакета RST никто не шлёт. Это и стоило
 * двух суток на realme 2026-09-23, а до У17 это замечал только пинг, до 36 секунд.
 *
 * Возвращается, когда рвать пора: сеть сменилась либо пропала.
 */
internal suspend fun networkBrokeChannel(watch: NetworkWatch) {
    merge(
        watch.switched,
        // `drop(1)` и здесь: рвёт только ПЕРЕХОД в «нет». Канал, поднятый при устаревшем
        // «нет» (прошивка промолчала, потолок ожидания вышел, а сеть на деле есть),
        // иначе рвался бы в ту же секунду — и так по кругу.
        watch.state.drop(1).filter { it == NetworkState.LOST }.map { },
    ).first()
}

/**
 * Дождаться, пока канал окажется глухим (беда 2026-12-17).
 *
 * Телефон спал, соединение за это время умерло, а закрыть его некому. Пинг это заметит, но через
 * два интервала — до тридцати шести секунд, — а звонок звонит сорок пять. Поэтому, когда канал под
 * подозрением ([asks]: вернулся человек, подало голос другое соединение, телефон проснулся), его
 * спрашивают сразу: [ask] просит у сервера кадр, который он обязан прислать, и тишина дольше
 * [waitMs] значит, что слать некуда. Сказано точно ([LinkAsk.sure]) — сервер сам не видит
 * канала, — спрашивать незачем.
 *
 * @return кто подсказал; возвращается, только когда канал глух. [live] ложно — канал и так
 *   поднимается, проверять нечего.
 */
internal suspend fun channelWentDeaf(
    asks: Flow<LinkAsk>,
    live: () -> Boolean,
    heard: () -> Long,
    waitMs: Long,
    ask: () -> Unit,
): LinkAsk = asks.filter { live() }.first {
    if (it.sure) return@first true
    val before = heard()
    ask()
    delay(waitMs)
    live() && heard() == before
}

/** Канал глух — поднимаем заново, не дожидаясь пинга. */
internal class ChannelDeaf(val by: LinkAsk) : Exception("канал молчит — поднимается заново")

/** Канал разорван нами самими: сеть сменилась или пропала, и держать его незачем. */
internal class NetworkSwitched : Exception("сеть сменилась — канал поднимается заново")

/** Попытка не открыла канал за отведённое время при живой сети — сторож её оборвал. */
internal class ChannelStuck : Exception("попытка не открыла канал — начинаю заново")
