package io.tima.core.network

import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.concurrent.thread
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/** Страж на настоящем клиенте и настоящем сокете (ПЛАН-(ЗШ) §3): что на самом деле дошло до сервера. */
class GuardedRequestsTest {

    private class Asked(val line: String, val body: String)

    @Test
    fun восемнадцать_карточек_одной_ссылки_один_запрос_и_ответ_у_каждой() = serving({ Thread.sleep(150); "200 OK" to "answer" }) { client, url, asked ->
        val got = (1..18).map { async { client.get("$url/api/v1/links/abc").bodyAsText() } }.awaitAll()
        assertEquals(List(18) { "answer" }, got)
        assertEquals(1, asked.size)
        // Ответ не запоминается: спросили позже — спросили заново.
        client.get("$url/api/v1/links/abc").bodyAsText()
        assertEquals(2, asked.size)
    }

    @Test
    fun вопрос_списком_тоже_один_а_другой_список_и_отправка_отдельно() = serving({ Thread.sleep(100); "200 OK" to "{}" }) { client, url, asked ->
        suspend fun about(ids: String) = client.post("$url/api/v1/entities/about") { setBody(ids) }.bodyAsText()
        (List(5) { "a" } + List(3) { "b" }).map { async { about(it) } }.awaitAll()
        assertEquals(listOf("a", "b"), asked.map { it.body }.sorted())
        asked.clear()
        List(3) { async { client.post("$url/api/v1/messages") { setBody("привет") } } }.awaitAll()
        assertEquals(3, asked.size, "отправку не склеиваем: повтор отличает сервер по ключу")
    }

    @Test
    fun спрашивавший_ушёл_с_экрана_ответ_получают_остальные() = serving({ Thread.sleep(200); "200 OK" to "ok" }) { client, url, asked ->
        val first = launch { client.get("$url/api/v1/links/x") }
        withTimeout(2_000) { while (asked.isEmpty()) delay(5) }
        val second = async { client.get("$url/api/v1/links/x").bodyAsText() }
        delay(30)
        first.cancel()
        assertEquals("ok", withTimeout(3_000) { second.await() })
        assertEquals(2, asked.size)
    }

    @Test
    fun отказ_по_кругу_до_сервера_доходит_три_раза_а_приложение_видит_тот_же_ответ() = serving({ "403 Forbidden" to "not_member" }) { client, url, asked ->
        repeat(40) {
            val r = client.get("$url/api/v1/groups/1/messages")
            assertEquals(403 to "not_member", r.status.value to r.bodyAsText(), "раз ${it + 1}")
        }
        assertEquals(3, asked.size)
        client.get("$url/api/v1/groups/2/messages")
        assertEquals(4, asked.size, "соседний запрос ни при чём")
    }

    @Test
    fun сервер_остановил_устройство_молчат_все_кроме_звонка() = serving({ "429 Too Many Requests\r\nRetry-After: 30\r\nX-Tima-Limit: device" to "{}" }) { client, url, asked ->
        client.get("$url/api/v1/devices")
        repeat(10) { assertEquals(429, client.get("$url/api/v1/other/$it").status.value) }
        assertEquals(1, asked.size)
        client.post("$url/api/v1/calls/7/answer")
        assertEquals(2, asked.size, "ответить на звонок можно всегда")
    }

    @Test
    fun до_сервера_не_дошли_повторы_придержаны_и_причина_прежняя() = runBlocking {
        val port = ServerSocket(0).use { it.localPort }
        val client = timaHttpClientWithChannel(guard = RequestGuard(System::currentTimeMillis))
        try {
            repeat(3) { assertFailsWith<java.io.IOException> { client.get("http://127.0.0.1:$port/api/v1/groups") } }
            val held = assertFailsWith<RequestHeld> { client.get("http://127.0.0.1:$port/api/v1/groups") }
            assertEquals(classifyFailure(held.cause), classifyFailure(held), "о связи судят по прошлой неудаче")
        } finally {
            client.close()
        }
    }

    @Test
    fun пять_зависших_фоновых_не_держат_звонок() = serving({ if ("calls" !in it.line) Thread.sleep(3_000); "200 OK" to "ok" }) { client, url, asked ->
        val stuck = (1..12).map { launch { client.get("$url/api/v1/slow/$it") } }
        withTimeout(2_000) { while (asked.size < 5) delay(10) }
        delay(100)
        assertEquals(5, asked.size, "фоновых разом — пять")
        val started = System.currentTimeMillis()
        assertEquals("ok", client.post("$url/api/v1/calls/7/answer").bodyAsText())
        assertTrue(System.currentTimeMillis() - started < 1_000, "звонок ждал чужой очереди")
        stuck.forEach { it.cancel() }
    }

    @Test
    fun запасное_соединение_закрывается_и_следующий_запрос_идёт_новым() = runBlocking {
        val idle = IdleConnections()
        serve({ "200 OK" to "ok" }, client = { timaHttpClientWithChannel(guard = RequestGuard(System::currentTimeMillis), idle = idle) }) { client, url, _, sockets ->
            repeat(3) { client.get("$url/api/v1/a/$it").bodyAsText() }
            assertEquals(1, sockets.size, "соединение переиспользуется")
            idle.drop()
            client.get("$url/api/v1/b").bodyAsText()
            assertEquals(2, sockets.size)
        }
    }

    // ── Сервер на голом сокете: соединение держит, отвечает по одному ────────

    private fun serving(answer: (Asked) -> Pair<String, String>, check: suspend kotlinx.coroutines.CoroutineScope.(HttpClient, String, MutableList<Asked>) -> Unit) = runBlocking {
        serve(answer, { timaHttpClientWithChannel(guard = RequestGuard(System::currentTimeMillis)) }) { c, u, a, _ -> check(c, u, a) }
    }

    private suspend fun serve(
        answer: (Asked) -> Pair<String, String>,
        client: () -> HttpClient,
        check: suspend kotlinx.coroutines.CoroutineScope.(HttpClient, String, MutableList<Asked>, List<Socket>) -> Unit,
    ) {
        val asked = CopyOnWriteArrayList<Asked>()
        val sockets = CopyOnWriteArrayList<Socket>()
        ServerSocket(0).use { server ->
            thread(isDaemon = true) { runCatching { while (true) server.accept().let { s -> sockets += s; thread(isDaemon = true) { runCatching { talk(s, asked, answer) } } } } }
            val c = client()
            try {
                kotlinx.coroutines.coroutineScope { check(c, "http://127.0.0.1:${server.localPort}", asked, sockets) }
            } finally {
                c.close()
                sockets.forEach { runCatching { it.close() } }
            }
        }
    }

    private fun talk(socket: Socket, asked: MutableList<Asked>, answer: (Asked) -> Pair<String, String>) {
        val input = socket.getInputStream()
        while (true) {
            val head = StringBuilder()
            while (!head.endsWith("\r\n\r\n")) head.append(input.read().also { check(it >= 0) }.toChar())
            val length = head.lines().firstOrNull { it.startsWith("Content-Length:", ignoreCase = true) }?.substringAfter(':')?.trim()?.toInt() ?: 0
            val request = Asked(head.lines().first(), input.readNBytes(length).decodeToString())
            asked += request
            val (status, body) = answer(request)
            socket.getOutputStream().apply {
                write("HTTP/1.1 $status\r\nContent-Length: ${body.encodeToByteArray().size}\r\n\r\n$body".toByteArray())
                flush()
            }
        }
    }
}
