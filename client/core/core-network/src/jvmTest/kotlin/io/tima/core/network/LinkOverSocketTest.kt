package io.tima.core.network

import io.ktor.client.plugins.websocket.webSocket
import io.ktor.client.request.get
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import java.net.ServerSocket
import java.net.Socket
import java.security.MessageDigest
import java.util.Base64
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.concurrent.thread
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Беда 2026-12-17 на настоящих сокетах: канал принят и молчит, пинг его ещё не поймал, а запросы к тому же серверу проходят.
 * Ответ на запрос обязан поднять канал сам (ПЛАН-(СВ) §2).
 */
class LinkOverSocketTest {

    private val sockets = CopyOnWriteArrayList<Socket>()
    private val channels = CopyOnWriteArrayList<Socket>()

    /** Канал принимает рукопожатие и молчит; на запросы отвечает, что канала у устройства нет, и называет звонок. */
    private fun serve(server: ServerSocket) = thread(isDaemon = true) {
        runCatching {
            while (true) {
                val socket = server.accept().also { sockets += it }
                thread(isDaemon = true) {
                    runCatching {
                        val input = socket.getInputStream()
                        while (true) {
                            val head = StringBuilder()
                            while (!head.endsWith("\r\n\r\n")) head.append(input.read().also { check(it >= 0) }.toChar())
                            val key = head.lines().firstOrNull { it.startsWith("Sec-WebSocket-Key:", ignoreCase = true) }?.substringAfter(':')?.trim()
                            val answer = if (key == null) {
                                "HTTP/1.1 200 OK\r\nX-Tima-Channel: none\r\nX-Tima-Calls: 41\r\nContent-Length: 2\r\n\r\nok"
                            } else {
                                channels += socket
                                val accept = Base64.getEncoder().encodeToString(
                                    MessageDigest.getInstance("SHA-1").digest((key + "258EAFA5-E914-47DA-95CA-C5AB0DC85B11").toByteArray()),
                                )
                                "HTTP/1.1 101 Switching Protocols\r\nUpgrade: websocket\r\nConnection: Upgrade\r\nSec-WebSocket-Accept: $accept\r\n\r\n"
                            }
                            socket.getOutputStream().apply { write(answer.toByteArray()); flush() }
                        }
                    }
                }
            }
        }
    }

    @Test
    fun канал_молчит_а_запрос_прошёл_канал_под_подозрением_и_звонок_назван() = runBlocking {
        ServerSocket(0).use { server ->
            serve(server)
            var now = 0L
            val links = LinkWatch { now }
            val client = timaHttpClientWithChannel(pingMs = 60_000, onReply = links::replied)
            val base = "127.0.0.1:${server.localPort}"
            val opened = CompletableDeferred<Unit>()
            val asked = CompletableDeferred<LinkAsk>()
            val call = CompletableDeferred<Long>()
            val jobs = listOf(
                launch { links.asks.collect { asked.complete(it) } },
                launch { links.calls.collect { call.complete(it) } },
                launch {
                    client.webSocket("ws://$base/ws") {
                        links.channelOpened()
                        opened.complete(Unit)
                        for (frame in incoming) links.channelHeard()
                    }
                },
            )
            try {
                withTimeout(5_000) { opened.await() }
                assertEquals(1, channels.size)
                // Рукопожатие само — ответ сервера, но про канал оно не свидетель.
                delay(50)
                assertEquals(false, asked.isCompleted)
                now += 60_000
                client.get("http://$base/api/v1/anything")
                assertEquals(LinkAsk(LinkVoice.Reply, sure = true), withTimeout(2_000) { asked.await() })
                assertEquals(41L, withTimeout(2_000) { call.await() })
            } finally {
                jobs.forEach { it.cancel() }
                sockets.forEach { runCatching { it.close() } }
                client.close()
            }
        }
    }
}
