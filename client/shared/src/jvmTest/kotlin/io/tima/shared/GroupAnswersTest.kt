package io.tima.shared

import io.tima.core.network.EventStreamProtocol
import io.tima.core.notify.Notice
import io.tima.core.notify.Notifier
import io.tima.core.words.RussianWords
import io.tima.domain.chat.BookEntry
import io.tima.domain.chat.BookKey
import io.tima.domain.chat.BookList
import io.tima.domain.chat.ChatLine
import io.tima.domain.chat.ChatPerson
import io.tima.domain.chat.CommentReplyRow
import io.tima.domain.chat.FoundMessage
import io.tima.domain.chat.InAppKind
import io.tima.domain.chat.InAppMove
import io.tima.domain.chat.InAppNotices
import io.tima.domain.chat.InAppSettings
import io.tima.domain.chat.InAppTarget
import io.tima.domain.chat.MessageDisplay
import io.tima.domain.chat.NoticeCounts
import io.tima.domain.chat.NoticeTab
import io.tima.domain.chat.PersonLook
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** «Вам ответили» и «вас упомянули» в группах (ПЛАН-(УО)): шторка, карточка, список; поддельное упоминание. */
class GroupAnswersTest {

    @Test
    fun состав_группы_доходит_до_упоминаний_из_ответа_сервера() {
        // 313: ответ приводился к чужому типу, и упомянутых не было никогда.
        val people = listOf("u-1", "u-2").map { io.tima.core.network.RemoteMember(userId = it, role = "member", joinedAt = null, bannedUntil = null) }
        assertEquals(listOf("u-1", "u-2"), mentionable(io.tima.core.network.MembersResult.Members(people)))
        assertEquals(null, mentionable(io.tima.core.network.MembersResult.Refused(500, "internal")))
    }

    private class Shade : Notifier {
        val rows = linkedMapOf<String, Notice>()
        var sounds = 0
        override fun show(notice: Notice): Long {
            rows[notice.key] = notice
            if (notice.alert) sounds++
            return 0
        }

        override fun hide(key: String) { rows.remove(key) }
        override fun hideAll() = rows.clear()
        override fun badge(total: Int) = Unit
        fun lines() = rows.values.map { it.who to it.what }
    }

    private val shade = Shade()
    private val journal = MemoryNoticeJournal()
    private var clock = 5_000_000L
    private var settings = InAppSettings(groups = true)
    private val inside = InAppNotices({ settings }) { clock }.apply {
        visible(true)
        moved(setOf("window:social"), InAppMove.Switch, entity = false)
    }
    private val shown get() = inside.state.value.shown.map { it.notice }

    /** Что лежит у сервера: номер → текст; нет — не открылось. */
    private val texts = mutableMapOf<Long, String>()
    private var finds = 0
    private var readUpTo = 0L

    /** Прочитано на другом устройстве, а телефон об этом ещё не знает. */
    private var readElsewhere = 0L
    private val caughtUp = mutableListOf<Long>()
    private var rows = listOf<CommentReplyRow>()
    private var myNick = "boris"

    private fun entry(id: String, name: String, list: BookList = BookList.Usual) =
        BookEntry(id = BookKey.ofPhone("+7916000$id"), phone = "+7916000$id", namePhone = name, userId = "u-$id", list = list)

    private fun TestScope.notices(quiet: QuietHours = QuietHours(), muted: Set<String> = emptySet()) = Notices(
        notifier = shade, me = "u-me",
        entryOf = { id -> listOf(entry("1122", "Аня"), entry("3344", "Спам", BookList.Blocked)).firstOrNull { it.userId == id } },
        cardOf = { null }, look = { PersonLook() }, words = { RussianWords }, journal = journal, now = { clock }, scope = this,
        inCall = { false }, groupTitle = { "Садоводы $it" }, mutedOf = { id, _ -> id in muted }, quiet = { quiet }, inside = inside,
    )

    private fun answers(notices: Notices) = GroupAnswers(
        notices = notices, inside = inside, card = { inside.groupsOn }, me = { ChatPerson(nick = myNick) },
        find = { group, id ->
            finds++
            texts[id]?.let { FoundMessage.Found(ChatLine("d$id", group, MessageDisplay.RECEIVED, it, outgoing = false, atMs = clock, localId = 0, serverId = id)) } ?: FoundMessage.Unavailable("closed")
        },
        titleOf = { "Садоводы $it" }, read = { _, id -> id <= readUpTo }, catchUp = { _, id -> caughtUp += id; readUpTo = maxOf(readUpTo, readElsewhere) }, rows = { rows },
    )

    private fun event(id: Long, mention: Boolean = false, from: String = "u-1122", group: String = "g1") =
        EventStreamProtocol.Decision.GroupAnswered(group, id, if (mention) 0 else 5, from, mention, clock, 1)

    @Test
    fun ответ_в_отключённой_группе_виден_и_в_шторке_и_карточкой() = runTest {
        texts[7] = "Приду"
        answers(notices(muted = setOf("g1"))).arrived(event(7))
        assertEquals(listOf<Pair<String?, String>>("Садоводы g1" to "Вам ответили"), shade.lines())
        assertEquals(1, shade.sounds, "группа отключена, а ответ звучит")
        val card = shown.single()
        assertEquals(listOf("Аня", "Садоводы g1", "Приду", InAppKind.Group), listOf(card.name, card.place, card.text, card.kind))
        assertEquals(InAppTarget.Group("g1", 7, "Садоводы g1"), card.target)
    }

    @Test
    fun одна_группа_одна_строка_а_не_новое_и_ответ_рядом() = runTest {
        val n = notices()
        n.entityNew("group", "g1", 7)
        assertEquals("Новое в группе", shade.lines().single().second)
        answers(n).arrived(event(7))
        assertEquals(listOf<Pair<String?, String>>("Садоводы g1" to "Вам ответили"), shade.lines(), "общая строка ушла")
        n.entityNew("group", "g2", 3)
        assertEquals(listOf("Вам ответили", "Новое в группе"), shade.lines().map { it.second })
        answers(n).arrived(event(9, group = "g3"))
        assertTrue(shade.lines().any { it == (null to "Вам ответили в 2 группах") }, "${shade.lines()}")
        assertEquals(3, NoticeCounts(journal.activeNow()).tab(NoticeTab.Groups), "группа с ответом не считается дважды")
        n.viewed("g1", "просмотрена")
        testScheduler.advanceUntilIdle()
        assertTrue(shade.lines().any { it == ("Садоводы g3" to "Вам ответили") }, "посмотрели группу — её строка снята: ${shade.lines()}")
    }

    @Test
    fun упоминание_показывается_только_со_своим_ником_в_тексте() = runTest {
        val a = answers(notices())
        texts[7] = "@anya, гляньте"
        a.arrived(event(7, mention = true))
        a.arrived(event(8, mention = true)) // не открылось — верить нечему
        assertTrue(shade.rows.isEmpty() && shown.isEmpty(), "поддельный список не показан")
        texts[9] = "@Boris, гляньте"
        a.arrived(event(9, mention = true))
        assertEquals("Вас упомянули", shade.lines().single().second)
        assertEquals("@Boris, гляньте", shown.single().text)
        // Сменили ник — по новому узнаётся тоже.
        myNick = "borya"
        texts[10] = "@borya"
        a.arrived(event(10, mention = true, group = "g2"))
        assertEquals(2, shown.size)
    }

    @Test
    fun без_ключа_ответ_виден_именем_и_группой() = runTest {
        answers(notices()).arrived(event(7))
        assertNull(shown.single().text)
        assertEquals("Садоводы g1", shown.single().place)
    }

    @Test
    fun заблокированный_и_прочитанное_молчат_а_настройка_убирает_только_карточку() = runTest {
        val a = answers(notices())
        a.arrived(event(7, from = "u-3344"))
        a.arrived(event(7, from = "u-me"))
        readUpTo = 7
        a.arrived(event(7))
        assertTrue(shade.rows.isEmpty() && shown.isEmpty())
        settings = InAppSettings()
        finds = 0
        a.arrived(event(8))
        assertEquals("Вам ответили", shade.lines().single().second, "шторка — всегда")
        assertTrue(shown.isEmpty(), "внутри приложения по умолчанию — нет")
        assertEquals(0, finds, "карточка не нужна — за текстом не ходим")
    }

    @Test
    fun прочитанное_на_другом_устройстве_снимается_как_только_телефон_узнал() = runTest {
        readElsewhere = 7
        answers(notices(muted = setOf("g1"))).arrived(event(7))
        testScheduler.advanceUntilIdle()
        assertEquals(listOf(7L), caughtUp, "вершину отключённой группы сервер сам не присылает — спросили")
        assertTrue(shade.rows.isEmpty() && shown.isEmpty(), "${shade.lines()}")
    }

    @Test
    fun открытая_группа_карточки_не_ждёт_а_окно_общения_ждёт() = runTest {
        val n = notices()
        inside.moved(setOf("window:activity"), InAppMove.Switch, entity = false)
        answers(n).arrived(event(7))
        assertEquals(1, shown.size, "на всех окнах (заказчик 2026-12-18)")
        inside.moved(setOf("chat:g1"), InAppMove.Entry, entity = true)
        assertTrue(shown.isEmpty(), "группа открыта")
        n.watching("g1")
        shade.rows.clear()
        answers(n).arrived(event(8))
        assertTrue(shade.rows.isEmpty(), "группу читают — уведомлять не о чем")
    }

    @Test
    fun ответ_в_отключённой_группе_переживает_перезапуск_а_прочитанный_нет() = runTest {
        val n = notices(muted = setOf("g1", "g2"))
        answers(n).arrived(event(7))
        answers(n).arrived(event(8, group = "g2"))
        // Вершины — только неотключённых, поэтому без списка непрочитанных групп сверка сняла бы и ответ.
        n.reconcile(unread = emptyMap(), missed = emptyMap(), tops = emptySet(), unreadGroups = setOf("g1"))
        assertEquals(setOf("g1"), NoticeCounts(journal.activeNow()).entities(NoticeTab.Groups))
    }

    @Test
    fun список_ответов_без_поддельных_упоминаний_и_каждое_сверяется_раз() = runTest {
        fun row(id: Long, mention: Boolean) = CommentReplyRow("group", "g1", 0, id, 0, 5, "u-1122", id, mention = mention)
        rows = listOf(row(1, false), row(2, true), row(3, true), CommentReplyRow("channel", "c", 9, 4, 0, 1, "u-1122", 4))
        texts[2] = "@boris"
        texts[3] = "@anya"
        val a = answers(notices())
        assertEquals(listOf(1L, 2L, 4L), a.list()!!.map { it.commentId })
        val once = finds
        a.list()
        assertEquals(once, finds, "сверенное не открывается снова")
        assertEquals("@boris", a.textOf(rows[1]))
        assertTrue(rows[0].inChat && !rows[3].inChat)
    }
}
