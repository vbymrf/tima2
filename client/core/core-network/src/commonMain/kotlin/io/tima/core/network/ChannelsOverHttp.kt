package io.tima.core.network

import io.ktor.client.HttpClient
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.tima.domain.chat.ChannelInfo
import io.tima.domain.chat.ChannelStep
import io.tima.domain.chat.Channels
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject

/**
 * Каналы по HTTP: создание (ПЛАН-(СО)-СООБЩЕСТВ С5), свои каналы, подписка и отписка.
 */
class ChannelsOverHttp(
    private val route: ServerRoute,
    private val client: HttpClient,
    private val token: () -> String,
) : Channels {

    override suspend fun create(
        title: String,
        description: String,
        inCatalogue: Boolean,
        comments: Boolean,
    ): ChannelStep {
        val response = try {
            client.post(route.api("/api/v1/channels")) {
                header("Authorization", "Bearer ${token()}")
                contentType(ContentType.Application.Json)
                setBody(
                    buildJsonObject {
                        put("title", JsonPrimitive(title))
                        put("description", JsonPrimitive(description))
                        put("is_public", JsonPrimitive(inCatalogue))
                        put("comments_enabled", JsonPrimitive(comments))
                    }.toString(),
                )
            }
        } catch (e: Throwable) {
            return ChannelStep.Offline(classifyFailure(e).retryDelayMs)
        }
        val body = response.jsonBody()
        return if (response.status == HttpStatusCode.Created) {
            ChannelStep.Created(body?.str("channel_id").orEmpty())
        } else {
            ChannelStep.Refused(body.codeOf())
        }
    }

    /**
     * `POST|DELETE /api/v1/channels/{id}/subscribe` — подписаться и отписаться (2026-11-25: «Подписаться» на странице
     * канала молчала — запроса в клиенте не было). `false` — отказ (секретный, бан) или нет связи.
     */
    suspend fun subscribe(channelId: String, on: Boolean): Boolean {
        val path = route.api("/api/v1/channels/$channelId/subscribe")
        val response = try {
            if (on) {
                client.post(path) { header("Authorization", "Bearer ${token()}") }
            } else {
                client.delete(path) { header("Authorization", "Bearer ${token()}") }
            }
        } catch (_: Throwable) {
            return false
        }
        return response.status == HttpStatusCode.OK
    }

    /** `GET /api/v1/channels` — свои каналы без лент людей (ПЛАН-(СЦ) СЦ3). `null` — нет связи. */
    suspend fun mine(): List<ChannelInfo>? {
        val response = try {
            client.get(route.api("/api/v1/channels")) { header("Authorization", "Bearer ${token()}") }
        } catch (_: Throwable) {
            return null
        }
        if (response.status != HttpStatusCode.OK) return null
        return response.jsonBody()?.get("channels")?.jsonArrayOrNull()?.mapNotNull { e ->
            val o = e.jsonObjectOrNull() ?: return@mapNotNull null
            if (o.bool("feed") == true) return@mapNotNull null
            ChannelInfo(
                channelId = o.str("channel_id") ?: return@mapNotNull null,
                title = o.str("title").orEmpty(),
                owner = o.bool("owner") ?: false,
                moderator = o.bool("moderator") ?: false,
                admin = o.bool("admin") ?: false,
                isPublic = o.bool("is_public") ?: true,
                secret = o.bool("hidden") ?: false,
                communityId = o.str("community_id")?.ifBlank { null },
                lastPostAtMs = o.long("last_post_at_ms") ?: 0L,
            )
        }.orEmpty()
    }
}
