package io.tima.core.network

import io.ktor.client.HttpClient
import io.ktor.client.request.header
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.tima.domain.chat.CarryStep
import io.tima.domain.chat.MessageBodyCodec
import io.tima.domain.chat.PageEntry
import io.tima.domain.chat.PageStep
import io.tima.domain.chat.UserPages
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray

/**
 * Страница человека по HTTP: своя лента, чужая лента и перенос к себе.
 *
 * ── ТЕКСТ БЕРЁТСЯ ИЗ ОРИГИНАЛА ──────────────────────────────────────────────
 *
 * У принесённой записи сервер отдаёт содержимое оригинала как есть — те же байты, что
 * были подписаны автором. Разбирает их тот же кодек, что и открытые сообщения групп:
 * второе представление текста завело бы второй способ его испортить.
 *
 * ── ЧЕГО ЗДЕСЬ ПОКА НЕТ, И ЭТО НАЗВАНО ──────────────────────────────────────
 *
 * **Подпись автора на странице не проверяется.** Для проверки нужен ключ устройства,
 * которым запись подписана, а он спрашивается по цепочке «участник группы → его
 * устройства» — то есть ровно то, чего у читателя чужой страницы нет. Пока текст
 * показывается как пришёл: контур публичный, сервер его и так видит. Проверку подписи на
 * странице заводить придётся вместе с раздачей ключей устройств вне группы, и это
 * отдельная работа, а не строчка здесь.
 */
class UserPagesOverHttp(
    private val route: ServerRoute,
    private val client: HttpClient,
    private val token: () -> String,
    private val codec: MessageBodyCodec,
) : UserPages {

    override suspend fun carry(kind: String, containerId: String, messageId: Long, level: Int): CarryStep {
        val response = try {
            client.post(route.api("/api/v1/users/me/feed/items")) {
                header("Authorization", "Bearer ${token()}")
                contentType(ContentType.Application.Json)
                setBody(
                    "{\"kind\":\"$kind\",\"container_id\":\"$containerId\"" +
                        ",\"message_id\":$messageId,\"level\":$level}",
                )
            }
        } catch (e: Throwable) {
            return CarryStep.Offline(classifyFailure(e).retryDelayMs)
        }
        val body = response.jsonBody()
        return when {
            response.status == HttpStatusCode.Created ->
                CarryStep.Carried(body?.long("post_id") ?: 0)

            body.codeOf() == "cannot_carry" -> CarryStep.CannotCarry
            response.status == HttpStatusCode.NotFound -> CarryStep.NotFound
            else -> CarryStep.Refused(body.codeOf())
        }
    }

    override suspend fun page(userId: String): PageStep = pageOf(userId, "")

    override suspend fun older(userId: String, before: Long, limit: Int): PageStep =
        pageOf(userId, "?before=$before&limit=$limit")

    private suspend fun pageOf(userId: String, query: String): PageStep {
        val path = (if (userId == "me") "/api/v1/users/me/feed" else "/api/v1/users/$userId/feed") + query
        val response = try {
            client.get(route.api(path)) { header("Authorization", "Bearer ${token()}") }
        } catch (e: Throwable) {
            return PageStep.Offline(classifyFailure(e).retryDelayMs)
        }
        val body = response.jsonBody()
        return when {
            response.status == HttpStatusCode.OK ->
                PageStep.Page(
                    entries = entriesOf(body),
                    channelId = body?.str("channel_id").orEmpty(),
                    // Поля нет — считаем, что обсуждения открыты: так было до появления
                    // выключателя, и молчание не должно закрывать разговор.
                    commentsEnabled = body?.bool("comments_enabled") ?: true,
                    // Поля нет у своей страницы — там вопрос «дружит ли он со мной» не
                    // имеет смысла. `null` — «не сказано», а не «не дружит».
                    friend = body?.bool("friend"),
                    // Стена (ПЛАН-(ОЛ) ОЛ10): доступ, подписка, число подписчиков. Прежний сервер полей не шлёт.
                    access = body?.str("access"),
                    following = body?.bool("following"),
                    canFollow = body?.bool("can_follow") ?: false,
                    followers = body?.int("followers"),
                )
            response.status == HttpStatusCode.NotFound -> PageStep.NoPage
            else -> PageStep.Refused(body.codeOf())
        }
    }

    override suspend fun remove(postId: Long): CarryStep {
        val response = try {
            client.delete(route.api("/api/v1/users/me/feed/items/$postId")) {
                header("Authorization", "Bearer ${token()}")
            }
        } catch (e: Throwable) {
            return CarryStep.Offline(classifyFailure(e).retryDelayMs)
        }
        return when (response.status) {
            HttpStatusCode.NoContent -> CarryStep.Carried(postId)
            HttpStatusCode.NotFound -> CarryStep.NotFound
            else -> CarryStep.Refused(response.jsonBody().codeOf())
        }
    }

    private fun entriesOf(body: JsonObject?): List<PageEntry> = pageEntriesOf(body, codec)
}

/** Текст своей записи узлами: перевод строки между узлами, как у сообщения с разметкой. */
private fun nodesText(row: JsonObject): String? = runCatching {
    row["nodes"]?.jsonArray?.mapNotNull { (it as? JsonPrimitive)?.content }
}.getOrNull()?.filter { it.isNotEmpty() }?.joinToString("\n")?.takeIf { it.isNotEmpty() }

/**
 * Записи Стены из ответа сервера — одна разборка на свою Стену, чужую и ленту друзей (ПЛАН-(ОЛ) ОЛ12): второй
 * способ разобрать то же самое завёл бы второй способ его испортить.
 */
internal fun pageEntriesOf(body: JsonObject?, codec: MessageBodyCodec): List<PageEntry> {
    run {
        val items = runCatching { body?.get("items")?.jsonArray }.getOrNull() ?: return emptyList()
        return items.mapNotNull { element ->
            val row = element.jsonObjectOrNull() ?: return@mapNotNull null
            // Оформление: у принесённого из группы — из тела оригинала, у своей записи и записи
            // канала — узлы и разметка открытым текстом (журнал работ, строка 30).
            val payload = row.str("payload")?.let { runCatching { decodeBase64Url(it) }.getOrNull() }?.takeIf { it.isNotEmpty() }
            val markup = row["markup"]?.let { m -> (m as? JsonPrimitive)?.content ?: m.toString() }?.takeIf { it != "null" }.orEmpty()
            val nodes = runCatching { row["nodes"]?.jsonArray?.mapNotNull { (it as? JsonPrimitive)?.content } }.getOrNull().orEmpty()
            val decoded = if (payload != null) codec.decodeLine(payload) else codec.decodeOpen(nodes, markup)
            PageEntry(
                postId = row.long("post_id") ?: return@mapNotNull null,
                level = row.int("level") ?: 1,
                atMs = row.long("created_at_unix_ms") ?: 0,
                authorId = row.str("author_id").orEmpty(),
                // Тело не разобралось — строка остаётся: человек должен видеть, что запись
                // на странице есть. Спрятать её значило бы соврать о содержимом страницы.
                text = row.str("payload")
                    ?.let { runCatching { decodeBase64Url(it) }.getOrNull() }
                    ?.takeIf { it.isNotEmpty() }
                    ?.let { codec.decodeText(it) }
                    // Своя запись — без конверта: текст узлами (запись из редактора страницы).
                    ?: nodesText(row),
                rich = decoded?.rich,
                carriedBy = row.str("carried_by").orEmpty(),
                sourceTitle = row.str("source_title").orEmpty(),
                refKind = row.str("ref_kind").orEmpty(),
                refContainerId = row.str("ref_container_id").orEmpty(),
                refMessageId = row.long("ref_message_id") ?: 0,
                comments = row.int("comments") ?: 0,
                commentsClosed = row.bool("comments_closed") ?: false,
                reactions = io.tima.domain.chat.Reactions(emotionCountsOf(row), row.str("my_emotion")?.takeIf { it.isNotEmpty() }),
                eventKind = row.str("event_kind").orEmpty(),
                eventGroupId = row.str("event_group_id").orEmpty(),
                eventGroupTitle = row.str("event_group_title").orEmpty(),
                eventGroupKind = row.str("event_group_kind").orEmpty(),
                eventGroupMembers = row.int("event_group_members") ?: 0,
                eventViewerMember = row.bool("event_viewer_member") ?: false,
                wallOwner = row.str("wall_owner").orEmpty(),
                via = row.str("via").orEmpty(),
                channelId = row.str("channel_id").orEmpty(),
                raw = row.toString(),
            )
        }
    }
}

/** Узлы и разметка своей записи — из строки JSON сервера ([PageEntry.raw]): «Изменить» открывает их редактором. */
fun openBodyOfEntry(raw: String): Pair<List<String>, String>? {
    val row = runCatching { kotlinx.serialization.json.Json.parseToJsonElement(raw) }.getOrNull()?.jsonObjectOrNull() ?: return null
    val nodes = runCatching { row["nodes"]?.jsonArray?.mapNotNull { (it as? JsonPrimitive)?.content } }.getOrNull().orEmpty()
    val markup = row["markup"]?.let { m -> (m as? JsonPrimitive)?.content ?: m.toString() }?.takeIf { it != "null" }.orEmpty()
    return if (nodes.isEmpty()) null else nodes to markup
}

/**
 * Записи ленты, сохранённые на устройстве строками JSON сервера (ПЛАН-(ОЛ) ОЛ20), — обратно в [PageEntry] тем же
 * разбором, что у ответа. Битая строка пропускается, а не роняет ленту.
 */
fun storedPageEntries(raws: List<String>, codec: MessageBodyCodec): List<PageEntry> {
    val items = raws.mapNotNull { r -> runCatching { kotlinx.serialization.json.Json.parseToJsonElement(r) }.getOrNull() }
    return pageEntriesOf(JsonObject(mapOf("items" to kotlinx.serialization.json.JsonArray(items))), codec)
}
