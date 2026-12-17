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
}
