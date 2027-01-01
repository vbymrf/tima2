package io.tima.core.network

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.tima.domain.chat.CommunityItem
import io.tima.domain.chat.EntityKind
import io.tima.domain.chat.ShowcaseOf
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

/** Сообщество — папка (ADR-0054): число людей и «я внутри» — у каждой сущности, сумму складывает устройство. */
class CommunityPageTest {
    private val route = ServerRoute.from(RouteConfig(host = "example.com"))
    private val answers = mapOf(
        "/api/v1/communities/с1" to """{"community":{"community_id":"с1","title":"Двор","owner":false,"admin":true},"description":[],
            "items":[{"kind":"channel","id":"к1","title":"Новости","members":9,"mine":true},
                     {"kind":"group","id":"г1","title":"Совет","personal":true,"members":3}]}""",
        "/api/v1/entities/about" to """{"about":{"г1":"о доме"},"titles":{"г1":"Совет"},"personal":["г1"]}""",
    )
    private val client = HttpClient(MockEngine { request ->
        respond(answers.getValue(request.url.segments.joinToString("/", "/")), HttpStatusCode.OK, headersOf("Content-Type", "application/json"))
    }) { timaDefaults() }

    @Test
    fun число_сообщества_сумма_его_сущностей() = runTest {
        val page = CommunitiesOverHttp(route, client, token = { "t" }, me = { "я" }).page("с1")!!
        assertEquals(
            listOf(
                CommunityItem("channel", "к1", "Новости", members = 9, mine = true),
                CommunityItem("group", "г1", "Совет", personal = true, members = 3),
            ),
            page.items,
        )
        assertEquals(12, page.people)
    }

    @Test
    fun закрытый_канал_не_подписчику_пуст_а_не_без_связи() = runTest {
        fun showcase(status: HttpStatusCode) = ShowcaseOverHttp(route, HttpClient(MockEngine { respond("{}", status) }) { timaDefaults() }) { "t" }
        val of = ShowcaseOf("channel", "к1")
        assertEquals(0, showcase(HttpStatusCode.Forbidden).page(of)?.open?.size)
        assertEquals(null, showcase(HttpStatusCode.InternalServerError).page(of))
    }

    @Test
    fun страница_знает_что_группа_личная_и_тому_кого_в_ней_нет() = runTest {
        val invites = InvitesOverHttp(route, client, token = { "t" })
        assertEquals(EntityFacts("о доме", personal = true), invites.facts(EntityKind.Group, "г1"))
        assertEquals(EntityFacts(null, personal = false), invites.facts(EntityKind.Group, "г2"))
    }
}
