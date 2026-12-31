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

/** Имя сущности для ссылки (ПЛАН-(СЦ) §1.21, 2026-12-09): задаётся владельцем один раз, при создании. */
interface EntityNames {
    /** Свободно ли имя: `true` — да, `false` — занято, `null` — не узнали (нет связи). */
    suspend fun free(name: String): Boolean?

    /** Занять имя за сущностью; `true` — занято за ней. */
    suspend fun claim(kind: EntityKind, id: String, name: String): Boolean
}

/**
 * Приглашения (СЦ2). Сервер держит состояние и по нему пускает; карточку человеку шлёт клиент пригласившего —
 * сообщением-ссылкой [inviteLink] в их личной переписке.
 */
interface EntityInvites {
    suspend fun invite(kind: EntityKind, entityId: String, userId: String): InviteStep
    suspend fun mine(): List<EntityInvite>?
    /** [announce] — «Рассказать на Стене» при принятии приглашения в группу (ПЛАН-(ОЛ) ОЛ15); у канала и сообщества не читается. */
    suspend fun answer(inviteId: String, accept: Boolean, announce: Boolean = true): InviteStep

    companion object {
        /**
         * Ссылка карточки приглашения: нажатие открывает «Принять / Отказаться». С 297 — на домене ссылок,
         * `https://tim-a.ru/i/<номер>` (заказчик 2026-12-09: «переводить»): нажимается и вне TIMA.
         */
        fun inviteLink(inviteId: String): String = "$WEB_INVITE$inviteId"

        /**
         * Номер приглашения из ссылки карточки: `…/i/<номер>` на любом адресе TIMA ([LINK_HOSTS]), `tima://i/<номер>` —
         * кнопка страницы сайта. Прежние `tima://invite/…` не поддерживаются (заказчик 2026-12-09: «старые ссылки лучше не
         * поддерживать»). Не наша — `null`.
         */
        fun inviteIdOf(url: String): String? {
            val u = url.trim()
            val rest = INVITE_PREFIXES.firstOrNull { u.startsWith(it, ignoreCase = true) }?.let { u.substring(it.length) } ?: return null
            val id = rest.substringBefore('?').substringBefore('#').trimEnd('/')
            return id.takeIf { it.isNotBlank() && it.all { c -> c in '0'..'9' || c in 'A'..'Z' || c in 'a'..'z' || c == '-' } }
        }

        /** Своя ссылка: открывается внутри TIMA, без окна перехода. */
        fun isOwn(url: String): Boolean = url.startsWith("tima://") || linkKeyOf(url) != null || inviteIdOf(url) != null

        /**
         * Веб-ссылка на сущность (ПЛАН-(СЦ) §1.21; заказчик 2026-12-09: «5.1 а, 5.2 а»): постоянный домен ссылок и
         * короткий постоянный код — адреса сервера в ней нет, и переезд сервера её не ломает. Нажимается в любом
         * мессенджере; у кого ТИМА стоит — открывается в ней, у кого нет — страница на сайте.
         */
        fun webLink(code: String): String = "$WEB_LINK$code"

        /**
         * Что стоит в ссылке на сущность после `/e/`: адрес TIMA ([LINK_HOSTS], `http` и `https`) или `tima://e/` —
         * кнопка «Открыть в TIMA» страницы сайта. Своя ссылка — значит открывается в приложении, а не в браузере
         * (заказчик 2026-12-09: «если сайт TIMA и есть префикс — выдаём сущность, если нет такой — сообщение ошибку»):
         * отдаётся что угодно непустое, годится ли оно — [validLinkKey]. Не наша ссылка или пусто — `null`.
         */
        fun linkKeyOf(url: String): String? {
            val rest = url.trim().let { u ->
                LINK_PREFIXES.firstOrNull { u.startsWith(it, ignoreCase = true) }?.let { u.substring(it.length) }
            } ?: return null
            return rest.substringBefore('?').substringBefore('#').trimEnd('/').takeIf { it.isNotEmpty() }
        }

        /** Годится ли ключ ссылки: код (8 знаков латиницы и цифр) или имя сущности ([validName]). */
        fun validLinkKey(key: String): Boolean =
            (key.length == LINK_CODE_LENGTH && key.all { c -> c in '0'..'9' || c in 'A'..'Z' || c in 'a'..'z' }) || validName(key)

        /**
         * Имя сущности для ссылки (заказчик 2026-12-09: «имя от 15 символов как ник»): как ник человека — латиница,
         * цифры, подчёркивание; короче 15 — в резерве; не длиннее 32. Занятость — без учёта регистра, решает сервер.
         */
        fun validName(name: String): Boolean =
            name.length in NAME_MIN..NAME_MAX && name.all { c -> c in '0'..'9' || c in 'A'..'Z' || c in 'a'..'z' || c == '_' }

        /**
         * Адрес ссылок по умолчанию — им «Поделиться» и карточка приглашения строят ссылку (заказчик 2026-12-09: «по
         * умолчанию используем тот, что указан — щас tim-a.ru»).
         */
        const val LINK_HOST: String = "tim-a.ru"

        /**
         * Сайты TIMA: ссылка `…/e/…` или `…/i/…` на любом из них — своя, открывается в приложении (заказчик 2026-12-09:
         * «у нас есть три сайта уже timadd.ru, tim-a.ru, пацак.рф — приложение само должно определить как внутренние
         * ссылки… на приложении хранятся адреса своих сайтов»). Кириллический адрес — и буквами, и в записи для сети
         * (punycode). Снаружи, из других приложений, ссылку отдаёт системный фильтр `AndroidManifest.xml` — там те же
         * адреса; новый сайт дописывается в оба места.
         */
        val SITES: List<String> = listOf(LINK_HOST, "timadd.ru", "пацак.рф", "xn--80aa4ar0b.xn--p1ai")
        val LINK_HOSTS: List<String> = SITES.flatMap { listOf(it, "www.$it") }
        const val NAME_MIN: Int = 15
        const val NAME_MAX: Int = 32
        const val WEB_LINK: String = "https://$LINK_HOST/e/"
        const val WEB_INVITE: String = "https://$LINK_HOST/i/"
        const val LINK_CODE_LENGTH: Int = 8
        private val LINK_PREFIXES = LINK_HOSTS.flatMap { h -> listOf("https://$h/e/", "http://$h/e/") } + "tima://e/"
        private val INVITE_PREFIXES = LINK_HOSTS.flatMap { h -> listOf("https://$h/i/", "http://$h/i/") } + "tima://i/"
    }
}
