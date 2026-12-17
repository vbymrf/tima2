package io.tima.shared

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
        assertTrue(!woke)
        assertEquals(5_000, currentTime, "пауза не выдержана")
    }

    @Test
    fun сеть_вернулась_и_пробуем_сразу() = runTest {
        // Главное этой задачи: вернувшаяся сеть не должна ждать паузы отступления, до
        // минуты, — звонок живёт сорок пять секунд.
        val сеть = Сеть(NetworkState.LOST)
        var woke = false
        launch { woke = waitBeforeRetry(сеть, pauseMs = 5_000, ceilingMs = 60_000) }
        runCurrent()
        advanceTimeBy(1_000)
        сеть.state.value = NetworkState.AVAILABLE
        runCurrent()

        assertTrue(woke, "не проснулись на возвращение сети")
        assertEquals(1_000, currentTime, "проснулись не сразу")
    }

    @Test
    fun возврат_в_приложение_обрывает_паузу() = runTest {
        // Отчёт CLLY 2026-12-17: канал лежал с паузой две минуты, а человек уже смотрел на экран.
        val возврат = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
        launch { waitBeforeRetry(Сеть(NetworkState.AVAILABLE), pauseMs = 120_000, ceilingMs = 60_000, returned = возврат) }
        runCurrent()
        advanceTimeBy(3_000)
        возврат.tryEmit(Unit)
        runCurrent()
        assertEquals(0, coroutineContext[kotlinx.coroutines.Job]!!.children.count(), "пауза продолжается")
        assertEquals(3_000, currentTime)
    }

    @Test
    fun глухой_канал_узнаётся_по_молчанию_после_вопроса() = runTest {
        val возврат = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
        var спросили = 0
        var глух = false
        launch { channelWentDeaf(возврат, live = { true }, heard = { 7 }, waitMs = 4_000) { спросили++ }; глух = true }
        runCurrent()
        возврат.tryEmit(Unit)
        advanceTimeBy(3_999)
        assertEquals(1, спросили)
        assertTrue(!глух, "не дождались ответа")
        advanceTimeBy(2)
        assertTrue(глух, "канал молчит, а его считают живым")
    }

    @Test
    fun живой_канал_после_возврата_не_рвётся() = runTest {
        val возврат = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
        var кадров = 0L
        var глух = false
        val проверка = launch { channelWentDeaf(возврат, live = { true }, heard = { кадров }, waitMs = 4_000) { кадров++ }; глух = true }
        runCurrent()
        repeat(3) { возврат.tryEmit(Unit); advanceTimeBy(5_000) }
        assertTrue(!глух, "канал ответил, а его порвали")
        assertEquals(3, кадров)
        проверка.cancel()
    }

    @Test
    fun канал_который_поднимается_не_спрашивают() = runTest {
        val возврат = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
        var спросили = 0
        val проверка = launch { channelWentDeaf(возврат, live = { false }, heard = { 0 }, waitMs = 4_000) { спросили++ } }
        runCurrent()
        возврат.tryEmit(Unit)
        advanceTimeBy(10_000)
        assertEquals(0, спросили)
        assertTrue(проверка.isActive)
        проверка.cancel()
    }

    @Test
    fun смена_сети_будит_раньше_паузы() = runTest {
        val сеть = Сеть(NetworkState.AVAILABLE)
        var woke = false
        launch { woke = waitBeforeRetry(сеть, pauseMs = 60_000, ceilingMs = 60_000) }
        runCurrent()
        advanceTimeBy(2_000)
        сеть.switched.tryEmit(Unit)
        runCurrent()

        assertTrue(woke)
        assertEquals(2_000, currentTime)
    }

    @Test
    fun без_сети_ждём_до_потолка_а_не_вечно() = runTest {
        // Прошивка, однажды не приславшая `onAvailable`, иначе оставила бы канал
        // мёртвым навсегда. Потолок — страховка, а не опрос.
        val woke = waitBeforeRetry(Сеть(NetworkState.LOST), pauseMs = 5_000, ceilingMs = 60_000)
        assertTrue(!woke)
        assertEquals(60_000, currentTime, "без сети ждали паузу, а не потолок")
    }

    @Test
    fun нынешнее_состояние_не_событие() = runTest {
        // Сеть ЕСТЬ уже сейчас — это не «появилась». Проснись мы на нынешнее значение, и
        // пауза отступления перестала бы существовать: цикл молотил бы сервер без
        // передышки, пока тот отказывает.
        val woke = waitBeforeRetry(Сеть(NetworkState.AVAILABLE), pauseMs = 3_000, ceilingMs = 60_000)
        assertTrue(!woke)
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
