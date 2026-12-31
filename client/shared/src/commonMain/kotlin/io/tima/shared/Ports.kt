package io.tima.shared

import io.tima.core.call.Calls
import io.tima.domain.chat.CallHistory
import io.tima.core.encryption.DeviceIdentity
import io.tima.domain.chat.AccessPort
import io.tima.domain.chat.MessageLevels
import io.tima.domain.chat.Channels
import io.tima.domain.chat.CommentSwitches
import io.tima.domain.chat.Communities
import io.tima.domain.chat.PersonLocales
import io.tima.domain.chat.PostComments
import io.tima.domain.chat.UserPages
import io.tima.core.network.DevicesApi
import io.tima.core.network.EscrowApi
import io.tima.core.network.GroupKeyRecoveryApi
import io.tima.core.network.GroupKeysApi
import io.tima.core.network.GroupsApi
import io.tima.core.network.KeysApi
import io.tima.core.media.Media
import io.tima.core.network.UsersApi
import io.tima.domain.chat.ContactDiscovery
import io.tima.domain.chat.Friends
import io.tima.domain.account.Profile
import io.tima.domain.account.ConfirmDeviceLink
import io.tima.core.network.AppVersionApi
import io.tima.core.network.ProblemsOverHttp
import io.tima.domain.account.MyDevices
import io.tima.domain.account.TransfersApi
import io.tima.domain.account.VirtualsApi

/**
 * Порты композиции: что экраны и подсистемы берут из сети.
 *
 * ── ЗАЧЕМ ЭТО ВМЕСТО ОДНОГО КЛАССА `Сеть` ───────────────────────────────────
 *
 * `Сеть` — двенадцать публичных свойств, и каждое новое окно добавляет туда
 * тринадцатое. Пока экранов было три, это выглядело удобно; на семи оказывается,
 * что окно «состав группы» видит транспорт личных сообщений, а окно «устройства» —
 * escrow. Видит не по нужде, а потому что ему передали всё.
 *
 * Порт называет, что нужно ИМЕННО ЭТОМУ куску приложения. Новый раздел объявляет
 * свой порт и получает свои три-четыре ручки; понадобилось больше — значит шов
 * недоделан, и чинится шов, а не расширяется порт.
 *
 * `Сеть` реализует все три и остаётся внутри композиции: наружу торчат порты.
 */

/** Личные переписки: найти собеседника, назвать автора, попросить ключ группы. */
interface ChatPorts {
    /** Кто скрывается за номером телефона. */
    val directory: UsersApi

    /** История личных переписок и просьба о их ключах («сообщение недоступно, запросить»). */
    val history: io.tima.core.network.HistoryApi

    /** Удаление сообщения у всех (Решения §8). */
    val removal: io.tima.domain.chat.RemoteDelete

    /** Закреплённое сообщение (ПЛАН-(ЗО) ЗО3). */
    val pins: io.tima.domain.chat.RemotePins

    /** Описание — сообщения уровня 0 и суперсообщение (ПЛАН-(ЗО) ЗО4–ЗО5). */
    val showcase: io.tima.core.network.ShowcaseOverHttp

    /** Эмоции, пальцы, настройки «Описания» (ПЛАН-(СЦ) §1.18, СЦ37–СЦ40). */
    val reactions: io.tima.core.network.ReactionsOverHttp

    /** Комментарии к сообщению уровня 0 группы или сообщества (§1.18, 11): `group` или `community`. */
    fun level0Comments(kind: String): io.tima.domain.chat.PostComments

    /** Сообщение по номеру — вставленное, подкладка, переход (Решения §11.3–§11.4). */
    val byNumber: io.tima.core.network.MessageByNumberOverHttp

    /**
     * Сверка книги: кто из этих номеров в TIMa (Д4).
     *
     * Здесь, а не отдельным портом: сверка нужна вкладке «Контакты», и та же вкладка
     * живёт в окне «Телефон» рядом с перепиской.
     */
    val discovery: ContactDiscovery

    /**
     * Друзья: добавить и убрать (Д1б, Д7).
     *
     * Здесь же, а не отдельным портом: друзьями становятся из книги, и книга живёт в
     * этом же окне.
     */
    val friends: Friends

    /** Свой профиль: имя и ник (Д8). */
    val profile: Profile

    /** Медиа-хранилище: аватары авторов в переписке и свой аватар. */
    val media: Media

    /**
     * Недостающие версии группового ключа: попросить и отдать.
     *
     * Нужен окну переписки, потому что «сообщение не читается» чинится именно
     * отсюда — просьбой к тому, у кого ключ есть.
     */
    val keyRecovery: GroupKeyRecoveryApi

    /**
     * Сужение круга у уже отправленного сообщения (ADR-0019 §6).
     *
     * Здесь, а не в [GroupPorts]: сужают из окна переписки, глядя на саму реплику, — там
     * же, где видна её метка. Состав группы к этому отношения не имеет.
     */
    val messageLevels: MessageLevels

    /**
     * Страница человека: перенос к себе и чтение ленты.
     *
     * Здесь же, а не отдельным портом: «добавить себе» нажимают из окна переписки, глядя
     * на саму реплику, и страница — то место, куда это ведёт.
     */
    val pages: UserPages

    /** Стена (ПЛАН-(ОЛ)): лист, подписчики, подписка, друзья, лента друзей. Умолчание — `null` (проверки). */
    val walls: io.tima.domain.chat.Walls?
        get() = null

    /** Своя запись на странице — редактором (Решения §10.2). Умолчание — писать некуда (проверки). */
    val pagePosts: io.tima.domain.chat.PagePosts
        get() = io.tima.domain.chat.PagePosts { _, _, _ -> io.tima.domain.chat.PublishStep.Refused("no_page_posts") }

    /**
     * Разговор под записью: комментарии канала и страницы (ADR-0024).
     *
     * Здесь же, а не отдельным портом: комментарии открывают из ленты, глядя на запись, —
     * там же, где стоит перенос к себе. Отдельный порт означал бы второй способ добраться
     * до того же канала.
     */
    val comments: PostComments

    /** Выключатели обсуждения: канал целиком и одна запись (ADR-0024 §6). */
    val commentSwitches: CommentSwitches

    /**
     * Сигналинг звонка: начать, ответить, завершить (ПЛАН-(З)-ЗВОНКОВ §0).
     *
     * Только сигналинг. Медиа приходит другим путём — движком от платформы: у него свой
     * `Context` и своя библиотека, и общий код их не видит.
     */
    val calls: Calls

    /**
     * Журнал звонков с сервера (Ж1) — **источник правды**, в отличие от местной копии.
     *
     * Отдельным портом от [calls], хотя ручка соседняя. Тот — про звонок, который идёт;
     * этот — про прошлое, и нужен он экрану, а не разговору.
     */
    val callHistory: CallHistory

    /** Создание канала — мастер создания (ПЛАН-(СО)-СООБЩЕСТВ С5). */
    val channels: Channels

    /** Сообщества: создание, страница, связывание готового. */
    val communities: Communities

    /** Страна и язык в профиле (ПЛАН-(Я)-ЯЗЫКА Я7): ими сервер штампует запись. */
    val locales: PersonLocales

    /** Приглашения и «секретная» у сущностей (ПЛАН-(СЦ) СЦ2). */
    val invites: io.tima.core.network.InvitesOverHttp

    /** Владение по ключу личности (ПЛАН-(СЦ) §6, СЦ11). */
    val ownership: io.tima.core.network.OwnershipOverHttp

    /** Переписка «сущность — человек» (ПЛАН-(СЦ) §1.9, СЦ15). */
    val threads: io.tima.core.network.ThreadsOverHttp

    /** Звуковые чаты сообществ (ПЛАН-(СЦ) СЦ7). */
    val voiceChats: io.tima.core.network.VoiceChatsOverHttp
}

/** Группы: создание, состав, ротация ключа при смене состава. */
interface GroupPorts {
    val groups: GroupsApi
    val directory: UsersApi

    /** Ключи устройств участников: на них заворачивается новый групповой ключ. */
    val keys: KeysApi

    /** Ключ эпохи: escrow-блоб выпускается вместе с версией ключа (ADR-0004). */
    val escrow: EscrowApi

    /** Выпуск версии ключа и выдача обёрток. */
    val groupKeys: GroupKeysApi

    /**
     * Передача уже существующей версии тому, кому её не выдавали.
     *
     * Отдельно от [ключиГрупп], потому что это другая работа: там выпуск новой
     * версии, здесь — раздача старой по просьбе.
     */
    val groupKeyRecovery: GroupKeyRecoveryApi

    /**
     * Доступ к закрытым записям: просьбы и выдача (ADR-0019, третий круг).
     *
     * В портах группы, а не переписки: доступ открывает админ, глядя на состав, и живёт
     * это подокно рядом с участниками.
     */
    val access: AccessPort
}

/** Устройства: список, отключение, платформа, подтверждение привязки. */
interface DevicePorts {
    val myFleet: MyDevices

    /**
     * Какая версия лежит на сервере — для вкладки «Обновление».
     *
     * Ручка публичная, токена не требует: спросить должно и устройство, на котором ещё
     * не вошли. Живёт среди портов устройств, потому что спрашивают о версии там же, где
     * смотрят, чем читают, — в настройках.
     */
    val appVersion: AppVersionApi

    /**
     * Отправка отчётов о проблеме (ПЛАН-(Б)-ОТЛАДКИ.md, Б3).
     *
     * Токен внутри необязателен: отчёт принимается и без входа — «не могу войти» это
     * самая частая жалоба, и требовать для неё авторизацию значит её не услышать.
     */
    val problems: ProblemsOverHttp

    /** Объявление платформы серверу: телефон это или ПК (key-lifecycle.md §2). */
    val devices: DevicesApi

    /**
     * Виртуальные аккаунты: завести и перечислить свои (ПЛАН-(Д)-КОНТАКТОВ.md, Д10, Д11).
     *
     * Здесь, а не в [ChatPorts]: виртуальный аккаунт — отдельный пользователь, и заводят
     * его тем же ключом личности, которым подтверждают устройства. К переписке это
     * отношения не имеет: у нового аккаунта её ещё нет вовсе.
     */
    val virtuals: VirtualsApi

    /**
     * Передача виртуального аккаунта другому человеку (Д12).
     *
     * Рядом с [virtuals] и по той же причине: это распоряжение аккаунтом, а не переписка.
     */
    val transfers: TransfersApi

    /**
     * Подтверждение привязки требует ключа ЭТОГО устройства: подпись над данными из
     * кода делается им, а живёт он в хранилище платформы, а не в сети.
     */
    fun linkConfirmation(identity: DeviceIdentity, signingKey: ByteArray? = null): ConfirmDeviceLink
}

/**
 * Какая сборка работает.
 *
 * **Поток обязателен, и он не для красоты.** Номера версий сравнимы только внутри одного
 * потока сборок: v1 дошла до `version_code` 24, v2 начала заново, и сравнение чисел без
 * потока предложило бы человеку с v2 поставить поверх себя прошлогоднюю v1.
 *
 * Значения порождаются сборкой из `gradle.properties` — одно место на Android и ПК.
 * Умолчание пустое: проверкам и снимкам версия не нужна, а выдуманная версия в тесте
 * однажды доедет до экрана.
 */
data class Build(
    val name: String = "",
    val code: Int = 0,
    val stream: String = "",
)
