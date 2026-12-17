package io.tima.core.network

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import io.ktor.http.headersOf
import io.tima.domain.chat.Addressed
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** Ответ и упоминание в группе (ПЛАН-(УО)) — на проводе: что уходит с сообщением и какой кадр приходит. */
class GroupAnsweredWireTest {

    private val json = headersOf("Content-Type", ContentType.Application.Json.toString())

    @Test
    fun ответ_и_упомянутые_уходят_рядом_с_телом_а_без_них_поля_нет() = runTest {
        val bodies = mutableListOf<String>()
        val transport = GroupTransportOverHttp(
            GroupMessagesApi(
                ServerRoute.from(RouteConfig(host = "example.com")),
                HttpClient(MockEngine { req -> bodies += (req.body as TextContent).text; respond("""{"message_id":1}""", HttpStatusCode.Created, json) }),
                token = { "t" },
            ),
        )
        transport.send("g", "a", 1, 0, ByteArray(1), ByteArray(64), 1, addressed = Addressed(7, listOf("u-1", "u-2")))
        transport.send("g", "b", 1, 0, ByteArray(1), ByteArray(64), 1)
        assertTrue("\"reply_to\":7" in bodies[0] && "\"mentions\":[\"u-1\",\"u-2\"]" in bodies[0], bodies[0])
        kotlinx.serialization.json.Json.parseToJsonElement(bodies[0]) // тело собрано строкой — обязано остаться JSON
        assertTrue("\"reply_to\":0" in bodies[1])
        assertFalse("mentions" in bodies[1])
    }

    @Test
    fun кадр_ответа_и_упоминания() {
        val protocol = EventStreamProtocol()
        val reply = assertIs<EventStreamProtocol.Decision.GroupAnswered>(
            protocol.decide("""{"event":"group.reply","event_id":5,"group_id":"g","message_id":12,"reply_to":7,"author_id":"u-1","created_at_unix_ms":77}"""),
        )
        assertEquals(listOf("g", 12L, 7L, "u-1", false, 77L, 5L), listOf(reply.groupId, reply.messageId, reply.replyTo, reply.authorId, reply.mention, reply.atMs, reply.eventId))
        val mention = assertIs<EventStreamProtocol.Decision.GroupAnswered>(
            protocol.decide("""{"event":"group.reply","event_id":6,"group_id":"g","message_id":13,"mention":true,"author_id":"u-1"}"""),
        )
        assertTrue(mention.mention && mention.replyTo == 0L)
        val broken = assertIs<EventStreamProtocol.Decision.Skip>(protocol.decide("""{"event":"group.reply","event_id":8,"group_id":"g"}"""))
        assertEquals(8L, broken.eventId, "пропущенное всё равно подтверждается")
    }
}
