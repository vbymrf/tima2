package io.tima.domain.chat

/**
 * «Секретная» у сущности (doc_mig/ПЛАН-(СЦ)-СОЦИУМА.md, СЦ2): поставить или снять. Отдельным портом, а не полем
 * создания: признак меняется и после — владельцем и админом, — а мастер ставит его сразу после рождения.
 */
fun interface EntitySecrecy {
    /** `true` — сервер принял. */
    suspend fun set(kind: EntityKind, id: String, secret: Boolean): Boolean
}

/** Приглашение в группу, канал, сообщество (СЦ2). */
data class EntityInvite(
    val inviteId: String,
    val kind: EntityKind,
    val entityId: String,
    val inviterId: String,
    val title: String,
    val secret: Boolean,
    /** Личная группа: вход со сменой ключа, как при приёме заявки (Г3). */
    val personal: Boolean,
    val expiresAt: String,
)

/** Что вышло из приглашения или ответа на него. */
sealed interface InviteStep {
    data class Sent(val invite: EntityInvite) : InviteStep
    data object Answered : InviteStep

    /** Человек уже внутри. */
    data object Already : InviteStep

    /** Нет права приглашать. */
    data object Forbidden : InviteStep

    /** Приглашения или сущности нет, срок прошёл, на него уже ответили. */
    data object Gone : InviteStep
    data object Offline : InviteStep
    data class Refused(val reason: String) : InviteStep
}

/**
 * Приглашения (СЦ2). Сервер держит состояние и по нему пускает; карточку человеку шлёт клиент пригласившего —
 * сообщением-ссылкой [inviteLink] в их личной переписке.
 */
interface EntityInvites {
    suspend fun invite(kind: EntityKind, entityId: String, userId: String): InviteStep
    suspend fun mine(): List<EntityInvite>?
    suspend fun answer(inviteId: String, accept: Boolean): InviteStep

    companion object {
        /**
         * Ссылка карточки приглашения: нажатие открывает «Принять / Отказаться». С 297 — на домене ссылок,
         * `https://tim-a.ru/i/<номер>` (заказчик 2026-12-09: «переводить»): нажимается и вне TIMA.
         */
        fun inviteLink(inviteId: String): String = "$WEB_INVITE$inviteId"

        /**
         * Номер приглашения из ссылки карточки: `https://tim-a.ru/i/<номер>` (и `http`, и `www.`), `tima://i/<номер>` —
         * кнопка страницы сайта, прежняя `tima://invite/<номер>`. Не наша — `null`.
         */
        fun inviteIdOf(url: String): String? {
            val u = url.trim()
            val rest = INVITE_PREFIXES.firstOrNull { u.startsWith(it, ignoreCase = true) }?.let { u.substring(it.length) } ?: return null
            val id = rest.substringBefore('?').substringBefore('#').trimEnd('/')
            return id.takeIf { it.isNotBlank() && it.all { c -> c in '0'..'9' || c in 'A'..'Z' || c in 'a'..'z' || c == '-' } }
        }

        /** Своя ссылка: открывается внутри TIMA, без окна перехода. */
        fun isOwn(url: String): Boolean = url.startsWith("tima://") || linkCodeOf(url) != null || inviteIdOf(url) != null

        /** Прежняя ссылка на сущность (§1.6, 2): нажатие открывает её страницу; с 296 — запасная, когда кода нет. */
        fun entityLink(kind: EntityKind, id: String): String = "$ENTITY_SCHEME${kind.wire}/$id"

        /** Вид и номер сущности из ссылки; не наша — `null`. */
        fun entityOf(url: String): Pair<EntityKind, String>? {
            if (!url.startsWith(ENTITY_SCHEME)) return null
            val parts = url.removePrefix(ENTITY_SCHEME).split('/')
            if (parts.size != 2 || parts[1].isBlank()) return null
            return EntityKind.fromWire(parts[0])?.let { it to parts[1] }
        }

        /**
         * Веб-ссылка на сущность (ПЛАН-(СЦ) §1.21; заказчик 2026-12-09: «5.1 а, 5.2 а»): постоянный домен ссылок и
         * короткий постоянный код — адреса сервера в ней нет, и переезд сервера её не ломает. Нажимается в любом
         * мессенджере; у кого ТИМА стоит — открывается в ней, у кого нет — страница на сайте.
         */
        fun webLink(code: String): String = "$WEB_LINK$code"

        /**
         * Код из ссылки на сущность: `https://tim-a.ru/e/<код>` (и `http`, и `www.`), `tima://e/<код>` — кнопка
         * «Открыть в ТИМЕ» на странице сайта. Код — 8 знаков латиницы и цифр; иное — `null`.
         */
        fun linkCodeOf(url: String): String? {
            val rest = url.trim().let { u ->
                LINK_PREFIXES.firstOrNull { u.startsWith(it, ignoreCase = true) }?.let { u.substring(it.length) }
            } ?: return null
            val code = rest.substringBefore('?').substringBefore('#').trimEnd('/')
            return code.takeIf { it.length == LINK_CODE_LENGTH && it.all { c -> c in '0'..'9' || c in 'A'..'Z' || c in 'a'..'z' } }
        }

        const val INVITE_SCHEME: String = "tima://invite/"
        const val ENTITY_SCHEME: String = "tima://entity/"

        /** Домен ссылок — постоянный, отдельно от адреса сервера (заказчик 2026-12-09: «tim-a.ru — это верный адрес»). */
        const val LINK_HOST: String = "tim-a.ru"
        const val WEB_LINK: String = "https://$LINK_HOST/e/"
        const val WEB_INVITE: String = "https://$LINK_HOST/i/"
        const val LINK_CODE_LENGTH: Int = 8
        private val LINK_PREFIXES = listOf(
            WEB_LINK, "http://$LINK_HOST/e/", "https://www.$LINK_HOST/e/", "http://www.$LINK_HOST/e/", "tima://e/",
        )
        private val INVITE_PREFIXES = listOf(
            WEB_INVITE, "http://$LINK_HOST/i/", "https://www.$LINK_HOST/i/", "http://www.$LINK_HOST/i/", "tima://i/", INVITE_SCHEME,
        )
    }
}
