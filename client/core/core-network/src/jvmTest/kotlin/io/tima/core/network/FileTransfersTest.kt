package io.tima.core.network

import io.ktor.http.ContentType
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import java.io.BufferedInputStream
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.thread
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Байты файлов — на настоящем сокете (ПЛАН-(СВ) §4): подменный движок сроков не держит и обрыва посередине не покажет.
 * Срок тишины здесь — [IDLE] вместо тридцати секунд.
 */
class FileTransfersTest {

    private val file = ByteArray(400_000) { (it * 31).toByte() }

    private fun transfers() = FileTransfers(timaFilesClient(idleMs = IDLE), links = null, waitMs = 20, replyMs = IDLE * 2)

    // ── Скачивание ──────────────────────────────────────────────────────────

    @Test
    fun медленный_но_идущий_файл_доходит_сколько_бы_ни_шёл() = serving({ _, out, _ ->
        // Двадцать кусков по 100 мс — две секунды, впятеро дольше срока тишины. Прежний общий срок порвал бы его.
        out.head(200, file.size)
        file.toList().chunked(file.size / 20) { part ->
            out.write(part.toByteArray())
            out.flush()
            Thread.sleep(100)
        }
    }) { url, asked ->
        assertContentEquals(file, transfers().download("m") { url })
        assertEquals(1, asked.size, "с первого раза")
    }

    @Test
    fun оборвалось_посередине_продолжаем_с_места() = serving({ request, out, n ->
        val from = request.range()
        if (from == 0) out.head(200, file.size) else out.head(206, file.size - from)
        // Первые два раза сервер роняет соединение на середине остатка.
        val upTo = if (n < 2) from + (file.size - from) / 2 else file.size
        out.write(file, from, upTo - from)
        out.flush()
        // Обрыв — не в ту же микросекунду, что байты: на занятой машине читающий не успевал взять ничего, непрочитанное
        // при обрыве пропадало целиком, и «дальше прежнего» не выходило (2027-01-01, дважды при полном прогоне).
        if (n < 2) Thread.sleep(IDLE / 2)
    }) { url, asked ->
        assertContentEquals(file, transfers().download("m") { url })
        val from = asked.map { it.range() }
        assertEquals(3, from.size)
        // Непрочитанное из буфера при обрыве пропадает — просим чуть раньше места обрыва, но каждый раз дальше прежнего.
        assertTrue(from[0] == 0 && from[1] in 1..200_000 && from[2] > from[1], "просили с $from")
    }

    @Test
    fun хранилище_не_умеет_с_места_файл_не_портится() = serving({ _, out, n ->
        out.head(200, file.size)
        out.write(file, 0, if (n == 0) 150_000 else file.size)
    }) { url, _ ->
        assertContentEquals(file, transfers().download("m") { url }, "второй раз отдали целиком — начинаем с нуля, а не дописываем")
    }

    @Test
    fun встал_намертво_обрываем_по_тишине_и_сдаёмся_со_второй_попытки() = serving({ _, out, _ ->
        out.head(200, file.size)
        out.flush()
        Thread.sleep(60_000)
    }) { url, asked ->
        val started = System.currentTimeMillis()
        assertNull(transfers().download("m") { url })
        val took = System.currentTimeMillis() - started
        assertEquals(FileTransfers.TRIES, asked.size)
        assertTrue(took in IDLE..IDLE * 8, "ждали $took мс при сроке $IDLE")
    }

    @Test
    fun отказ_хранилища_не_повторяем() = serving({ _, out, _ -> out.head(404, 0) }) { url, asked ->
        assertNull(transfers().download("m") { url })
        assertEquals(1, asked.size)
    }

    @Test
    fun разом_не_больше_четырёх() {
        val now = AtomicInteger()
        val most = AtomicInteger()
        serving({ _, out, _ ->
            most.accumulateAndGet(now.incrementAndGet(), ::maxOf)
            Thread.sleep(60)
            now.decrementAndGet()
            out.head(200, 3)
            out.write(byteArrayOf(1, 2, 3))
        }) { url, _ ->
            val t = transfers()
            val all = runBlocking { (1..16).map { async { t.download("m$it") { url } } }.awaitAll() }
            assertTrue(all.all { it?.size == 3 })
            assertEquals(FileTransfers.DOWNLOADS, most.get())
        }
    }

    // ── Отправка ────────────────────────────────────────────────────────────

    @Test
    fun медленный_приём_не_рвёт_отправку() = serving({ request, out, _ ->
        // Сервер читает по куску раз в 100 мс: на всё уходит две секунды, впятеро больше срока тишины, но тишины нет.
        request.drain(pauseMs = 100)
        out.head(200, 0)
    }) { url, _ ->
        assertTrue(transfers().upload("m", url, ByteArray(3_000_000), ContentType.Application.OctetStream))
    }

    @Test
    fun отправка_оборвалась_идёт_заново() = serving({ request, out, n ->
        if (n > 0) {
            request.drain()
            out.head(200, 0)
        }
    }) { url, asked ->
        assertTrue(transfers().upload("m", url, file, ContentType.Application.OctetStream))
        assertEquals(2, asked.size)
    }

    // ── Сервер на голом сокете ──────────────────────────────────────────────

    private class Request(val head: List<String>, private val input: BufferedInputStream) {
        fun range(): Int = head.firstOrNull { it.startsWith("Range:", ignoreCase = true) }?.substringAfter("bytes=")?.substringBefore('-')?.toInt() ?: 0

        /** Прочитать тело до конца; [pauseMs] — с передышкой после каждых 150 КБ. */
        fun drain(pauseMs: Long = 0) {
            var left = head.first { it.startsWith("Content-Length:", ignoreCase = true) }.substringAfter(':').trim().toInt()
            val buffer = ByteArray(150_000)
            while (left > 0) {
                val n = input.read(buffer, 0, minOf(buffer.size, left))
                if (n < 0) return
                left -= n
                if (pauseMs > 0) Thread.sleep(pauseMs)
            }
        }
    }

    private fun OutputStream.head(code: Int, length: Int) =
        write("HTTP/1.1 $code x\r\nContent-Length: $length\r\nConnection: close\r\n\r\n".toByteArray())

    private fun serving(answer: (Request, OutputStream, Int) -> Unit, check: suspend (url: String, asked: List<Request>) -> Unit) {
        val asked = CopyOnWriteArrayList<Request>()
        val open = CopyOnWriteArrayList<Socket>()
        // Приёмный буфер мал: иначе система приняла бы весь файл сама, и медленной сети в проверке не было бы.
        ServerSocket().use { server ->
            server.receiveBufferSize = 64 * 1024
            server.bind(InetSocketAddress("127.0.0.1", 0))
            thread(isDaemon = true) {
                runCatching {
                    while (true) {
                        val socket = server.accept().also { open += it }
                        thread(isDaemon = true) {
                            runCatching {
                                socket.use {
                                    val input = BufferedInputStream(it.getInputStream())
                                    val head = StringBuilder()
                                    while (!head.endsWith("\r\n\r\n")) head.append(input.read().also { c -> check(c >= 0) }.toChar())
                                    val request = Request(head.lines(), input)
                                    val n = synchronized(asked) { asked += request; asked.size - 1 }
                                    answer(request, it.getOutputStream(), n)
                                    it.getOutputStream().flush()
                                }
                            }
                        }
                    }
                }
            }
            try {
                runBlocking { check("http://127.0.0.1:${server.localPort}/f", asked) }
            } finally {
                open.forEach { runCatching { it.close() } }
            }
        }
    }

    private companion object {
        const val IDLE = 400L
    }
}
