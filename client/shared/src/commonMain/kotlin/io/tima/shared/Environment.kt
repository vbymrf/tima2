package io.tima.shared

import kotlinx.coroutines.flow.first
import io.tima.core.diag.Journal
import io.tima.core.diag.LogCode
import io.tima.core.network.CallHistoryOverHttp
import io.tima.core.network.CallsOverHttp
import io.tima.core.database.SqlCallLog
import io.tima.core.database.SqlChatJournal
import io.tima.core.database.SqlChatFeed
import io.tima.core.database.SqlChatFacts
import io.tima.core.database.SqlBook
import io.tima.core.database.SqlCommunitySections
import io.tima.core.database.SqlContacts
import io.tima.core.database.SqlSettings
import io.tima.domain.chat.CallLog
import io.tima.domain.chat.ChatFacts
import io.tima.domain.chat.Book
import io.tima.domain.chat.ContactDiscovery
import io.tima.domain.chat.EditMessage
import io.tima.domain.chat.Friends
import io.tima.domain.account.Profile
import io.tima.domain.chat.ObserveBook
import io.tima.domain.chat.ObserveContacts
import io.tima.domain.chat.Settings
import io.tima.core.database.SqlChatsFeed
import io.tima.core.database.SqlInboxStore
import io.tima.core.database.SqlGroupKeys
import io.tima.core.database.SqlOutboxStore
import io.tima.core.database.SqlReadMarks
import io.tima.core.database.TimaDatabase
import io.tima.core.encryption.AccountSigningKey
import io.tima.core.encryption.DeviceIdentity
import io.tima.core.encryption.DeviceProverOverKodium
import io.tima.core.encryption.DeviceKeyFactoryOverKodium
import io.tima.core.encryption.LinkSignerOverKodium
import io.tima.core.encryption.LocalStoreFieldCipher
import io.tima.core.encryption.TextBodyCodec
import io.tima.core.network.AccountApiOverHttp
import io.tima.core.network.AuthApi
import io.tima.core.network.DeviceLinkConfirmOverHttp
import io.tima.core.network.DeviceLinkStartOverHttp
import io.tima.core.network.AppVersionApi
import io.tima.core.network.DeviceTokenApi
import io.tima.core.network.TokenRenewal
import io.tima.core.network.ProblemsOverHttp
import io.tima.core.network.DeviceBookOverHttp
import io.tima.core.network.DevicesApi
import io.tima.core.network.EscrowApi
import io.tima.core.network.EventStream
import io.tima.core.network.GroupKeyRecoveryApi
import io.tima.core.network.GroupKeysApi
import io.tima.core.network.GroupMessagesApi
import io.tima.core.network.LevelAccessOverHttp
import io.tima.core.network.MessageLevelsOverHttp
import io.tima.core.network.ChannelsOverHttp
import io.tima.core.network.CommentSwitchesOverHttp
import io.tima.core.network.CommunitiesOverHttp
import io.tima.core.network.PersonLocalesOverHttp
import io.tima.core.network.PostCommentsOverHttp
import io.tima.core.network.UserPagesOverHttp
import io.tima.core.network.GroupsApi
import io.tima.core.network.HttpMessageTransport
import io.tima.core.network.KeysApi
import io.tima.core.network.ContactsOverHttp
import io.tima.core.network.FriendsOverHttp
import io.tima.core.media.Media
import io.tima.core.network.MediaOverHttp
import io.tima.core.network.AccountStoreOverHttp
import io.tima.core.network.ProfileOverHttp
import io.tima.core.network.TransfersOverHttp
import io.tima.core.network.VirtualsOverHttp
import io.tima.core.network.UsersApi
import io.tima.core.network.LinkConfirmApi
import io.tima.core.network.LinkStartApi
import io.tima.core.network.RouteConfig
import io.tima.core.network.ServerRoute
import io.tima.core.network.ServerLink
import io.tima.core.network.httpEngine
import io.tima.core.network.timaDefaults
import io.tima.core.outbox.FieldCipher
import io.tima.core.outbox.Inbox
import io.tima.core.outbox.Outbox
import io.tima.core.outbox.UuidDedupKeys
import io.tima.core.secrets.SecretVault
import io.tima.core.secrets.Account
import io.tima.core.secrets.Accounts
import io.tima.core.secrets.VaultSecretStore
import io.tima.core.secrets.platformVault
import io.tima.domain.account.ConfirmDeviceLink
import io.tima.domain.account.LinkNewDevice
import io.tima.domain.account.MyDevices
import io.tima.domain.account.RegisterDevice
import io.tima.domain.account.Session
import io.tima.domain.account.TransfersApi
import io.tima.domain.account.VirtualsApi
import io.tima.domain.chat.ChatJournal
import io.tima.domain.chat.MarkRead
import io.tima.domain.chat.ObserveChat
import io.tima.domain.chat.ObserveChats
import io.tima.domain.chat.SendMessage

/**
 * Вход: то, что работает **до** появления устройства.
 *
 * Отдельно от [Окружение], и это не аккуратность, а найденная поломка. Сначала окружение
 * само порождало секрет устройства, если его не было. Потом регистрация порождала свой —
 * через [DeviceKeyFactoryOverKodium], потому что серверу нужны ключи, выведенные ровно из
 * него. Второй секрет затирал первый, и база, записанная под первым ключом покоя,
 * **становилась нечитаемой**: строки на месте, содержимое не открыть.
 *
 * Поэтому секрет устройства порождается **в одном месте** — в регистрации, — а локальная
 * база открывается только когда он есть. Пока устройства нет, открывать нечего: своей
 * переписки у неоформленного устройства не бывает.
 */
class Entry private constructor(
    val registration: RegisterDevice,
    /**
     * Привязка к аккаунту, который уже есть на другом устройстве.
     *
     * Живёт здесь, а не в [Сеть], потому что нужна **до** входа: у нового устройства ещё
     * нет ни аккаунта, ни токена, и весь смысл привязки — получить их без SMS.
     */
    val link: LinkNewDevice,
    /** Адрес сервера: он же понадобится сети после входа. */
    val host: String,
    /** На чём мы работаем. Приложение объявляет это серверу при каждом запуске. */
    val platform: Platform,
    private val secrets: VaultSecretStore,
    private val accounts: Accounts,
) {

    /**
     * Заведённое устройство: секрет **и** сессия.
     *
     * Различие не формальное. Секрет пишется ДО вызова сервера (иначе умри процесс между
     * «сервер завёл устройство» и «мы сохранили ключ» — и устройство осталось бы на
     * сервере навсегда без ключа). Значит секрет без сессии означает незаконченный вход, и
     * пускать по нему в приложение нельзя: сервер про такое устройство не знает.
     *
     * @return `null` — надо входить.
     */
    fun created(): Device? {
        // Есть список аккаунтов — берём текущий из него. Нет — читаем прежнее место:
        // до Д11 сессия лежала одна и без имени аккаунта, и терять её при обновлении
        // приложения значило бы потребовать перерегистрации на пустом месте.
        accounts.current()?.let { userId ->
            val store = accounts.store(userId)
            val session = store.session() ?: return@let
            val secret = store.deviceSecret() ?: return@let
            return Device(secret, session)
        }
        val session = secrets.session() ?: return null
        val secret = secrets.deviceSecret() ?: return null
        // Прежний одиночный вход переезжает в список при первом же запуске: дальше
        // работает только новый путь, и двух источников правды не остаётся.
        accounts.remember(Account(userId = session.userId), session, secret)
        return Device(secret, session)
    }

    /**
     * Аккаунты этого устройства — ПЛАН-(Д)-КОНТАКТОВ.md, Д11.
     *
     * Основной и его виртуальные равны во всём, кроме телефона: у каждого своя сессия,
     * свой ключ покоя и своя база.
     */
    fun accountList(): List<Account> = accounts.all()

    /** Кто сейчас. */
    fun currentAccount(): String? = accounts.current()

    /** Вход аккаунта потерян (заказчик 2026-11-20); `null` — жив или не проверялся. */
    fun lostOf(userId: String): io.tima.core.secrets.AccountLost? = accounts.lost(userId)

    /** Запомнить, что вход потерян: сервер ответил «устройство отозвано». */
    fun markLost(userId: String, reason: String, deleteAt: Long?) {
        if (accounts.lost(userId) == null) {
            Journal.note(LogCode.ACCOUNT_OUT, "вход аккаунта потерян — запомнено", "почему" to reason.ifBlank { "не сказано" })
        }
        accounts.markLost(userId, reason, deleteAt ?: 0L, nowMillis())
    }

    /**
     * Сколько у аккаунта неотправленного (Д11, путь Б, смягчение 2).
     *
     * Читается из хранилища платформы, а не из очереди: чужая очередь лежит в чужой базе
     * под чужим ключом покоя, и открыть её ради числа значило бы держать рядом ключи всех
     * аккаунтов — ровно то, чего путь Б и избегает.
     */
    fun pendingOf(userId: String): Int = accounts.pending(userId)

    /** Открытый аккаунт оставляет своё число списку: больше его записать некому. */
    fun notePending(userId: String, howMany: Int) = accounts.notePending(userId, howMany)

    /**
     * Переключиться на другой аккаунт.
     *
     * Ничего не отправляет и ничего не закрывает: пересборка окружения — дело того, кто
     * его собирает. Здесь меняется только указатель, и это намеренно: переключение,
     * которое само лезет в сеть, нечем отменить.
     */
    fun switchAccount(userId: String) = accounts.switchTo(userId)

    /**
     * Пин-код аккаунта на этом устройстве (ПЛАН-(ПН)): хеш PBKDF2 с солью, ошибки и паузы — в
     * разделе аккаунта хранилища платформы. Работает без сети (Р13).
     */
    fun pin(userId: String): io.tima.core.secrets.PinLock =
        accounts.pin(userId, io.tima.core.encryption.PinCrypto::hash, io.tima.core.encryption.PinCrypto::salt, { nowMillis() })

    /**
     * Выйти из аккаунта на этом устройстве (ПЛАН-(А)-ВЫХОДА-ИЗ-АККАУНТА.md, А4/А5).
     *
     * Аккаунт **откладывается** (решение 1в): остаются запись в списке, ключи и база — снят
     * только указатель «текущий». Прежнее одиночное место сессии (до Д11) очищается: иначе
     * [created] нашёл бы его и вошёл обратно; в список аккаунт к этому времени уже
     * переехал — это проверяется, и без переезда выход не делается вовсе.
     *
     * @return `false` — выходить не из чего или аккаунт не переехал в список.
     */
    fun signOut(): Boolean {
        val userId = accounts.current() ?: return false
        val store = accounts.store(userId)
        if (store.session() == null || store.deviceSecret() == null) return false
        accounts.leave()
        secrets.clear()
        Journal.note(LogCode.ACCOUNT_OUT, "выход из аккаунта — отложен", "отложенных" to accounts.all().size)
        return true
    }

    /** Вернуть отложенный аккаунт (А6). */
    fun returnTo(userId: String) {
        accounts.switchTo(userId)
        Journal.note(LogCode.ACCOUNT_BACK, "возврат отложенного аккаунта")
    }

    /** Карточка отложенного аккаунта для экрана входа: имя, номер, с какого дня. */
    fun cardOf(userId: String): io.tima.core.secrets.AccountCard? = accounts.card(userId)

    /** Открытый аккаунт оставляет списку своё имя и номер — больше их записать некому. */
    fun noteCard(userId: String, name: String, phone: String, nickname: String = "") =
        accounts.noteCard(userId, name, phone, nowMillis(), nickname)

    /**
     * Забыть отложенный аккаунт на этом устройстве (заказчик 2026-10-06): его нет на сервере.
     * Уходят запись, ключи и сессия; база остаётся файлом и больше не открывается.
     */
    fun forget(userId: String) {
        accounts.forget(userId)
        Journal.note(LogCode.ACCOUNT_OUT, "отложенный аккаунт забыт — его нет на сервере", "осталось" to accounts.all().size)
    }

    /**
     * Есть ли отложенный аккаунт на сервере — проверяется при «Вернуть» (заказчик 2026-10-06):
     * продлить его вход ключом его устройства, как при каждом запуске. `true` — жив (новый токен
     * сохранён), `false` — устройство отключено или аккаунт удалён, `null` — не узнали (нет сети):
     * тогда возвращаем как раньше, и отключение покажет уже экран аккаунта.
     */
    suspend fun aliveOnServer(userId: String): Boolean? {
        val store = accounts.store(userId)
        val session = store.session() ?: return false
        val secret = store.deviceSecret() ?: return false
        val link = io.tima.core.network.ServerLink.open(host)
        return try {
            val issuedAt = nowMillis() / 1000
            val bytes = io.tima.core.network.deviceTokenSigningBytes(session.userId, session.deviceId, issuedAt)
            val signature = io.tima.core.encryption.DeviceTokenSignerOverKodium(io.tima.core.encryption.deviceIdentityFrom(secret)).sign(bytes)
                ?: return null
            when (val r = DeviceTokenApi(link.route, link.client).renew(session.userId, session.deviceId, issuedAt, signature)) {
                is io.tima.core.network.DeviceTokenResult.Renewed -> {
                    rememberSession(session.copy(accessToken = r.accessToken))
                    accounts.clearLost(userId)
                    true
                }
                is io.tima.core.network.DeviceTokenResult.Revoked -> {
                    markLost(userId, r.reason, r.deleteAt)
                    false
                }
                else -> null
            }
        } finally {
            runCatching { link.client.close() }
        }
    }

    /**
     * Сколько нового у неоткрытого аккаунта (заказчик 2026-10-07: оранжевое число у аватара в панели
     * переходов) — `GET /users/me/news` его же входом. Вход продлевается ключом его устройства, как
     * в [aliveOnServer]. `null` — не узнали: число не показывается.
     */
    suspend fun newsOf(userId: String): Int? {
        // Вход потерян — не опрашивать: сервер ответит тем же отказом (заказчик 2026-11-20, три 401 на realme).
        if (accounts.lost(userId) != null) return null
        val store = accounts.store(userId)
        val session = store.session() ?: return null
        val secret = store.deviceSecret() ?: return null
        val link = io.tima.core.network.ServerLink.open(host)
        return try {
            val issuedAt = nowMillis() / 1000
            val bytes = io.tima.core.network.deviceTokenSigningBytes(session.userId, session.deviceId, issuedAt)
            val signature = io.tima.core.encryption.DeviceTokenSignerOverKodium(io.tima.core.encryption.deviceIdentityFrom(secret)).sign(bytes)
                ?: return null
            val answer = DeviceTokenApi(link.route, link.client).renew(session.userId, session.deviceId, issuedAt, signature)
            if (answer is io.tima.core.network.DeviceTokenResult.Revoked) {
                markLost(userId, answer.reason, answer.deleteAt)
                return null
            }
            val renewed = answer as? io.tima.core.network.DeviceTokenResult.Renewed ?: return null
            rememberSession(session.copy(accessToken = renewed.accessToken))
            io.tima.core.network.NewsOverHttp(link.route, link.client) { renewed.accessToken }.messages()
        } catch (e: Throwable) {
            null
        } finally {
            runCatching { link.client.close() }
        }
    }

    /** Каким устройством аккаунт вошёл заново — для имени его базы (А5). */
    fun relinkedDevice(userId: String): String? = accounts.relinked(userId)

    /** Запомнить заведённый аккаунт (свой или виртуальный) и сделать текущим. */
    fun rememberAccount(account: Account, session: Session, deviceSecret: ByteArray) =
        accounts.remember(account, session, deviceSecret)

    /**
     * Сохранить обновлённый токен (находка 2026-09-06).
     *
     * Токен живёт сутки и обновляется сам; незаписанный — означает, что после перезапуска
     * приложение снова придёт за новым, и так каждый запуск. Пишется в хранилище того
     * аккаунта, чья это сессия, а не «текущего»: обновиться может и не тот, кто открыт.
     */
    fun rememberSession(session: Session) {
        accounts.store(session.userId).saveSession(session)
        // Прежнее одиночное место тоже обновляем, пока оно есть: до Д11 сессия лежала
        // там, и человек, не переехавший в список, иначе остался бы со старым токеном.
        if (accounts.current() == null) secrets.saveSession(session)
    }

    /** Всё, что нужно приложению после входа: ключ покоя базы и кто мы для сервера. */
    class Device(val secret: ByteArray, val session: Session)

    /**
     * Ключ подписи устройств этого телефона у аккаунта [userId] (ПЛАН-(ДУ+ИУ)-УСТРОЙСТВ-И-ИСТОРИИ ДУ1):
     * читается при подтверждении QR, пишется, когда человек вводит фразу в «Устройствах».
     */
    fun signingKeys(userId: String): AskSecrets = object : AskSecrets {
        override fun get(): ByteArray? = accounts.store(userId).askSecret()
        override fun put(secret: ByteArray) = accounts.store(userId).saveAskSecret(secret)
    }

    /** Ключи шифрования устройства на эпоху у аккаунта [userId] (ПЛАН-(ПС) ПС3). */
    fun epochKeys(userId: String): EpochKeySecrets = object : EpochKeySecrets {
        override fun epochs(): List<String> = accounts.store(userId).epochKeyEpochs()
        override fun get(epoch: String): ByteArray? = accounts.store(userId).epochKeySecret(epoch)
        override fun put(epoch: String, secret: ByteArray) = accounts.store(userId).saveEpochKeySecret(epoch, secret)
        override fun remove(epoch: String) = accounts.store(userId).removeEpochKeySecret(epoch)
    }

    /** Секрет копии ключей аккаунта [userId] — только на телефонах (Р46). */
    fun keyCopySecrets(userId: String): KeyCopySecrets = object : KeyCopySecrets {
        override fun get(): Pair<Int, ByteArray>? = accounts.store(userId).keyCopySecret()
        override fun put(epoch: Int, secret: ByteArray) = accounts.store(userId).saveKeyCopySecret(epoch, secret)
        override fun clear() = accounts.store(userId).removeKeyCopySecret()
    }

    companion object {

        /**
         * @param host адрес сервера. По умолчанию стенд: другого сервера пока не
         *   существует.
         *
         * Боевой способ — подписанный конфиг маршрутов (К3.3), и он написан; ключ выпуска
         * ещё не выдан, поэтому обновление маршрутов **отвергается целиком**. Подменять
         * адрес снаружи умеет только платформа: на ПК это переменная окружения, и читает её
         * приложение для ПК. `System.getenv` в общем коде нет — его нет на iOS, и попытка
         * прочитать окружение здесь была первой же ошибкой при выносе сборки в общий модуль.
         */
        /**
         * @param платформа объявляется **вызывающим**, и умолчания у неё нет. Умолчание
         *   здесь уже было — `"desktop"`, — и телефон объявлял себя ПК: см. [Платформа].
         *
         * `scope` хранилища остаётся строкой `"desktop"` на всех платформах намеренно.
         * Это имя раздела внутри хранилища самой платформы (у Android — своё, у iOS —
         * своё), то есть значение опаковое; переименовать его сейчас значило бы оставить
         * секреты каждой уже существующей установки в разделе, куда никто больше не
         * заглянет — то есть потребовать перерегистрации без всякой пользы.
         */
        fun create(
            platform: Platform,
            host: String = STAND,
            secretStore: SecretVault = platformVault(scope = "desktop"),
        ): Entry {
            val link = ServerLink.open(host)
            val route = link.route
            val client = link.client
            val secrets = VaultSecretStore(secretStore)
            val deviceSecrets = secrets
            return Entry(
                host = host,
                platform = platform,
                link = LinkNewDevice(
                    api = DeviceLinkStartOverHttp(LinkStartApi(route, client)),
                    keys = DeviceKeyFactoryOverKodium,
                    secrets = deviceSecrets,
                ),
                registration = RegisterDevice(
                    api = AccountApiOverHttp(AuthApi(route, client)),
                    keys = DeviceKeyFactoryOverKodium,
                    secrets = secrets,
                    platform = platform.server,
                    prover = DeviceProverOverKodium,
                ),
                secrets = secrets,
                accounts = Accounts(secretStore),
            )
        }

        /** Стенд: единственный существующий сервер. Punycode — тот же, что в харнессе. */
        const val STAND: String = "xn--80aa4ar0b.xn--p1ai"
    }
}


/**
 * Сеть заведённого устройства: то, что требует токена.
 *
 * Отдельно от [Вход], потому что здесь нужна сессия, а у входа её ещё нет. Токен берётся
 * **на каждый вызов**, а не один раз: он живёт меньше приложения.
 */
class Network(
    private val link: ServerLink,
    private val session: Session,
    /**
     * Живой токен устройства (находка 2026-09-06).
     *
     * Раньше здесь стояло `session.accessToken` — значение, не менявшееся никогда. Через
     * сутки оно превращалось в мёртвое, и каждый вызов возвращал `401`. Теперь токен
     * спрашивается у держателя, который умеет его обновить; `null` — держателя нет
     * (проверки), и берётся то, что было в сессии.
     */
    private val tokens: DeviceTokens? = null,
    /**
     * Чем себя называет эта сборка: номер и ряд.
     *
     * Нужно ровно одному — живому каналу, чтобы сервер мог сказать «приложение
     * устарело» вместо молчаливой глухоты. Умолчание пустое: проверкам версия не нужна,
     * а выдуманная однажды доедет до экрана.
     */
    private val build: Build = Build(),
    /** Взаимный подъём соединений этой сессии (ПЛАН-(СВ)): сюда говорят канал, запросы, файлы и разговор. */
    val links: io.tima.core.network.LinkWatch = io.tima.core.network.LinkWatch(io.tima.core.network.SleepClock::now),
) : ChatPorts, GroupPorts, DevicePorts {
    /** Страж запросов и запасные соединения — к ним обращается приёмник (ПЛАН-(ЗШ)). */
    val guard: io.tima.core.network.RequestGuard? get() = link.guard
    val idle: io.tima.core.network.IdleConnections get() = link.idle


    /** Тот токен, которым подписывается ЭТОТ вызов. */
    private fun token(): String = tokens?.access ?: session.accessToken
    override val keys: KeysApi = KeysApi(link.route, link.client, token = { token() })
    override val escrow: EscrowApi = EscrowApi(link.route, link.client, token = { token() })
    val transport: HttpMessageTransport = HttpMessageTransport(link.route, link.client, token = { token() })

    /** Справочник: кто скрывается за номером телефона. Нужен, чтобы начать переписку. */
    override val directory: UsersApi = UsersApi(link.route, link.client, token = { token() })

    /** Сверка книги: `POST /users/discover`, куда уходит номер, а хранится слепой индекс. */
    override val discovery: ContactDiscovery =
        ContactsOverHttp(link.route, link.client, token = { token() })

    /** Друзья: свой список, правит только владелец. */
    override val friends: Friends =
        FriendsOverHttp(link.route, link.client, token = { token() })

    /** Профиль: имя свободно, ник один раз на личность, аватар ссылкой на медиа. */
    override val profile: Profile =
        ProfileOverHttp(link.route, link.client, token = { token() })

    /** Ячейка копии книги у сервера и служебная группа аккаунта (ПЛАН-(РЗ)-РАЗДЕЛОВ Р2а). */
    val accountStore: AccountStoreOverHttp =
        AccountStoreOverHttp(link.route, link.client, token = { token() })

    /** Ячейка «ключ копии» — копия аккаунта, вид `keycopy` (план КК, КК8). */
    val keyCopyStore: AccountStoreOverHttp =
        AccountStoreOverHttp(link.route, link.client, token = { token() }, kind = "keycopy")

    /** Ячейка отметок «просмотрено до» — копия аккаунта, вид `reads` (ЖУ9). */
    val readsStore: AccountStoreOverHttp =
        AccountStoreOverHttp(link.route, link.client, token = { token() }, kind = "reads")

    /** Медиа-хранилище: init → PUT → complete. Пока единственный потребитель — аватар. */
    override val media: Media = MediaOverHttp(link.route, link.client, link.files, links, token = { token() })

    /** Устройства аккаунта: объявить платформу, показать список, отключить. */
    override val devices: DevicesApi = DevicesApi(link.route, link.client, token = { token() })

    /** Виртуальные аккаунты: завести своей подписью, перечислить свои (Д10). */
    override val virtuals: VirtualsApi =
        VirtualsOverHttp(link.route, link.client, token = { token() })

    /** Передача: выдать код, отменить, предъявить код с фразой (Д12). */
    override val transfers: TransfersApi =
        TransfersOverHttp(link.route, link.client, token = { token() })

    /** Группы: создание, состав, роли. */
    override val groups: GroupsApi = GroupsApi(link.route, link.client, token = { token() })

    /** Групповые ключи: ротация и выдача обёрток этому устройству. */
    override val groupKeys: GroupKeysApi = GroupKeysApi(link.route, link.client, token = { token() })

    /**
     * Отправка сообщений группы.
     *
     * Отдельный порт от личного транспорта: у группового сообщения нет ни конверта, ни
     * обёрток на устройства — есть версия ключа либо открытый текст.
     */
    /** SMS на номер аккаунта изнутри — для запрета «Начать заново» (ДУ10). */
    val sms: AuthApi = AuthApi(link.route, link.client)

    /** Копия ключей по модели Matrix (§3а). */
    val keyCopy: io.tima.core.network.KeyCopyApi =
        io.tima.core.network.KeyCopyApi(link.route, link.client, token = { token() })

    val groupMessages: GroupMessagesApi =
        GroupMessagesApi(link.route, link.client, token = { token() })

    /**
     * Сужение круга у уже отправленного сообщения (ADR-0019 §6).
     *
     * Отдельной ручкой, а не полем отправки: сужают не тем же действием, которым пишут, и
     * права на это разные — своё сообщение сужает автор, чужое админ.
     */
    /**
     * Страница человека: своя лента, чужая лента и перенос к себе.
     *
     * Кодек здесь тот же, что у сообщений: у принесённой записи сервер отдаёт байты
     * оригинала, и разбирать их вторым способом значило бы завести второе представление
     * текста.
     */
    override val pages: UserPagesOverHttp =
        UserPagesOverHttp(link.route, link.client, token = { token() }, codec = TextBodyCodec)

    override val pagePosts: io.tima.domain.chat.PagePosts =
        io.tima.core.network.PagePostsOverHttp(link.route, link.client, token = { token() })

    /** Стена (ПЛАН-(ОЛ) ОЛ10–ОЛ12): лист, подписчики, подписка, друзья, лента друзей. */
    override val walls: io.tima.domain.chat.Walls =
        io.tima.core.network.WallsOverHttp(link.route, link.client, token = { token() }, codec = TextBodyCodec)

    /**
     * Комментарии: текст приходит открытым, кодек здесь не нужен вовсе.
     *
     * Это не небрежность и не упущение: у комментария нет подписи автора — контур
     * публичный, как у постов канала. Байты с подписью бывают только у записей,
     * принесённых из группы.
     */
    override val comments: PostCommentsOverHttp =
        PostCommentsOverHttp(link.route, link.client, token = { token() })

    /**
     * Звонки: только сигналинг. Ручки на сервере были задолго до клиента, но до
     * 2026-09-19 их не звал никто — поэтому они и не были проверены ничем.
     */
    override val calls: CallsOverHttp =
        CallsOverHttp(link.route, link.client, token = { token() })

    /** Лента состояний и «прочитано» (ПЛАН-(ОП)). */
    val states: io.tima.core.network.StatesOverHttp =
        io.tima.core.network.StatesOverHttp(link.route, link.client, token = { token() })

    /** Журнал звонков: страница прошлого. Копия его живёт в базе — [Environment.callLog]. */
    override val callHistory: CallHistoryOverHttp =
        CallHistoryOverHttp(link.route, link.client, token = { token() })

    override val commentSwitches: CommentSwitchesOverHttp =
        CommentSwitchesOverHttp(link.route, link.client, token = { token() })

    override val channels: ChannelsOverHttp =
        ChannelsOverHttp(link.route, link.client, token = { token() })

    /**
     * Сообщества. Кто мы — нужно самому порту: «что можно внести» значит «где я владелец»,
     * и отбор идёт по владельцу в ответах серверных списков.
     */
    override val locales: PersonLocalesOverHttp =
        PersonLocalesOverHttp(link.route, link.client, token = { token() })

    override val communities: CommunitiesOverHttp =
        CommunitiesOverHttp(link.route, link.client, token = { token() }, me = { session.userId })

    override val invites: io.tima.core.network.InvitesOverHttp =
        io.tima.core.network.InvitesOverHttp(link.route, link.client, token = { token() })

    override val ownership: io.tima.core.network.OwnershipOverHttp =
        io.tima.core.network.OwnershipOverHttp(link.route, link.client, token = { token() })

    override val threads: io.tima.core.network.ThreadsOverHttp =
        io.tima.core.network.ThreadsOverHttp(link.route, link.client, token = { token() })

    override val voiceChats: io.tima.core.network.VoiceChatsOverHttp =
        io.tima.core.network.VoiceChatsOverHttp(link.route, link.client, token = { token() })

    override val access: LevelAccessOverHttp =
        LevelAccessOverHttp(link.route, link.client, token = { token() })

    override val messageLevels: MessageLevelsOverHttp =
        MessageLevelsOverHttp(link.route, link.client, token = { token() })

    /**
     * Недостающие версии ключа: попросить и отдать.
     *
     * Отдельно от [ключиГрупп], потому что это другая работа: там выпуск новой версии,
     * здесь передача уже существующей тому, кому её не выдавали.
     */
    override val keyRecovery: GroupKeyRecoveryApi =
        GroupKeyRecoveryApi(link.route, link.client, token = { token() })

    /** История личных переписок на новом устройстве (ИУ1–ИУ3). */
    override val history: io.tima.core.network.HistoryApi =
        io.tima.core.network.HistoryApi(link.route, link.client, token = { token() })

    /** Удаление у всех (Решения §8). */
    override val removal: io.tima.domain.chat.RemoteDelete =
        io.tima.core.network.MessageRemovalOverHttp(link.route, link.client, token = { token() })

    /** Закреплённое (ПЛАН-(ЗО) ЗО3). */
    override val pins: io.tima.domain.chat.RemotePins =
        io.tima.core.network.PinsOverHttp(link.route, link.client, token = { token() })

    /** Описание и суперсообщение (ПЛАН-(ЗО) ЗО4–ЗО5). */
    override val showcase: io.tima.core.network.ShowcaseOverHttp =
        io.tima.core.network.ShowcaseOverHttp(link.route, link.client, token = { token() })

    /** Эмоции, пальцы, настройки «Описания» (ПЛАН-(СЦ) §1.18). */
    override val reactions: io.tima.core.network.ReactionsOverHttp =
        io.tima.core.network.ReactionsOverHttp(link.route, link.client, token = { token() })

    override fun level0Comments(kind: String): io.tima.domain.chat.PostComments =
        io.tima.core.network.Level0CommentsOverHttp(link.route, link.client, token = { token() }, kind = kind)

    /** Сообщение по номеру (Решения §11.3–§11.4). */
    override val byNumber: io.tima.core.network.MessageByNumberOverHttp =
        io.tima.core.network.MessageByNumberOverHttp(link.route, link.client, token = { token() })

    /**
     * То же самое под именем порта групп.
     *
     * Два имени у одной ручки — не дублирование: порт переписок называет её «чем
     * чинится нечитаемое сообщение», порт групп — «чем раздаются старые версии».
     * Это разные вопросы к одному и тому же маршруту.
     */
    override val groupKeyRecovery: GroupKeyRecoveryApi get() = keyRecovery

    /**
     * Свои устройства как случай использования.
     *
     * Появилось вместе с привязкой: подключить устройство стало делом одного скана, значит
     * отключать человек должен уметь сам.
     */
    override val myFleet: MyDevices = MyDevices(DeviceBookOverHttp(devices))

    /** Версия на сервере. Без токена: её спрашивают и до входа. */
    override val appVersion: AppVersionApi = AppVersionApi(link.route, link.client)

    // Отчёт о проблеме уходит с токеном, если он есть: сервер тогда сам свяжет отчёт с
    // аккаунтом и устройством, не веря присланному.
    override val problems: ProblemsOverHttp =
        ProblemsOverHttp(link.route, link.client) { token() }

    /**
     * Подтверждение привязки нового устройства.
     *
     * Требует ключа этого устройства: подпись над данными из кода делается им. Ключ даёт
     * приложение, потому что он живёт в хранилище платформы, а не в сети.
     */
    override fun linkConfirmation(identity: DeviceIdentity, signingKey: ByteArray?): ConfirmDeviceLink = ConfirmDeviceLink(
        api = DeviceLinkConfirmOverHttp(LinkConfirmApi(link.route, link.client, token = { token() })),
        signer = LinkSignerOverKodium(identity, signingKey?.let { AccountSigningKey.fromRaw(it) }),
    )

    /**
     * Живой канал событий.
     *
     * Собирается здесь, а не у приёмника: адрес и клиент стали приватными, и это
     * было целью — Ktor не поднимается выше core-network. Приёмник получает готовый
     * поток и про транспорт не знает.
     */
    /**
     * Живой канал, который **называет себя**: версию сборки и ряд.
     *
     * Иначе сервер не может сказать «это приложение устарело», и сборка, переставшая
     * понимать кадры, просто перестаёт получать события — неотличимо от плохой сети.
     */
    fun eventChannel(): EventStream = EventStream(
        link.route,
        link.client,
        token = { token() },
        appCode = build.code,
        appStream = build.stream,
    )

    /** Держатель токена: он же обновляет его по сроку и по `401`. */
    val tokenKeeper: DeviceTokens? get() = tokens

    companion object {
        /** Тот же адрес и тот же клиент, что у входа: сервер один. */
        fun create(
            session: Session,
            host: String = Entry.STAND,
            /**
             * Подписать байты ключом устройства — для обновления токена.
             *
             * `null` означает «обновлять нечем»: тогда токен остаётся тем, что был в
             * сессии, и через сутки всё вернётся к `401`. Так собирают Network проверки,
             * которым сеть не нужна вовсе.
             */
            sign: ((ByteArray) -> ByteArray?)? = null,
            /** Куда сохранить обновлённую сессию, чтобы она пережила перезапуск. */
            remember: (Session) -> Unit = {},
            now: () -> Long = { nowMillis() },
            /** Чем сборка называет себя серверу — см. поле `build`. */
            build: Build = Build(),
        ): Network {
            // Обновление ставится на КЛИЕНТ, а не на каждый вызов: `401` ловится в одном
            // месте, там же запрос и повторяется с новым токеном.
            val renewal = TokenRenewal()
            val links = io.tima.core.network.LinkWatch(io.tima.core.network.SleepClock::now)
            val link = ServerLink.open(host, liveChannel = true, renewal = renewal, onReply = links::replied)
            val tokens = sign?.let {
                DeviceTokens(
                    api = DeviceTokenApi(link.route, link.client),
                    session = session,
                    sign = it,
                    now = now,
                    remember = remember,
                )
            }
            renewal.renew = { if (tokens?.renew() == true) tokens.access else null }
            return Network(link = link, session = session, tokens = tokens, build = build, links = links)
        }
    }
}

/**
 * Сборка приложения для ПК — **единственное место, где всё соединяется**.
 *
 * Ни один модуль ниже не знает, кто его собирает: очередь получает хранилище портом,
 * хранилище — шифр, экран — случаи использования. Здесь это перестаёт быть абстракцией и
 * становится путями к файлам.
 *
 * **Отправки в сеть здесь пока нет**: насос очереди подключается вместе с транспортом,
 * следующим срезом. Сообщение ложится в очередь и честно висит с отметкой «ждёт» — это
 * правда о его состоянии, а не недоделка.
 */
class Environment private constructor(
    val db: TimaDatabase,
    val cipher: FieldCipher,
    /** Своя папка медиа аккаунта (Решения §6): фото и файлы вне пузыря, закрытые своим ключом. */
    val media: io.tima.core.media.MediaFolder,
    /** Кто я: по этому отличается своё сообщение со второго устройства от чужого. */
    private val myUserId: String,
    /** Какое я устройство: штамп на правках книги для слияния копий (Р2а). */
    private val myDeviceId: String,
) {

    /** Очередь исходящих: одна на приложение, потому что одна на базу. */
    // Время написания — по часам сервера (беда 2026-10-29: часы ПК спешили, и его сообщения вставали «в будущее»);
    // сроки повторов — по часам устройства, с ними сравнивает цикл отправки.
    val queue: Outbox = Outbox(
        SqlOutboxStore(db, cipher, onUnreadable = { key ->
            // Беда 2026-11-20: строка очереди под чужим ключом покоя — отложена, а не роняет приложение.
            Journal.trouble(LogCode.QUEUE_UNREADABLE, "строка очереди не открывается ключом покоя — отложена", "запись" to key.take(8))
        }),
        nowMs = { msNow() },
        stampMs = { io.tima.core.network.ServerClock.now() },
    )

    /**
     * Машина входящих. Одна на приложение по той же причине: одна база.
     *
     * Конверт записывается ДО попытки разбора — иначе падение расшифровки теряет
     * сообщение навсегда, живой канал его больше не пришлёт.
     */
    val incoming: Inbox = Inbox(SqlInboxStore(db, cipher), nowMs = { msNow() })

    /**
     * Факты о переписке: вид, собеседник, знаем ли о ней вообще.
     *
     * Порт вместо прямого запроса: схема базы перестала быть публичным API — до этого
     * миграция столбца была правкой экранов и приёмника.
     */
    /**
     * Книга групповых ключей.
     *
     * Здесь же, а не только внутри [GroupKeyOrchestrator]: ключи нужны и отправке
     * ([GroupSender]) — она обязана взять свежую версию перед шифрованием.
     */
    /**
     * Ключ группы лёг на устройство — пополнить копию (М2). Ставит сборка аккаунта; до неё —
     * некому, и ключ просто ложится в базу.
     */
    @kotlin.concurrent.Volatile
    var onGroupKeyStored: ((String, Int, ByteArray) -> Unit)? = null

    val groupKeyBook: SqlGroupKeys = SqlGroupKeys(db, cipher, onPut = { g, v, k -> onGroupKeyStored?.invoke(g, v, k) })

    val chatFacts: ChatFacts = SqlChatFacts(db)

    /** Название переписки — для уведомлений, которым список целиком не нужен. */
    val chatTitles = io.tima.core.database.SqlChatTitles(db, cipher)

    /** Прежние личности аккаунта (М6, Р55): их сообщения в перенесённой истории — свои. */
    val priorIdentities: io.tima.core.database.PriorIdentities = io.tima.core.database.PriorIdentities(db)

    val chats: ObserveChats = ObserveChats(SqlChatsFeed(db, TextBodyCodec, cipher, myUserId, priorIdentities::ids))

    /**
     * Прежняя книга: люди, с которыми уже есть переписка.
     *
     * Оставлена до Д9: на ней держится выбор собеседника в «Новой переписке». Вкладка
     * «Контакты» с неё уже ушла — там своя книга ([book]), которая читается с телефона
     * и живёт своей жизнью.
     */
    val contacts: ObserveContacts = ObserveContacts(SqlContacts(db, cipher))

    /** Своя книга контактов: телефонная книга плюс заведённое руками (Д2). */
    val bookStorage: Book = SqlBook(db, cipher, now = { msNow() }, device = { myDeviceId })

    /** Набор разделов сообществ и раздел у переписки (ПЛАН-(РЗ)-РАЗДЕЛОВ Р5). */
    val communitySections: SqlCommunitySections = SqlCommunitySections(db)

    val book: ObserveBook = ObserveBook(bookStorage)

    /** Настройки экранов: вид списка и что показывать (Д5). */
    val settings: Settings = SqlSettings(db)

    /**
     * Настройки — первому кадру окна, без ожидания (заказчик 2027-01-01: «переход должен быть сразу»). При запуске их
     * читают заранее, вместе со сборкой, на фоновом потоке — [prepareFirstFrame]; прочитанное отдаётся один раз. Окно,
     * которое система пересоздала позже, читает свежие само.
     */
    fun firstFrameSettings(): Map<String, String> =
        prepared?.also { prepared = null } ?: runCatching { settings.now() }.getOrDefault(emptyMap())

    fun prepareFirstFrame() {
        prepared = runCatching { settings.now() }.getOrNull()
    }

    @kotlin.concurrent.Volatile
    private var prepared: Map<String, String>? = null

    /** Каким устройствам собеседников доверять (ДУ3): ключи личности, запомненные при встрече. */
    val trustGate: DeviceTrustGate = DeviceTrustGate(settings)

    /**
     * Журнал звонков — копия серверного (Ж2).
     *
     * **Копия, а не источник.** Строку звонка заводит сервер, здесь она лежит, чтобы
     * вкладка открывалась без сети и без ожидания. Этим журнал и отличается от
     * переписки, хотя читается экраном так же: потерянная переписка — потеря навсегда,
     * потерянный журнал — один запрос.
     */
    val callLog: CallLog = SqlCallLog(db)

    /** Журнал уведомлений — числа вкладок, окон, строк и значка (ПЛАН-(ЖУ)-ЖУРНАЛА-УВЕДОМЛЕНИЙ.md, ЖУ1). */
    val noticeJournal: io.tima.domain.chat.NoticeJournal = io.tima.core.database.SqlNoticeJournal(db)

    /** Что прочитано: сверка журнала уведомлений (ЖУ1) и отметки копии аккаунта (ЖУ9). */
    val readState: io.tima.core.database.SqlReadState = io.tima.core.database.SqlReadState(db)


    private val chatFeed = SqlChatFeed(db, TextBodyCodec, cipher, myUserId, priorIdentities::ids)

    val chat: ObserveChat = ObserveChat(chatFeed)

    /** Строки переписки разобранными — «Содержимому» (ПЛАН-(СЦ) СЦ20): последние `limit`, от старых к новым. */
    suspend fun chatLines(chatId: String, limit: Int): List<io.tima.domain.chat.ChatLine> =
        chatFeed.page(chatId, limit).first()

    /** Лента канала и «Содержимое» на устройстве (СЦ20, СЦ22), закрытые ключом устройства. */
    val socialCache: io.tima.core.database.SqlSocialCache = io.tima.core.database.SqlSocialCache(db, cipher)

    /** Строка по номеру из базы — первое место, где ищется вставленное и подкладка. */
    val localMessages: io.tima.domain.chat.LocalMessages = chatFeed

    /**
     * Местные записи в переписке: смена круга у сообщения и служебная строка о ней.
     *
     * Пишет их приёмник по событию сервера. Наружу они не уходят: подписи у такой строки
     * нет, и уйти ей некуда — каждый участник получает своё событие сам.
     */
    val journal: ChatJournal = SqlChatJournal(db, TextBodyCodec, cipher)

    /** Открытая переписка прочитана: счётчик непрочитанного обязан гаснуть. */
    val reading: MarkRead = MarkRead(BusyTolerantReadMarks(SqlReadMarks(incoming)))

    val send: SendMessage = SendMessage(
        queue = queue,
        codec = TextBodyCodec,
        keys = UuidDedupKeys,
    )

    /** Удаление в базе устройства: у себя и пометка «удалено у всех» (Решения §8). */
    val removal: io.tima.core.database.SqlMessageRemoval = io.tima.core.database.SqlMessageRemoval(db)

    /** Черновики переписок — зашифрованные, переживают перезапуск (Решения §9). */
    val drafts: io.tima.domain.chat.Drafts = io.tima.core.database.SqlDrafts(db, cipher, nowMs = { msNow() })

    /** «Только продолжение» у своего исходящего (Решения §11.3). */
    val continuations: io.tima.domain.chat.ContinuationMarks = io.tima.core.database.SqlContinuationMarks(db)

    /** Подборка сообщений — указатели — на устройстве (Решения §11.2, ПЛАН-(УК)). */
    val picks: io.tima.domain.chat.MessagePicks =
        io.tima.domain.chat.MessagePicks(io.tima.core.database.SqlPicks(db), nowMs = { msNow() })

    /** Разделы указателей — свой набор (ПЛАН-(УК) УК2). */
    val pointerSections: io.tima.core.database.SqlPointerSections = io.tima.core.database.SqlPointerSections(db)

    /** Сообщения-цели, полученные с сервера, — закрытые ключом устройства (ПЛАН-(УК) УК1). */
    val refCache: io.tima.domain.chat.RefCache = io.tima.core.database.SqlRefCache(db, cipher)

    /**
     * Правка своего сообщения (ADR-0045): та же очередь, те же ключи, исходное — из ленты.
     * Кнопка «Изменить» — в меню сообщения (ПЛАН-(РС) РС7).
     */
    val edit: EditMessage = EditMessage(
        queue = queue,
        bodies = chatFeed,
        codec = TextBodyCodec,
        keys = UuidDedupKeys,
    )

    companion object {

        /**
         * Открыть окружение над **уже открытой базой**.
         *
         * База приходит снаружи, и это единственное, что осталось платформенным: на ПК её
         * открывает `desktopDatabase(файл)`, на Android — `androidDatabase(context, имя)`.
         * Правила поведения от этого не зависят вовсе, поэтому и живут здесь.
         *
         * @param секретУстройства те самые 32 байта, из которых выведены ключи устройства.
         *   Ключ покоя базы выводится из них же, поэтому **чужой секрет означает
         *   нечитаемую базу**, а не ошибку: строки на месте, содержимое не открыть.
         *   Порождает секрет только регистрация — см. [Вход].
         * @param myUserId кто я. Нужен переписке: входящее от себя же — своё сообщение,
         *   написанное с другого своего устройства.
         */
        fun open(
            db: TimaDatabase,
            deviceSecret: ByteArray,
            myUserId: String,
            myDeviceId: String = "",
            media: io.tima.core.media.MediaFolder = io.tima.core.media.MediaFolder.NONE,
        ): Environment = Environment(db, LocalStoreFieldCipher(deviceSecret), media, myUserId, myDeviceId)
    }
}

/** Где лежит секрет копии ключей телефона (Р46): эпоха и закрытый ключ копии. */
interface KeyCopySecrets {
    fun get(): Pair<Int, ByteArray>?
    fun put(epoch: Int, secret: ByteArray)

    /** Стереть (план КК, КК11). */
    fun clear() {}
}

/** Где лежат ключи шифрования устройства на эпоху (ПЛАН-(ПС) ПС3): эпоха «2026-10» → секрет. */
interface EpochKeySecrets {
    fun epochs(): List<String>
    fun get(epoch: String): ByteArray?
    fun put(epoch: String, secret: ByteArray)
    fun remove(epoch: String)
}

/** Где лежит ключ подписи устройств телефона (ДУ1). */
interface AskSecrets {
    fun get(): ByteArray?
    fun put(secret: ByteArray)
}
