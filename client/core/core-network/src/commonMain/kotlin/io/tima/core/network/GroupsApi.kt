package io.tima.core.network

import io.ktor.client.HttpClient
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.intOrNull
import io.ktor.client.request.header
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType

/**
 * Группы: создать, перечислить, участники.
 *
 * **Название группы сервер видит открытым** — так устроена его схема (`group_service.go`:
 * `title` до 200 байт, столбец обычный). Для публичной группы это неизбежно: её ищут по
 * названию. Для частной — расхождение с правилом «имя переписки это содержимое», по
 * которому имя личной переписки лежит у нас под шифром покоя и на сервер не уходит вовсе.
 * Решать это правкой клиента нельзя (сервер требует `title`), поэтому расхождение
 * **записано вопросом заказчику**, а клиент пока работает по контракту сервера.
 *
 * Ключей группы здесь нет: они отдельная ручка и отдельная забота (`GroupKeysApi`).
 */
class GroupsApi(
    private val route: ServerRoute,
    private val client: HttpClient,
    private val token: () -> String,
) {

    /**
     * `POST /api/v1/groups` — создать группу.
     *
     * @param kind `private` или `public`. Умолчание сервера — `private`, и мы его повторяем
     *   явно: вид группы решает, кто её видит, и полагаться на чужое умолчание в таком
     *   вопросе нельзя.
     */
    suspend fun create(
        title: String,
        kind: String = "private",
        description: String = "",
        /** Временная группа звонка (ПЛАН-(ГЗ)-ГРУППОВЫХ-ЗВОНКОВ ГЗ1): живёт срок от последнего звонка. */
        callTemp: Boolean = false,
    ): GroupCreateResult {
        val response = try {
            client.post(route.api("/api/v1/groups")) {
                header("Authorization", "Bearer ${token()}")
                contentType(ContentType.Application.Json)
                val temp = if (callTemp) ""","call_temp":true""" else ""
                setBody(
                    if (description.isEmpty()) {
                        """{"kind":"$kind","title":${quote(title)}$temp}"""
                    } else {
                        """{"kind":"$kind","title":${quote(title)},"description":${quote(description)}$temp}"""
                    },
                )
            }
        } catch (e: Throwable) {
            return GroupCreateResult.NoConnection(classifyFailure(e))
        }
        val body = response.jsonBody()
        if (response.status != HttpStatusCode.Created) {
            return GroupCreateResult.Refused(response.status.value, body.codeOf())
        }
        return body?.str("group_id")?.let { GroupCreateResult.Created(it) }
            ?: GroupCreateResult.Refused(response.status.value, "201 без group_id")
    }

    /** `GET /api/v1/groups` — мои группы: те, где у меня действующее членство. */
    suspend fun mine(): GroupsResult {
        val response = try {
            client.get(route.api("/api/v1/groups")) {
                header("Authorization", "Bearer ${token()}")
            }
        } catch (e: Throwable) {
            return GroupsResult.NoConnection(classifyFailure(e))
        }
        val body = response.jsonBody()
        if (response.status != HttpStatusCode.OK) {
            return GroupsResult.Refused(response.status.value, body.codeOf())
        }
        val groups = body?.get("groups")?.jsonArrayOrNull()?.mapNotNull { element ->
            val objectValue = element.jsonObjectOrNull() ?: return@mapNotNull null
            val id = objectValue.str("group_id") ?: return@mapNotNull null
            RemoteGroup(
                groupId = id,
                title = objectValue.str("title").orEmpty(),
                kind = objectValue.str("kind").orEmpty(),
                ownerId = objectValue.str("owner_id").orEmpty(),
                myRole = objectValue.str("my_role").orEmpty(),
                callTtlUntil = objectValue.str("call_ttl_until").orEmpty(),
                communityId = objectValue.str("community_id").orEmpty(),
                hidden = objectValue.bool("hidden") ?: false,
                deleteAt = objectValue.str("delete_at").orEmpty(),
            )
        }
        return groups?.let { GroupsResult.Groups(it) }
            ?: GroupsResult.Refused(response.status.value, "ответ без groups")
    }

    /** `GET /api/v1/groups/cards` — карточки, которые мне открыли (вкладка «Друзья»). */
    suspend fun cards(): CardsResult {
        val response = try {
            client.get(route.api("/api/v1/groups/cards")) {
                header("Authorization", "Bearer ${token()}")
            }
        } catch (e: Throwable) {
            return CardsResult.NoConnection(classifyFailure(e))
        }
        val body = response.jsonBody()
        if (response.status != HttpStatusCode.OK) {
            return CardsResult.Refused(response.status.value, body.codeOf())
        }
        val cards = body?.get("cards")?.jsonArrayOrNull()?.mapNotNull { element ->
            val objectValue = element.jsonObjectOrNull() ?: return@mapNotNull null
            val id = objectValue.str("group_id") ?: return@mapNotNull null
            RemoteCard(
                groupId = id,
                title = objectValue.str("title").orEmpty(),
                description = objectValue.str("description").orEmpty(),
                kind = objectValue.str("kind").orEmpty(),
            )
        }
        return cards?.let { CardsResult.Cards(it) }
            ?: CardsResult.Refused(response.status.value, "ответ без cards")
    }

    /**
     * `POST /api/v1/groups/{id}/join-requests` — попроситься в группу. [announce] — «Рассказать на Стене» (ПЛАН-(ОЛ)
     * ОЛ15): сервер помнит его с просьбой и пишет событие, когда её примут. Без умолчания: человек, который
     * выключателя не видел, на Стене не рассказывает.
     */
    suspend fun askToJoin(groupId: String, announce: Boolean): AskResult {
        val response = try {
            client.post(route.api("/api/v1/groups/$groupId/join-requests")) {
                header("Authorization", "Bearer ${token()}")
                contentType(ContentType.Application.Json)
                setBody(if (announce) "{\"announce\":true}" else "{}")
            }
        } catch (e: Throwable) {
            return AskResult.NoConnection(classifyFailure(e))
        }
        val body = response.jsonBody()
        if (response.status != HttpStatusCode.Created) {
            return AskResult.Refused(response.status.value, body.codeOf())
        }
        return AskResult.Asked(body?.str("state").orEmpty())
    }

    /**
     * Кто просит вступить — `GET /groups/{id}/join-requests` (ADR-0018 п. 7): идентификаторы, последний попросивший
     * первым. Очередь сервер отдаёт владельцу и админу; остальным и при сбое сети — `null`.
     */
    suspend fun joinRequests(groupId: String): List<String>? {
        val response = try {
            client.get(route.api("/api/v1/groups/$groupId/join-requests")) {
                header("Authorization", "Bearer ${token()}")
            }
        } catch (e: Throwable) {
            return null
        }
        if (response.status != HttpStatusCode.OK) return null
        return response.jsonBody()?.get("requests")?.jsonArrayOrNull()?.mapNotNull { it.jsonObjectOrNull()?.str("user_id") }
    }

    /**
     * Моя просьба вступить — тем же путём: `true` — ждёт ответа, `false` — её нет или на неё ответили, `null` — не
     * узнали (сети нет, отказ).
     */
    suspend fun myRequestWaits(groupId: String): Boolean? {
        val response = try {
            client.get(route.api("/api/v1/groups/$groupId/join-requests")) {
                header("Authorization", "Bearer ${token()}")
            }
        } catch (e: Throwable) {
            return null
        }
        if (response.status != HttpStatusCode.OK) return null
        return response.jsonBody()?.str("my_state")?.let { it == "pending" }
    }

    /**
     * Ответить на просьбу вступить — `PATCH /groups/{id}/join-requests/{кто}`. Принятого сервер добавляет сам, тем же
     * путём, что «Позвать». `null` — ответ принят; иначе код отказа сервера, `no_connection` — сети нет.
     */
    suspend fun answerJoinRequest(groupId: String, userId: String, accept: Boolean): String? = try {
        val response = client.patch(route.api("/api/v1/groups/$groupId/join-requests/$userId")) {
            header("Authorization", "Bearer ${token()}")
            contentType(ContentType.Application.Json)
            setBody("{\"accept\":$accept}")
        }
        if (response.status.value in 200..299) null else response.jsonBody().codeOf()
    } catch (e: Throwable) {
        "no_connection"
    }

    /**
     * Заявки новых личностей на место прежних — `GET /groups/{id}/identity-claims` (ДУ6, Р9).
     * Видят владелец, админ и модератор; остальным — `null`, как и при сбое сети.
     */
    suspend fun identityClaims(groupId: String): List<IdentityClaim>? {
        val response = try {
            client.get(route.api("/api/v1/groups/$groupId/identity-claims")) {
                header("Authorization", "Bearer ${token()}")
            }
        } catch (e: Throwable) {
            return null
        }
        if (response.status != HttpStatusCode.OK) return null
        val body = response.jsonBody()
        return body?.get("claims")?.jsonArrayOrNull()?.mapNotNull { element ->
            val o = element.jsonObjectOrNull() ?: return@mapNotNull null
            IdentityClaim(o.str("user_id") ?: return@mapNotNull null, o.str("from_user_id").orEmpty(), o.str("role").orEmpty())
        }.orEmpty()
    }

    /** Подтвердить новую личность: она становится участником, прежняя выходит (Р14). */
    suspend fun confirmIdentityClaim(groupId: String, userId: String): Boolean = try {
        client.post(route.api("/api/v1/groups/$groupId/identity-claims/$userId/confirm")) {
            header("Authorization", "Bearer ${token()}")
        }.status.value in 200..299
    } catch (e: Throwable) {
        false
    }

    /** `GET /api/v1/groups/{id}/members` — участники и роли. */
    suspend fun members(groupId: String): MembersResult {
        val response = try {
            client.get(route.api("/api/v1/groups/$groupId/members")) {
                header("Authorization", "Bearer ${token()}")
            }
        } catch (e: Throwable) {
            return MembersResult.NoConnection(classifyFailure(e))
        }
        val body = response.jsonBody()
        if (response.status != HttpStatusCode.OK) {
            return MembersResult.Refused(response.status.value, body.codeOf())
        }
        val members = body?.get("members")?.jsonArrayOrNull()?.mapNotNull { element ->
            val objectValue = element.jsonObjectOrNull() ?: return@mapNotNull null
            val id = objectValue.str("user_id") ?: return@mapNotNull null
            RemoteMember(
                userId = id,
                role = objectValue.str("role").orEmpty(),
                joinedAt = objectValue.str("joined_at"),
                bannedUntil = objectValue.str("banned_until"),
                hue = objectValue["hue"]?.jsonPrimitive?.intOrNull,
            )
        }
        return members?.let { MembersResult.Members(it) }
            ?: MembersResult.Refused(response.status.value, "ответ без members")
    }

    /**
     * `POST /api/v1/groups/{id}/members` — добавить участника.
     *
     * Роль строго ниже своей — это правило сервера, и отдельный исход [MemberResult.Forbidden]
     * нужен, чтобы человеку сказать про права, а не про сеть.
     */
    suspend fun addMember(groupId: String, userId: String, role: String = "member"): MemberResult {
        val response = try {
            client.post(route.api("/api/v1/groups/$groupId/members")) {
                header("Authorization", "Bearer ${token()}")
                contentType(ContentType.Application.Json)
                setBody("""{"user_id":"$userId","role":"$role"}""")
            }
        } catch (e: Throwable) {
            return MemberResult.NoConnection(classifyFailure(e))
        }
        return outcome(response)
    }

    /** `DELETE /api/v1/groups/{id}/members/{userId}` — убрать участника или выйти самому. */
    /**
     * Мой цвет полосы в группе: `PUT …/members/me/color {hue}`, `null` — `DELETE`, сбросить.
     * Занят другим (пока участников не больше 80 % оттенков) — `Refused(409, "hue_taken")`.
     */
    suspend fun setMyHue(groupId: String, hue: Int?): MemberResult {
        val response = try {
            if (hue == null) {
                client.delete(route.api("/api/v1/groups/$groupId/members/me/color")) {
                    header("Authorization", "Bearer ${token()}")
                }
            } else {
                client.put(route.api("/api/v1/groups/$groupId/members/me/color")) {
                    header("Authorization", "Bearer ${token()}")
                    contentType(ContentType.Application.Json)
                    setBody("{\"hue\":$hue}")
                }
            }
        } catch (e: Throwable) {
            return MemberResult.NoConnection(classifyFailure(e))
        }
        return outcome(response)
    }

    suspend fun removeMember(groupId: String, userId: String): MemberResult {
        val response = try {
            client.delete(route.api("/api/v1/groups/$groupId/members/$userId")) {
                header("Authorization", "Bearer ${token()}")
            }
        } catch (e: Throwable) {
            return MemberResult.NoConnection(classifyFailure(e))
        }
        return outcome(response)
    }

    private suspend fun outcome(response: io.ktor.client.statement.HttpResponse): MemberResult {
        val body = response.jsonBody()
        val code = body.codeOf()
        return when {
            response.status.value in 200..299 -> MemberResult.Done
            code == "user_not_found" -> MemberResult.NoSuchUser
            code == "forbidden" -> MemberResult.Forbidden
            else -> MemberResult.Refused(response.status.value, code)
        }
    }

    /**
     * Название в JSON — со сбежавшими кавычками и переводами строк.
     *
     * Тело собирается строкой (как во всех ручках этого модуля), и название — единственное
     * место, куда попадает текст **от человека**. Без экранирования кавычка в названии
     * ломала бы JSON, и выглядело бы это как отказ сервера на пустом месте.
     */
    private fun quote(text: String): String {
        val sb = StringBuilder("\"")
        for (glyph in text) {
            when (glyph) {
                '"' -> sb.append("\\\"")
                '\\' -> sb.append("\\\\")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                else -> if (glyph < ' ') sb.append("\\u").append(glyph.code.toString(16).padStart(4, '0'))
                else sb.append(glyph)
            }
        }
        return sb.append('"').toString()
    }
}

/** Группа, как её видит сервер. */
class RemoteGroup(
    val groupId: String,
    val title: String,
    val kind: String,
    val ownerId: String,
    /** Моя роль: `owner`, `admin`, `moderator`, `member`. От неё зависит, что мне можно. */
    val myRole: String,
    /** Временная группа звонка — когда удалится (RFC 3339); пусто — группа обычная. */
    val callTtlUntil: String = "",
    /** Сообщество, в которое группа внесена; пусто — отдельная. */
    val communityId: String = "",
    /** Секретная (ПЛАН-(СЦ) СЦ2). */
    val hidden: Boolean = false,
    /** Срок удаления (СЦ14), ISO; пусто — не назначено. */
    val deleteAt: String = "",
)

/** Участник группы. */
class RemoteMember(
    val userId: String,
    val role: String,
    val joinedAt: String?,
    /** Забанен до этого времени. `null` — не забанен. */
    val bannedUntil: String?,
    /** Номер оттенка полосы 0…99 в этой группе; `null` — не выбирал (сервер 0053). */
    val hue: Int? = null,
)

sealed interface GroupCreateResult {
    data class Created(val groupId: String) : GroupCreateResult
    data class Refused(val status: Int, val code: String) : GroupCreateResult
    data class NoConnection(val link: LinkState) : GroupCreateResult
}

sealed interface GroupsResult {
    data class Groups(val groups: List<RemoteGroup>) : GroupsResult
    data class Refused(val status: Int, val code: String) : GroupsResult
    data class NoConnection(val link: LinkState) : GroupsResult
}

/** Карточка чужой группы, как её отдаёт сервер. */
class RemoteCard(
    val groupId: String,
    val title: String,
    val description: String,
    val kind: String,
)

sealed interface CardsResult {
    data class Cards(val cards: List<RemoteCard>) : CardsResult
    data class Refused(val status: Int, val code: String) : CardsResult
    data class NoConnection(val link: LinkState) : CardsResult
}

sealed interface AskResult {
    data class Asked(val state: String) : AskResult
    data class Refused(val status: Int, val code: String) : AskResult
    data class NoConnection(val link: LinkState) : AskResult
}

sealed interface MembersResult {
    data class Members(val members: List<RemoteMember>) : MembersResult
    data class Refused(val status: Int, val code: String) : MembersResult
    data class NoConnection(val link: LinkState) : MembersResult
}

/** Исход правки состава. */
sealed interface MemberResult {
    data object Done : MemberResult

    /** Такого пользователя нет: приглашать некого. */
    data object NoSuchUser : MemberResult

    /** Прав не хватает: добавляют owner и admin, роль — строго ниже своей. */
    data object Forbidden : MemberResult
    data class Refused(val status: Int, val code: String) : MemberResult
    data class NoConnection(val link: LinkState) : MemberResult
}

/** Заявка новой личности на место прежней в группе (ДУ6). */
class IdentityClaim(val userId: String, val fromUserId: String, val role: String)
