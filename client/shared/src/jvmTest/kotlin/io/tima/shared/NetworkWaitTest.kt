package io.tima.shared

import io.tima.core.network.LinkAsk
import io.tima.core.network.LinkVoice
import io.tima.core.network.NetworkState
import io.tima.core.network.NetworkWatch
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Ожидание перед подъёмом канала — У17.
 *
 * Проверяется то, что ADR-0016 §4 обещал с июля и чего не было: просыпаться на смену сети,
 * а не по таймеру. И то, что легко сломать, «упростив»: нынешнее состояние — не событие.
 */
class NetworkWaitTest {

    private class Сеть(начало: NetworkState) : NetworkWatch {
        override val state = MutableStateFlow(начало)
        override val switched = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    }

    @Test
    fun без_события_ждём_паузу_целиком() = runTest {
        val woke = waitBeforeRetry(Сеть(NetworkState.AVAILABLE), pauseMs = 5_000, ceilingMs = 60_000)
        assertEquals(RetryWake.Time, woke)
        assertEquals(5_000, currentTime, "пауза не выдержана")
    }

    @Test
    fun сеть_вернулась_и_пробуем_сразу() = runTest {
        // Главное этой задачи: вернувшаяся сеть не должна ждать паузы отступления, до
        // минуты, — звонок живёт сорок пять секунд.
        val сеть = Сеть(NetworkState.LOST)
        var woke: RetryWake? = null
        launch { woke = waitBeforeRetry(сеть, pauseMs = 5_000, ceilingMs = 60_000) }
        runCurrent()
        advanceTimeBy(1_000)
        сеть.state.value = NetworkState.AVAILABLE
        runCurrent()

        assertEquals(RetryWake.Network, woke, "не проснулись на возвращение сети")
        assertEquals(1_000, currentTime, "проснулись не сразу")
    }

    @Test
    fun голос_соседа_обрывает_паузу_и_назван() = runTest {
        // Отчёт CLLY 2026-12-17: канал лежал с паузой две минуты, а запросы проходили и человек уже смотрел на экран.
        val просьбы = просьбы()
        var woke: RetryWake? = null
        launch { woke = waitBeforeRetry(Сеть(NetworkState.AVAILABLE), pauseMs = 120_000, ceilingMs = 60_000, asks = просьбы) }
        runCurrent()
        advanceTimeBy(3_000)
        просьбы.tryEmit(LinkAsk(LinkVoice.Reply, sure = true))
        runCurrent()
        assertEquals(RetryWake.Asked(LinkVoice.Reply), woke)
        assertEquals(3_000, currentTime)
    }

    @Test
    fun пауза_пережившая_сон_не_досчитывается() = runTest {
        // 2026-12-17: Redmi поднял канал через шесть минут вместо пяти секунд — телефон спал, а счёт стоял.
        var проспали = 0L
        var woke: RetryWake? = null
        launch { woke = waitBeforeRetry(Сеть(NetworkState.AVAILABLE), pauseMs = 120_000, ceilingMs = 60_000, clock = { currentTime + проспали }) }
        runCurrent()
        advanceTimeBy(20_000)
        assertEquals(null, woke)
        проспали = 3_600_000
        advanceTimeBy(SLEEP_STEP_MS + 1)
        assertEquals(RetryWake.Time, woke, "час прошёл, а ждём ещё ${120_000 - currentTime} мс")
    }

    @Test
    fun без_сна_пауза_та_же() = runTest {
        val woke = waitBeforeRetry(Сеть(NetworkState.AVAILABLE), pauseMs = 120_000, ceilingMs = 60_000, clock = { currentTime })
        assertEquals(RetryWake.Time, woke)
        assertEquals(120_000, currentTime)
    }

    @Test
    fun глухой_канал_узнаётся_по_молчанию_после_вопроса() = runTest {
        val просьбы = просьбы()
        var спросили = 0
        var глух: LinkAsk? = null
        launch { глух = channelWentDeaf(просьбы, live = { true }, heard = { 7 }, waitMs = 4_000) { спросили++ } }
        runCurrent()
        просьбы.tryEmit(возврат)
        advanceTimeBy(3_999)
        assertEquals(1, спросили)
        assertEquals(null, глух, "не дождались ответа")
        advanceTimeBy(2)
        assertEquals(возврат, глух, "канал молчит, а его считают живым")
    }

    @Test
    fun сервер_сам_не_видит_канала_не_переспрашиваем() = runTest {
        val просьбы = просьбы()
        var спросили = 0
        var глух: LinkAsk? = null
        launch { глух = channelWentDeaf(просьбы, live = { true }, heard = { 7 }, waitMs = 4_000) { спросили++ } }
        runCurrent()
        просьбы.tryEmit(LinkAsk(LinkVoice.Reply, sure = true))
        runCurrent()
        assertEquals(LinkVoice.Reply, глух?.voice)
        assertEquals(0, спросили)
        assertEquals(0, currentTime, "четыре секунды — от сорока пяти, что звонит вызов")
    }

    @Test
    fun живой_канал_после_возврата_не_рвётся() = runTest {
        val просьбы = просьбы()
        var кадров = 0L
        var глух = false
        val проверка = launch { channelWentDeaf(просьбы, live = { true }, heard = { кадров }, waitMs = 4_000) { кадров++ }; глух = true }
        runCurrent()
        repeat(3) { просьбы.tryEmit(возврат); advanceTimeBy(5_000) }
        assertTrue(!глух, "канал ответил, а его порвали")
        assertEquals(3, кадров)
        проверка.cancel()
    }

    @Test
    fun канал_который_поднимается_не_спрашивают() = runTest {
        val просьбы = просьбы()
        var спросили = 0
        val проверка = launch { channelWentDeaf(просьбы, live = { false }, heard = { 0 }, waitMs = 4_000) { спросили++ } }
        runCurrent()
        просьбы.tryEmit(возврат)
        advanceTimeBy(10_000)
        assertEquals(0, спросили)
        assertTrue(проверка.isActive)
        проверка.cancel()
    }

    private val возврат = LinkAsk(LinkVoice.Return, sure = false)
    private fun просьбы() = MutableSharedFlow<LinkAsk>(extraBufferCapacity = 1)

    @Test
    fun смена_сети_будит_раньше_паузы() = runTest {
        val сеть = Сеть(NetworkState.AVAILABLE)
        var woke: RetryWake? = null
        launch { woke = waitBeforeRetry(сеть, pauseMs = 60_000, ceilingMs = 60_000) }
        runCurrent()
        advanceTimeBy(2_000)
        сеть.switched.tryEmit(Unit)
        runCurrent()

        assertEquals(RetryWake.Network, woke)
        assertEquals(2_000, currentTime)
    }

    @Test
    fun без_сети_ждём_до_потолка_а_не_вечно() = runTest {
        // Прошивка, однажды не приславшая `onAvailable`, иначе оставила бы канал
        // мёртвым навсегда. Потолок — страховка, а не опрос.
        val woke = waitBeforeRetry(Сеть(NetworkState.LOST), pauseMs = 5_000, ceilingMs = 60_000)
        assertEquals(RetryWake.Time, woke)
        assertEquals(60_000, currentTime, "без сети ждали паузу, а не потолок")
    }

    @Test
    fun нынешнее_состояние_не_событие() = runTest {
        // Сеть ЕСТЬ уже сейчас — это не «появилась». Проснись мы на нынешнее значение, и
        // пауза отступления перестала бы существовать: цикл молотил бы сервер без
        // передышки, пока тот отказывает.
        val woke = waitBeforeRetry(Сеть(NetworkState.AVAILABLE), pauseMs = 3_000, ceilingMs = 60_000)
        assertEquals(RetryWake.Time, woke)
        assertEquals(3_000, currentTime)
    }

    @Test
    fun канал_рвётся_на_смену_и_на_пропажу_но_не_на_нынешнее() = runTest {
        val сеть = Сеть(NetworkState.LOST)
        var разорван = false
        launch { networkBrokeChannel(сеть); разорван = true }
        runCurrent()
        // Канал поднят при устаревшем «нет»: рвать его сразу нельзя — иначе по кругу.
        assertTrue(!разорван, "канал разорван нынешним состоянием")

        сеть.state.value = NetworkState.AVAILABLE
        runCurrent()
        assertTrue(!разорван)

        сеть.state.value = NetworkState.LOST
        runCurrent()
        assertTrue(разорван, "пропажа сети не разорвала канал")
    }
}
