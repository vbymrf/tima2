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
    private var skew = 0L
    private val box = InAppNotices({ settings }, { skew }, { clock }).apply {
        visible(true)
        go(SOCIAL, InAppMove.Switch)
    }
    private val shown get() = box.state.value.shown.map { it.notice.key }
    private val waiting get() = box.state.value.waiting.map { it.key }
    private var number = 0L

    private fun message(from: String, at: Long = clock): InAppNotice {
        val id = ++number
        return InAppNotice(
            key = InAppNotices.messageKey(from, id), kind = InAppKind.Message, chat = InAppNotices.chatKey(from), who = from, name = from, atMs = at,
            target = InAppTarget.Chat(from, id), seenAt = setOf(InAppNotices.chatKey(from)), text = "текст $id",
        )
    }

    private fun missed(from: String) = InAppNotice(
        key = "call-${++number}", kind = InAppKind.Missed, chat = InAppNotices.chatKey(from), who = from, name = from, atMs = clock,
        target = InAppTarget.Calls, seenAt = emptySet(),
    )

    private fun reply() = InAppNotice(
        key = "reply-${++number}", kind = InAppKind.Reply, chat = "reply:channel:n", who = "anya", name = "Аня", atMs = clock,
        target = InAppTarget.Comment("channel", "n", 1, 2, 0), seenAt = setOf("comments:channel:n:1"), place = "Новости",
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
    fun часы_телефона_спешат_и_сверились_уже_после_открытия_первое_сообщение_показано() {
        // Samsung спешил на 1 мин 32 с (2026-12-18): окно показалось до ответа сервера, и полторы минуты всё было «без окна».
        skew = -92_000
        clock += 5_000
        assertEquals(InAppOutcome.Shown, box.arrive(message("petr", at = clock + skew)))
        assertEquals(InAppOutcome.Outside, box.arrive(message("mama", at = clock + skew - 60_000)), "а старое — по-прежнему без окна")
    }

    @Test
    fun обрыв_связи_при_открытом_окне_показывается_хоть_и_написано_раньше() {
        clock += 60_000
        assertEquals(InAppOutcome.Shown, box.arrive(message("petr", at = clock - 40_000)))
    }

    @Test
    fun открытый_чат_карточки_не_даёт_а_окна_дают_все() {
        box.go(setOf("chat:petr"), InAppMove.Other)
        assertEquals(InAppOutcome.Visible, box.arrive(message("petr")))
        assertEquals(InAppOutcome.Shown, box.arrive(message("mama")), "другой чат — показываем")
        assertEquals(InAppOutcome.Shown, box.arrive(missed("petr")), "звонок в чате не виден")
        // Заказчик 2026-12-18: «находимся в Телефон, Чаты — уведомление приходит в шапку».
        box.go(PHONE, InAppMove.Switch)
        assertEquals(InAppOutcome.Shown, box.arrive(message("mama")))
        assertEquals(InAppOutcome.Shown, box.arrive(missed("petr")))
        assertEquals(InAppOutcome.Shown, box.arrive(reply()))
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
    fun вход_в_переписку_или_сущность_снимает_показанное_раньше_двух_секунд_а_свежее_едет_с_нами() {
        for (entity in listOf(CHANNEL, setOf("chat:olya"))) {
            box.close()
            clock += 10_000
            box.go(SOCIAL, InAppMove.Back)
            val old = message("petr")
            box.arrive(old)
            clock += 1_500
            val fresh = message("mama")
            box.arrive(fresh)
            clock += 600
            box.go(entity, InAppMove.Other)
            assertEquals(listOf(fresh.key), shown, "$entity")
        }
    }

    @Test
    fun окна_вкладки_звонок_настройки_и_назад_не_снимают() {
        val petr = message("petr")
        box.arrive(petr)
        val walk = listOf(
            PHONE to InAppMove.Switch, setOf("window:activity") to InAppMove.Switch, setOf("settings") to InAppMove.Other,
            PHONE to InAppMove.Back, setOf("person:olya") to InAppMove.Other,
            // Окно, где осталась открытой переписка: сменили окно, а не вошли в неё.
            setOf("chat:olya") to InAppMove.Switch, SOCIAL to InAppMove.Switch, CHANNEL to InAppMove.Back,
        )
        for ((place, how) in walk) {
            clock += 30_000
            box.go(place, how)
            assertEquals(listOf(petr.key), shown, "$place, $how")
        }
        // Звонок места не меняет: экран занят, потом всё на месте.
        box.busy(true)
        clock += 60_000
        box.busy(false)
        assertEquals(listOf(petr.key), shown)
    }

    @Test
    fun свайп_и_назад_мимо_своей_переписки_не_снимают_а_прочтение_снимает() {
        // Заказчик 2026-12-18: «свайп влево и вправо может переместить на чат — тоже не снимаем… и стрелка назад».
        val petr = message("petr")
        box.arrive(petr)
        for (how in listOf(InAppMove.Switch, InAppMove.Back)) {
            clock += 30_000
            box.go(setOf("chat:petr"), how)
            assertTrue(box.state.value.here.isEmpty(), "сообщение перед глазами — карточки о нём нет")
            box.go(PHONE, InAppMove.Switch)
            assertEquals(listOf(petr.key), box.state.value.here.map { it.notice.key }, "$how: проскочили мимо — уведомление на месте")
        }
        box.go(setOf("chat:petr"), InAppMove.Switch)
        box.read("chat:petr")
        assertTrue(shown.isEmpty(), "задержались и прочитали")
        box.arrive(message("petr").also { box.go(PHONE, InAppMove.Switch) })
        box.go(setOf("chat:petr"), InAppMove.Other)
        assertTrue(shown.isEmpty(), "открыли сами — снято сразу")
    }

    @Test
    fun то_же_место_переходом_не_считается() {
        box.arrive(message("petr"))
        clock += 10_000
        box.go(SOCIAL, InAppMove.Other)
        assertEquals(1, shown.size)
    }

    @Test
    fun по_уведомлению_и_назад_список_остаётся_без_открытого() {
        box.go(CHANNEL, InAppMove.Other)
        val petr = message("petr")
        val mama = message("mama")
        val olya = message("olya")
        listOf(petr, mama, olya).forEach { box.arrive(it) }
        clock += 30_000
        box.taken(mama.key)
        box.go(setOf("chat:mama"), InAppMove.Entry)
        assertEquals(listOf(petr.key, olya.key), shown, "ушли в чат — минус одно")
        clock += 30_000
        box.go(CHANNEL, InAppMove.Back)
        assertEquals(listOf(petr.key, olya.key), shown, "вернулись — список на месте")
        clock += 30_000
        box.go(SOCIAL, InAppMove.Back)
        assertEquals(listOf(petr.key, olya.key), shown, "и дальше «назад» — тоже")
    }

    @Test
    fun по_пропущенному_на_звонки_уходят_только_пропущенные() {
        // Живая проверка 2026-12-17: сообщение Redmi пропало из списка, хотя открывали пропущенный от realme.
        box.go(CHANNEL, InAppMove.Other)
        val redmi = message("redmi")
        val call = missed("realme")
        val other = missed("honor")
        listOf(redmi, call, other).forEach { box.arrive(it) }
        box.taken(call.key)
        box.go(PHONE, InAppMove.Entry)
        assertEquals(listOf(redmi.key, other.key), shown)
        box.missedSeen()
        assertEquals(listOf(redmi.key), shown, "пропущенные на «Звонках» видели, сообщение — нет")
    }

    @Test
    fun из_чата_по_второму_уведомлению_и_два_раза_назад() {
        val petr = message("petr")
        val mama = message("mama")
        val olya = message("olya")
        listOf(petr, mama, olya).forEach { box.arrive(it) }
        box.taken(petr.key)
        box.go(setOf("chat:petr"), InAppMove.Entry)
        box.taken(mama.key)
        box.go(setOf("chat:mama"), InAppMove.Entry)
        clock += 30_000
        box.go(setOf("chat:petr"), InAppMove.Back)
        box.go(SOCIAL, InAppMove.Back)
        assertEquals(listOf(olya.key), shown)
    }

    @Test
    fun из_чата_уведомления_на_человека_список_держится_а_в_другую_переписку_гаснет() {
        val petr = message("petr")
        box.arrive(petr)
        box.arrive(message("mama"))
        box.go(setOf("chat:mama"), InAppMove.Entry)
        clock += 30_000
        box.go(setOf("person:mama"), InAppMove.Other)
        assertEquals(listOf(petr.key), shown)
        box.go(setOf("chat:olya"), InAppMove.Other)
        assertTrue(shown.isEmpty())
    }

    // ── «Только крестиком» (заказчик 2026-12-18) ────────────────────────────

    @Test
    fun только_крестиком_ни_переход_ни_прочтение_ни_уход_из_приложения_не_снимают() {
        settings = InAppSettings(hold = true)
        val petr = message("petr")
        val mama = message("mama")
        val call = missed("olya")
        listOf(petr, mama, call).forEach { box.arrive(it) }
        val all = listOf(petr.key, mama.key, call.key)
        clock += 30_000
        box.taken(petr.key)
        box.go(setOf("chat:petr"), InAppMove.Entry)
        box.read("chat:petr")
        assertEquals(listOf(mama.key, call.key), box.state.value.here.map { it.notice.key }, "в самой переписке её сообщение перед глазами")
        box.go(SOCIAL, InAppMove.Back)
        assertEquals(all, box.state.value.here.map { it.notice.key }, "вышли — список прежний")
        box.go(CHANNEL, InAppMove.Other)
        box.missedSeen()
        assertEquals(all, shown)
        box.visible(false)
        assertEquals(InAppOutcome.Away, box.arrive(message("olya")), "пришедшее без окна — дело шторки")
        box.visible(true)
        assertEquals(all, shown)
        val olya = message("olya")
        box.arrive(olya)
        assertEquals(all + olya.key, shown, "копится")
        box.gone(mama.key)
        assertEquals(listOf(petr.key, call.key, olya.key), shown, "удалённое автором показывать нечего")
        box.close()
        assertTrue(shown.isEmpty())
    }

    @Test
    fun только_крестиком_ждущее_но_уже_увиденное_не_встаёт() {
        settings = InAppSettings(hold = true)
        box.close()
        box.arrive(message("petr"))
        val mama = message("mama")
        box.arrive(mama)
        box.read("chat:petr")
        clock += 10_000
        box.tick()
        assertEquals(listOf(mama.key), shown)
    }

    @Test
    fun открыли_чат_уходят_все_его_сообщения() {
        val first = message("mama")
        val second = message("mama")
        val petr = message("petr")
        listOf(first, petr, second).forEach { box.arrive(it) }
        box.taken(second.key)
        box.go(setOf("chat:mama"), InAppMove.Entry)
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
        box.go(CHANNEL, InAppMove.Other)
        assertEquals(listOf(petr.key, mama.key), waiting)
        box.go(setOf("chat:mama"), InAppMove.Other)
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
        box.go(setOf("chat:petr"), InAppMove.Other)
        box.go(SOCIAL, InAppMove.Back)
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

    /** Переход; переписка ли это или сущность, решает `insideEntity` в `shared` — здесь по ключу. */
    private fun InAppNotices.go(place: Set<String>, how: InAppMove) =
        moved(place, how, entity = place.any { it.substringBefore(':') in setOf("chat", "channel", "comments") })

    private companion object {
        val SOCIAL = setOf("window:social")
        val PHONE = setOf("window:phone")
        val CHANNEL = setOf("channel:news")
    }
}
