package io.tima.core.network

import io.ktor.client.plugins.websocket.webSocket
import java.io.DataInputStream
import java.net.ServerSocket
import java.security.MessageDigest
import java.util.Base64
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.thread
import kotlin.test.Test
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Перекличка живого канала — **на настоящем сокете и настоящем движке** (беда 2026-12-17).
 *
 * Интервал, заданный плагину `WebSockets`, движок OkHttp не применяет: сеанс его запоминает
 * и отдаёт по запросу, а сокету не передаёт. С 2026-09-23 клиент «пинговал» только в настройках, и
 * мёртвый канал держался до обрыва самим TCP — четверть часа вместо тридцати шести секунд.
 * Подменный движок этого не покажет, поэтому здесь сервер на голом сокете.
 */
class ChannelPingTest {

    @Test
    fun клиент_шлёт_свой_ping_с_заданным_интервалом() = silent { port, pings ->
        val client = timaHttpClientWithChannel(pingMs = 200)
        // Сокет закроется сам, не дождавшись pong, — исключение здесь ожидаемое, о нём второй тест.
        withTimeoutOrNull(1_000) { runCatching { client.webSocket("ws://127.0.0.1:$port/ws") { for (frame in incoming) Unit } } }
        client.close()
        assertTrue(pings.get() >= 1, "за пять интервалов не пришло ни одного ping")
    }

    @Test
    fun молчащий_сервер_закрывает_канал_за_два_интервала_с_запасом() = silent { port, _ ->
        val client = timaHttpClientWithChannel(pingMs = 200)
        val ended = withTimeoutOrNull(5_000) {
            runCatching { client.webSocket("ws://127.0.0.1:$port/ws") { for (frame in incoming) Unit } }
        }
        client.close()
        assertNotNull(ended, "сервер не ответил ни на один ping, а канал считается живым")
    }

    /** Сервер, который принял WebSocket и замолчал: ни pong, ни закрытия — как мёртвая сеть. */
    private fun silent(check: suspend (port: Int, pings: AtomicInteger) -> Unit) {
        val pings = AtomicInteger()
        ServerSocket(0).use { server ->
            thread(isDaemon = true) {
                runCatching {
                    while (true) {
                        val socket = server.accept()
                        thread(isDaemon = true) { runCatching { serve(DataInputStream(socket.getInputStream()), socket.getOutputStream(), pings) } }
                    }
                }
            }
            runBlocking { check(server.localPort, pings) }
        }
    }

    private fun serve(input: DataInputStream, output: java.io.OutputStream, pings: AtomicInteger) {
        val head = StringBuilder()
        while (!head.endsWith("\r\n\r\n")) head.append(input.readByte().toInt().toChar())
        val key = head.lines().first { it.startsWith("Sec-WebSocket-Key", ignoreCase = true) }.substringAfter(":").trim()
        val accept = Base64.getEncoder().encodeToString(
            MessageDigest.getInstance("SHA-1").digest((key + "258EAFA5-E914-47DA-95CA-C5AB0DC85B11").toByteArray()),
        )
        output.write(
            ("HTTP/1.1 101 Switching Protocols\r\nUpgrade: websocket\r\nConnection: Upgrade\r\n" +
                "Sec-WebSocket-Accept: $accept\r\n\r\n").toByteArray(),
        )
        output.flush()
        while (true) {
            val opcode = input.readUnsignedByte() and 0x0F
            val length = input.readUnsignedByte() and 0x7F
            input.skipBytes(4 + length) // маска и тело: управляющие кадры короче 126 байт
            if (opcode == 0x9) pings.incrementAndGet()
        }
    }
}
