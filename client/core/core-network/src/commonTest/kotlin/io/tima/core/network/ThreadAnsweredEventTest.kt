package io.tima.core.network

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** Ответы человеку (ПЛАН-(ВУ) ВУ6): от сущности, на комментарий, под своей записью. Кадры — как их шлёт сервер. */
class ThreadAnsweredEventTest {

    private val protocol = EventStreamProtocol()

    @Test
    fun ответ_сущности_человеку_а_обращение_команде_пропускается() {
        val d = assertIs<EventStreamProtocol.Decision.ThreadAnswered>(
            protocol.decide("""{"event":"entity.thread","event_id":3,"entity_kind":"channel","entity_id":"ch-1","message_id":12,"side":"entity"}"""),
        )
        assertEquals(listOf("channel", "ch-1", 12L, 3L), listOf(d.kind, d.entityId, d.messageId, d.eventId))
        val staff = assertIs<EventStreamProtocol.Decision.Skip>(
            protocol.decide("""{"event":"entity.thread","event_id":4,"entity_kind":"channel","entity_id":"ch-1","message_id":13,"side":"user"}"""),
        )
        assertEquals(4L, staff.eventId, "пропущенное всё равно подтверждается")
    }

    @Test
    fun комментарий_под_своей_записью_несёт_текст_ответ_на_комментарий_нет() {
        val mine = assertIs<EventStreamProtocol.Decision.CommentArrived>(
            protocol.decide("""{"event":"channel.comment","event_id":5,"channel_id":"ch-1","post_id":2,"comment_id":9,"author_id":"u-1","text":"Спасибо","created_at_unix_ms":77}"""),
        )
        assertFalse(mine.reply)
        assertEquals("Спасибо", mine.text)
        assertEquals(77L, mine.atMs)
        val reply = assertIs<EventStreamProtocol.Decision.CommentArrived>(
            protocol.decide("""{"event":"comment.reply","event_id":6,"kind":"community","entity_id":"co-1","message_id":2,"comment_id":10,"author_id":"u-1","created_at_unix_ms":78}"""),
        )
        assertTrue(reply.reply)
        assertEquals("", reply.text)
        assertEquals(78L, reply.atMs)
    }

    /** Новое в ветке, где я писал (ПЛАН-(КВ), решение 34): не ответ мне — и назваться ответом не должно. */
    @Test
    fun новое_в_ветке_не_ответ() {
        val d = assertIs<EventStreamProtocol.Decision.CommentArrived>(
            protocol.decide("""{"event":"comment.branch","event_id":7,"kind":"channel","entity_id":"ch-1","message_id":2,"comment_id":11,"thread_comment_id":9,"author_id":"u-1","created_at_unix_ms":79}"""),
        )
        assertTrue(d.branch)
        assertFalse(d.reply)
        assertEquals(listOf("ch-1", 2L, 11L, "u-1", 79L, 7L), listOf(d.channelId, d.postId, d.commentId, d.authorId, d.atMs, d.eventId))
        assertIs<EventStreamProtocol.Decision.Skip>(protocol.decide("""{"event":"comment.branch","event_id":8,"kind":"channel"}"""))
    }

    @Test
    fun ветка_в_выдаче_несёт_последнее_сообщение() {
        fun entry(json: String) = commentEntryOf(kotlinx.serialization.json.Json.parseToJsonElement(json).jsonObjectOrNull()!!, 1, 5)
        val branch = entry("""{"author_id":"u-1","text":"первое","replies":2,"last":{"post_id":9,"author_id":"u-2","text":"последнее","thread_comment_id":1,"reply_to":4}}""")
        assertEquals(9L, branch.place, "место ветки — последнее сообщение")
        assertEquals(listOf("u-2", "последнее", 1L, 4L, 5L), branch.last!!.let { listOf(it.authorId, it.text, it.threadCommentId, it.replyTo, it.parentPostId) })
        val plain = entry("""{"author_id":"u-1","text":"первое","replies":1}""")
        assertEquals(null, plain.last)
        assertEquals(1L, plain.place)
    }
}
