package io.tima.core.network

import io.ktor.client.HttpClient
import io.ktor.client.request.header
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.tima.domain.chat.EntityInvite
import io.tima.domain.chat.EntityInvites
import io.tima.domain.chat.EntityKind
import io.tima.domain.chat.EntitySecrecy
import io.tima.domain.chat.InviteStep
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject

/**
 * Приглашения и «секретная» по HTTP (doc_mig/ПЛАН-(СЦ)-СОЦИУМА.md, СЦ2; сервер `entity_invites.go`,
 * `entity_secret.go`).
 */
class InvitesOverHttp(
    private val route: ServerRoute,
    private val client: HttpClient,
    private val token: () -> String,
) : EntityInvites, EntitySecrecy, io.tima.domain.chat.EntityNames {

    private fun path(kind: EntityKind, id: String): String = when (kind) {
        EntityKind.Group -> "/api/v1/groups/$id"
        EntityKind.Channel -> "/api/v1/channels/$id"
        EntityKind.Community -> "/api/v1/communities/$id"
        EntityKind.Voice -> "/api/v1/voice-rooms/$id"
    }

    override suspend fun invite(kind: EntityKind, entityId: String, userId: String): InviteStep {
        val response = try {
            client.post(route.api(path(kind, entityId) + "/invites")) {
                header("Authorization", "Bearer ${token()}")
                contentType(ContentType.Application.Json)
                setBody(buildJsonObject { put("user_id", JsonPrimitive(userId)) }.toString())
            }
        } catch (_: Throwable) {
            return InviteStep.Offline
        }
        val body = response.jsonBody()
        return when (response.status) {
            HttpStatusCode.Created -> body?.let(::inviteOf)?.let { InviteStep.Sent(it) } ?: InviteStep.Refused("201 без приглашения")
            HttpStatusCode.Conflict -> InviteStep.Already
            HttpStatusCode.Forbidden -> InviteStep.Forbidden
            HttpStatusCode.NotFound -> InviteStep.Gone
            else -> InviteStep.Refused(body.codeOf())
        }
    }

    override suspend fun mine(): List<EntityInvite>? {
        val response = try {
            client.get(route.api("/api/v1/users/me/invites")) { header("Authorization", "Bearer ${token()}") }
        } catch (_: Throwable) {
            return null
        }
        if (response.status != HttpStatusCode.OK) return null
        return response.jsonBody()?.get("invites")?.jsonArrayOrNull()?.mapNotNull { it.jsonObjectOrNull()?.let(::inviteOf) }
    }

    override suspend fun answer(inviteId: String, accept: Boolean, announce: Boolean): InviteStep {
        val response = try {
            client.put(route.api("/api/v1/invites/$inviteId")) {
                header("Authorization", "Bearer ${token()}")
                contentType(ContentType.Application.Json)
                // «Рассказать на Стене» при принятии приглашения в группу (ПЛАН-(ОЛ) ОЛ15): у канала и сообщества сервер его
                // не читает.
                setBody(buildJsonObject { put("accept", JsonPrimitive(accept)); if (accept && announce) put("announce", JsonPrimitive(true)) }.toString())
            }
        } catch (_: Throwable) {
            return InviteStep.Offline
        }
        return when (response.status) {
            HttpStatusCode.OK -> InviteStep.Answered
            HttpStatusCode.NotFound, HttpStatusCode.Gone -> InviteStep.Gone
            else -> InviteStep.Refused(response.jsonBody().codeOf())
        }
    }

    /** У группы — тем же PATCH, что прочие настройки; у канала и сообщества — `PUT …/hidden`. */
    override suspend fun set(kind: EntityKind, id: String, secret: Boolean): Boolean = try {
        val body = buildJsonObject { put("hidden", JsonPrimitive(secret)) }.toString()
        val response = if (kind == EntityKind.Group) {
            client.patch(route.api(path(kind, id))) {
                header("Authorization", "Bearer ${token()}")
                contentType(ContentType.Application.Json)
                setBody(body)
            }
        } else {
            client.put(route.api(path(kind, id) + "/hidden")) {
                header("Authorization", "Bearer ${token()}")
                contentType(ContentType.Application.Json)
                setBody(body)
            }
        }
        response.status == HttpStatusCode.OK
    } catch (_: Throwable) {
        false
    }

    /**
     * Удаление с месяцем на отмену (ПЛАН-(СЦ) СЦ14): `DELETE /{вид}/{id}` ставит срок, `DELETE …/deletion` отменяет.
     * `true` — сервер принял.
     */
    suspend fun deleteEntity(kind: EntityKind, id: String, cancel: Boolean): Boolean = try {
        client.delete(route.api(path(kind, id) + if (cancel) "/deletion" else "")) {
            header("Authorization", "Bearer ${token()}")
        }.status == HttpStatusCode.NoContent
    } catch (_: Throwable) {
        false
    }

    /** Срок удаления: ISO-время или `null` — не назначено; `""` — нет связи. */
    suspend fun deletionAt(kind: EntityKind, id: String): String? = try {
        val response = client.get(route.api(path(kind, id) + "/deletion")) { header("Authorization", "Bearer ${token()}") }
        if (response.status != HttpStatusCode.OK) "" else response.jsonBody()?.str("delete_at")
    } catch (_: Throwable) {
        ""
    }

    /** Роль участника группы (ПЛАН-(СЦ) СЦ6): admin, moderator, member — строго ниже своей. */
    suspend fun setRole(groupId: String, userId: String, role: String): Boolean = try {
        client.put(route.api("/api/v1/groups/$groupId/members/$userId/role")) {
            header("Authorization", "Bearer ${token()}")
            contentType(ContentType.Application.Json)
            setBody(buildJsonObject { put("role", JsonPrimitive(role)) }.toString())
        }.status.value in 200..299
    } catch (_: Throwable) {
        false
    }

    /** Бан участника группы на [seconds] (СЦ6): писать не может; модератор и выше — того, кто ниже. */
    suspend fun ban(groupId: String, userId: String, seconds: Long): Boolean = try {
        client.post(route.api("/api/v1/groups/$groupId/members/$userId/ban")) {
            header("Authorization", "Bearer ${token()}")
            contentType(ContentType.Application.Json)
            setBody(buildJsonObject { put("seconds", JsonPrimitive(seconds)) }.toString())
        }.status.value in 200..299
    } catch (_: Throwable) {
        false
    }

    /** Журнал ролей группы (СЦ6): новые первыми; `null` — сервер не ответил или права нет. */
    suspend fun roleLog(kind: EntityKind, id: String): List<io.tima.domain.chat.RoleLogEntry>? = try {
        val r = client.get(route.api(path(kind, id) + "/role-log")) { header("Authorization", "Bearer ${token()}") }
        if (r.status != HttpStatusCode.OK) null else r.jsonBody()?.get("entries")?.jsonArrayOrNull()?.mapNotNull { e ->
            val o = e.jsonObjectOrNull() ?: return@mapNotNull null
            io.tima.domain.chat.RoleLogEntry(
                actorId = o.str("actor_id") ?: return@mapNotNull null,
                targetId = o.str("target_id") ?: return@mapNotNull null,
                action = o.str("action").orEmpty(),
                detail = o.str("detail").orEmpty(),
                atMs = o.str("at")?.let { runCatching { kotlinx.datetime.Instant.parse(it).toEpochMilliseconds() }.getOrNull() } ?: 0L,
            )
        }
    } catch (_: Throwable) {
        null
    }

    /**
     * Модератор или админ канала, админ сообщества (СЦ6, СЦ21): выдать или снять. `role` — у канала: `moderator`
     * (умолчание) или `admin`; админа назначает владелец, модератора — владелец и админ.
     */
    suspend fun setStaff(kind: EntityKind, id: String, userId: String, on: Boolean, role: String? = null): Boolean = try {
        val base = path(kind, id) + if (kind == EntityKind.Channel) "/moderators" else "/admins"
        val r = if (on) {
            client.post(route.api(base)) {
                header("Authorization", "Bearer ${token()}")
                contentType(ContentType.Application.Json)
                setBody(buildJsonObject {
                    put("user_id", JsonPrimitive(userId))
                    role?.let { put("role", JsonPrimitive(it)) }
                }.toString())
            }
        } else {
            client.delete(route.api("$base/$userId")) { header("Authorization", "Bearer ${token()}") }
        }
        r.status.value in 200..299
    } catch (_: Throwable) {
        false
    }

    /**
     * Лента канала (СЦ3, СЦ22): страница записей, новые сверху; `before` — старше этого номера (0 — с самых новых).
     * `null` — нет связи или канал закрыт.
     */
    suspend fun channelPosts(channelId: String, before: Long = 0, limit: Int = 50): List<io.tima.domain.chat.ChannelFeedPost>? = try {
        val q = "limit=$limit" + if (before > 0) "&before=$before" else ""
        val r = client.get(route.api("/api/v1/channels/$channelId/posts?$q")) { header("Authorization", "Bearer ${token()}") }
        if (r.status != HttpStatusCode.OK) null else r.jsonBody()?.get("posts")?.jsonArrayOrNull()?.mapNotNull { e ->
            e.jsonObjectOrNull()?.let(::channelPostOf)
        }?.sortedByDescending { it.postId }
    } catch (_: Throwable) {
        null
    }

    /**
     * Запись в канал (СЦ3, СЦ22): пишут владелец, админ, модератор. Текст, узлы, разметка — для поиска и прежнего показа;
     * `body` — тело документом (фото, файлы); с ним текст может быть пустым. Уровень — 1 «всем»: уровень 0 — это
     * описание (ПЛАН-(ЗО)), и запись ленты уровнем 0 попадала в «Описание» и «Управление → Сообщения» (живьём на 274).
     */
    suspend fun channelPublish(
        channelId: String,
        text: String,
        body: ByteArray? = null,
        nodes: List<String> = emptyList(),
        markup: String = "",
        level: Int = 1,
    ): Boolean = try {
        client.post(route.api("/api/v1/channels/$channelId/posts")) {
            header("Authorization", "Bearer ${token()}")
            contentType(ContentType.Application.Json)
            setBody(buildJsonObject {
                put("text", JsonPrimitive(text))
                put("nodes", kotlinx.serialization.json.JsonArray(nodes.map { JsonPrimitive(it) }))
                if (markup.isNotEmpty()) put("markup", JsonPrimitive(markup))
                body?.let { put("body", JsonPrimitive(b64.encode(it))) }
                put("level", JsonPrimitive(level))
            }.toString())
        }.status.value in 200..299
    } catch (_: Throwable) {
        false
    }

    /** Число участников (группа) или подписчиков (канал, сообщество) — шапка страницы (§4б п. 9). */
    suspend fun counts(kind: EntityKind, ids: List<String>): Map<String, Int> = try {
        if (ids.isEmpty()) emptyMap() else {
            val r = client.post(route.api("/api/v1/entities/counts")) {
                header("Authorization", "Bearer ${token()}")
                contentType(ContentType.Application.Json)
                setBody(buildJsonObject {
                    put("kind", JsonPrimitive(kind.wire))
                    put("ids", kotlinx.serialization.json.JsonArray(ids.take(500).map { JsonPrimitive(it) }))
                }.toString())
            }
            r.jsonBody()?.get("counts")?.jsonObjectOrNull()?.mapNotNull { (k, v) -> (v as? JsonPrimitive)?.content?.toIntOrNull()?.let { k to it } }?.toMap().orEmpty()
        }
    } catch (_: Throwable) {
        emptyMap()
    }

    /** Аватар сущности (ПЛАН-(СЦ) СЦ5): своё завершённое медиа; пусто — снять. */
    suspend fun setAvatar(kind: EntityKind, id: String, mediaId: String): Boolean = try {
        client.put(route.api(path(kind, id) + "/avatar")) {
            header("Authorization", "Bearer ${token()}")
            contentType(ContentType.Application.Json)
            setBody(buildJsonObject { put("media_id", JsonPrimitive(mediaId)) }.toString())
        }.status == HttpStatusCode.OK
    } catch (_: Throwable) {
        false
    }

    /** Аватары сущностей вида: номер → media_id; нет связи — пусто. */
    suspend fun avatars(kind: EntityKind, ids: List<String>): Map<String, String> = try {
        if (ids.isEmpty()) emptyMap() else {
            val r = client.post(route.api("/api/v1/entities/avatars")) {
                header("Authorization", "Bearer ${token()}")
                contentType(ContentType.Application.Json)
                setBody(buildJsonObject {
                    put("kind", JsonPrimitive(kind.wire))
                    put("ids", kotlinx.serialization.json.JsonArray(ids.take(500).map { JsonPrimitive(it) }))
                }.toString())
            }
            r.jsonBody()?.get("avatars")?.jsonObjectOrNull()?.mapNotNull { (k, v) -> (v as? JsonPrimitive)?.content?.let { k to it } }?.toMap().orEmpty()
        }
    } catch (_: Throwable) {
        emptyMap()
    }

    /**
     * Подписчики канала или сообщества (ПЛАН-(ВС) 16, СЦ19, СЦ23): команде — с владельцем, командой и забаненными
     * (`team = true`); подписчику — только номера, если включено «Показывать участников». Нет прав или связи — `null`.
     */
    suspend fun entitySubscribers(kind: EntityKind, id: String): ChannelSubscribers? = try {
        val r = client.get(route.api(path(kind, id) + "/subscribers")) {
            header("Authorization", "Bearer ${token()}")
        }
        if (r.status != HttpStatusCode.OK) null else r.jsonBody()?.let { body ->
            fun ids(key: String) = (body[key] as? kotlinx.serialization.json.JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.content }.orEmpty()
            ChannelSubscribers(
                subscribers = ids("subscribers"),
                ownerId = (body["owner_id"] as? JsonPrimitive)?.content.orEmpty(),
                moderators = ids("moderators"),
                admins = ids("admins"),
                banned = ids("banned"),
                team = body.containsKey("owner_id"),
            )
        }
    } catch (_: Throwable) {
        null
    }

    /** Подписчики канала (ПЛАН-(ВС) 16) — прежнее имя. */
    suspend fun channelSubscribers(channelId: String): ChannelSubscribers? = entitySubscribers(EntityKind.Channel, channelId)

    /** «Исключить» (ПЛАН-(ВС) 16, СЦ23): может подписаться снова; у сообщества — и с его каналов и групп. */
    suspend fun removeSubscriber(kind: EntityKind, id: String, userId: String): Boolean = try {
        client.delete(route.api(path(kind, id) + "/subscribers/" + userId)) {
            header("Authorization", "Bearer ${token()}")
        }.status == HttpStatusCode.NoContent
    } catch (_: Throwable) {
        false
    }

    /** Исключить подписчика канала — прежнее имя. */
    suspend fun removeSubscriber(channelId: String, userId: String): Boolean = removeSubscriber(EntityKind.Channel, channelId, userId)

    /** «Забанить» (`on`) и «Снять бан» (СЦ21, СЦ23): забаненный не подписывается, пока не снимут. */
    suspend fun banSubscriber(kind: EntityKind, id: String, userId: String, on: Boolean): Boolean = try {
        val url = route.api(path(kind, id) + "/subscribers/" + userId + "/ban")
        val r = if (on) client.post(url) { header("Authorization", "Bearer ${token()}") } else client.delete(url) { header("Authorization", "Bearer ${token()}") }
        r.status == HttpStatusCode.NoContent
    } catch (_: Throwable) {
        false
    }

    /** Админы канала (СЦ21) из команды: `GET …/moderators` → `admins`; нет связи — пусто. */
    suspend fun channelAdmins(channelId: String): List<String> = try {
        val r = client.get(route.api(path(EntityKind.Channel, channelId) + "/moderators")) { header("Authorization", "Bearer ${token()}") }
        (r.jsonBody()?.get("admins") as? kotlinx.serialization.json.JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.content }.orEmpty()
    } catch (_: Throwable) {
        emptyList()
    }

    /** «Показывать участников» сущностей вида (СЦ19): номер → включено; без связи — пусто. */
    suspend fun showMembers(kind: EntityKind, ids: List<String>): Map<String, Boolean> = try {
        if (ids.isEmpty()) emptyMap() else {
            val r = client.post(route.api("/api/v1/entities/show-members")) {
                header("Authorization", "Bearer ${token()}")
                contentType(ContentType.Application.Json)
                setBody(buildJsonObject {
                    put("kind", JsonPrimitive(kind.wire))
                    put("ids", kotlinx.serialization.json.JsonArray(ids.take(200).map { JsonPrimitive(it) }))
                }.toString())
            }
            r.jsonBody()?.get("show")?.jsonObjectOrNull()?.mapNotNull { (k, v) -> (v as? JsonPrimitive)?.content?.toBooleanStrictOrNull()?.let { k to it } }?.toMap().orEmpty()
        }
    } catch (_: Throwable) {
        emptyMap()
    }

    /** Сменить «Показывать участников» (СЦ19): владелец и админ. */
    suspend fun setShowMembers(kind: EntityKind, id: String, on: Boolean): Boolean = try {
        client.put(route.api(path(kind, id) + "/show-members")) {
            header("Authorization", "Bearer ${token()}")
            contentType(ContentType.Application.Json)
            setBody(buildJsonObject { put("show", JsonPrimitive(on)) }.toString())
        }.status == HttpStatusCode.OK
    } catch (_: Throwable) {
        false
    }

    /** Медленный режим комментариев канала (СЦ21), секунды; 0 — выключен. Владелец и админ. */
    suspend fun setChannelSlowMode(channelId: String, sec: Int): Boolean = try {
        client.put(route.api(path(EntityKind.Channel, channelId) + "/slow-mode")) {
            header("Authorization", "Bearer ${token()}")
            contentType(ContentType.Application.Json)
            setBody(buildJsonObject { put("sec", JsonPrimitive(sec)) }.toString())
        }.status == HttpStatusCode.OK
    } catch (_: Throwable) {
        false
    }

    /**
     * Ключ ссылки на сущность (ПЛАН-(СЦ) §1.21): имя, если задано, иначе код (выданный раньше или новый). `null` — нет
     * связи: «Поделиться» говорит об этом, прежних ссылок `tima://entity/…` больше нет (2026-12-09).
     */
    suspend fun linkKey(kind: EntityKind, id: String): String? = try {
        val r = client.post(route.api("/api/v1/links")) {
            header("Authorization", "Bearer ${token()}")
            contentType(ContentType.Application.Json)
            setBody(buildJsonObject {
                put("kind", JsonPrimitive(kind.wire))
                put("id", JsonPrimitive(id))
            }.toString())
        }
        if (r.status != HttpStatusCode.OK) null else r.jsonBody()?.let { o ->
            (o["name"] as? JsonPrimitive)?.content?.takeIf { it.isNotBlank() }
                ?: (o["code"] as? JsonPrimitive)?.content?.takeIf { it.isNotBlank() }
        }
    } catch (_: Throwable) {
        null
    }

    /** Сущность по ключу ссылки (код или имя): нашлась, такой нет или нет связи. */
    suspend fun entityByKey(key: String): LinkLookup = try {
        val r = client.get(route.api("/api/v1/links/$key")) { header("Authorization", "Bearer ${token()}") }
        when (r.status) {
            HttpStatusCode.OK -> r.jsonBody()?.let { o ->
                val kind = (o["kind"] as? JsonPrimitive)?.content?.let { EntityKind.fromWire(it) }
                val id = (o["entity_id"] as? JsonPrimitive)?.content
                if (kind != null && !id.isNullOrBlank()) {
                    LinkLookup.Found(
                        kind, id,
                        title = (o["title"] as? JsonPrimitive)?.content.orEmpty(),
                        public = (o["public"] as? JsonPrimitive)?.content == "true",
                        secret = (o["secret"] as? JsonPrimitive)?.content == "true",
                    )
                } else {
                    null
                }
            } ?: LinkLookup.Missing
            HttpStatusCode.NotFound -> LinkLookup.Missing
            else -> LinkLookup.Offline
        }
    } catch (_: Throwable) {
        LinkLookup.Offline
    }

    /**
     * Поиск сущностей (ПЛАН-(СЦ) §1.22): по имени, названию и описанию; закрытые — по точному имени, секретных нет.
     * `null` — нет связи или сервер поиска ещё не знает.
     */
    suspend fun searchEntities(query: String, kind: io.tima.domain.chat.SearchKind): List<io.tima.domain.chat.EntitySearchHit>? = try {
        val r = client.get(route.api("/api/v1/entities/search")) {
            header("Authorization", "Bearer ${token()}")
            url {
                parameters.append("q", query)
                if (kind.wire.isNotEmpty()) parameters.append("kind", kind.wire)
            }
        }
        if (r.status != HttpStatusCode.OK) null else r.jsonBody()?.get("hits")?.jsonArrayOrNull()?.mapNotNull { el ->
            val o = el.jsonObjectOrNull() ?: return@mapNotNull null
            val k = o.str("kind")?.let { EntityKind.fromWire(it) } ?: return@mapNotNull null
            io.tima.domain.chat.EntitySearchHit(
                type = io.tima.domain.chat.EntityType(
                    k,
                    if (o.bool("public") != false) io.tima.domain.chat.EntityReach.Public else io.tima.domain.chat.EntityReach.Personal,
                ),
                id = o.str("id") ?: return@mapNotNull null,
                title = o.str("title").orEmpty(),
                about = o.str("about").orEmpty(),
                name = o.str("name").orEmpty(),
                count = o.long("count")?.toInt() ?: 0,
            )
        } ?: emptyList()
    } catch (_: Throwable) {
        null
    }

    /** Свободно ли имя для ссылки: тот же запрос — 404 значит свободно. */
    override suspend fun free(name: String): Boolean? = when (entityByKey(name)) {
        LinkLookup.Missing -> true
        is LinkLookup.Found -> false
        LinkLookup.Offline -> null
    }

    /** Занять имя за сущностью (владелец, один раз). */
    override suspend fun claim(kind: EntityKind, id: String, name: String): Boolean = try {
        client.put(route.api("/api/v1/links/name")) {
            header("Authorization", "Bearer ${token()}")
            contentType(ContentType.Application.Json)
            setBody(buildJsonObject {
                put("kind", JsonPrimitive(kind.wire))
                put("id", JsonPrimitive(id))
                put("name", JsonPrimitive(name))
            }.toString())
        }.status == HttpStatusCode.OK
    } catch (_: Throwable) {
        false
    }

    /** Описания сущностей вида (ПЛАН-(ВС) 10–11): номер → описание; у кого описания нет и без связи — пусто. */
    suspend fun abouts(kind: EntityKind, ids: List<String>): Map<String, String> = aboutField(kind, ids, "about")

    /**
     * Названия несекретных сущностей (2026-11-25): «Описание», открытое ссылкой, — с названием в шапке. Сервер без
     * поля `titles` отвечает пустым — название остаётся пустым, как было.
     */
    suspend fun titles(kind: EntityKind, ids: List<String>): Map<String, String> = aboutField(kind, ids, "titles")

    /** Сущность для её страницы: описание и «личная» — у той, где меня нет, вид со своих списков не узнать. */
    suspend fun facts(kind: EntityKind, id: String): EntityFacts? = try {
        aboutBody(kind, listOf(id))?.let { body ->
            EntityFacts(
                about = (body["about"]?.jsonObjectOrNull()?.get(id) as? JsonPrimitive)?.content,
                personal = (body["personal"] as? kotlinx.serialization.json.JsonArray)?.any { (it as? JsonPrimitive)?.content == id } == true,
            )
        }
    } catch (_: Throwable) {
        null
    }

    private suspend fun aboutBody(kind: EntityKind, ids: List<String>): JsonObject? =
        client.post(route.api("/api/v1/entities/about")) {
            header("Authorization", "Bearer ${token()}")
            contentType(ContentType.Application.Json)
            setBody(buildJsonObject {
                put("kind", JsonPrimitive(kind.wire))
                put("ids", kotlinx.serialization.json.JsonArray(ids.take(500).map { JsonPrimitive(it) }))
            }.toString())
        }.takeIf { it.status == HttpStatusCode.OK }?.jsonBody()

    private suspend fun aboutField(kind: EntityKind, ids: List<String>, field: String): Map<String, String> = try {
        if (ids.isEmpty()) emptyMap() else {
            aboutBody(kind, ids)?.get(field)?.jsonObjectOrNull()?.mapNotNull { (k, v) -> (v as? JsonPrimitive)?.content?.let { k to it } }?.toMap().orEmpty()
        }
    } catch (_: Throwable) {
        emptyMap()
    }

    /** Название и описание (ПЛАН-(ВС) 10): `null` — поле не меняется; пустое описание — описания нет. */
    suspend fun setAbout(kind: EntityKind, id: String, title: String?, about: String?): Boolean = try {
        client.put(route.api(path(kind, id) + "/about")) {
            header("Authorization", "Bearer ${token()}")
            contentType(ContentType.Application.Json)
            setBody(buildJsonObject {
                title?.let { put("title", JsonPrimitive(it)) }
                about?.let { put("about", JsonPrimitive(it)) }
            }.toString())
        }.status == HttpStatusCode.OK
    } catch (_: Throwable) {
        false
    }

    /** Переименовать группу (ПЛАН-(СЦ) СЦ5, «Основное»): тем же PATCH, что прочие настройки. */
    suspend fun rename(groupId: String, title: String): Boolean = try {
        client.patch(route.api(path(EntityKind.Group, groupId))) {
            header("Authorization", "Bearer ${token()}")
            contentType(ContentType.Application.Json)
            setBody(buildJsonObject { put("title", JsonPrimitive(title)) }.toString())
        }.status == HttpStatusCode.OK
    } catch (_: Throwable) {
        false
    }

    private fun inviteOf(o: JsonObject): EntityInvite? {
        val id = o.str("invite_id") ?: return null
        val kind = EntityKind.fromWire(o.str("entity_kind").orEmpty()) ?: return null
        return EntityInvite(
            inviteId = id,
            kind = kind,
            entityId = o.str("entity_id").orEmpty(),
            inviterId = o.str("inviter_id").orEmpty(),
            title = o.str("title").orEmpty(),
            secret = o.bool("hidden") ?: false,
            personal = o.bool("personal") ?: false,
            expiresAt = o.str("expires_at").orEmpty(),
        )
    }
}

private val b64 = kotlin.io.encoding.Base64.UrlSafe.withPadding(kotlin.io.encoding.Base64.PaddingOption.ABSENT_OPTIONAL)

/** Запись канала из ответа сервера или из сохранённого на устройстве (СЦ22) — один разбор. */
fun channelPostOf(o: JsonObject): io.tima.domain.chat.ChannelFeedPost? = io.tima.domain.chat.ChannelFeedPost(
    postId = o.long("post_id") ?: return null,
    authorId = o.str("author_id").orEmpty(),
    text = o.str("text").orEmpty(),
    atMs = o.long("created_at_unix_ms") ?: 0L,
    comments = o.int("comments") ?: 0,
    commentsClosed = o.bool("comments_closed") ?: false,
    raw = o.toString(),
    bodyB64 = o.str("body").orEmpty(),
    nodes = (o["nodes"] as? kotlinx.serialization.json.JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.content }.orEmpty(),
    markup = o["markup"]?.let { m -> (m as? JsonPrimitive)?.content ?: m.toString() }.orEmpty(),
    level = o.int("level") ?: 0,
    reactions = emotionCountsOf(o),
    myEmotion = o.str("my_emotion")?.takeIf { it.isNotEmpty() },
    myVote = o.int("my_vote") ?: 0,
    system = o.str("system").orEmpty(),
)

/** Эмоции сообщения из ответа сервера (ПЛАН-(СЦ) §1.18): `reactions: [{emotion, count}]`; неизвестные ключи — мимо. */
fun emotionCountsOf(o: JsonObject): List<io.tima.domain.chat.EmotionCount> =
    (o["reactions"] as? kotlinx.serialization.json.JsonArray)?.mapNotNull { e ->
        val r = e as? JsonObject ?: return@mapNotNull null
        val key = r.str("emotion") ?: return@mapNotNull null
        if (io.tima.domain.chat.Emotion.of(key) == null) return@mapNotNull null
        io.tima.domain.chat.EmotionCount(key, r.int("count") ?: 0)
    }.orEmpty()

/** Сохранённая запись канала (JSON) — обратно в запись. */
fun channelPostOf(raw: String): io.tima.domain.chat.ChannelFeedPost? = runCatching {
    (kotlinx.serialization.json.Json.parseToJsonElement(raw) as? JsonObject)?.let(::channelPostOf)
}.getOrNull()

/**
 * Подписчики канала или сообщества (ПЛАН-(ВС) 16, СЦ19, СЦ23): кто подписан; команде — ещё владелец, команда (у канала
 * `moderators` — все с ролью), админы и забаненные. `team = false` — ответ подписчику: только номера.
 */
data class ChannelSubscribers(
    val subscribers: List<String>,
    val ownerId: String,
    val moderators: List<String>,
    val admins: List<String> = emptyList(),
    val banned: List<String> = emptyList(),
    val team: Boolean = true,
)

/** [about] — описание, `null` — нет; [personal] — личная группа или закрытый канал. */
data class EntityFacts(val about: String?, val personal: Boolean)

/** Что за ключом ссылки (ПЛАН-(СЦ) §1.21): сущность, «такой нет» или нет связи — окно ошибки различает два последних. */
sealed interface LinkLookup {
    /** [title], [public], [secret] — для кнопки ссылки «вид + название»; у секретной названия нет. */
    data class Found(
        val kind: EntityKind,
        val id: String,
        val title: String = "",
        val public: Boolean = true,
        val secret: Boolean = false,
    ) : LinkLookup
    data object Missing : LinkLookup
    data object Offline : LinkLookup
}
