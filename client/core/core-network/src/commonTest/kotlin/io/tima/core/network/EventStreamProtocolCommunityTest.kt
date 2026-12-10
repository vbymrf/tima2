package io.tima.core.network

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** Кадр «группу внесли в сообщество или вынули» (2026-12-10, «В2а»): служебная строка в переписку группы. */
class EventStreamProtocolCommunityTest {

    private val protocol = EventStreamProtocol()

    @Test
    fun внесение_и_исключение_разбираются() {
        val linked = assertIs<EventStreamProtocol.Decision.CommunityLinked>(
            protocol.decide("""{"event":"group.community_linked","event_id":7,"group_id":"g-1","title":"Двор","linked":true,"at":1000}"""),
        )
        assertEquals("g-1", linked.groupId)
        assertEquals("Двор", linked.title)
        assertTrue(linked.linked)
        assertEquals(1000L, linked.atMs)
        assertEquals(7L, linked.eventId)
        val out = assertIs<EventStreamProtocol.Decision.CommunityLinked>(
            protocol.decide("""{"event":"group.community_linked","event_id":8,"group_id":"g-1","title":"Двор","linked":false}"""),
        )
        assertFalse(out.linked)
        assertIs<EventStreamProtocol.Decision.Skip>(protocol.decide("""{"event":"group.community_linked","event_id":9}"""))
    }
}
