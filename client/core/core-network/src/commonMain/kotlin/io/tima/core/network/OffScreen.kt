package io.tima.core.network

import io.ktor.client.HttpClient
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import io.ktor.client.request.delete as ktorDelete
import io.ktor.client.request.get as ktorGet
import io.ktor.client.request.patch as ktorPatch
import io.ktor.client.request.post as ktorPost
import io.ktor.client.request.put as ktorPut

/**
 * **Запрос к серверу не исполняется на потоке, который рисует окно** (беда 2026-12-31 «запуск Redmi шесть секунд»,
 * решение заказчика 2027-01-01).
 *
 * ── ЗАЧЕМ ────────────────────────────────────────────────────────────────────
 *
 * Ktor на свой поток уводит только сам обмен по сети. Всё остальное — сборка запроса, два десятка плагинов, страж,
 * журнал, чтение тела — идёт там, откуда позвали. Экраны зовут из `LaunchedEffect`, то есть с главного потока: на
 * Redmi сразу после первого кадра десяток таких запросов занимал его на две секунды, и строки переписок ждали их.
 *
 * ── ПОЧЕМУ ЗДЕСЬ, А НЕ В КАЖДОЙ РУЧКЕ ────────────────────────────────────────
 *
 * Ручек две сотни, и новая забыла бы. Эти `get`, `post`, `put`, `patch`, `delete` называются как у Ktor и лежат в том
 * же пакете, что ручки: импорт из Ktor не нужен, а есть он — перекрыл бы их. Поэтому импорта нет нигде, кроме этого
 * файла, и за этим следит `OffScreenTest`.
 *
 * Позвали не с потока окна — ничего не меняется, и лишнего перехода между потоками нет.
 */
internal suspend fun <T> offScreen(work: suspend () -> T): T =
    if (onScreenThread()) withContext(Dispatchers.Default) { work() } else work()

/** Мы сейчас на потоке, который рисует окно? */
internal expect fun onScreenThread(): Boolean

internal suspend fun HttpClient.get(url: String, block: HttpRequestBuilder.() -> Unit = {}): HttpResponse =
    offScreen { ktorGet(url, block) }

internal suspend fun HttpClient.post(url: String, block: HttpRequestBuilder.() -> Unit = {}): HttpResponse =
    offScreen { ktorPost(url, block) }

internal suspend fun HttpClient.put(url: String, block: HttpRequestBuilder.() -> Unit = {}): HttpResponse =
    offScreen { ktorPut(url, block) }

internal suspend fun HttpClient.patch(url: String, block: HttpRequestBuilder.() -> Unit = {}): HttpResponse =
    offScreen { ktorPatch(url, block) }

internal suspend fun HttpClient.delete(url: String, block: HttpRequestBuilder.() -> Unit = {}): HttpResponse =
    offScreen { ktorDelete(url, block) }

/** Тело ответа разобранным. Разбор большого списка на слабом телефоне — десятки миллисекунд, и окну они не нужны. */
internal suspend fun HttpResponse.parsedBody(): JsonElement = offScreen { Json.parseToJsonElement(bodyAsText()) }
