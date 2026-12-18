package io.tima.core.network

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** Правила стража запросов — ПЛАН-(ЗШ) §3. Часы свои. */
class RequestGuardTest {

    private var clock = 1_000_000L
    private val guard = RequestGuard { clock }

    private fun go(key: String, urgent: Boolean = false) = guard.enter(key, key, urgent)
    private fun sent(key: String, urgent: Boolean = false) = go(key, urgent) is RequestGuard.Pass.Go

    // ── Один и тот же отказ ─────────────────────────────────────────────────

    @Test
    fun два_раза_сразу_а_третий_ждёт_и_отвечает_прошлым_отказом() {
        repeat(2) {
            assertTrue(sent("a"), "попытка ${it + 1}: человек нажал ещё раз или моргнула сеть")
            guard.failed("a", "a", "нет $it")
        }
        assertTrue(sent("a"))
        guard.failed("a", "a", "нет 2")
        assertEquals(RequestGuard.Pass.Hold("нет 2"), go("a"), "сервер уже ответил — отдаём его ответ")
        assertTrue(sent("b"), "пауза — у запроса, а не у приложения")
        clock += RequestGuard.FIRST_PAUSE_MS
        assertTrue(sent("a"))
    }

    @Test
    fun паузы_растут_до_минуты_и_шквал_кончается() {
        assertEquals(listOf(0L, 0L, 5_000L, 10_000L, 20_000L, 40_000L, 60_000L, 60_000L), (1..8).map(RequestGuard::pauseAfter))
        // 30 сентября: отказ, и сразу снова — семнадцать минут, 12 231 раз. Здесь цикл молотит каждые 80 мс столько же.
        var reached = 0
        repeat(12_750) {
            if (sent("token")) {
                reached++
                guard.failed("token", "token", "401")
            }
            clock += 80
        }
        assertTrue(reached in 10..25, "до сервера дошло $reached")
    }

    @Test
    fun срок_сервера_главнее_лестницы() {
        sent("slow")
        guard.failed("slow", "slow", "429", serverWaitMs = 30_000)
        clock += 29_999
        assertIs<RequestGuard.Pass.Hold>(go("slow"), "сервер назвал срок — ждём с первого раза")
        clock += 1
        assertTrue(sent("slow"))
    }

    @Test
    fun отказ_забывается_когда_положение_переменилось() {
        fun refuse() = repeat(4) { guard.failed("g", "g", "403") }
        refuse()
        assertFalse(sent("g"))
        guard.passed("join", changed = true)
        assertTrue(sent("g"), "вступили — прежний отказ был про прежнее")
        refuse()
        guard.passed("other", changed = false)
        assertFalse(sent("g"), "чужой вопрос ничего не менял")
        guard.changed()
        assertTrue(sent("g"), "пришло событие")
        refuse()
        guard.linkBack()
        assertTrue(sent("g"), "связь вернулась")
    }

    // ── Сервер остановил всё устройство ─────────────────────────────────────

    @Test
    fun предел_на_устройство_останавливает_всё_кроме_звонков_и_сообщений() {
        guard.failed("a", "a", "429", serverWaitMs = 40_000, everything = true)
        assertEquals(RequestGuard.Pass.Hold("429"), go("b"))
        assertTrue(sent("call", urgent = true))
        guard.linkBack()
        assertFalse(sent("b"), "он не про связь")
        clock += 40_000
        assertTrue(sent("b"))
    }

    // ── Общий темп ──────────────────────────────────────────────────────────

    @Test
    fun самая_занятая_минута_человека_проходит_без_задержек() {
        // 144 запроса за минуту — больше ни в одном из 122 отчётов; и 32 за секунду — открытая группа.
        repeat(32) { assertEquals(RequestGuard.Pass.Go(0), go("открыли $it")) }
        repeat(112) {
            clock += 535
            assertEquals(RequestGuard.Pass.Go(0), go("дальше $it"))
        }
    }

    @Test
    fun разные_запросы_без_остановки_упираются_в_темп_ниже_предела_сервера() {
        var sent = 0
        repeat(60_000 / 10) {
            val pass = go("q$it")
            if (pass is RequestGuard.Pass.Go && pass.waitMs == 0L) sent++
            if (pass is RequestGuard.Pass.Go) assertTrue(pass.waitMs <= RequestGuard.LONGEST_MS)
            clock += 10
        }
        // Из очереди вышли бы и те, кому сказано подождать; всего выданного за минуту не больше ведра и притока.
        assertTrue(sent >= RequestGuard.BURST, "сразу прошло $sent")
        val perMinute = RequestGuard.BURST + RequestGuard.PER_SECOND * 60
        assertTrue(perMinute < 300, "за минуту может уйти $perMinute при пределе сервера 300")
        assertTrue(sent("звонок", urgent = true), "звонок очереди не ждёт")
    }

    @Test
    fun срочный_проходит_но_не_бесконечно() {
        repeat(RequestGuard.FREE_URGENT) {
            assertTrue(sent("call", urgent = true))
            guard.failed("call", "call", "500")
        }
        assertTrue(sent("call", urgent = true))
        guard.failed("call", "call", "500")
        assertFalse(sent("call", urgent = true), "одиннадцать отказов подряд — это уже ошибка, а не звонок")
    }

    @Test
    fun что_вне_очереди_и_что_только_спрашивает() {
        for ((m, p) in listOf("POST" to "calls", "GET" to "calls/updates", "POST" to "messages", "POST" to "groups/1/messages", "GET" to "groups/1/keys", "GET" to "keys/devices")) {
            assertTrue(RequestGuard.urgent(m, "/api/v1/$p"), "$m $p")
        }
        for ((m, p) in listOf("GET" to "groups/1/messages", "GET" to "groups", "POST" to "entities/about", "GET" to "callsign")) {
            assertFalse(RequestGuard.urgent(m, "/api/v1/$p"), "$m $p")
        }
        assertTrue(RequestGuard.asks("POST", "/api/v1/users/names"))
        assertFalse(RequestGuard.asks("POST", "/api/v1/messages"), "два одинаковых сообщения — два сообщения")
    }
}
