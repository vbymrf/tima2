package io.tima.domain.chat

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Правила уведомлений внутри приложения — ПЛАН-(ВУ) §3, по тесту на строку. Часы свои. */
class InAppNoticesTest {

    private var clock = 1_000_000L
    private var settings = InAppSettings(replies = true)
    private val box = InAppNotices({ settings }, { clock }).apply {
        visible(true)
        moved(SOCIAL, InAppMove.Other)
    }
    private val shown get() = box.state.value.shown.map { it.notice.key }
    private val waiting get() = box.state.value.waiting.map { it.key }
    private var number = 0L

    private fun message(from: String, at: Long = clock): InAppNotice {
        val id = ++number
        return InAppNotice(
            key = InAppNotices.messageKey(from, id), kind = InAppKind.Message, chat = InAppNotices.chatKey(from), who = from, name = from, atMs = at,
            target = InAppTarget.Chat(from, id), seenAt = setOf(InAppNotices.chatKey(from), "window:phone"), text = "текст $id",
        )
    }

    private fun missed(from: String) = InAppNotice(
        key = "call-${++number}", kind = InAppKind.Missed, chat = InAppNotices.chatKey(from), who = from, name = from, atMs = clock,
        target = InAppTarget.Calls, seenAt = setOf("window:phone"),
    )

    private fun reply() = InAppNotice(
        key = "reply-${++number}", kind = InAppKind.Reply, chat = "reply:channel:n", who = "anya", name = "Аня", atMs = clock,
        target = InAppTarget.Comment("channel", "n", 1, 2, 0), seenAt = setOf("window:talk", "comments:channel:n:1"), place = "Новости",
    )

    // ── Пришло ──────────────────────────────────────────────────────────────

    @Test
    fun личное_в_чужом_месте_показывается_и_дуга_бежит_пять_секунд() {
        assertEquals(InAppOutcome.Shown, box.arrive(message("petr")))
        assertEquals(clock + 5_000, box.state.value.spinUntilMs)
    }

    @Test
    fun выключено_в_настройках_не_показывается() {
        settings = InAppSettings(on = false)
        assertEquals(InAppOutcome.Off, box.arrive(message("petr")))
        settings = InAppSettings(replies = false)
        assertEquals(InAppOutcome.Off, box.arrive(reply()))
        assertEquals(InAppOutcome.Shown, box.arrive(message("petr")), "выключены только ответы")
        // Группы — своей настройкой (ПЛАН-(УО) §5): «Ответы вам» их не включает.
        settings = InAppSettings(replies = true)
        val group = reply().copy(kind = InAppKind.Group, target = InAppTarget.Group("g", 1, "Садоводы"))
        assertEquals(InAppOutcome.Off, box.arrive(group))
        settings = InAppSettings(groups = true)
        assertEquals(InAppOutcome.Shown, box.arrive(group))
    }

    @Test
    fun окно_не_на_экране_не_показывается_ни_сейчас_ни_потом() {
        box.visible(false)
        assertEquals(InAppOutcome.Away, box.arrive(message("petr")))
        box.visible(true)
        assertEquals(0, box.tick())
        assertTrue(shown.isEmpty())
    }

    @Test
    fun пришедшее_пока_окна_не_было_доехало_при_открытом_не_показывается() {
        val written = clock
        box.visible(false)
        clock += 60_000
        box.visible(true)
        assertEquals(InAppOutcome.Outside, box.arrive(message("petr", at = written + 30_000)))
    }

    @Test
    fun обрыв_связи_при_открытом_окне_показывается_хоть_и_написано_раньше() {
        clock += 60_000
        assertEquals(InAppOutcome.Shown, box.arrive(message("petr", at = clock - 40_000)))
    }

    @Test
    fun открытый_чат_и_окно_телефон_карточки_не_дают() {
        box.moved(setOf("chat:petr"), InAppMove.Other)
        assertEquals(InAppOutcome.Visible, box.arrive(message("petr")))
        assertEquals(InAppOutcome.Shown, box.arrive(message("mama")), "другой чат — показываем")
        assertEquals(InAppOutcome.Shown, box.arrive(missed("petr")), "звонок в чате не виден")
        box.moved(setOf("window:phone"), InAppMove.Other)
        assertEquals(InAppOutcome.Visible, box.arrive(message("mama")))
        assertEquals(InAppOutcome.Visible, box.arrive(missed("petr")))
        assertEquals(InAppOutcome.Shown, box.arrive(reply()), "ответ в «Телефоне» не виден")
    }

    @Test
    fun повтор_того_же_второй_раз_не_встаёт() {
        val m = message("petr")
        box.arrive(m)
        assertEquals(InAppOutcome.Repeat, box.arrive(m))
        assertEquals(1, shown.size)
    }

    // ── Переходы ────────────────────────────────────────────────────────────

    @Test
    fun переход_гасит_показанное_раньше_двух_секунд_а_свежее_едет_с_нами() {
        val old = message("petr")
        box.arrive(old)
        clock += 1_500
        val fresh = message("mama")
        box.arrive(fresh)
        clock += 600
        box.moved(CHANNEL, InAppMove.Other)
        assertEquals(listOf(fresh.key), shown)
        clock += 2_000
        box.moved(SOCIAL, InAppMove.Back)
        assertTrue(shown.isEmpty(), "обычное «назад» — тоже переход")
    }

    @Test
    fun то_же_место_переходом_не_считается() {
        box.arrive(message("petr"))
        clock += 10_000
        box.moved(SOCIAL, InAppMove.Other)
        assertEquals(1, shown.size)
    }

    @Test
    fun по_уведомлению_и_назад_список_остаётся_без_открытого() {
        box.moved(CHANNEL, InAppMove.Other)
        val petr = message("petr")
        val mama = message("mama")
        val olya = message("olya")
        listOf(petr, mama, olya).forEach { box.arrive(it) }
        clock += 30_000
        box.taken(mama.key)
        box.moved(setOf("chat:mama"), InAppMove.Entry)
        assertEquals(listOf(petr.key, olya.key), shown, "ушли в чат — минус одно")
        clock += 30_000
        box.moved(CHANNEL, InAppMove.Back)
        assertEquals(listOf(petr.key, olya.key), shown, "вернулись — список на месте")
        clock += 30_000
        box.moved(SOCIAL, InAppMove.Back)
        assertTrue(shown.isEmpty(), "дальше — обычный переход")
    }

    @Test
    fun по_пропущенному_в_телефон_личное_прячется_а_после_назад_снова_в_списке() {
        // Живая проверка 2026-12-17: сообщение Redmi пропало из списка, хотя открывали пропущенный от realme.
        box.moved(CHANNEL, InAppMove.Other)
        val redmi = message("redmi")
        val call = missed("realme")
        val other = missed("honor")
        listOf(redmi, call, other).forEach { box.arrive(it) }
        box.taken(call.key)
        box.moved(setOf("window:phone"), InAppMove.Entry)
        assertTrue(box.state.value.here.isEmpty(), "в «Телефоне» эмблемы личного нет")
        clock += 30_000
        box.moved(CHANNEL, InAppMove.Back)
        assertEquals(listOf(redmi.key), box.state.value.here.map { it.notice.key }, "пропущенные на «Звонках» видели, сообщение — нет")
        // А обычный переход в «Телефон» — гасит, как и прежде.
        box.moved(setOf("window:phone"), InAppMove.Other)
        box.moved(CHANNEL, InAppMove.Back)
        assertTrue(shown.isEmpty())
    }

    @Test
    fun из_чата_по_второму_уведомлению_и_два_раза_назад() {
        val petr = message("petr")
        val mama = message("mama")
        val olya = message("olya")
        listOf(petr, mama, olya).forEach { box.arrive(it) }
        box.taken(petr.key)
        box.moved(setOf("chat:petr"), InAppMove.Entry)
        box.taken(mama.key)
        box.moved(setOf("chat:mama"), InAppMove.Entry)
        clock += 30_000
        box.moved(setOf("chat:petr"), InAppMove.Back)
        box.moved(SOCIAL, InAppMove.Back)
        assertEquals(listOf(olya.key), shown)
    }

    @Test
    fun из_чата_уведомления_пошли_дальше_сами_список_гаснет() {
        box.arrive(message("petr"))
        box.arrive(message("mama"))
        box.moved(setOf("chat:mama"), InAppMove.Entry)
        clock += 30_000
        box.moved(setOf("person:mama"), InAppMove.Other)
        assertTrue(shown.isEmpty())
        box.arrive(message("petr"))
        clock += 30_000
        box.moved(setOf("chat:mama"), InAppMove.Back)
        assertTrue(shown.isEmpty(), "«назад» сюда — уже не с уведомления")
    }

    @Test
    fun открыли_чат_уходят_все_его_сообщения() {
        val first = message("mama")
        val second = message("mama")
        val petr = message("petr")
        listOf(first, petr, second).forEach { box.arrive(it) }
        box.taken(second.key)
        box.moved(setOf("chat:mama"), InAppMove.Entry)
        assertEquals(listOf(petr.key), shown, "в открытом чате видны оба")
    }

    // ── Закрыли ─────────────────────────────────────────────────────────────

    @Test
    fun после_закрытия_десять_секунд_новое_ждёт_потом_показывается_разом() {
        box.arrive(message("petr"))
        box.close()
        assertTrue(shown.isEmpty())
        clock += 3_000
        val a = message("mama")
        assertEquals(InAppOutcome.Waiting, box.arrive(a))
        clock += 6_999
        val b = message("petr")
        box.arrive(b)
        assertEquals(0, box.tick(), "на десятой секунде ещё рано")
        clock += 1
        assertEquals(2, box.tick())
        assertEquals(listOf(a.key, b.key), shown)
    }

    @Test
    fun ждущее_переход_не_гасит_но_место_где_оно_видно_снимает() {
        box.close()
        val petr = message("petr")
        val mama = message("mama")
        box.arrive(petr)
        box.arrive(mama)
        clock += 5_000
        box.moved(CHANNEL, InAppMove.Other)
        assertEquals(listOf(petr.key, mama.key), waiting)
        box.moved(setOf("chat:mama"), InAppMove.Other)
        assertEquals(listOf(petr.key), waiting)
    }

    @Test
    fun не_показывать_этот_чат_до_его_открытия() {
        settings = InAppSettings(after = InAppAfter.Chat)
        box.arrive(message("petr"))
        box.arrive(message("mama"))
        box.close()
        clock += 20_000
        assertEquals(InAppOutcome.Muted, box.arrive(message("petr")))
        assertEquals(InAppOutcome.Muted, box.arrive(message("mama")), "закрыт весь список — оба чата")
        assertEquals(InAppOutcome.Shown, box.arrive(message("olya")))
        box.moved(setOf("chat:petr"), InAppMove.Other)
        box.moved(SOCIAL, InAppMove.Back)
        assertEquals(InAppOutcome.Shown, box.arrive(message("petr")), "чат открывали — запрет снят")
        assertEquals(InAppOutcome.Muted, box.arrive(message("mama")))
    }

    @Test
    fun не_показывать_до_следующего_открытия_приложения() {
        settings = InAppSettings(after = InAppAfter.App)
        box.arrive(message("petr"))
        box.close()
        clock += 60_000
        assertEquals(InAppOutcome.Muted, box.arrive(message("olya")))
        box.visible(false)
        box.visible(true)
        assertEquals(InAppOutcome.Shown, box.arrive(message("olya")))
    }

    // ── Занят экран, раскрытие, уборка ──────────────────────────────────────

    @Test
    fun экран_занят_копим_освободился_показываем() {
        box.busy(true)
        val m = message("petr")
        assertEquals(InAppOutcome.Waiting, box.arrive(m))
        assertEquals(0, box.tick())
        box.busy(false)
        assertEquals(1, box.tick())
        assertEquals(listOf(m.key), shown)
    }

    @Test
    fun эмблема_раскрывает_и_сворачивает_пустую_не_раскрыть() {
        box.toggle()
        assertFalse(box.state.value.open)
        box.arrive(message("petr"))
        box.toggle()
        assertTrue(box.state.value.open)
        box.toggle()
        assertFalse(box.state.value.open)
    }

    @Test
    fun один_человек_фото_разные_нет() {
        assertNull(box.state.value.onlyFrom)
        box.arrive(message("petr"))
        box.arrive(missed("petr"))
        assertEquals("petr", box.state.value.onlyFrom)
        box.arrive(message("mama"))
        assertNull(box.state.value.onlyFrom)
    }

    @Test
    fun удалённое_уходит_прочитанный_чат_уходит_правка_меняет_текст() {
        val a = message("petr")
        val b = message("mama")
        val c = message("mama")
        val call = missed("olya")
        listOf(a, b, c, call).forEach { box.arrive(it) }
        val spin = box.state.value.spinUntilMs
        clock += 1_000
        box.edited(a.key, "новое")
        assertEquals("новое", box.state.value.shown.first().notice.text)
        assertEquals(spin, box.state.value.spinUntilMs, "от правки дуга не бежит")
        box.gone(b.key)
        assertEquals(listOf(a.key, c.key, call.key), shown)
        box.read("chat:mama")
        assertEquals(listOf(a.key, call.key), shown)
        box.missedSeen()
        assertEquals(listOf(a.key), shown)
    }

    @Test
    fun окно_ушло_гаснет_всё() {
        box.arrive(message("petr"))
        box.busy(true)
        box.arrive(message("mama"))
        box.visible(false)
        assertTrue(shown.isEmpty() && waiting.isEmpty())
    }

    private companion object {
        val SOCIAL = setOf("window:social")
        val CHANNEL = setOf("channel:news")
    }
}
