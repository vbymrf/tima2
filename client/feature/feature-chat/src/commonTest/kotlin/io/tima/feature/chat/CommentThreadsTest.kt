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
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Окно комментариев с вложением (ПЛАН-(КВ)-КОММЕНТАРИЕВ-И-ВЕТОК): верхний уровень страницами, ответы подгружаются в
 * момент нажатия, ответ на комментарий ложится в его вложение, плашка откликов складывает эмоции наездом.
 */
class CommentThreadsTest {

    private class Threaded(
        val top: MutableList<CommentEntry> = mutableListOf(),
        val nested: MutableMap<Long, MutableList<CommentEntry>> = mutableMapOf(),
    ) : PostComments {
        val topCalls = mutableListOf<Long>()
        val repliesCalls = mutableListOf<Long>()
        var lastReplyTo: Long = -1

        override suspend fun under(channelId: String, postId: Long, after: Long) =
            CommentsStep.Conversation(top, level = 1)

        override suspend fun top(channelId: String, postId: Long, after: Long, limit: Int): CommentsStep {
            topCalls += after
            return CommentsStep.Conversation(top.filter { it.postId > after }.take(limit), level = 1)
        }

        override suspend fun replies(channelId: String, postId: Long, thread: Long): CommentsStep {
            repliesCalls += thread
            return CommentsStep.Conversation(nested[thread].orEmpty(), level = 1)
        }

        override suspend fun write(channelId: String, postId: Long, text: String) = write(channelId, postId, text, 0)

        override suspend fun write(channelId: String, postId: Long, text: String, replyTo: Long): CommentStep {
            lastReplyTo = replyTo
            val thread = top.firstOrNull { it.postId == replyTo }?.postId
                ?: nested.entries.firstOrNull { (_, list) -> list.any { it.postId == replyTo } }?.key
            val id = 1000L + top.size + nested.values.sumOf { it.size }
            if (thread == null) top += entry(id) else nested.getOrPut(thread) { mutableListOf() } += entry(id, thread, replyTo)
            return CommentStep.Written(id)
        }

        var lastBody: ByteArray? = null

        override suspend fun writeBody(channelId: String, postId: Long, text: String, body: ByteArray, replyTo: Long): CommentStep {
            lastBody = body
            return write(channelId, postId, text, replyTo)
        }

        override suspend fun remove(channelId: String, postId: Long) = CommentStep.Written(postId)
    }

    @Test
    fun вложение_уходит_телом_и_ложится_во_вложение_ответа() = runTest {
        val comments = Threaded(top = mutableListOf(entry(1)))
        val store = CommentsStore(comments, this, "ch", 5)
        store.refresh()
        runCurrent()
        store.reply(store.state.value.entries.first())

        val ok = store.sendBody(byteArrayOf(1, 2, 3), "Фото")
        runCurrent()

        assertTrue(ok)
        assertEquals(listOf<Byte>(1, 2, 3), comments.lastBody?.toList(), "тело — как собрала скрепка")
        assertEquals(1L, comments.lastReplyTo, "ответ — на выбранный комментарий")
        assertEquals(1, store.state.value.replies[1L]?.size, "вложение раскрыто и перечитано")
        assertEquals(null, store.state.value.replyTo)
    }

    @Test
    fun ответы_подгружаются_в_момент_нажатия_и_сворачиваются() = runTest {
        val comments = Threaded(
            top = mutableListOf(entry(1, replies = 2), entry(2)),
            nested = mutableMapOf(1L to mutableListOf(entry(11, 1, 1), entry(12, 1, 11))),
        )
        val store = CommentsStore(comments, this, "ch", 5)
        store.refresh()
        runCurrent()
        assertTrue(comments.repliesCalls.isEmpty(), "ответы не грузятся, пока вложение не раскрыли")
        assertEquals(4, store.state.value.total, "в шапке — все комментарии вместе с ответами")

        store.toggle(1)
        runCurrent()
        assertEquals(listOf(1L), comments.repliesCalls)
        assertEquals(listOf(11L, 12L), store.state.value.replies[1]?.map { it.postId })
        assertTrue(1L in store.state.value.open)

        store.toggle(1)
        assertFalse(1L in store.state.value.open, "второе нажатие сворачивает")
    }

    @Test
    fun ответ_на_ответ_ложится_во_вложение_верхнего_и_раскрывает_его() = runTest {
        val comments = Threaded(
            top = mutableListOf(entry(1, replies = 1)),
            nested = mutableMapOf(1L to mutableListOf(entry(11, 1, 1))),
        )
        val store = CommentsStore(comments, this, "ch", 5)
        store.refresh()
        runCurrent()
        store.toggle(1)
        runCurrent()

        store.reply(store.state.value.replies.getValue(1).first())
        store.draft("спасибо")
        store.send()
        runCurrent()

        assertEquals(11L, comments.lastReplyTo, "сервер получает, на что ответили")
        assertEquals(null, store.state.value.replyTo, "после отправки «Ответ: имя» снимается")
        assertEquals(2, store.state.value.replies.getValue(1).size, "ответ — во вложении верхнего комментария")
        assertEquals(2, store.state.value.entries.first().replies, "число под комментарием выросло")
        assertTrue(1L in store.state.value.open)
    }

    @Test
    fun верхний_уровень_страницами_и_показать_ещё() = runTest {
        val all = (1L..(ReadComments.PAGE + 5)).map { entry(it) }.toMutableList()
        val comments = Threaded(top = all)
        val store = CommentsStore(comments, this, "ch", 5)
        store.refresh()
        runCurrent()
        assertEquals(ReadComments.PAGE, store.state.value.entries.size)
        assertTrue(store.state.value.more, "полная страница — есть ещё")

        store.more()
        runCurrent()
        assertEquals(ReadComments.PAGE + 5, store.state.value.entries.size)
        assertFalse(store.state.value.more, "неполная страница — больше нет")
        assertEquals(ReadComments.PAGE.toLong(), comments.topCalls.last(), "следующая — после последнего показанного")
    }

    @Test
    fun эмоции_наезжают_только_когда_не_помещаются() {
        // Помещаются — с зазором.
        assertEquals(40, overlapStep(count = 3, size = 30, gap = 10, minStep = 13, available = 200))
        // Не помещаются — шаг сжимается до того, что влезает.
        assertEquals(17, overlapStep(count = 9, size = 30, gap = 10, minStep = 13, available = 166))
        // Но не меньше минимума: иначе числа в углах налезут друг на друга.
        assertEquals(13, overlapStep(count = 9, size = 30, gap = 10, minStep = 13, available = 60))
    }

    private companion object {
        fun entry(id: Long, thread: Long = 0, replyTo: Long = 0, replies: Int = 0) =
            CommentEntry(id, "u$id", "комментарий $id", id, 5, threadCommentId = thread, replyTo = replyTo, replies = replies)
    }
}
