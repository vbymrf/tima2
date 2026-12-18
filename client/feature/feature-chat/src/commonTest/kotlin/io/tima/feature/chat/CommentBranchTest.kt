package io.tima.feature.chat

import io.tima.domain.chat.CommentEntry
import io.tima.domain.chat.CommentStep
import io.tima.domain.chat.CommentsStep
import io.tima.domain.chat.PostComments
import io.tima.domain.chat.ReadComments
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Ветка в комментариях (ПЛАН-(КВ), решение 34; заказчик 2026-12-18, 1а): ответили на ответ — комментарий с ответами стоит
 * одним блоком на месте последнего сообщения; одиночный ответ — вложением, как было.
 */
class CommentBranchTest {

    /** Сервер: место, последнее сообщение и страницы считает он — так же, как `ListCommentsBranched`. */
    private class Branching(private val knows: Boolean = true) : PostComments {
        val all = mutableListOf<CommentEntry>()
        val asked = mutableListOf<Long>()

        fun say(id: Long, replyTo: Long = 0) {
            val target = all.firstOrNull { it.postId == replyTo }
            all += CommentEntry(id, "u$id", "текст $id", id, 5, threadCommentId = target?.let { if (it.threadCommentId != 0L) it.threadCommentId else it.postId } ?: 0, replyTo = replyTo)
        }

        private fun tops() = all.filter { it.threadCommentId == 0L }.map { t ->
            val replies = all.filter { it.threadCommentId == t.postId }
            t.copy(replies = replies.size, last = if (knows && replies.any { it.replyTo != t.postId }) replies.last() else null)
        }

        override suspend fun under(channelId: String, postId: Long, after: Long) = CommentsStep.Conversation(all, 1)

        override suspend fun top(channelId: String, postId: Long, after: Long, limit: Int): CommentsStep {
            asked += after
            return CommentsStep.Conversation(tops().filter { it.place > after }.sortedBy { it.place }.take(limit), 1, branches = knows)
        }

        override suspend fun replies(channelId: String, postId: Long, thread: Long) =
            CommentsStep.Conversation(all.filter { it.threadCommentId == thread }, 1)

        override suspend fun write(channelId: String, postId: Long, text: String) = write(channelId, postId, text, 0)

        override suspend fun write(channelId: String, postId: Long, text: String, replyTo: Long): CommentStep {
            val id = all.maxOf { it.postId } + 1
            say(id, replyTo)
            return CommentStep.Written(id)
        }

        override suspend fun remove(channelId: String, postId: Long): CommentStep {
            all.removeAll { it.postId == postId }
            return CommentStep.Written(postId)
        }
    }

    private fun ids(s: CommentsStore) = s.state.value.entries.map { it.postId }

    @Test
    fun ветка_стоит_на_месте_последнего_сообщения_одним_блоком() = runTest {
        val server = Branching().apply { say(1); say(2, 1); say(3); say(4, 2); say(5) }
        val store = CommentsStore(server, this, "ch", 5)
        store.refresh()
        runCurrent()
        assertEquals(listOf(3L, 1L, 5L), ids(store), "первая написана раньше всех, а стоит по последнему ответу")

        val rows = commentRows(store.state.value)
        val branch = assertIs<CommentRow.Branch>(rows[1])
        assertEquals(1L, branch.entry.postId)
        assertEquals(4L, branch.last.postId, "последнее — целиком")
        assertEquals(3, branch.count, "сообщений — вместе с первым")
        assertEquals("b:1", topKey(branch.entry, store.state.value), "черта «Новые комментарии» встаёт над блоком")
        assertEquals(3, rows.size, "ответы свёрнутой ветки строками не показаны")

        store.toggle(1)
        runCurrent()
        val open = commentRows(store.state.value)
        assertEquals(listOf("c:3", "c:1", "t:1", "c:2", "c:4", "h:1", "c:5"), open.map { it.key }, "раскрыли — вся ветка на месте")
        assertEquals("c:1", topKey(store.state.value.entries[1], store.state.value))
    }

    @Test
    fun одиночный_ответ_остаётся_вложением_на_своём_месте() = runTest {
        val server = Branching().apply { say(1); say(2); say(3, 1); say(4, 1) }
        val store = CommentsStore(server, this, "ch", 5)
        store.refresh()
        runCurrent()
        assertEquals(listOf(1L, 2L), ids(store), "два ответа самому комментарию — ещё не ветка")
        assertNull(store.state.value.entries.first().last)
        assertEquals(listOf("c:1", "t:1", "c:2"), commentRows(store.state.value).map { it.key })
    }

    @Test
    fun мой_ответ_на_ответ_заводит_ветку_и_ведёт_к_нему() = runTest {
        val server = Branching().apply { say(1); say(2, 1); say(3) }
        val store = CommentsStore(server, this, "ch", 5)
        store.refresh()
        runCurrent()
        store.toggle(1)
        runCurrent()
        assertEquals(listOf(1L, 3L), ids(store))

        store.reply(store.state.value.replies.getValue(1).first())
        store.draft("и я")
        store.send()
        runCurrent()
        assertEquals(listOf(3L, 1L), ids(store), "ветка опустилась вниз вместе с моим сообщением")
        assertEquals(4L, store.state.value.entries.last().last?.postId)
        assertEquals(4L, store.state.value.sentId)
        assertTrue("c:4" in commentRows(store.state.value).map { it.key }, "ветка раскрыта — моё видно")
    }

    @Test
    fun раскрытие_не_двигает_разговор_под_пальцем() = runTest {
        val server = Branching().apply { say(1); say(2, 1); say(3) }
        val store = CommentsStore(server, this, "ch", 5)
        store.refresh()
        runCurrent()
        // Пока окно открыто, кто-то ответил на ответ.
        server.say(4, 2)
        store.toggle(1)
        runCurrent()
        assertEquals(listOf(1L, 3L), ids(store), "раскрыли — разговор остался на месте")
        assertEquals(2, store.state.value.replies.getValue(1).size)
        store.refresh()
        runCurrent()
        assertEquals(listOf(3L, 1L), ids(store), "перечитали список — ветка на своём")
    }

    @Test
    fun страницы_идут_от_места_и_ветка_не_двоится() = runTest {
        val server = Branching()
        for (id in 1L..(ReadComments.PAGE + 5L)) server.say(id)
        val first = ReadComments.PAGE.toLong()
        val store = CommentsStore(server, this, "ch", 5)
        store.refresh()
        runCurrent()
        assertTrue(store.state.value.more)

        // В ветке первого комментария написали после загрузки первой страницы: она уехала вниз.
        server.say(100, 1)
        server.say(101, 100)
        // Своё — туда же: встаёт в конец, за незагруженными.
        store.reply(CommentEntry(101, "u101", "текст 101", 101, 5, threadCommentId = 1, replyTo = 100))
        store.draft("моё")
        store.send()
        runCurrent()
        assertEquals(1L, ids(store).last())

        store.more()
        runCurrent()
        assertEquals(first, server.asked.last(), "страница — от места последнего, что отдал сервер, а не от своей ветки внизу")
        assertEquals((2L..(first + 5)).toList() + 1L, ids(store), "никто не пропущен, ветка одна и внизу")
    }

    @Test
    fun убрали_ответ_на_ответ_ветки_больше_нет() = runTest {
        val server = Branching().apply { say(1); say(2, 1); say(3); say(4, 2) }
        val store = CommentsStore(server, this, "ch", 5)
        store.refresh()
        runCurrent()
        store.toggle(1)
        runCurrent()
        assertEquals(listOf(3L, 1L), ids(store))
        store.remove(store.state.value.replies.getValue(1).last())
        runCurrent()
        assertEquals(listOf(1L, 3L), ids(store), "остался одиночный ответ — вложение на своём месте")
        assertNull(store.state.value.entries.first().last)
    }

    @Test
    fun прежний_сервер_веток_не_знает_и_всё_как_было() = runTest {
        val server = Branching(knows = false).apply { say(1); say(2, 1); say(3); say(4, 2) }
        val store = CommentsStore(server, this, "ch", 5)
        store.refresh()
        runCurrent()
        store.toggle(1)
        runCurrent()
        store.reply(store.state.value.replies.getValue(1).last())
        store.draft("и я")
        store.send()
        runCurrent()
        assertEquals(listOf(1L, 3L), ids(store))
        assertNull(store.state.value.entries.first().last)
    }
}
