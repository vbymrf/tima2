package io.tima.core.network

import io.ktor.client.HttpClientConfig
import io.ktor.client.call.HttpClientCall
import io.ktor.client.call.save
import io.ktor.client.plugins.api.Send
import io.ktor.client.plugins.api.createClientPlugin
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.http.HttpHeaders
import io.ktor.http.content.OutgoingContent
import io.tima.core.diag.ProcessLock
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

/**
 * Страж на выходе приложения (ПЛАН-(ЗШ)): всё, что идёт к серверу, идёт здесь, поэтому правило одно на всех, и забыть его в новом
 * месте нельзя. Правила — [RequestGuard], а здесь то, что делает их настоящими:
 *
 * - **Одинаковые вопросы в один миг — один запрос.** 2026-12-18 открытая группа спросила одну ссылку восемнадцать раз за секунду:
 *   каждая карточка сама. Ответ получают все. Отменили того, кто спрашивал, — спрашивает следующий.
 * - **Прошлый отказ вместо нового запроса**, пока идёт пауза.
 * - **Фоновых разом — не больше [SLOTS]**; звонки и сообщения места не ждут.
 *
 * Ставится **первым**: ожидание здесь не должно съедать срок запроса, а повтор после обновления токена — считаться новым.
 */
internal fun HttpClientConfig<*>.installGuard(guard: RequestGuard) {
    val flights = Flights()
    val slots = Semaphore(SLOTS)
    install(createClientPlugin("СтражЗапросов") {
        on(Send) { request ->
            val url = request.url.build()
            val path = url.encodedPath
            if (path == "/ws") return@on proceed(request)
            val method = request.method.value
            val urgent = RequestGuard.urgent(method, path)
            val asks = RequestGuard.asks(method, path)
            val key = method + " " + url.encodedPathAndQuery + bodyKey(request) + (request.headers[HttpHeaders.Authorization]?.hashCode() ?: "")
            val shown = method + " " + shortPath(path)

            suspend fun go(): HttpClientCall {
                when (val pass = guard.enter(key, shown, urgent)) {
                    is RequestGuard.Pass.Hold -> {
                        (pass.answer as? HttpClientCall)?.let { return it }
                        throw RequestHeld(pass.answer as? Throwable)
                    }
                    is RequestGuard.Pass.Go -> if (pass.waitMs > 0) delay(pass.waitMs)
                }
                val call = try {
                    if (urgent) proceed(request) else slots.withPermit { proceed(request) }
                } catch (e: Throwable) {
                    // Отменили нас — это не неудача запроса. Срок запроса приходит такой же отменой, но мы-то живы.
                    if (e is CancellationException && !currentCoroutineContext().isActive) throw e
                    guard.failed(key, shown, (e as? CancellationException)?.cause ?: e)
                    throw e
                }
                val status = call.response.status.value
                if (status < 400) {
                    guard.passed(key, changed = !asks)
                    return call
                }
                return call.save().also {
                    guard.failed(
                        key, shown, it,
                        serverWaitMs = call.response.headers[HttpHeaders.RetryAfter]?.toLongOrNull()?.times(1_000),
                        everything = call.response.headers[LIMIT_HEADER] == LIMIT_DEVICE,
                    )
                }
            }

            if (!asks) return@on go()
            while (true) {
                val (mine, other) = flights.join(key)
                if (other != null) {
                    // Ответ того, кто спросил раньше; не дождался он — спрашиваем сами.
                    other.await()?.let { return@on it }
                    continue
                }
                try {
                    val answer = go().save()
                    mine?.complete(answer)
                    return@on answer
                } finally {
                    flights.leave(key)
                    mine?.complete(null)
                }
            }
            @Suppress("UNREACHABLE_CODE")
            error("цикл кончается ответом")
        }
    })
}

/** Запрос не ушёл: страж придержал его. [cause] — чем кончился прошлый; по нему же судят о связи. */
class RequestHeld(cause: Throwable?) : Exception("запрос придержан: " + (cause?.let { "${it::class.simpleName} ${it.message}" } ?: "слишком много запросов"), cause)

/** Тело — частью ключа: `POST` с другими номерами — другой вопрос. Потоковое не читаем, оно неповторимо. */
private fun bodyKey(request: HttpRequestBuilder): String = when (val body = request.body) {
    is OutgoingContent.ByteArrayContent -> "#" + body.bytes().contentHashCode()
    is OutgoingContent.NoContent -> ""
    else -> "#" + body.hashCode()
}

/** Вопросы, на которые ещё не ответили. */
private class Flights {
    private val lock = ProcessLock()
    private val flying = mutableMapOf<String, CompletableDeferred<HttpClientCall?>>()

    /** Первый получает своё — ему и спрашивать; остальные — чужое, его ждать. */
    fun join(key: String): Pair<CompletableDeferred<HttpClientCall?>?, CompletableDeferred<HttpClientCall?>?> = lock.hold {
        flying[key]?.let { null to it } ?: CompletableDeferred<HttpClientCall?>().let { flying[key] = it; it to null }
    }

    fun leave(key: String) {
        lock.hold { flying.remove(key) }
    }
}

private const val SLOTS = 5
private const val LIMIT_HEADER = "X-Tima-Limit"
private const val LIMIT_DEVICE = "device"
