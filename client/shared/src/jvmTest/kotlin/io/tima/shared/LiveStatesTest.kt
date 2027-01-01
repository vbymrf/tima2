package io.tima.shared

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.tima.core.network.RouteConfig
import io.tima.core.network.ServerRoute
import io.tima.core.network.StatesOverHttp
import io.tima.core.network.timaDefaults
import io.tima.domain.chat.Settings
import io.tima.feature.chat.ChatReceipt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** «Доставлено», «прочитано», «печатает», «в сети» на приложении (ПЛАН-(ОП)). */
@OptIn(ExperimentalCoroutinesApi::class)
class LiveStatesTest {

    private class Memory : Settings {
        val values = MutableStateFlow<Map<String, String>>(emptyMap())
        override fun all(): Flow<Map<String, String>> = values
        override fun now(): Map<String, String> = values.value
        override suspend fun put(name: String, value: String) {
            values.value = values.value + (name to value)
        }
    }

    private val route = ServerRoute.from(RouteConfig(host = "example.com"))

    private fun api(onRead: (String) -> Unit = {}, body: () -> String): StatesOverHttp =
        StatesOverHttp(route, HttpClient(MockEngine { request ->
            if (request.method == HttpMethod.Put) {
                onRead(request.url.encodedPath)
                respond("", HttpStatusCode.NoContent)
            } else {
                respond(body(), HttpStatusCode.OK, headersOf("Content-Type", "application/json"))
            }
        }) { timaDefaults() }, token = { "t" })

    @Test
    fun лента_кладёт_отметки_и_печатает_и_помнит_номер() = runTest {
        val settings = Memory()
        val clock = 1_000_000L
        val live = LiveStates(
            api = api {
                """{"rev":7,"now_ms":$clock,"states":[
                   {"kind":"receipt","rev":5,"chat_id":"c1","peer_id":"p","delivered_ms":100,"read_ms":90},
                   {"kind":"typing","rev":6,"chat_id":"c1","from_id":"p","until_ms":${clock + 6_000}},
                   {"kind":"presence","rev":7,"user_id":"p","online":true,"until_ms":${clock + 60_000},"last_seen_ms":0}]}"""
            },
            settings = settings,
            scope = CoroutineScope(backgroundScope.coroutineContext + UnconfinedTestDispatcher(testScheduler)),
            now = { clock },
        )
        live.top(7)
        assertEquals(ChatReceipt(100, 90), live.receipts.value["c1"])
        assertTrue((live.typing.value["c1"] ?: 0) > clock, "печатает не легло: ${live.typing.value}")
        assertTrue(live.presence.value["p"]?.onlineAt(clock) == true, "в сети не легло")
        assertEquals("7", settings.values.value["states.rev"], "номер ленты не запомнен")
        assertEquals("100:90", settings.values.value["states.receipt.c1"], "отметки не пережили бы перезапуск")
    }

    @Test
    fun вершина_и_отключение_из_ленты() = runTest {
        val settings = Memory()
        val raised = mutableListOf<Triple<String, String, Long>>()
        val live = LiveStates(
            api = api {
                """{"rev":3,"now_ms":0,"states":[
                   {"kind":"notify","rev":1,"entity_kind":"group","entity_id":"g2","off":true},
                   {"kind":"top","rev":2,"entity_kind":"group","entity_id":"g1","top_id":10,"top_at_ms":5,"unread":4,"preview":"встреча: в 10:00"},
                   {"kind":"top","rev":3,"entity_kind":"group","entity_id":"g2","top_id":11,"top_at_ms":6,"unread":1}]}"""
            },
            settings = settings,
            scope = CoroutineScope(backgroundScope.coroutineContext + UnconfinedTestDispatcher(testScheduler)),
        )
        live.onTopRaised = { kind, id, top -> raised += Triple(kind, id, top) }
        live.top(3)
        // Время и текст последнего — для строки Социума (ПЛАН-(СЦ) СЦ3); текст с двоеточием переживает запись.
        assertEquals(LiveStates.Top(10, 4, 5, "встреча: в 10:00"), live.tops.value["group:g1"])
        assertEquals("10:4:5:встреча: в 10:00", settings.values.value["states.top.group:g1"], "вершина не пережила бы перезапуск")
        val restarted = LiveStates(
            api = api { """{"rev":3,"states":[]}""" },
            settings = settings,
            scope = CoroutineScope(backgroundScope.coroutineContext + UnconfinedTestDispatcher(testScheduler)),
        )
        testScheduler.advanceUntilIdle()
        assertEquals(LiveStates.Top(10, 4, 5, "встреча: в 10:00"), restarted.tops.value["group:g1"], "после перезапуска")
        assertTrue(live.isMuted("group", "g2"), "отключение не легло")
        assertEquals(listOf(Triple("group", "g1", 10L)), raised, "уведомлена отключённая или не уведомлена включённая")
        live.readEntity("group", "g1", 10)
        assertEquals(0, live.tops.value["group:g1"]?.unread, "отметка не погасила число у себя")
        assertEquals("1", settings.values.value["states.muted.group:g2"], "отключение не пережило бы перезапуск")
    }

    /**
     * Запись на Стене человека приходит «новым в канале», а строки в «Каталоге» у Стены нет (заказчик 2027-01-01,
     * realme): уведомление негде было снять, и «Социум» показывал 1 навсегда.
     */
    @Test
    fun новое_на_стене_не_уведомляет_а_в_канале_каталога_уведомляет() = runTest {
        val raised = mutableListOf<String>()
        var asked = 0
        var page = """{"rev":2,"states":[
            {"kind":"top","rev":1,"entity_kind":"channel","entity_id":"стена","top_id":88,"top_at_ms":5,"unread":2},
            {"kind":"top","rev":2,"entity_kind":"channel","entity_id":"канал","top_id":12,"top_at_ms":6,"unread":1}]}"""
        val live = LiveStates(
            api = api { page },
            settings = Memory(),
            scope = CoroutineScope(backgroundScope.coroutineContext + UnconfinedTestDispatcher(testScheduler)),
            catalogue = { asked++; setOf("канал") },
        )
        live.onTopRaised = { kind, id, _ -> raised += "$kind:$id" }
        live.top(2)
        assertEquals(listOf("channel:канал"), raised)
        assertEquals(setOf("channel:канал"), live.activeTops(), "сверка при запуске завела бы уведомление Стены снова")

        page = """{"rev":3,"states":[{"kind":"top","rev":3,"entity_kind":"channel","entity_id":"стена","top_id":90,"top_at_ms":7,"unread":3}]}"""
        live.top(3)
        assertEquals(listOf("channel:канал"), raised, "вторая запись Стены уведомила")
        assertEquals(1, asked, "список каналов спрашивается на каждую запись Стены")
    }

    /**
     * ПЛАН-(ДС) §5: новое в канале приходит кадром самого канала — прибавляется здесь, в сеть за ним не ходим. Посчитанное
     * при подключении второй раз не считается, отключённый канал число копит молча.
     */
    @Test
    fun новое_в_канале_прибавляется_без_похода_в_сеть() = runTest {
        val settings = Memory()
        settings.put("states.top.channel:к1", "10:2:5:")
        settings.put("states.muted.channel:к2", "1")
        val raised = mutableListOf<Triple<String, String, Long>>()
        var asked = 0
        val live = LiveStates(
            api = api { asked++; """{"rev":1,"states":[]}""" },
            settings = settings,
            scope = CoroutineScope(backgroundScope.coroutineContext + UnconfinedTestDispatcher(testScheduler)),
        )
        live.onTopRaised = { kind, id, top -> raised += Triple(kind, id, top) }
        live.channelNews("к1", topId = 10, atMs = 5, count = 1)
        assertEquals(2, live.tops.value["channel:к1"]?.unread, "посчитанное при подключении посчитано дважды")
        live.channelNews("к1", topId = 13, atMs = 9, count = 3)
        assertEquals(LiveStates.Top(13, 5, 9), live.tops.value["channel:к1"])
        live.channelNews("к1", topId = 400, atMs = 10, count = 300)
        assertEquals(100, live.tops.value["channel:к1"]?.unread, "больше, чем считает сервер")
        live.channelNews("к2", topId = 1, atMs = 9, count = 1)
        assertEquals(1, live.tops.value["channel:к2"]?.unread)
        assertEquals(listOf(Triple("channel", "к1", 13L), Triple("channel", "к1", 400L)), raised)
        assertEquals(0, asked, "за новым в канале сходили в сеть")
    }

    /** Подъём канала связи: способ доставки — один раз за процесс, страница — со всеми каналами; сигнал — без них. */
    @Test
    fun при_подключении_спрашивает_каналы_и_называет_способ_доставки() = runTest {
        for (older in listOf(false, true)) {
            val sent = mutableListOf<String>()
            val client = HttpClient(MockEngine { request ->
                if (request.method == HttpMethod.Put) {
                    val mode = request.body.toByteArray().decodeToString()
                    sent += mode
                    // Сервер постарше способа `channels` не знает.
                    respond("", if (older && "channels" in mode) HttpStatusCode.BadRequest else HttpStatusCode.NoContent)
                } else {
                    sent += request.url.encodedPathAndQuery.substringAfter("states")
                    respond("""{"rev":4,"states":[]}""", HttpStatusCode.OK, headersOf("Content-Type", "application/json"))
                }
            }) { timaDefaults() }
            val live = LiveStates(
                api = StatesOverHttp(route, client, token = { "t" }),
                settings = Memory(),
                scope = CoroutineScope(backgroundScope.coroutineContext + UnconfinedTestDispatcher(testScheduler)),
            )
            live.top(-1)
            live.top(-1)
            live.top(9)
            val modes = listOf("""{"mode":"channels"}""") + if (older) listOf("""{"mode":"tops"}""") else emptyList()
            assertEquals(
                modes + listOf("?after=0&preview=0&channels=1", "?after=4&preview=0&channels=1", "?after=4&preview=0"),
                sent, "сервер постарше: $older",
            )
        }
    }

    /** Уведомление, заведённое до починки: приходит список каналов — и оно снимается само, с верным «почему». */
    @Test
    fun застрявшее_уведомление_снимает_пришедший_каталог() = runTest {
        val settings = Memory()
        settings.put("states.top.channel:стена", "88:2:5:")
        settings.put("states.top.channel:канал", "12:1:6:")
        settings.put("states.top.group:вышел", "9:4:6:")
        val cleared = mutableListOf<String>()
        val live = LiveStates(
            api = api { """{"rev":0,"states":[]}""" },
            settings = settings,
            scope = CoroutineScope(backgroundScope.coroutineContext + UnconfinedTestDispatcher(testScheduler)),
        )
        live.onTopCleared = { kind, id, by -> cleared += "$kind:$id — $by" }
        live.listed("channel", setOf("канал"))
        assertEquals(listOf("channel:стена — строки в «Каталоге» нет"), cleared)
        live.listed("group", setOf("другая"))
        assertEquals("group:вышел — строки в «Каталоге» нет", cleared.last(), "группа, откуда вышел с непрочитанным")
        assertEquals(setOf("channel:канал"), live.activeTops())
        assertEquals("88:0:5:", settings.values.value["states.top.channel:стена"], "после перезапуска вернулось бы")
    }

    /** Прочитанное остаётся прочитанным после перезапуска: у realme три прочитанные группы возвращались каждый раз. */
    @Test
    fun прочитанное_не_возвращается_после_перезапуска() = runTest {
        val settings = Memory()
        fun live(body: () -> String) = LiveStates(
            api = api { body() },
            settings = settings,
            scope = CoroutineScope(backgroundScope.coroutineContext + UnconfinedTestDispatcher(testScheduler)),
        )
        var page = """{"rev":5,"states":[{"kind":"top","rev":5,"entity_kind":"group","entity_id":"g1","top_id":10,"top_at_ms":5,"unread":1}]}"""
        val first = live { page }
        first.top(5)
        assertEquals(setOf("group:g1"), first.activeTops())
        first.readEntity("group", "g1", 10)
        testScheduler.advanceUntilIdle()
        page = """{"rev":6,"states":[{"kind":"top","rev":6,"entity_kind":"group","entity_id":"g1","top_id":10,"top_at_ms":5,"unread":0}]}"""
        first.top(6)

        assertEquals(emptySet(), live { """{"rev":6,"states":[]}""" }.activeTops(), "сверка завела бы уведомление снова")
    }

    /** Записанное до починки: лента один раз читается с начала, и сервер поправляет число сам. */
    @Test
    fun записанное_до_починки_исправляет_сервер_один_раз() = runTest {
        val settings = Memory()
        settings.put("states.rev", "40")
        settings.put("states.top.group:g1", "10:1:5:")
        val asked = mutableListOf<String>()
        fun live() = LiveStates(
            api = StatesOverHttp(route, HttpClient(MockEngine { request ->
                if (request.method == HttpMethod.Put) return@MockEngine respond("", HttpStatusCode.NoContent)
                val after = request.url.parameters["after"].orEmpty().also { asked += it }
                val rows = if (after == "0") """{"kind":"top","rev":39,"entity_kind":"group","entity_id":"g1","top_id":10,"top_at_ms":5,"unread":0}""" else ""
                respond("""{"rev":40,"states":[$rows]}""", HttpStatusCode.OK, headersOf("Content-Type", "application/json"))
            }) { timaDefaults() }, token = { "t" }),
            settings = settings,
            scope = CoroutineScope(backgroundScope.coroutineContext + UnconfinedTestDispatcher(testScheduler)),
        )
        val cleared = mutableListOf<String>()
        val first = live()
        first.onTopCleared = { kind, id, _ -> cleared += "$kind:$id" }
        first.top(-1)
        assertEquals(listOf("group:g1"), cleared)
        assertEquals(emptySet(), first.activeTops())
        live().top(-1)
        assertEquals(listOf("0", "40"), asked, "с начала — один раз, дальше со своего номера")
    }

    /** Нет связи — про незнакомый канал не узнать: уведомляем, как раньше, молчать хуже. */
    @Test
    fun каталог_не_пришёл_канал_уведомляет() = runTest {
        val raised = mutableListOf<String>()
        val live = LiveStates(
            api = api { """{"rev":1,"states":[{"kind":"top","rev":1,"entity_kind":"channel","entity_id":"канал","top_id":12,"top_at_ms":6,"unread":1}]}""" },
            settings = Memory(),
            scope = CoroutineScope(backgroundScope.coroutineContext + UnconfinedTestDispatcher(testScheduler)),
            catalogue = { null },
        )
        live.onTopRaised = { kind, id, _ -> raised += "$kind:$id" }
        live.top(1)
        assertEquals(listOf("channel:канал"), raised)
        assertEquals(setOf("channel:канал"), live.activeTops())
    }

    @Test
    fun печатаю_не_чаще_раза_в_пять_секунд_и_отмена() = runTest {
        var clock = 0L
        val live = LiveStates(
            api = api { """{"rev":0,"states":[]}""" },
            settings = Memory(),
            scope = CoroutineScope(backgroundScope.coroutineContext + UnconfinedTestDispatcher(testScheduler)),
            now = { clock },
        )
        live.typed("c1", "p")
        clock = 1_000
        live.typed("c1", "p")
        clock = 5_500
        live.typed("c1", "p")
        live.stopTyping()
        val sent = generateSequence { live.frames.tryReceive().getOrNull() }.toList()
        assertEquals(
            listOf(true, true, false),
            sent.map { it.contains("\"on\":true") },
            "кадры «печатаю»: $sent",
        )
    }

    @Test
    fun прочитано_уходит_один_раз_на_новое() = runTest {
        val reads = mutableListOf<String>()
        val live = LiveStates(
            api = api(onRead = { reads += it }) { """{"rev":0,"states":[]}""" },
            settings = Memory(),
            scope = CoroutineScope(backgroundScope.coroutineContext + UnconfinedTestDispatcher(testScheduler)),
        )
        live.read("c1", 100)
        live.read("c1", 100)
        live.read("c1", 90)
        live.read("c1", 120)
        // Запрос идёт своим потоком поддельного сервера — ждём его настоящим временем.
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            kotlinx.coroutines.withTimeout(5_000) { while (reads.size < 2) kotlinx.coroutines.delay(10) }
            kotlinx.coroutines.delay(100)
        }
        assertEquals(2, reads.size, "«прочитано» ушло не по разу на новое: $reads")
    }
}
