package io.tima.core.network

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import io.ktor.http.headersOf
import io.tima.domain.chat.OpenBody
import io.tima.domain.chat.PublishStep
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals

/** Запись на своей странице — `POST /channels/{id}/posts` узлами и разметкой открытым текстом. */
class PagePostsOverHttpTest {

    private val route = ServerRoute.from(RouteConfig(host = "example.com"))

    @Test
    fun узлы_разметка_и_уровень_уходят_открытыми() = runTest {
        var path = ""
        var sent = ""
        val posts = PagePostsOverHttp(
            route,
            HttpClient(
                MockEngine { req ->
                    path = req.url.encodedPath
                    sent = (req.body as TextContent).text
                    respond("""{"post_id":42}""", HttpStatusCode.Created, headersOf("Content-Type", "application/json"))
                },
            ) { timaDefaults() },
            token = { "t" },
        )
        val step = posts.publish("ch-1", OpenBody("Сбор\nв 9", listOf("Сбор", "в 9"), """{"n":[1,2]}"""), 2)
        assertEquals(PublishStep.Published(42), step)
        assertEquals("/api/v1/channels/ch-1/posts", path)
        val json = Json.parseToJsonElement(sent).jsonObject
        assertEquals(listOf("Сбор", "в 9"), json["nodes"]!!.jsonArray.map { it.jsonPrimitive.content })
        assertEquals("""{"n":[1,2]}""", json["markup"]!!.jsonPrimitive.content)
        assertEquals(2, json["level"]!!.jsonPrimitive.int)
    }

    @Test
    fun правка_уходит_по_номеру_записи_без_уровня() = runTest {
        var asked = ""
        var sent = ""
        val posts = PagePostsOverHttp(
            route,
            HttpClient(
                MockEngine { req ->
                    asked = req.method.value + " " + req.url.encodedPath
                    sent = (req.body as TextContent).text
                    respond("", HttpStatusCode.NoContent)
                },
            ) { timaDefaults() },
            token = { "t" },
        )
        assertEquals(PublishStep.Published(7), posts.edit("ch-1", 7, OpenBody("правка", listOf("правка"), "")))
        assertEquals("PATCH /api/v1/channels/ch-1/posts/7", asked)
        val json = Json.parseToJsonElement(sent).jsonObject
        assertEquals(listOf("правка"), json["nodes"]!!.jsonArray.map { it.jsonPrimitive.content })
        assertEquals(null, json["level"], "правка уровня не меняет")
    }

    @Test
    fun содержимое_своей_записи_достаётся_из_строки_сервера() {
        assertEquals(listOf("Сбор", "в 9") to """{"n":[1,2]}""", openBodyOfEntry("""{"post_id":1,"nodes":["Сбор","в 9"],"markup":{"n":[1,2]}}"""))
        assertEquals(listOf("x") to "", openBodyOfEntry("""{"nodes":["x"],"markup":null}"""))
        assertEquals(null, openBodyOfEntry("""{"nodes":[]}"""), "ссылка на чужое — править нечего")
        assertEquals(null, openBodyOfEntry(""))
    }

    /** Догрузка старого, комментарии к своим записям, «Рассказать на Стене» — что именно уходит на сервер. */
    @Test
    fun адреса_догрузки_ответов_и_просьбы() = runTest {
        val asked = mutableListOf<String>()
        val bodies = mutableListOf<String>()
        val client = HttpClient(
            MockEngine { req ->
                asked += req.url.encodedPathAndQuery
                (req.body as? TextContent)?.let { bodies += it.text }
                val reply = when {
                    "comments/replies" in req.url.encodedPath -> """{"replies":[{"kind":"channel","entity_id":"w","message_id":3,"comment_id":9,"author_id":"u","wall":true},{"kind":"channel","entity_id":"c","message_id":3,"comment_id":8,"author_id":"u"}]}"""
                    "join-requests" in req.url.encodedPath -> """{"state":"pending"}"""
                    else -> """{"channel_id":"w","items":[]}"""
                }
                respond(reply, if ("join-requests" in req.url.encodedPath) HttpStatusCode.Created else HttpStatusCode.OK, headersOf("Content-Type", "application/json"))
            },
        ) { timaDefaults() }
        val pages = UserPagesOverHttp(route, client, { "t" }, NoBodies)
        pages.older("me", before = 40, limit = 50)
        pages.older("u-2", before = 7, limit = 1)
        val rows = ThreadsOverHttp(route, client, { "t" }).commentReplies().orEmpty()
        val groups = GroupsApi(route, client) { "t" }
        groups.askToJoin("g", announce = true)
        groups.askToJoin("g", announce = false)
        assertEquals("/api/v1/users/me/feed?before=40&limit=50", asked[0])
        assertEquals("/api/v1/users/u-2/feed?before=7&limit=1", asked[1])
        assertEquals(true, "wall=1" in asked[2], asked[2])
        assertEquals(listOf(true, false), rows.map { it.wall })
        assertEquals(listOf("{\"announce\":true}", "{}"), bodies)
    }

    private object NoBodies : io.tima.domain.chat.MessageBodyCodec {
        override fun encodeText(text: String): ByteArray = text.encodeToByteArray()
        override fun decodeText(body: ByteArray): String? = body.decodeToString()
    }

    @Test
    fun отказ_сервера_кодом() = runTest {
        val posts = PagePostsOverHttp(
            route,
            HttpClient(MockEngine { respond("""{"code":"not_owner"}""", HttpStatusCode.Forbidden, headersOf("Content-Type", "application/json")) }) { timaDefaults() },
            token = { "t" },
        )
        assertEquals(PublishStep.Refused("not_owner"), posts.publish("ch", OpenBody("x", listOf("x"), ""), 1))
    }
}
