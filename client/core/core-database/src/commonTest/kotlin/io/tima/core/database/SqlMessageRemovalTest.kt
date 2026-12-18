package io.tima.core.database

import io.tima.core.outbox.IncomingEntry
import io.tima.core.outbox.IncomingState
import io.tima.domain.chat.DecodedLine
import io.tima.domain.chat.FoundMessage
import io.tima.domain.chat.MessageBodyCodec
import io.tima.domain.chat.MessagePicks
import io.tima.domain.chat.ObserveChat
import io.tima.domain.chat.PickResult
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Удаление в базе устройства (Решения §8) и Подборка (§11.2): у себя — строки нет, у всех — в переписке сообщения
 * нет вовсе (заказчик 2026-12-18), в базе остаётся пометка без содержимого; правки уходят вместе с исходным.
 */
class SqlMessageRemovalTest {

    private object Plain : MessageBodyCodec {
        override fun encodeText(text: String) = text.encodeToByteArray()
        override fun decodeText(body: ByteArray) = body.decodeToString()
        override fun decodeEdited(body: ByteArray, edits: List<ByteArray>) =
            DecodedLine(edits.lastOrNull()?.decodeToString() ?: body.decodeToString(), null)
    }

    private val db = testDatabase()
    private val cipher = testCipher()
    private val inbox = SqlInboxStore(db, cipher)
    private val feed = SqlChatFeed(db, Plain, cipher, "u-я")
    private val removal = SqlMessageRemoval(db)

    private fun incoming(id: Long, text: String, editOf: Long = 0) {
        inbox.putIfAbsent(IncomingEntry(chatId = "c", messageId = id, envelope = byteArrayOf(9), state = IncomingState.RECEIVED, receivedAtMs = id, sentAtMs = id))
        inbox.storeParsed("c", id, text.encodeToByteArray(), "u-он", -1, 0, editOf = editOf)
        inbox.update(inbox.byKey("c", id)!!.copy(state = IncomingState.STORED))
    }

    @Test
    fun у_всех_в_переписке_сообщения_нет_вовсе() = runTest {
        incoming(1, "было")
        incoming(2, "правка", editOf = 1)
        incoming(3, "осталось")
        removal.markDeleted("c", 1)
        assertEquals(listOf("осталось"), ObserveChat(feed).page("c").first().map { it.text })
        assertEquals(2L, db.messagesQueries.countAll().executeAsOne(), "правка стёрта вместе с исходным")
        assertNull(feed.original("c", 1), "удалённое не правится")
    }

    @Test
    fun спросившему_по_номеру_известно_что_удалено() {
        incoming(1, "было")
        removal.markDeleted("c", 1)
        val line = feed.line("c", 1)!!
        assertTrue(line.deleted)
        assertNull(line.text)
        assertEquals(FoundMessage.Unavailable(FoundMessage.MISSING), feed.find("c", 1), "сервер спрашивать незачем")
        assertNull(feed.find("c", 9), "чего на устройстве не было — решает сервер")
    }

    @Test
    fun удалённое_не_возвращается_повторным_приходом() = runTest {
        incoming(1, "было")
        removal.markDeleted("c", 1)
        val again = inbox.putIfAbsent(IncomingEntry(chatId = "c", messageId = 1, envelope = byteArrayOf(9), state = IncomingState.RECEIVED, receivedAtMs = 5, sentAtMs = 5))
        assertEquals(false, again, "пометка занимает место сообщения")
        assertTrue(ObserveChat(feed).page("c").first().isEmpty())
    }

    @Test
    fun удалённое_не_считается_непрочитанным_и_не_занимает_места_в_ленте() = runTest {
        val read = SqlReadState(db)
        incoming(1, "первое")
        incoming(2, "второе")
        incoming(3, "третье")
        removal.markDeleted("c", 1)
        assertEquals(2L, read.unread("c"))
        assertEquals(2L, feed.firstUnread("c"), "черта «Новые сообщения» — над первым, которое видно")
        assertEquals(2, feed.depth("c", 2), "удалённое в счёт места не идёт")
        assertEquals(0, feed.depth("c", 1), "к удалённому лента не дорастает")
        removal.markDeleted("c", 2)
        removal.markDeleted("c", 3)
        assertTrue(read.unreadChats().isEmpty(), "удалили всё непрочитанное — переписка не новая")
    }

    @Test
    fun у_себя_строки_нет() = runTest {
        incoming(1, "было")
        incoming(2, "правка", editOf = 1)
        removal.forMe("c", "c/1", 1)
        assertTrue(ObserveChat(feed).page("c").first().isEmpty())
        assertEquals(0L, db.messagesQueries.countAll().executeAsOne())
    }

    @Test
    fun подборка_до_двадцати_на_уровень() {
        val picks = MessagePicks(SqlPicks(db), nowMs = { 0 })
        repeat(MessagePicks.MAX) { assertEquals(PickResult.Added, picks.add("self", "c", it + 1L)) }
        assertEquals(PickResult.Already, picks.add("self", "c", 1))
        assertEquals(PickResult.Full, picks.add("self", "c", MessagePicks.MAX + 1L))
        assertEquals(PickResult.Added, picks.add("group:g", "g", 99), "у другого уровня — своя подборка")
    }
}
