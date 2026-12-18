package io.tima.core.network

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Взаимный подъём соединений — ПЛАН-(СВ) §2, по тесту на строку. Часы свои. */
@OptIn(ExperimentalCoroutinesApi::class)
class LinkWatchTest {

    private var clock = 1_000_000L
    private val links = LinkWatch { clock }
    private val asks = mutableListOf<LinkAsk>()
    private val calls = mutableListOf<Long>()
    private var alive = 0

    private fun watching(body: suspend TestScope.() -> Unit) = runTest(UnconfinedTestDispatcher()) {
        val scope = CoroutineScope(backgroundScope.coroutineContext)
        scope.launch { links.asks.collect { asks += it } }
        scope.launch { links.calls.collect { calls += it } }
        scope.launch { links.alive.collect { alive++ } }
        body()
    }

    private fun open() {
        links.channelOpened()
        clock += 30_000
        links.channelHeard()
    }

    // ── Что говорит ответ на запрос ─────────────────────────────────────────

    @Test
    fun сервер_канала_не_видит_а_мы_считаем_живым_поднимаем_сразу() = watching {
        // Ровно 2026-12-17: запросы проходят, сервер знает, что канала нет, — и теперь говорит об этом.
        open()
        links.replied(none = true)
        assertEquals(listOf(LinkAsk(LinkVoice.Reply, sure = true)), asks)
    }

    @Test
    fun канал_на_месте_ответ_ничего_не_трогает() = watching {
        open()
        repeat(50) {
            clock += 1_000
            links.replied(none = false)
        }
        assertTrue(asks.isEmpty())
    }

    @Test
    fun ответ_собранный_до_открытия_канала_его_не_рвёт() = watching {
        links.channelOpened()
        clock += 4_000
        links.replied(none = true)
        assertTrue(asks.isEmpty(), "канал встал четыре секунды назад, ответ мог быть собран раньше")
        clock += 2_000
        links.replied(none = true)
        assertEquals(1, asks.size)
    }

    @Test
    fun канал_стоит_в_паузе_а_запрос_прошёл_поднимаем() = watching {
        links.channelClosed()
        links.replied(none = true)
        assertEquals(listOf(LinkAsk(LinkVoice.Reply, sure = true)), asks)
    }

    @Test
    fun вершина_звонков_больше_прежней_забираем_раз() = watching {
        links.replied(none = true, callsTop = 5)
        links.replied(none = true, callsTop = 5)
        links.replied(none = true, callsTop = 4)
        links.replied(none = true, callsTop = 6)
        assertEquals(listOf(5L, 6L), calls)
        links.replied(none = true, callsTop = 0)
        assertEquals(2, calls.size, "звонков не было никогда — забирать нечего")
    }

    // ── Файлы и разговор ────────────────────────────────────────────────────

    @Test
    fun файл_и_разговор_поднимают_стоящий_а_молчащий_спрашивают() = watching {
        links.heard(LinkVoice.Call)
        assertEquals(LinkAsk(LinkVoice.Call, sure = true), asks.single())
        open()
        asks.clear()
        links.heard(LinkVoice.File)
        assertTrue(asks.isEmpty(), "канал только что говорил")
        clock += LinkWatch.QUIET_MS + 1
        repeat(20) { links.heard(LinkVoice.File) }
        assertEquals(listOf(LinkAsk(LinkVoice.File, sure = false)), asks, "двадцать файлов — один вопрос")
    }

    @Test
    fun канал_поднялся_очереди_не_ждут() = watching {
        links.channelOpened()
        assertEquals(1, alive)
    }

    // ── Часы ────────────────────────────────────────────────────────────────

    @Test
    fun проснулись_канал_под_вопросом_а_мелкая_задержка_не_сон() = watching {
        open()
        links.checkClock(realMs = 40_000, countedMs = 15_000)
        assertTrue(asks.isEmpty(), "двадцать пять секунд — телефон был занят")
        links.checkClock(realMs = 3_600_000, countedMs = 15_000)
        assertEquals(listOf(LinkAsk(LinkVoice.Wake, sure = false)), asks)
    }

    @Test
    fun четверть_часа_тишины_спрашиваем_один_раз() = watching {
        open()
        clock += LinkWatch.SILENCE_MS + 1
        links.checkClock(15_000, 15_000)
        links.checkClock(15_000, 15_000)
        assertEquals(listOf(LinkAsk(LinkVoice.Silence, sure = false)), asks)
    }

    @Test
    fun закрытый_канал_часы_не_тревожат() = watching {
        links.checkClock(3_600_000, 15_000)
        assertTrue(asks.isEmpty())
    }

    // ── Шквал ───────────────────────────────────────────────────────────────

    @Test
    fun сто_ответов_подряд_один_подъём() = watching {
        repeat(100) {
            clock += 50
            links.replied(none = true)
        }
        assertEquals(1, asks.size)
    }

    @Test
    fun запросы_проходят_а_канал_не_встаёт_подъёмы_всё_реже() = watching {
        // Сеть, где `/ws` закрыт, а запросы ходят: каждый ответ говорит «канала нет», и так часами.
        val at = mutableListOf<Long>()
        repeat(3_600) {
            clock += 1_000
            links.replied(none = true)
            if (asks.size > at.size) at += clock
        }
        val gaps = at.zipWithNext { a, b -> b - a }
        assertEquals(listOf(10_000L, 20_000L, 40_000L, 80_000L, 120_000L), gaps.take(5))
        assertTrue(gaps.drop(5).all { it == LinkWatch.LAST_GAP_MS }, "$gaps")
        assertTrue(at.size < 40, "за час подъёмов ${at.size}")
    }

    @Test
    fun вернулся_человек_или_сменилась_сеть_счёт_заново() = watching {
        repeat(200) {
            clock += 1_000
            links.replied(none = true)
        }
        asks.clear()
        links.returned()
        assertEquals(LinkAsk(LinkVoice.Return, sure = false), asks.single())
        links.replied(none = true)
        assertEquals(2, asks.size, "человек смотрит на экран — ждать прежнего срока незачем")
        links.fresh()
        clock += 1
        links.replied(none = true)
        assertEquals(3, asks.size)
    }

    // ── Отчёт ───────────────────────────────────────────────────────────────

    @Test
    fun в_отчёте_видно_кто_когда_слышал_сервер() = watching {
        assertNull(links.lastHeard().channelMs, "канал не открывали")
        open()
        links.replied(none = false)
        clock += 7_000
        val heard = links.lastHeard()
        assertEquals(7_000, heard.channelMs)
        assertEquals(mapOf(LinkVoice.Reply to 7_000L), heard.others)
        links.channelClosed()
        assertNull(links.lastHeard().channelMs)
    }
}
