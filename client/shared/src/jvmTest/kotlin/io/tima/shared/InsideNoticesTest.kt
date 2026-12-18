package io.tima.shared

import androidx.compose.runtime.mutableStateOf
import io.tima.core.notify.Notice
import io.tima.core.notify.Notifier
import io.tima.core.words.RussianWords
import io.tima.domain.chat.BookEntry
import io.tima.domain.chat.BookKey
import io.tima.domain.chat.BookList
import io.tima.domain.chat.InAppAfter
import io.tima.domain.chat.InAppKind
import io.tima.domain.chat.InAppLook
import io.tima.domain.chat.InAppMove
import io.tima.domain.chat.InAppNotices
import io.tima.domain.chat.InAppSettings
import io.tima.domain.chat.InAppTarget
import io.tima.domain.chat.MediaSummary
import io.tima.domain.chat.PersonLook
import io.tima.feature.shell.Window
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Уведомления внутри приложения в связке с остальным (ПЛАН-(ВУ)): что до них доходит из `Notices`, куда ведёт нажатие,
 * как считаются места. Сами правила — `InAppNoticesTest` в `domain-chat`.
 */
class InsideNoticesTest {

    private class Shade : Notifier {
        val rows = mutableListOf<Notice>()
        override fun show(notice: Notice): Long {
            rows += notice
            return 0
        }

        override fun hide(key: String) = Unit
        override fun hideAll() = Unit
        override fun badge(total: Int) = Unit
    }

    private val shade = Shade()
    private var clock = 5_000_000L
    private var settings = InAppSettings()
    private val inside = InAppNotices({ settings }) { clock }.apply {
        visible(true)
        moved(setOf("window:social"), InAppMove.Switch, entity = false)
    }
    private val shown get() = inside.state.value.shown.map { it.notice }

    private fun entry(id: String, name: String, list: BookList = BookList.Usual) =
        BookEntry(id = BookKey.ofPhone("+7916000$id"), phone = "+7916000$id", namePhone = name, userId = "u-$id", list = list)

    private fun TestScope.notices(quiet: QuietHours = QuietHours(), muted: Set<String> = emptySet()) = Notices(
        notifier = shade, me = "u-me",
        entryOf = { id -> listOf(entry("1122", "Борис"), entry("3344", "Спам", BookList.Blocked)).firstOrNull { it.userId == id } },
        cardOf = { null }, look = { PersonLook() }, words = { RussianWords }, journal = MemoryNoticeJournal(), now = { clock }, scope = this,
        inCall = { false }, mutedOf = { id, _ -> id in muted }, quiet = { quiet }, inside = inside,
    )

    private suspend fun Notices.message(chat: String, from: String, id: Long, text: String? = "Привет", atMs: Long = clock) {
        arrived(chat, from, ref = "$chat/$id", sentAtMs = atMs)
        opened(chat, from, OpenedMessage(id, text, atMs))
    }

    @Test
    fun внутрь_попадает_после_проверки_подписи_с_именем_и_текстом() = runTest {
        val n = notices()
        n.arrived("c-1", "u-1122", ref = "c-1/7", sentAtMs = clock)
        assertTrue(shown.isEmpty(), "до проверки подписи имени верить нельзя")
        n.opened("c-1", "u-1122", OpenedMessage(7, "Привет", clock))
        val one = shown.single()
        assertEquals("Борис", one.name)
        assertEquals("Привет", one.text)
        assertEquals(InAppTarget.Chat("c-1", 7), one.target)
        assertTrue(shade.rows.isNotEmpty(), "шторка живёт своей жизнью")
    }

    @Test
    fun заблокированный_отключённый_и_не_беспокоить_молчат_и_внутри() = runTest {
        notices().message("c-2", "u-3344", 1)
        notices(muted = setOf("c-1")).message("c-1", "u-1122", 2)
        val allDay = QuietHours(on = true, from = 0, to = 1439)
        notices(quiet = allDay).message("c-1", "u-1122", 3)
        // В последнюю минуту суток «весь день» не действует — тогда проверять нечего.
        if (allDay.now()) assertTrue(shown.isEmpty(), "показано: ${shown.map { it.key }}")
    }

    @Test
    fun закрыть_карточку_не_значит_прочитать() = runTest {
        val n = notices()
        n.message("c-1", "u-1122", 1)
        val before = shade.rows.size
        inside.close()
        testScheduler.advanceUntilIdle()
        assertEquals(before, shade.rows.size, "шторку закрытие не трогает")
    }

    @Test
    fun пропущенный_показан_один_раз_а_старый_из_догонки_нет() = runTest {
        val n = notices()
        repeat(3) { n.missed("call-1", "u-1122", atMs = clock) }
        assertEquals(listOf(InAppKind.Missed), shown.map { it.kind })
        n.missed("call-old", "u-1122", atMs = clock - 3_600_000)
        assertEquals(1, shown.size, "звонили, пока приложения на экране не было")
        n.callsViewed()
        assertTrue(shown.isEmpty(), "открыли «Звонки»")
    }

    @Test
    fun прочитан_здесь_или_на_другом_устройстве_уходит_из_карточки() = runTest {
        val n = notices()
        n.message("c-1", "u-1122", 1)
        n.viewed("c-1", "прочитано на другом устройстве")
        assertTrue(shown.isEmpty())
    }

    @Test
    fun подсказка_windows_не_всплывает_только_когда_окно_впереди_и_карточки_включены() = runTest {
        val n = notices()
        n.message("c-1", "u-1122", 1)
        assertTrue(shade.rows.last().popup, "окно за другими — как раньше")
        n.windowFront = true
        n.message("c-2", "u-1122", 2)
        assertFalse(shade.rows.last().popup, "впереди — говорит карточка")
        n.entityNew("group", "g-1", 5)
        assertTrue(shade.rows.last().popup, "о группе карточки нет — подсказка остаётся")
        settings = InAppSettings(on = false)
        n.message("c-3", "u-1122", 3)
        assertTrue(shade.rows.last().popup, "карточки выключены")
    }

    // ── Переходы ────────────────────────────────────────────────────────────

    @Test
    fun чат_по_уведомлению_встаёт_поверх_и_назад_ведёт_откуда_ушли() {
        val nav = Navigator(mutableStateOf(Window.Social))
        nav.open(Where.ChannelFeed("news", "Новости"))
        assertEquals(InAppMove.Other, nav.lastMove)
        nav.open(Where.Chat("c-1", null), Via.InApp)
        assertEquals(InAppMove.Entry, nav.lastMove)
        assertEquals(Window.Social, nav.window, "окно то же")
        nav.where = Where.Nothing
        assertEquals(InAppMove.Back, nav.lastMove, "стрелка шапки — тоже «назад»")
        assertEquals(Where.ChannelFeed("news", "Новости"), nav.where)
    }

    @Test
    fun пропущенный_из_чата_того_же_окна_возвращает_в_этот_чат() {
        val nav = Navigator(mutableStateOf(Window.Phone))
        nav.open(Where.Chat("c-olya", null))
        nav.enter(Window.Phone, Via.InApp)
        assertEquals(Where.Nothing, nav.where, "«Телефон» с начала — на «Звонках»")
        assertTrue(nav.back())
        assertEquals(Where.Chat("c-olya", null), nav.where)
    }

    @Test
    fun прокрутка_к_сообщению_не_переход_а_окно_и_чат_разные_места() {
        assertEquals(insidePlace(Window.Social, Where.Chat("c-1", "Аня")), insidePlace(Window.Phone, Where.Chat("c-1", null, jumpTo = 9)))
        assertEquals(insidePlace(Window.Phone, Where.Settings()), insidePlace(Window.Phone, Where.Settings(io.tima.feature.shell.SettingsItem.NOTIFICATIONS)))
        assertEquals(setOf("window:phone"), insidePlace(Window.Phone, Where.Nothing))
        assertTrue(insidePlace(Window.Phone, Where.Nothing) != insidePlace(Window.Social, Where.Nothing))
        // Личное открыто только в своём чате — на этом самом ключе; в «Телефоне» уведомление показывается, как везде.
        val m = insideMessage("c-1", 1, "u", "Аня", null, 0)
        assertEquals(insidePlace(Window.Social, Where.Chat("c-1", null)), m.seenAt)
        assertEquals(emptySet(), insideMissed("call-1", "u", "Аня", 0).seenAt)
    }

    @Test
    fun снимает_вход_в_разговор_а_окно_настройки_и_страница_нет() {
        assertTrue(listOf(Where.Chat("c", null), Where.ChannelFeed("n", "Новости"), Where.Comments("n", 1), Where.Thread("group", "g", "Г")).all(::insideTalk))
        // Страница группы, канала, сообщества и все пункты настроек — не снимают (заказчик 2026-12-18).
        assertFalse(
            listOf(
                Where.Nothing, Where.Settings(), Where.Settings(io.tima.feature.shell.SettingsItem.NOTIFICATIONS), Where.Person("u"), Where.Members("g", null),
                Where.Manage("group", "g", "Г"), Where.Community("s"), Where.Showcase("group", "g", "Г"), Where.NotifySettings("channel", "n", "Н"),
            ).any(::insideTalk),
        )
        // В «Социуме» осталась открытой лента канала: вернулись в окно — это окно, а не вход в канал.
        val nav = Navigator(mutableStateOf(Window.Social))
        nav.open(Where.ChannelFeed("news", "Новости"))
        nav.enter(Window.Phone, Via.Rail)
        assertEquals(InAppMove.Switch, nav.lastMove)
        nav.toCall()
        assertEquals(InAppMove.Switch, nav.lastMove)
    }

    @Test
    fun окно_звонка_не_переход() {
        // Живая проверка 2026-12-17: позвонили — и показанное сообщение погасло, хотя человек никуда не ходил.
        assertEquals(null, insidePlace(Window.Call, Where.Nothing))
    }

    // ── Слова и настройки ───────────────────────────────────────────────────

    @Test
    fun текст_одной_строкой_а_без_текста_словами() {
        assertEquals("Привет. Как дела?", insideText("Привет.\nКак дела?", RussianWords))
        assertEquals("Фото · 3", insideText(MediaSummary.of(MediaSummary.Kind.PHOTO, 3), RussianWords))
        assertEquals(null, insideText(null, RussianWords))
    }

    @Test
    fun настройки_по_умолчанию_и_прочитано_через_секунду() {
        assertEquals(InAppSettings(on = true, look = InAppLook.Two, showText = true, replies = false, groups = false, after = InAppAfter.Ten), InsideKeys.settings(emptyMap()))
        assertEquals(InAppLook.Face, InsideKeys.settings(mapOf(InsideKeys.LOOK to "0")).look)
        assertEquals(1, InsideKeys.seenSeconds(emptyMap()))
        assertEquals(5, InsideKeys.seenSeconds(mapOf(InsideKeys.SEEN to "5")))
        assertEquals(1, InsideKeys.seenSeconds(mapOf(InsideKeys.SEEN to "0")), "нуля нет: мелькнувшее — не прочитанное")
        val set = InsideKeys.settings(mapOf(InsideKeys.ON to "0", InsideKeys.LOOK to "1", InsideKeys.TEXT to "0", InsideKeys.REPLIES to "1", InsideKeys.HOLD to "1", InsideKeys.AFTER to "chat"))
        assertEquals(InAppSettings(on = false, look = InAppLook.One, showText = false, replies = true, hold = true, after = InAppAfter.Chat), set)
    }
}
