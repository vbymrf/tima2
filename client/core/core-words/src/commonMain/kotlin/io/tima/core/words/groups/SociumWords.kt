package io.tima.core.words

/**
 * Слова Социума по единому плану (doc_mig/ПЛАН-(СЦ)-СОЦИУМА.md): типы сущностей, секретность, приглашения,
 * страница сущности и пузыри состояния.
 */
interface SociumWords {
    // Типы (СЦ2): словами — на странице и для чтения с экрана; в строке — значком.
    val personalGroup: String
    val publicGroup: String
    val secretGroup: String
    val publicChannel: String
    val channel: String
    val secretChannel: String
    val community: String
    val secretCommunity: String
    val voiceChat: String

    // Секретность (СЦ2).
    val secret: String
    val secretAbout: String

    // Приглашения (СЦ2).
    val invite: String
    val invited: String
    val inviteAccept: String
    val inviteDecline: String
    val inviteAccepted: String
    val inviteDeclined: String
    val inviteGone: String
    val invitesTitle: String
    fun inviteCard(title: String): String

    // Пузыри состояния страницы (§1.2, 6).
    val subscribed: String
    val notSubscribed: String
    val member: String

    /** Плашка в «Описании» у команды — роль вместо «Подписан» / «Участник» (заказчик 2026-11-30). */
    val pillOwner: String
    val pillAdmin: String
    val pillModerator: String
    val notMember: String
    val notifyOn: String
    val notifyOff: String
    val notifyBlocked: String
    val showLevels: String

    // Вкладки страницы (вариант В).
    val tabAbout: String
    val tabMembers: String

    /** Вкладка канала «Подписчики» и исключение (ПЛАН-(ВС) 16). */
    val tabSubscribers: String
    val excludeSubscriber: String
    val excludeSure: String
    val subscribersNone: String

    /** Девятый–одиннадцатый круг Социума (ПЛАН-(СЦ) СЦ16–СЦ23). */
    val notifyEntitySection: String
    val notifyThreadSection: String
    val notifyThreadOfCommunity: String
    val wordOn: String
    val wordOff: String
    val wordSilent: String
    val wordBlocked: String
    val notifyThreadHint: String
    val notifyEntityNeedsJoin: String
    val messagesBlockedMark: String
    val tabContent: String
    val contentPhotos: String
    val contentVideo: String
    val contentMusic: String
    val contentVoice: String
    val contentFiles: String
    val contentLinks: String
    val contentCollecting: String
    val contentEmpty: String
    val contentFromPhone: String
    val showInChat: String
    val showMembers: String
    val showMembersHint: String
    val banSubscriber: String
    val banSure: String
    val unbanSubscriber: String
    val bannedTitle: String
    val staffAdmins2: String
    val roleAdminShort: String
    val roleModeratorShort: String
    val writeSuper: String
    val writeLevelZero: String
    val superMark: String
    val editMessage: String
    val deleteMessage: String
    val deleteSure: String
    val levelZeroNone: String
    val makeSuper: String
    val unsetSuper: String
    val slowModeComments: String
    val slowOff: String
    val editingTitle: String
    val saveEdit: String
    val findTitle: String
    val findHint: String
    val findAbout: String
    val findReading: String
    val findNothing: String
    val commentsWord: String
    val superHides: String
    val settingsTitle: String
    val channelMore: String

    /** Последняя ячейка панели «Описания» (2026-12-09): лист остальных действий страницы. */
    val pageMore: String

    /** Имя сущности для ссылки (ПЛАН-(СЦ) §1.21, 2026-12-09): поле мастера создания и его подсказки. */
    val linkNameHint: String
    val linkNameAbout: String
    val linkNameBad: String
    val linkNameTaken: String
    val linkNameUnchecked: String

    /** Поиск «Социума» (ПЛАН-(СЦ) §1.22, 2026-12-09): поле, виды, заголовки, пустые случаи. */
    val searchHint: String
    val searchAll: String
    val searchGroups: String
    val searchChannels: String
    val searchCommunities: String
    val searchMine: String
    val searchFound: String
    val searchShort: String
    val searchOffline: String
    val searchNothing: String

    /** Ссылка TIMA, за которой ничего нет (2026-12-09), и «Поделиться» без связи. */
    val linkMissingTitle: String
    val linkMissing: String
    val linkMissingAbout: String
    val linkOffline: String
    val shareOffline: String
    val threadPhoto: String
    val threadFile: String
    val threadEditor: String
    val threadSending: String
    val tabManage: String
    val write: String
    val share: String
    val leave: String

    /** «Отписаться» — выход из канала подписчиком (2026-11-25). */
    val unsubscribe: String

    // Передача владения (СЦ11, §6.4).
    val transferTitle: String
    val transferAbout: String
    val transferNeedsOldKey: String
    val transferNoCandidates: String
    val transferSent: String
    val transferWithdraw: String
    fun transferPending(to: String): String
    fun ownershipOffered(title: String, from: String): String
    val ownershipAccepted: String
    val phraseHint: String
    val phraseAbout: String
    val badPhrase: String
    val offerDropped: String
    val receiverRole: String

    // Цвет названия своей роли (СЦ3, §1.2, 3).
    val ownColorTitle: String
    val ownColorAbout: String
    val ownColorDefault: String
    // Страница и «Управление» (СЦ4, СЦ5).
    val notifyTitle: String
    val manageMain: String
    val manageMainAbout: String
    val manageRoles: String
    val manageRolesAbout: String
    val manageRequests: String
    val manageRequestsAbout: String
    val joinAsksNone: String
    val joinAskDecline: String
    val manageAccess: String
    val manageAccessAbout: String
    val manageMessages: String
    val manageMessagesAbout: String
    val manageVoice: String
    val manageVoiceAbout: String
    val manageAppeals: String
    val manageAppealsAbout: String
    val manageDanger: String
    val manageDangerAbout: String
    val titleHint: String

    /** Описание сущности в «Основном» (ПЛАН-(ВС) 10): открытое, может отсутствовать. */
    val aboutHint: String
    val save: String
    val saved: String

    // Удаление с месяцем на отмену (СЦ14).
    val deleteEntity: String
    val deleteAbout: String
    val cancelDeletion: String
    fun willBeDeleted(date: String): String
    // Переписка «сущность — человек» (СЦ15).
    val answersEmpty: String

    /** Разделы «Общение → Ответы» (заказчик 2026-12-09, 1а): все вместе, ответы на комментарии, переписки. */
    val answersAll: String
    val answersReplies: String
    val answersThreads: String

    /** Подпись строки переписки с сущностью в «Ответах» — перед последним сообщением. */
    val answersThread: String

    /** Последнее в переписке — моё: вместо текста (2026-12-09). */
    val answersOurs: String

    /** Подпись шапки окна ответов в одной сущности (2026-12-09). */
    val entityRepliesCaption: String

    /** То же, когда среди строк есть новое в ветках комментариев (2026-12-18). */
    val branchRepliesCaption: String

    /** То же у группы, где отвечают и упоминают в переписке, а не в комментариях (ПЛАН-(УО)). */
    val groupAnswersCaption: String

    /** Кнопка карточки сущности в переписке (2026-12-09). */
    val cardOpen: String
    val cardJoin: String
    val cardSubscribe: String

    /** Сколько раз ответили под одним сообщением сущности — началом строки «Ответов» (1а): «Ответили 2 · имя». */
    fun answeredTimes(n: Int): String
    val notAccepting: String
    val threadBlocked: String
    val peopleLimit: String
    val writeHint: String
    val send: String
    val acceptMessages: String
    fun peopleToday(n: Int, limit: Int): String
    val blockedMark: String
    val blockPerson: String
    val unblockPerson: String
    val threadAbout: String
    // Звуковой чат (СЦ7).
    val voiceHost: String
    val voicePaused: String
    val voiceNoE2e: String
    val voiceText: String
    val voiceTakeHost: String
    val micOn: String
    val micOff: String
    val soundOn: String
    val soundOff: String
    val voiceChats: String
    val voiceNewHint: String
    val voiceCreate: String
    val voiceAllowMute: String
    val voiceHostAllowed: String
    val voiceHostKicks: String
    val voiceFull: String
    val voiceKicked: String
    fun voiceInside(n: Int): String

    /** Служебная строка о внесении и исключении (2026-12-10, «В2а»): «Группа внесена в сообщество «X»». */
    fun communityLinkLine(channel: Boolean, title: String, linked: Boolean): String

    /** Закрепление «Звуковые чаты» в папке сообщества (2026-12-10): сколько чатов и сколько в них сейчас говорят. */
    fun voicePinRooms(rooms: Int, talking: Int): String

    /** Закрепление, когда сидим в чате этого сообщества: «вы в чате · 4 из 10». */
    fun voicePinMine(now: Int, max: Int): String

    /** Строка списка звуковых чатов: «сейчас 4 · всего может 10», «никого · всего может 25». */
    fun voiceRoomState(now: Int, max: Int): String
    val voiceYouHere: String
    val voiceRoomFull: String
    val voiceNoRooms: String

    /** «Управление → Состав» сообщества (2026-12-10): внести, вынуть, порядок папки. */
    val manageComposition: String
    val manageCompositionAbout: String
    val compositionInFolder: String
    val compositionOrderNotSaved: String
    fun voiceMax(n: Int): String
    // Закреплённые группой (СЦ12).
    val pinnedGroup: String
    val pinsDefaultTitle: String
    val pinsDeleteGroup: String
    val pinsDeleteSome: String
    val pinsAdd: String
    val pinsReplace: String
    val pinsClearAll: String
    val pinsAlready: String
    val pinsFull: String
    val cancel: String
    fun pinsDeleteChosen(n: Int): String

    // Роли и бан (СЦ6).
    val makeModerator: String
    val makeAdmin: String
    val makeMember: String
    val banDay: String

    // Журнал ролей (СЦ6) и число участников (§4б п. 9).
    val roleLogTitle: String
    val roleLogHint: String
    val roleLogEmpty: String
    /** «добавил(а)», «назначил(а) модератором» … — между именем того, кто сделал, и того, с кем. */
    fun roleLogAction(action: String, detail: String, mine: Boolean = false): String
    val staffNobody: String
    fun membersCount(n: Int): String

    /** Медленный режим (СЦ21): «30 с», «5 мин», «1 ч»; 0 — «выкл». */
    fun slowLabel(sec: Int): String

    /**
     * «Настройки» страницы (ПЛАН-(СЦ) §1.14, 3): разделы видом сущности вместо слова «сущность». [kind] — group, channel,
     * community; [personal] — личная (не публичная); [secret] — секретная.
     */
    fun notifyIn(kind: String, personal: Boolean, secret: Boolean): String
    fun messagesFrom(kind: String, personal: Boolean, secret: Boolean): String
    fun subscribersCount(n: Int): String
    val you: String
    val staffModerators: String
    val staffAdmins: String
    val staffRemove: String
    val staffAdd: String

    // Лента канала (СЦ3).
    val channelFeed: String
    val channelAbout: String

    /** Лист «⋮» канала (ПЛАН-(ВС) 16). */
    val channelSettings: String

    /** Лист «⋮» сообщества (ПЛАН-(ВС) 15). */
    val communitySettings: String
    val channelEmpty: String
    val channelPostHint: String
    val channelPublish: String
    fun channelComments(n: Int): String
    val communityAbout: String
    /** Строка каталога: «подписан» — у канала и сообщества без роли (2026-11-20). */
    val rowSubscribed: String

    // ── Лента канала без пузыря, «Оценка», «Описание» (ПЛАН-(СЦ) §1.18, СЦ37–СЦ40) ──
    /** Название эмоции шкалы «Оценки» по ключу (approval…calm). */
    fun emotion(key: String): String
    /** Ось шкалы 0…4: Статус, Разрядка, Угроза, Внимание, Покой. */
    fun emotionAxis(axis: Int): String
    val rateTitle: String
    val rateHint: String

    /** Не подписчик нажал эмоции или палец (2026-11-25): заголовок и пояснение окна с «Подписаться». */
    val rateSubscribers: String
    val rateSubscribeAbout: String
    val rateAxis: String
    val rateMine: String
    val rateUnset: String
    val rateGiven: String
    val voteUp: String
    val voteDown: String
    val newRecords: String
    val modeFeed: String
    val modeArticle: String
    val modeFeedAbout: String
    val modeArticleAbout: String
    val modeSwitch: String
    val headerButton: String
    val headerButtonAbout: String
    val chooseMany: String
    val recordActions: String
    val recordPrev: String
    val recordNext: String
    val recordBack: String
    val recordDown: String
    val commentsClosed: String
    val showcaseWhole: String
    val showcaseWholeHint: String
    val showcaseComments: String
    val showcaseCommentsHint: String
}
