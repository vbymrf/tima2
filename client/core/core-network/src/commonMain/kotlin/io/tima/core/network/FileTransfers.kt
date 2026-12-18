package io.tima.core.network

import io.ktor.client.HttpClient
import io.ktor.client.plugins.timeout
import io.ktor.client.request.header
import io.ktor.client.request.prepareGet
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsChannel
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentLength
import io.ktor.http.contentType
import io.ktor.utils.io.readAvailable
import io.tima.core.diag.Journal
import io.tima.core.diag.LogCode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Байты файлов — туда и обратно (ПЛАН-(СВ) §4).
 *
 * - **Срок — тишина**, а не общее время: его держит сам клиент ([timaFilesClient]).
 * - **Скачивание продолжается с места**: оборвалось — просим остаток (`Range`), а не файл заново.
 * - **Отправка — сначала**: файл уходит одним куском, нарезки у хранилища пока нет.
 * - **Не все сразу**: [DOWNLOADS] и [UPLOADS] разом, остальные ждут — иначе двадцать фото переписки делят полосу так, что не
 *   приходит ни одно.
 * - **Оборвалось — ждём связи, а не часов**: канал поднялся ([LinkWatch.alive]) — продолжаем сразу; не поднялся за [WAIT_MS] —
 *   пробуем всё равно. [TRIES] попытки подряд без единого нового байта — сдаёмся, дальше дело человека: кнопка «Повторить».
 */
internal class FileTransfers(
    private val client: HttpClient,
    private val links: LinkWatch?,
    private val waitMs: Long = WAIT_MS,
    /** Сколько ждать ответа на отправленное: вдвое дольше тишины — за это время уходит хвост из буфера системы ([filesEngine]). */
    private val replyMs: Long = FILE_IDLE_MS * 2,
) {

    private val down = Semaphore(DOWNLOADS)
    private val up = Semaphore(UPLOADS)

    /** @param url ссылка; просится на каждую попытку заново — прежняя могла истечь. `null` — ссылки нет, файла тоже. */
    suspend fun download(mediaId: String, url: suspend () -> String?): ByteArray? = down.withPermit {
        var got = ByteArray(0)
        var size = 0
        var resumed = 0
        val done = trying(mediaId, "скачан", { size }, { resumed }) {
            val before = size
            val link = url() ?: return@trying Step.Refused
            val step = client.prepareGet(link) { if (size > 0) header(HttpHeaders.Range, "bytes=$size-") }.execute { answer ->
                when (answer.status) {
                    HttpStatusCode.PartialContent -> resumed++
                    // Хранилище остаток не отдало — отдаёт всё: начинаем с нуля.
                    HttpStatusCode.OK -> size = 0
                    else -> return@execute Step.Refused
                }
                val whole = size + (answer.contentLength() ?: 0L).toInt()
                if (whole > got.size) got = got.copyOf(whole)
                val body = answer.bodyAsChannel()
                while (true) {
                    if (size == got.size) {
                        // Длину не назвали или соврали: растём, пока есть что читать.
                        if (!body.awaitContent()) break
                        got = got.copyOf(maxOf(got.size * 2, CHUNK))
                    }
                    val n = body.readAvailable(got, size, got.size - size)
                    if (n < 0) break
                    size += n
                }
                if (size >= whole) Step.Done else Step.Again
            }
            if (step == Step.Again && size > before) Step.Moved else step
        }
        if (done) got.copyOf(size) else null
    }

    suspend fun upload(mediaId: String, url: String, bytes: ByteArray, type: ContentType): Boolean = up.withPermit {
        trying(mediaId, "отправлен", { bytes.size }, { 0 }) {
            val answer = client.put(url) {
                timeout { socketTimeoutMillis = replyMs }
                contentType(type)
                setBody(bytes)
            }
            if (answer.status.value in 200..299) Step.Done else Step.Refused
        }
    }

    private enum class Step { Done, Moved, Again, Refused }

    private suspend fun trying(mediaId: String, word: String, size: () -> Int, resumed: () -> Int, step: suspend () -> Step): Boolean {
        val started = SleepClock.now()
        var idle = 0
        var tries = 0
        var why = ""
        while (true) {
            tries++
            val before = size()
            val outcome = try {
                step()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                why = e::class.simpleName.orEmpty()
                if (size() > before) Step.Moved else Step.Again
            }
            when (outcome) {
                Step.Done -> {
                    links?.heard(LinkVoice.File)
                    // Удавшееся с первого раза молчит: иначе прокрутка ленты утопила бы журнал.
                    if (tries > 1 || size() >= TELL_BYTES) {
                        Journal.note(LogCode.MEDIA_LOAD, "файл $word", "файл" to mediaId.take(8), "размер" to size(), "мс" to SleepClock.now() - started, "попыток" to tries, "с места" to resumed())
                    }
                    return true
                }
                Step.Refused -> {
                    Journal.trouble(LogCode.MEDIA_LOAD, "файл не $word: хранилище отказало", "файл" to mediaId.take(8), "попыток" to tries)
                    return false
                }
                Step.Moved -> idle = 0
                Step.Again -> idle++
            }
            if (idle >= TRIES) {
                Journal.trouble(LogCode.MEDIA_LOAD, "файл не $word", "файл" to mediaId.take(8), "дошло" to size(), "мс" to SleepClock.now() - started, "попыток" to tries, "почему" to why)
                return false
            }
            withTimeoutOrNull(waitMs) { links?.alive?.first() }
        }
    }

    companion object {
        const val DOWNLOADS = 4
        const val UPLOADS = 2

        /** Попыток подряд, не принёсших ни байта; каждая — до тридцати секунд тишины. Больше — человек ждал бы кнопку минутами. */
        const val TRIES = 2
        const val WAIT_MS = 5_000L

        private const val CHUNK = 64 * 1024
        private const val TELL_BYTES = 1024 * 1024
    }
}
