package io.tima.core.network

import io.ktor.client.HttpClient
import io.ktor.client.request.header
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.tima.domain.chat.MessageBodyCodec
import io.tima.domain.chat.PageEntry
import io.tima.domain.chat.WallFollower
import io.tima.domain.chat.WallFriend
import io.tima.domain.chat.WallNews
import io.tima.domain.chat.WallSettings
import io.tima.domain.chat.WallStep
import io.tima.domain.chat.Walls
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray

/**
 * Стена по HTTP (ПЛАН-(ОЛ)-ЛЕНТ ОЛ10–ОЛ12): `/users/me/wall`, подписчики, подписка на чужую Стену, мои друзья,
 * мои подписки, лента друзей. Записи ленты друзей разбирает та же функция, что записи страницы.
 */
class WallsOverHttp(
    private val route: ServerRoute,
    private val client: HttpClient,
    private val token: () -> String,
    private val codec: MessageBodyCodec,
) : Walls {

    private suspend fun call(block: suspend () -> HttpResponse): Pair<HttpResponse?, Long> = try {
        block() to 0L
    } catch (e: Throwable) {
        null to classifyFailure(e).retryDelayMs
    }

    private fun settingsOf(o: JsonObject?): WallSettings = WallSettings(
        showTo = o?.int("show_to") ?: WallSettings.SHOW_FRIENDS,
        commentsEnabled = o?.bool("comments_enabled") ?: false,
        followers = o?.int("followers") ?: 0,
        followersNew = o?.int("followers_new") ?: 0,
    )

    private suspend fun <T> answer(response: HttpResponse?, retry: Long, ok: HttpStatusCode = HttpStatusCode.OK, value: (JsonObject?) -> T): WallStep<T> {
        if (response == null) return WallStep.Offline(retry)
        val body = response.jsonBody()
        return if (response.status == ok) WallStep.Ok(value(body)) else WallStep.Refused(body.codeOf())
    }

    override suspend fun settings(): WallStep<WallSettings> {
        val (r, retry) = call { client.get(route.api("/api/v1/users/me/wall")) { header("Authorization", "Bearer ${token()}") } }
        return answer(r, retry) { settingsOf(it) }
    }

    override suspend fun update(showTo: Int?, comments: Boolean?): WallStep<WallSettings> {
        val body = buildJsonObject {
            showTo?.let { put("show_to", JsonPrimitive(it)) }
            comments?.let { put("comments_enabled", JsonPrimitive(it)) }
        }.toString()
        val (r, retry) = call {
            client.patch(route.api("/api/v1/users/me/wall")) {
                header("Authorization", "Bearer ${token()}")
                contentType(ContentType.Application.Json)
                setBody(body)
            }
        }
        return answer(r, retry) { settingsOf(it) }
    }

    override suspend fun followers(): WallStep<List<WallFollower>> {
        val (r, retry) = call { client.get(route.api("/api/v1/users/me/wall/followers")) { header("Authorization", "Bearer ${token()}") } }
        return answer(r, retry) { o ->
            runCatching { o?.get("followers")?.jsonArray }.getOrNull().orEmpty().mapNotNull { e ->
                val f = e.jsonObjectOrNull() ?: return@mapNotNull null
                WallFollower(f.str("user_id") ?: return@mapNotNull null, f.long("since_unix_ms") ?: 0, f.bool("new") ?: false)
            }
        }
    }

    override suspend fun followersSeen(): Boolean {
        val (r, _) = call { client.post(route.api("/api/v1/users/me/wall/followers/seen")) { header("Authorization", "Bearer ${token()}") } }
        return r?.status == HttpStatusCode.NoContent
    }

    override suspend fun removeFollower(userId: String, ban: Boolean): Boolean {
        val path = "/api/v1/users/me/wall/followers/$userId" + if (ban) "?ban=1" else ""
        val (r, _) = call { client.delete(route.api(path)) { header("Authorization", "Bearer ${token()}") } }
        return r?.status == HttpStatusCode.NoContent
    }

    override suspend fun friends(): WallStep<List<WallFriend>> {
        val (r, retry) = call { client.get(route.api("/api/v1/users/me/wall/friends")) { header("Authorization", "Bearer ${token()}") } }
        return answer(r, retry) { o ->
            runCatching { o?.get("friends")?.jsonArray }.getOrNull().orEmpty().mapNotNull { e ->
                val f = e.jsonObjectOrNull() ?: return@mapNotNull null
                WallFriend(f.str("user_id") ?: return@mapNotNull null, f.bool("mutual") ?: false)
            }
        }
    }

    override suspend fun following(): WallStep<List<String>> {
        val (r, retry) = call { client.get(route.api("/api/v1/users/me/following")) { header("Authorization", "Bearer ${token()}") } }
        return answer(r, retry) { o ->
            runCatching { o?.get("following")?.jsonArray }.getOrNull().orEmpty().mapNotNull { e -> e.jsonObjectOrNull()?.str("user_id") }
        }
    }

    override suspend fun follow(userId: String, on: Boolean): WallStep<Boolean> {
        val path = route.api("/api/v1/users/$userId/wall/follow")
        val (r, retry) = call {
            if (on) client.post(path) { header("Authorization", "Bearer ${token()}") }
            else client.delete(path) { header("Authorization", "Bearer ${token()}") }
        }
        if (r == null) return WallStep.Offline(retry)
        return when (r.status) {
            HttpStatusCode.Created, HttpStatusCode.OK -> WallStep.Ok(true)
            HttpStatusCode.NoContent -> WallStep.Ok(false)
            else -> WallStep.Refused(r.jsonBody().codeOf())
        }
    }

    override suspend fun friendsFeed(before: Long, after: Long, limit: Int): WallStep<List<PageEntry>> {
        val query = buildString {
            append("/api/v1/users/me/feed/friends?limit=").append(limit)
            if (after > 0) append("&after=").append(after) else if (before > 0) append("&before=").append(before)
        }
        val (r, retry) = call { client.get(route.api(query)) { header("Authorization", "Bearer ${token()}") } }
        return answer(r, retry) { pageEntriesOf(it, codec) }
    }

    override suspend fun announce(groupId: String, kind: String): Boolean {
        val body = buildJsonObject {
            put("group_id", JsonPrimitive(groupId))
            put("kind", JsonPrimitive(kind))
        }.toString()
        val (r, _) = call {
            client.post(route.api("/api/v1/users/me/wall/events")) {
                header("Authorization", "Bearer ${token()}")
                contentType(ContentType.Application.Json)
                setBody(body)
            }
        }
        return r?.status == HttpStatusCode.NoContent
    }

    override suspend fun news(after: Long): WallNews? {
        val (r, _) = call {
            client.get(route.api("/api/v1/users/me/feed/friends?count=1&after=$after")) { header("Authorization", "Bearer ${token()}") }
        }
        if (r?.status != HttpStatusCode.OK) return null
        val body = r.jsonBody() ?: return null
        return WallNews(friends = body.int("count") ?: return null, followers = body.int("followers_new"))
    }
}
