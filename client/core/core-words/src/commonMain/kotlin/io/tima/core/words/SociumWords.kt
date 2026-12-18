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

object RussianSociumWords : SociumWords {
    override val personalGroup = "личная группа"
    override val publicGroup = "публичная группа"
    override val secretGroup = "секретная группа"
    override val publicChannel = "публичный канал"
    override val channel = "канал"
    override val secretChannel = "секретный канал"
    override val community = "сообщество"
    override val secretCommunity = "секретное сообщество"
    override val voiceChat = "звуковой чат"
    override val secret = "Секретная"
    override val secretAbout = "не находится в поиске и лентах, войти можно только по приглашению"
    override val invite = "Пригласить"
    override val invited = "Приглашение отправлено"
    override val inviteAccept = "Принять"
    override val inviteDecline = "Отказаться"
    override val inviteAccepted = "Вы приняли приглашение"
    override val inviteDeclined = "Вы отказались"
    override val inviteGone = "Приглашения уже нет"
    override val invitesTitle = "Приглашения"
    override fun inviteCard(title: String) = "Приглашение: $title"
    override val subscribed = "Подписан"
    override val notSubscribed = "Не подписан"
    override val member = "Участник"
    override val pillOwner = "Владелец"
    override val pillAdmin = "Админ"
    override val pillModerator = "Модератор"
    override val notMember = "Не участник"
    override val notifyOn = "Уведомления включены"
    override val notifyOff = "Уведомления выключены"
    override val notifyBlocked = "Уведомления заблокированы"
    override val showLevels = "Показывать уровень сообщений"
    override val tabAbout = "Описание"
    override val tabMembers = "Участники"
    override val tabSubscribers = "Подписчики"
    override val excludeSubscriber = "Исключить"
    override val excludeSure = "Точно исключить?"
    override val subscribersNone = "Подписчиков пока нет"
    override val notifyEntitySection = "Новое в сущности"
    override val notifyThreadSection = "Сообщения от сущности мне"
    override val notifyThreadOfCommunity = "Это переписка с сообществом, в которое входит эта сущность"
    override val wordOn = "Включены"
    override val wordOff = "Выключены"
    override val wordSilent = "Без уведомления"
    override val wordBlocked = "Заблокированы"
    override val notifyThreadHint = "Заблокированы — вам отсюда писать не смогут, а вы сможете"
    override val notifyEntityNeedsJoin = "Доступно после вступления или подписки"
    override val messagesBlockedMark = "сообщения заблокированы"
    override val tabContent = "Содержимое"
    override val contentPhotos = "Фото"
    override val contentVideo = "Видео"
    override val contentMusic = "Музыка"
    override val contentVoice = "Голосовые"
    override val contentFiles = "Файлы"
    override val contentLinks = "Ссылки"
    override val contentCollecting = "Собирается…"
    override val contentEmpty = "Здесь пока ничего нет"
    override val contentFromPhone = "Только то, что есть на этом устройстве: пролистайте переписку вверх — старое добавится"
    override val showInChat = "Показать в переписке"
    override val showMembers = "Показывать участников"
    override val showMembersHint = "Участники видят список имён, без ролей. В группе состав и так виден по авторам сообщений"
    override val banSubscriber = "Забанить"
    override val banSure = "Точно забанить?"
    override val unbanSubscriber = "Снять бан"
    override val bannedTitle = "Забанены"
    override val staffAdmins2 = "Админы"
    override val roleAdminShort = "админ"
    override val roleModeratorShort = "модератор"
    override val writeSuper = "Написать суперсообщение"
    override val writeLevelZero = "Написать сообщение уровня 0"
    override val superMark = "суперсообщение"
    override val editMessage = "Править"
    override val deleteMessage = "Удалить"
    override val deleteSure = "Точно удалить?"
    override val levelZeroNone = "Сообщений уровня 0 пока нет"
    override val makeSuper = "Сделать суперсообщением"
    override val unsetSuper = "Снять суперсообщение"
    override val slowModeComments = "Медленный режим комментариев"
    override val slowOff = "выкл"
    override val editingTitle = "Правка сообщения"
    override val saveEdit = "Сохранить"
    override val findTitle = "Найти"
    override val findHint = "Слово из сообщения"
    override val findAbout = "Ищется в сообщениях, которые есть на этом телефоне, и в сообщениях уровня 0"
    override val findReading = "Читаем сообщения…"
    override val findNothing = "Ничего не нашлось"
    override val commentsWord = "Комментарии"
    override val superHides = "Суперсообщение скрывает остальные сообщения уровня 0, если оно есть"
    override val settingsTitle = "Настройки"
    override val channelMore = "Ещё"
    override val pageMore = "Ещё"
    override val searchHint = "Название, имя или описание"
    override val searchAll = "Все"
    override val searchGroups = "Группы"
    override val searchChannels = "Каналы"
    override val searchCommunities = "Сообщества"
    override val searchMine = "Мои"
    override val searchFound = "В каталоге"
    override val searchShort = "Наберите хотя бы две буквы"
    override val searchOffline = "Нет связи — ищем только среди своих"
    override val searchNothing = "Ничего не нашлось"
    override val linkNameHint = "Имя для ссылки — необязательно"
    override val linkNameAbout = "Ссылка будет tim-a.ru/e/имя. От 15 до 32 знаков: латиница, цифры, «_». Задаётся один раз."
    override val linkNameBad = "Имя для ссылки: от 15 до 32 знаков — латиница, цифры, «_»"
    override val linkNameTaken = "Это имя для ссылки уже занято"
    override val linkNameUnchecked = "Нет связи — не проверить, свободно ли имя для ссылки"
    override val linkMissingTitle = "Ссылка"
    override val linkMissing = "Такой ссылки в TIMA нет"
    override val linkMissingAbout = "Проверьте адрес: после tim-a.ru/e/ стоит имя или код группы, канала или сообщества."
    override val linkOffline = "Нет связи — ссылку не проверить"
    override val shareOffline = "Нет связи — ссылку получить не удалось"
    override val threadPhoto = "Фото"
    override val threadFile = "Файл"
    override val threadEditor = "Редактор"
    override val threadSending = "Отправляется…"
    override val tabManage = "Управление"
    override val write = "Написать"
    override val share = "Поделиться"
    override val leave = "Выйти"
    override val unsubscribe = "Отписаться"
    override val transferTitle = "Передать владение"
    override val transferAbout = "Выберите, кому передать: принять может модератор и выше (в сообществе — админ). Вы станете участником."
    override val transferNeedsOldKey = "Передать можно ключом, которым владение получено. Введите прежнюю секретную фразу."
    override val transferNoCandidates = "Некому передать: назначьте модератора (в сообществе — админа)"
    override val transferSent = "Предложение отправлено, ждёт ответа 30 минут"
    override val transferWithdraw = "Отозвать предложение"
    override fun transferPending(to: String) = "Ждёт ответа: $to"
    override fun ownershipOffered(title: String, from: String) = "Вам передают владение «$title» от $from"
    override val ownershipAccepted = "Вы владелец"
    override val phraseHint = "12 слов секретной фразы"
    override val phraseAbout = "Подпись — вашей секретной фразой. Фраза не уходит с устройства и не сохраняется."
    override val badPhrase = "Фраза не та"
    override val offerDropped = "Три неверные фразы — предложение погашено"
    override val receiverRole = "Принять может модератор и выше (в сообществе — админ)"
    override val ownColorTitle = "Цвет названия своей роли"
    override val ownColorAbout = "где вы владелец, админ или модератор — название в строке этим цветом"
    override val ownColorDefault = "По умолчанию — зелёный"
    override val notifyTitle = "Уведомления"
    override val manageMain = "Основное"
    override val manageMainAbout = "аватар, название, «секретная»"
    override val manageRoles = "Роли"
    override val manageRolesAbout = "назначить и снять"
    override val manageRequests = "Заявки"
    override val manageRequestsAbout = "просят вступить"
    override val manageAccess = "Доступ"
    override val manageAccessAbout = "уровень 3 и сроки"
    override val manageMessages = "Сообщения"
    override val manageMessagesAbout = "суперсообщение, закреплённые"
    override val manageVoice = "Звуковые чаты"
    override val manageVoiceAbout = "создать, настройки, список"
    override val manageAppeals = "Обращения"
    override val manageAppealsAbout = "переписка с людьми, «Принимать сообщения»"
    override val manageDanger = "Опасное"
    override val manageDangerAbout = "передать владение, удалить"
    override val titleHint = "Название"
    override val aboutHint = "Описание — видно всем, можно оставить пустым"
    override val save = "Сохранить"
    override val saved = "Сохранено"
    override val deleteEntity = "Удалить"
    override val deleteAbout = "Удаление — через месяц: до тех пор его можно отменить, а всё живёт как прежде"
    override val cancelDeletion = "Отменить удаление"
    override fun willBeDeleted(date: String) = "Будет удалена $date"
    override val answersEmpty = "Вам пока никто не ответил и вы никому не писали"
    override val answersAll = "Все"
    override val answersReplies = "Ответы"
    override val answersThreads = "Переписки"
    override val answersThread = "Переписка"
    override val answersOurs = "наше сообщение"
    override val entityRepliesCaption = "Ответы на ваши комментарии"
    override val branchRepliesCaption = "Ответы и новое в ветках"
    override val groupAnswersCaption = "Ответы и упоминания"
    override val cardOpen = "Открыть"
    override val cardJoin = "Вступить"
    override val cardSubscribe = "Подписаться"
    override fun answeredTimes(n: Int) = "Ответили $n"
    override val notAccepting = "Сущность не принимает сообщения"
    override val threadBlocked = "Сообщения заблокированы"
    override val peopleLimit = "Сегодня уже написали пятерым — больше нельзя до завтра"
    override val writeHint = "Сообщение"
    override val send = "Отправить"
    override val acceptMessages = "Принимать сообщения"
    override fun peopleToday(n: Int, limit: Int) = "Сегодня написали: $n из $limit"
    override val blockedMark = "блок"
    override val blockPerson = "Заблокировать человека"
    override val unblockPerson = "Разблокировать"
    override val threadAbout = "Переписка с сущностью не шифруется: её читают те, кто за неё пишет"
    override val voiceHost = "ведущий"
    override val voicePaused = "На паузе: идёт звонок"
    override val voiceNoE2e = "Звук без сквозного шифрования, записи нет"
    override val voiceText = "Переписка"
    override val voiceTakeHost = "Стать ведущим"
    override val micOn = "Включить микрофон"
    override val micOff = "Выключить микрофон"
    override val soundOn = "Включить звук"
    override val soundOff = "Выключить звук"
    override val voiceChats = "Звуковые чаты"
    override val voiceNewHint = "Название звукового чата"
    override val voiceCreate = "Создать"
    override val voiceAllowMute = "Участники могут выключать микрофон и звук"
    override val voiceHostAllowed = "Ведущий разрешён"
    override val voiceHostKicks = "Ведущий может выгонять"
    override val voiceFull = "Звуковой чат полон"
    override val voiceKicked = "Вас выгнали из этого разговора"
    override fun voiceInside(n: Int) = "внутри: $n"
    override fun communityLinkLine(channel: Boolean, title: String, linked: Boolean) = when {
        channel && linked -> "Канал внесён в сообщество «$title»"
        channel -> "Канал вынут из сообщества «$title»"
        linked -> "Группа внесена в сообщество «$title»"
        else -> "Группа вынута из сообщества «$title»"
    }
    override fun voicePinRooms(rooms: Int, talking: Int) =
        "$rooms " + ruPlural(rooms, "чат", "чата", "чатов") + if (talking > 0) " · сейчас говорят $talking" else ""
    override fun voicePinMine(now: Int, max: Int) = "вы в чате · $now из $max"
    override fun voiceRoomState(now: Int, max: Int) = if (now > 0) "сейчас $now · всего может $max" else "никого · всего может $max"
    override val voiceYouHere = "вы здесь"
    override val voiceRoomFull = "заполнен"
    override val voiceNoRooms = "Звуковых чатов пока нет"
    override val manageComposition = "Состав"
    override val manageCompositionAbout = "внести своё, вынуть, порядок в папке"
    override val compositionInFolder = "В папке — в этом порядке"
    override val compositionOrderNotSaved = "Порядок не сохранён — нет связи"
    override fun voiceMax(n: Int) = "наибольшее число участников: $n"
    override val pinnedGroup = "Закреплена группа сообщений."
    override val pinsDefaultTitle = "Группа сообщений"
    override val pinsDeleteGroup = "Удалить группу"
    override val pinsDeleteSome = "Удалить сообщения"
    override val pinsAdd = "Добавить"
    override val pinsReplace = "Заменить"
    override val pinsClearAll = "Удалить все"
    override val pinsAlready = "Уже закреплено"
    override val pinsFull = "Закреплено 20 — уберите лишние"
    override val cancel = "Отмена"
    override fun pinsDeleteChosen(n: Int) = "Удалить выбранные: $n"
    override val makeModerator = "Сделать модератором"
    override val makeAdmin = "Сделать админом"
    override val makeMember = "Сделать участником"
    override val banDay = "Бан на сутки"
    override val roleLogTitle = "Журнал ролей"
    override val roleLogHint = "Роль назначается нажатием на участника во вкладке «Участники»."
    override val roleLogEmpty = "Записей пока нет"
    // «Вы добавили», но «Анна добавил(а)» (живой взгляд 2026-11-19: «Вы назначил(а)» резало слух).
    override fun roleLogAction(action: String, detail: String, mine: Boolean): String {
        val e = if (mine) "и" else "(а)"
        return when (action) {
            "add" -> "добавил$e"
            "remove" -> "исключил$e"
            "ban" -> "забанил$e на ${(detail.toLongOrNull() ?: 0) / 3600} ч:"
            "role" -> when (detail) {
                "admin" -> "назначил$e админом:"
                "moderator" -> "назначил$e модератором:"
                else -> "сделал$e участником:"
            }
            else -> action
        }
    }
    override val staffNobody = "Пока никого"
    override fun membersCount(n: Int) = "участников: $n"
    override fun notifyIn(kind: String, personal: Boolean, secret: Boolean) = "Уведомления в " + when (kind) {
        "channel" -> if (secret) "секретном канале" else if (personal) "канале" else "публичном канале"
        "community" -> if (secret) "секретном сообществе" else "сообществе"
        else -> if (secret) "секретной группе" else if (personal) "личной группе" else "публичной группе"
    }
    override fun messagesFrom(kind: String, personal: Boolean, secret: Boolean) = "Сообщения от " + when (kind) {
        "channel" -> if (secret) "секретного канала" else if (personal) "канала" else "публичного канала"
        "community" -> if (secret) "секретного сообщества" else "сообщества"
        else -> if (secret) "секретной группы" else if (personal) "личной группы" else "публичной группы"
    } + " мне"
    override fun slowLabel(sec: Int) = when {
        sec <= 0 -> slowOff
        sec < 60 -> "$sec с"
        sec < 3600 -> "${sec / 60} мин"
        else -> "${sec / 3600} ч"
    }
    override fun subscribersCount(n: Int) = "подписчиков: $n"
    override val you = "Вы"
    override val staffModerators = "Модераторы"
    override val staffAdmins = "Админы"
    override val staffRemove = "Снять"
    override val staffAdd = "Добавить"
    override val channelFeed = "Лента канала"
    override val channelAbout = "О канале"
    override val channelSettings = "Настройки канала"
    override val communitySettings = "Настройки сообщества"
    override val communityAbout = "О сообществе"
    override val rowSubscribed = "подписан"
    override val channelEmpty = "Записей пока нет"
    override val channelPostHint = "Новая запись"
    override val channelPublish = "Опубликовать"
    override fun channelComments(n: Int) = if (n > 0) "Комментарии: $n" else "Комментировать"
    override fun emotion(key: String) = when (key) {
        "approval" -> "Одобрение"
        "contempt" -> "Презрение"
        "laughter" -> "Смех"
        "pain" -> "Боль"
        "rage" -> "Ярость"
        "fear" -> "Страх"
        "interest" -> "Интерес"
        "boredom" -> "Скука"
        "calm" -> "Спокойствие"
        else -> key
    }
    override fun emotionAxis(axis: Int) = when (axis) {
        0 -> "Статус"
        1 -> "Разрядка"
        2 -> "Угроза"
        3 -> "Внимание"
        4 -> "Покой"
        else -> ""
    }
    override val rateTitle = "Оценка"
    override val rateHint = "одна эмоция · можно сменить"
    override val rateSubscribers = "Оценивают подписчики"
    override val rateSubscribeAbout = "Подпишитесь на канал — и сможете ставить эмоции и пальцы"
    override val rateAxis = "Ось"
    override val rateMine = "Ваш выбор"
    override val rateUnset = "Снять"
    override val rateGiven = "Уже поставили"
    override val voteUp = "Больше такого в моей ленте"
    override val voteDown = "Меньше такого в моей ленте"
    override val newRecords = "Новые записи"
    override val modeFeed = "Лента"
    override val modeArticle = "Статья"
    override val modeFeedAbout = "записи подряд"
    override val modeArticleAbout = "одна запись на экран"
    override val modeSwitch = "переключить"
    override val headerButton = "Показать кнопку в шапке"
    override val headerButtonAbout = "значок переключения перед «⋮» — для всех каналов"
    override val chooseMany = "Выбрать несколько"
    override val recordActions = "Действия с записью"
    override val recordPrev = "Предыдущая запись"
    override val recordNext = "Следующая запись"
    override val recordBack = "Назад — туда, откуда перешли"
    override val recordDown = "Вниз — к последней записи"
    override val commentsClosed = "Обсуждение закрыто"
    override val showcaseWhole = "Описание целиком"
    override val showcaseWholeHint = "Выключено — обрезкой: начало каждого сообщения с оформлением, нажатие — целиком"
    override val showcaseComments = "Комментарии к описанию"
    override val showcaseCommentsHint = "Нажатие на сообщение «Описания» открывает комментарии и оценку; пишут участники"
}

object EnglishSociumWords : SociumWords {
    override val personalGroup = "personal group"
    override val publicGroup = "public group"
    override val secretGroup = "secret group"
    override val publicChannel = "public channel"
    override val channel = "channel"
    override val secretChannel = "secret channel"
    override val community = "community"
    override val secretCommunity = "secret community"
    override val voiceChat = "voice chat"
    override val secret = "Secret"
    override val secretAbout = "not found in search or feeds; joining is by invitation only"
    override val invite = "Invite"
    override val invited = "Invitation sent"
    override val inviteAccept = "Accept"
    override val inviteDecline = "Decline"
    override val inviteAccepted = "You accepted the invitation"
    override val inviteDeclined = "You declined"
    override val inviteGone = "The invitation is no longer there"
    override val invitesTitle = "Invitations"
    override fun inviteCard(title: String) = "Invitation: $title"
    override val subscribed = "Subscribed"
    override val notSubscribed = "Not subscribed"
    override val member = "Member"
    override val pillOwner = "Owner"
    override val pillAdmin = "Admin"
    override val pillModerator = "Moderator"
    override val notMember = "Not a member"
    override val notifyOn = "Notifications on"
    override val notifyOff = "Notifications off"
    override val notifyBlocked = "Notifications blocked"
    override val showLevels = "Show message levels"
    override val tabAbout = "About"
    override val tabMembers = "Members"
    override val tabSubscribers = "Subscribers"
    override val excludeSubscriber = "Remove"
    override val excludeSure = "Remove for sure?"
    override val subscribersNone = "No subscribers yet"
    override val notifyEntitySection = "New posts here"
    override val notifyThreadSection = "Messages to me from here"
    override val notifyThreadOfCommunity = "This is the conversation with the community this belongs to"
    override val wordOn = "On"
    override val wordOff = "Off"
    override val wordSilent = "Without notification"
    override val wordBlocked = "Blocked"
    override val notifyThreadHint = "Blocked — they cannot write to you from here, but you still can write to them"
    override val notifyEntityNeedsJoin = "Available after joining or subscribing"
    override val messagesBlockedMark = "messages blocked"
    override val tabContent = "Content"
    override val contentPhotos = "Photos"
    override val contentVideo = "Video"
    override val contentMusic = "Music"
    override val contentVoice = "Voice"
    override val contentFiles = "Files"
    override val contentLinks = "Links"
    override val contentCollecting = "Collecting…"
    override val contentEmpty = "Nothing here yet"
    override val contentFromPhone = "Only what is on this device: scroll the conversation up to add older items"
    override val showInChat = "Show in conversation"
    override val showMembers = "Show members"
    override val showMembersHint = "Members see a list of names, without roles. In a group, authors of messages are visible anyway"
    override val banSubscriber = "Ban"
    override val banSure = "Ban for sure?"
    override val unbanSubscriber = "Unban"
    override val bannedTitle = "Banned"
    override val staffAdmins2 = "Admins"
    override val roleAdminShort = "admin"
    override val roleModeratorShort = "moderator"
    override val writeSuper = "Write a super message"
    override val writeLevelZero = "Write a level 0 message"
    override val superMark = "super message"
    override val editMessage = "Edit"
    override val deleteMessage = "Delete"
    override val deleteSure = "Delete for sure?"
    override val levelZeroNone = "No level 0 messages yet"
    override val makeSuper = "Make super message"
    override val unsetSuper = "Unset super message"
    override val slowModeComments = "Slow mode for comments"
    override val slowOff = "off"
    override val editingTitle = "Editing message"
    override val saveEdit = "Save"
    override val findTitle = "Find"
    override val findHint = "A word from a message"
    override val findAbout = "Searches the messages kept on this phone and the level 0 messages"
    override val findReading = "Reading messages…"
    override val findNothing = "Nothing found"
    override val commentsWord = "Comments"
    override val superHides = "A super message hides the other level 0 messages, if there is one"
    override val settingsTitle = "Settings"
    override val channelMore = "More"
    override val pageMore = "More"
    override val searchHint = "Title, name or description"
    override val searchAll = "All"
    override val searchGroups = "Groups"
    override val searchChannels = "Channels"
    override val searchCommunities = "Communities"
    override val searchMine = "Mine"
    override val searchFound = "In the catalog"
    override val searchShort = "Type at least two letters"
    override val searchOffline = "No connection — searching only your own"
    override val searchNothing = "Nothing found"
    override val linkNameHint = "Link name — optional"
    override val linkNameAbout = "The link will be tim-a.ru/e/name. 15 to 32 characters: Latin letters, digits, “_”. Set once."
    override val linkNameBad = "Link name: 15 to 32 characters — Latin letters, digits, “_”"
    override val linkNameTaken = "This link name is already taken"
    override val linkNameUnchecked = "No connection — can't check whether the link name is free"
    override val linkMissingTitle = "Link"
    override val linkMissing = "There is no such link in TIMA"
    override val linkMissingAbout = "Check the address: after tim-a.ru/e/ comes the name or code of a group, channel or community."
    override val linkOffline = "No connection — can't check the link"
    override val shareOffline = "No connection — couldn't get the link"
    override val threadPhoto = "Photo"
    override val threadFile = "File"
    override val threadEditor = "Editor"
    override val threadSending = "Sending…"
    override val tabManage = "Manage"
    override val write = "Write"
    override val share = "Share"
    override val leave = "Leave"
    override val unsubscribe = "Unsubscribe"
    override val transferTitle = "Transfer ownership"
    override val transferAbout = "Choose who receives it: a moderator or above (in a community, an admin). You will become a member."
    override val transferNeedsOldKey = "Ownership can be transferred only with the key it was received with. Enter your previous secret phrase."
    override val transferNoCandidates = "Nobody to transfer to: appoint a moderator (in a community, an admin)"
    override val transferSent = "Offer sent, waiting 30 minutes for an answer"
    override val transferWithdraw = "Withdraw the offer"
    override fun transferPending(to: String) = "Waiting for: $to"
    override fun ownershipOffered(title: String, from: String) = "$from is transferring \"$title\" to you"
    override val ownershipAccepted = "You are the owner"
    override val phraseHint = "12 words of the secret phrase"
    override val phraseAbout = "You sign with your secret phrase. It never leaves the device and is not stored."
    override val badPhrase = "Wrong phrase"
    override val offerDropped = "Three wrong phrases: the offer is cancelled"
    override val receiverRole = "Only a moderator or above (in a community, an admin) can accept"
    override val ownColorTitle = "Colour of your own roles"
    override val ownColorAbout = "where you are the owner, an admin or a moderator, the title is shown in this colour"
    override val ownColorDefault = "Default: green"
    override val notifyTitle = "Notifications"
    override val manageMain = "Main"
    override val manageMainAbout = "avatar, title, “secret”"
    override val manageRoles = "Roles"
    override val manageRolesAbout = "appoint and remove"
    override val manageRequests = "Requests"
    override val manageRequestsAbout = "asking to join"
    override val manageAccess = "Access"
    override val manageAccessAbout = "level 3 and terms"
    override val manageMessages = "Messages"
    override val manageMessagesAbout = "super message, pinned"
    override val manageVoice = "Voice chats"
    override val manageVoiceAbout = "create, settings, list"
    override val manageAppeals = "Appeals"
    override val manageAppealsAbout = "conversations with people, “Accept messages”"
    override val manageDanger = "Danger zone"
    override val manageDangerAbout = "transfer ownership, delete"
    override val titleHint = "Title"
    override val aboutHint = "Description — visible to everyone, may be left empty"
    override val save = "Save"
    override val saved = "Saved"
    override val deleteEntity = "Delete"
    override val deleteAbout = "Deletion happens in a month: until then it can be cancelled and everything works as before"
    override val cancelDeletion = "Cancel deletion"
    override fun willBeDeleted(date: String) = "Will be deleted on $date"
    override val answersEmpty = "Nobody has answered you yet and you have written to nobody"
    override val answersAll = "All"
    override val answersReplies = "Replies"
    override val answersThreads = "Conversations"
    override val answersThread = "Conversation"
    override val answersOurs = "our message"
    override val entityRepliesCaption = "Replies to your comments"
    override val branchRepliesCaption = "Replies and new in threads"
    override val groupAnswersCaption = "Replies and mentions"
    override val cardOpen = "Open"
    override val cardJoin = "Join"
    override val cardSubscribe = "Subscribe"
    override fun answeredTimes(n: Int) = "$n replies"
    override val notAccepting = "It does not accept messages"
    override val threadBlocked = "Messages are blocked"
    override val peopleLimit = "Already written to five people today — no more until tomorrow"
    override val writeHint = "Message"
    override val send = "Send"
    override val acceptMessages = "Accept messages"
    override fun peopleToday(n: Int, limit: Int) = "Written to today: $n of $limit"
    override val blockedMark = "blocked"
    override val blockPerson = "Block this person"
    override val unblockPerson = "Unblock"
    override val threadAbout = "Conversation with an entity is not end-to-end encrypted: those who write for it read it"
    override val voiceHost = "host"
    override val voicePaused = "Paused: a call is on"
    override val voiceNoE2e = "Sound is not end-to-end encrypted, nothing is recorded"
    override val voiceText = "Text"
    override val voiceTakeHost = "Become the host"
    override val micOn = "Turn microphone on"
    override val micOff = "Turn microphone off"
    override val soundOn = "Turn sound on"
    override val soundOff = "Turn sound off"
    override val voiceChats = "Voice chats"
    override val voiceNewHint = "Voice chat title"
    override val voiceCreate = "Create"
    override val voiceAllowMute = "Participants may turn microphone and sound off"
    override val voiceHostAllowed = "Host allowed"
    override val voiceHostKicks = "Host may remove people"
    override val voiceFull = "The voice chat is full"
    override val voiceKicked = "You were removed from this conversation"
    override fun voiceInside(n: Int) = "inside: $n"
    override fun communityLinkLine(channel: Boolean, title: String, linked: Boolean) =
        (if (channel) "The channel was " else "The group was ") + (if (linked) "added to" else "taken out of") + " the community “$title”"
    override fun voicePinRooms(rooms: Int, talking: Int) =
        "$rooms " + (if (rooms == 1) "chat" else "chats") + if (talking > 0) " · $talking talking now" else ""
    override fun voicePinMine(now: Int, max: Int) = "you're in the chat · $now of $max"
    override fun voiceRoomState(now: Int, max: Int) = if (now > 0) "now $now · up to $max" else "nobody · up to $max"
    override val voiceYouHere = "you're here"
    override val voiceRoomFull = "full"
    override val voiceNoRooms = "No voice chats yet"
    override val manageComposition = "Contents"
    override val manageCompositionAbout = "bring in your own, take out, order in the folder"
    override val compositionInFolder = "In the folder — in this order"
    override val compositionOrderNotSaved = "Order not saved — no connection"
    override fun voiceMax(n: Int) = "maximum participants: $n"
    override val pinnedGroup = "A group of messages is pinned."
    override val pinsDefaultTitle = "Message group"
    override val pinsDeleteGroup = "Delete the group"
    override val pinsDeleteSome = "Delete messages"
    override val pinsAdd = "Add"
    override val pinsReplace = "Replace"
    override val pinsClearAll = "Delete all"
    override val pinsAlready = "Already pinned"
    override val pinsFull = "20 pinned — remove some first"
    override val cancel = "Cancel"
    override fun pinsDeleteChosen(n: Int) = "Delete selected: $n"
    override val makeModerator = "Make moderator"
    override val makeAdmin = "Make admin"
    override val makeMember = "Make member"
    override val banDay = "Ban for a day"
    override val roleLogTitle = "Role log"
    override val roleLogHint = "To change a role, tap a member on the Members tab."
    override val roleLogEmpty = "No entries yet"
    override val staffNobody = "Nobody yet"
    override fun roleLogAction(action: String, detail: String, mine: Boolean) = when (action) {
        "add" -> "added"
        "remove" -> "removed"
        "ban" -> "banned for ${(detail.toLongOrNull() ?: 0) / 3600} h:"
        "role" -> when (detail) {
            "admin" -> "made admin:"
            "moderator" -> "made moderator:"
            else -> "made member:"
        }
        else -> action
    }
    override fun membersCount(n: Int) = "members: $n"
    override fun notifyIn(kind: String, personal: Boolean, secret: Boolean) = "Notifications in the " + when (kind) {
        "channel" -> if (secret) "secret channel" else if (personal) "channel" else "public channel"
        "community" -> if (secret) "secret community" else "community"
        else -> if (secret) "secret group" else if (personal) "personal group" else "public group"
    }
    override fun messagesFrom(kind: String, personal: Boolean, secret: Boolean) = "Messages to me from the " + when (kind) {
        "channel" -> if (secret) "secret channel" else if (personal) "channel" else "public channel"
        "community" -> if (secret) "secret community" else "community"
        else -> if (secret) "secret group" else if (personal) "personal group" else "public group"
    }
    override fun slowLabel(sec: Int) = when {
        sec <= 0 -> slowOff
        sec < 60 -> "$sec s"
        sec < 3600 -> "${sec / 60} min"
        else -> "${sec / 3600} h"
    }
    override fun subscribersCount(n: Int) = "subscribers: $n"
    override val you = "You"
    override val staffModerators = "Moderators"
    override val staffAdmins = "Admins"
    override val staffRemove = "Remove"
    override val staffAdd = "Add"
    override val channelFeed = "Channel feed"
    override val channelAbout = "About"
    override val channelSettings = "Channel settings"
    override val communitySettings = "Community settings"
    override val communityAbout = "About"
    override val rowSubscribed = "subscribed"
    override val channelEmpty = "No posts yet"
    override val channelPostHint = "New post"
    override val channelPublish = "Publish"
    override fun channelComments(n: Int) = if (n > 0) "Comments: $n" else "Comment"
    override fun emotion(key: String) = when (key) {
        "approval" -> "Approval"
        "contempt" -> "Contempt"
        "laughter" -> "Laughter"
        "pain" -> "Pain"
        "rage" -> "Rage"
        "fear" -> "Fear"
        "interest" -> "Interest"
        "boredom" -> "Boredom"
        "calm" -> "Calm"
        else -> key
    }
    override fun emotionAxis(axis: Int) = when (axis) {
        0 -> "Status"
        1 -> "Release"
        2 -> "Threat"
        3 -> "Attention"
        4 -> "Peace"
        else -> ""
    }
    override val rateTitle = "Rating"
    override val rateHint = "one emotion · can be changed"
    override val rateSubscribers = "Subscribers rate"
    override val rateSubscribeAbout = "Subscribe to the channel to add emotions and thumbs"
    override val rateAxis = "Axis"
    override val rateMine = "Your choice"
    override val rateUnset = "Remove"
    override val rateGiven = "Already given"
    override val voteUp = "More like this in my feed"
    override val voteDown = "Less like this in my feed"
    override val newRecords = "New posts"
    override val modeFeed = "Feed"
    override val modeArticle = "Article"
    override val modeFeedAbout = "posts one after another"
    override val modeArticleAbout = "one post per screen"
    override val modeSwitch = "switch"
    override val headerButton = "Show button in header"
    override val headerButtonAbout = "switch icon before «⋮» — for all channels"
    override val chooseMany = "Select several"
    override val recordActions = "Post actions"
    override val recordPrev = "Previous post"
    override val recordNext = "Next post"
    override val recordBack = "Back — to where you came from"
    override val recordDown = "Down — to the latest post"
    override val commentsClosed = "Comments closed"
    override val showcaseWhole = "Description in full"
    override val showcaseWholeHint = "Off — shortened: the start of each message with its formatting, tap — in full"
    override val showcaseComments = "Comments on description"
    override val showcaseCommentsHint = "Tapping a description message opens comments and rating; members write"
}

object SpanishSociumWords : SociumWords {
    override val personalGroup = "grupo personal"
    override val publicGroup = "grupo público"
    override val secretGroup = "grupo secreto"
    override val publicChannel = "canal público"
    override val channel = "canal"
    override val secretChannel = "canal secreto"
    override val community = "comunidad"
    override val secretCommunity = "comunidad secreta"
    override val voiceChat = "chat de voz"
    override val secret = "Secreto"
    override val secretAbout = "no aparece en búsquedas ni en feeds; solo se entra por invitación"
    override val invite = "Invitar"
    override val invited = "Invitación enviada"
    override val inviteAccept = "Aceptar"
    override val inviteDecline = "Rechazar"
    override val inviteAccepted = "Aceptaste la invitación"
    override val inviteDeclined = "La rechazaste"
    override val inviteGone = "La invitación ya no existe"
    override val invitesTitle = "Invitaciones"
    override fun inviteCard(title: String) = "Invitación: $title"
    override val subscribed = "Suscrito"
    override val notSubscribed = "No suscrito"
    override val member = "Miembro"
    override val pillOwner = "Dueño"
    override val pillAdmin = "Admin"
    override val pillModerator = "Moderador"
    override val notMember = "No es miembro"
    override val notifyOn = "Notificaciones activadas"
    override val notifyOff = "Notificaciones desactivadas"
    override val notifyBlocked = "Notificaciones bloqueadas"
    override val showLevels = "Mostrar nivel de mensajes"
    override val tabAbout = "Descripción"
    override val tabMembers = "Miembros"
    override val tabSubscribers = "Suscriptores"
    override val excludeSubscriber = "Expulsar"
    override val excludeSure = "¿Expulsar de verdad?"
    override val subscribersNone = "Aún no hay suscriptores"
    override val notifyEntitySection = "Novedades aquí"
    override val notifyThreadSection = "Mensajes para mí desde aquí"
    override val notifyThreadOfCommunity = "Es la conversación con la comunidad a la que pertenece"
    override val wordOn = "Activadas"
    override val wordOff = "Desactivadas"
    override val wordSilent = "Sin notificación"
    override val wordBlocked = "Bloqueados"
    override val notifyThreadHint = "Bloqueados: no podrán escribirte, pero tú sí podrás escribirles"
    override val notifyEntityNeedsJoin = "Disponible al unirse o suscribirse"
    override val messagesBlockedMark = "mensajes bloqueados"
    override val tabContent = "Contenido"
    override val contentPhotos = "Fotos"
    override val contentVideo = "Vídeo"
    override val contentMusic = "Música"
    override val contentVoice = "Voz"
    override val contentFiles = "Archivos"
    override val contentLinks = "Enlaces"
    override val contentCollecting = "Recopilando…"
    override val contentEmpty = "Aún no hay nada"
    override val contentFromPhone = "Solo lo que hay en este dispositivo: desplaza la conversación hacia arriba para añadir lo anterior"
    override val showInChat = "Mostrar en la conversación"
    override val showMembers = "Mostrar miembros"
    override val showMembersHint = "Los miembros ven una lista de nombres, sin roles. En un grupo, los autores de los mensajes se ven de todos modos"
    override val banSubscriber = "Vetar"
    override val banSure = "¿Vetar de verdad?"
    override val unbanSubscriber = "Quitar veto"
    override val bannedTitle = "Vetados"
    override val staffAdmins2 = "Administradores"
    override val roleAdminShort = "administrador"
    override val roleModeratorShort = "moderador"
    override val writeSuper = "Escribir supermensaje"
    override val writeLevelZero = "Escribir mensaje de nivel 0"
    override val superMark = "supermensaje"
    override val editMessage = "Editar"
    override val deleteMessage = "Eliminar"
    override val deleteSure = "¿Eliminar de verdad?"
    override val levelZeroNone = "Aún no hay mensajes de nivel 0"
    override val makeSuper = "Hacer supermensaje"
    override val unsetSuper = "Quitar supermensaje"
    override val slowModeComments = "Modo lento de comentarios"
    override val slowOff = "no"
    override val editingTitle = "Editando mensaje"
    override val saveEdit = "Guardar"
    override val findTitle = "Buscar"
    override val findHint = "Una palabra del mensaje"
    override val findAbout = "Busca en los mensajes guardados en este teléfono y en los de nivel 0"
    override val findReading = "Leyendo mensajes…"
    override val findNothing = "No se encontró nada"
    override val commentsWord = "Comentarios"
    override val superHides = "El supermensaje oculta los demás mensajes de nivel 0, si existe"
    override val settingsTitle = "Ajustes"
    override val channelMore = "Más"
    override val pageMore = "Más"
    override val searchHint = "Título, nombre o descripción"
    override val searchAll = "Todo"
    override val searchGroups = "Grupos"
    override val searchChannels = "Canales"
    override val searchCommunities = "Comunidades"
    override val searchMine = "Míos"
    override val searchFound = "En el catálogo"
    override val searchShort = "Escriba al menos dos letras"
    override val searchOffline = "Sin conexión — solo entre los suyos"
    override val searchNothing = "No se encontró nada"
    override val linkNameHint = "Nombre del enlace — opcional"
    override val linkNameAbout = "El enlace será tim-a.ru/e/nombre. De 15 a 32 caracteres: letras latinas, cifras, «_». Se fija una vez."
    override val linkNameBad = "Nombre del enlace: de 15 a 32 caracteres — letras latinas, cifras, «_»"
    override val linkNameTaken = "Este nombre de enlace ya está ocupado"
    override val linkNameUnchecked = "Sin conexión — no se puede comprobar si el nombre está libre"
    override val linkMissingTitle = "Enlace"
    override val linkMissing = "No existe ese enlace en TIMA"
    override val linkMissingAbout = "Revise la dirección: tras tim-a.ru/e/ va el nombre o el código de un grupo, canal o comunidad."
    override val linkOffline = "Sin conexión — no se puede comprobar el enlace"
    override val shareOffline = "Sin conexión — no se pudo obtener el enlace"
    override val threadPhoto = "Foto"
    override val threadFile = "Archivo"
    override val threadEditor = "Editor"
    override val threadSending = "Enviando…"
    override val tabManage = "Gestión"
    override val write = "Escribir"
    override val share = "Compartir"
    override val leave = "Salir"
    override val unsubscribe = "Cancelar suscripción"
    override val transferTitle = "Transferir la propiedad"
    override val transferAbout = "Elige a quién: puede aceptar un moderador o superior (en una comunidad, un administrador). Pasarás a ser miembro."
    override val transferNeedsOldKey = "Solo se transfiere con la clave con la que se recibió. Introduce tu frase secreta anterior."
    override val transferNoCandidates = "No hay a quién transferir: nombra un moderador (en una comunidad, un administrador)"
    override val transferSent = "Oferta enviada, espera respuesta 30 minutos"
    override val transferWithdraw = "Retirar la oferta"
    override fun transferPending(to: String) = "Esperando a: $to"
    override fun ownershipOffered(title: String, from: String) = "$from te transfiere «$title»"
    override val ownershipAccepted = "Eres el propietario"
    override val phraseHint = "12 palabras de la frase secreta"
    override val phraseAbout = "Firmas con tu frase secreta. No sale del dispositivo ni se guarda."
    override val badPhrase = "Frase incorrecta"
    override val offerDropped = "Tres frases incorrectas: la oferta se canceló"
    override val receiverRole = "Solo un moderador o superior (en una comunidad, un administrador) puede aceptar"
    override val ownColorTitle = "Color de tus roles"
    override val ownColorAbout = "donde eres propietario, administrador o moderador, el título va en este color"
    override val ownColorDefault = "Por defecto: verde"
    override val notifyTitle = "Notificaciones"
    override val manageMain = "Principal"
    override val manageMainAbout = "avatar, nombre, «secreto»"
    override val manageRoles = "Roles"
    override val manageRolesAbout = "asignar y quitar"
    override val manageRequests = "Solicitudes"
    override val manageRequestsAbout = "piden entrar"
    override val manageAccess = "Acceso"
    override val manageAccessAbout = "nivel 3 y plazos"
    override val manageMessages = "Mensajes"
    override val manageMessagesAbout = "supermensaje, fijados"
    override val manageVoice = "Chats de voz"
    override val manageVoiceAbout = "crear, ajustes, lista"
    override val manageAppeals = "Consultas"
    override val manageAppealsAbout = "conversaciones con personas, «Aceptar mensajes»"
    override val manageDanger = "Zona peligrosa"
    override val manageDangerAbout = "transferir la propiedad, eliminar"
    override val titleHint = "Nombre"
    override val aboutHint = "Descripción — visible para todos, puede quedar vacía"
    override val save = "Guardar"
    override val saved = "Guardado"
    override val deleteEntity = "Eliminar"
    override val deleteAbout = "Se elimina en un mes: hasta entonces se puede cancelar y todo funciona como antes"
    override val cancelDeletion = "Cancelar la eliminación"
    override fun willBeDeleted(date: String) = "Se eliminará el $date"
    override val answersEmpty = "Aún nadie te respondió y no escribiste a nadie"
    override val answersAll = "Todo"
    override val answersReplies = "Respuestas"
    override val answersThreads = "Conversaciones"
    override val answersThread = "Conversación"
    override val answersOurs = "nuestro mensaje"
    override val entityRepliesCaption = "Respuestas a sus comentarios"
    override val branchRepliesCaption = "Respuestas y novedades en hilos"
    override val groupAnswersCaption = "Respuestas y menciones"
    override val cardOpen = "Abrir"
    override val cardJoin = "Unirse"
    override val cardSubscribe = "Suscribirse"
    override fun answeredTimes(n: Int) = "$n respuestas"
    override val notAccepting = "No acepta mensajes"
    override val threadBlocked = "Mensajes bloqueados"
    override val peopleLimit = "Hoy ya se escribió a cinco personas: no más hasta mañana"
    override val writeHint = "Mensaje"
    override val send = "Enviar"
    override val acceptMessages = "Aceptar mensajes"
    override fun peopleToday(n: Int, limit: Int) = "Hoy se escribió a: $n de $limit"
    override val blockedMark = "bloq."
    override val blockPerson = "Bloquear a la persona"
    override val unblockPerson = "Desbloquear"
    override val threadAbout = "La conversación con una entidad no está cifrada de extremo a extremo: la leen quienes escriben por ella"
    override val voiceHost = "anfitrión"
    override val voicePaused = "En pausa: hay una llamada"
    override val voiceNoE2e = "El sonido no está cifrado de extremo a extremo, no se graba"
    override val voiceText = "Texto"
    override val voiceTakeHost = "Ser anfitrión"
    override val micOn = "Activar micrófono"
    override val micOff = "Silenciar micrófono"
    override val soundOn = "Activar sonido"
    override val soundOff = "Silenciar sonido"
    override val voiceChats = "Chats de voz"
    override val voiceNewHint = "Nombre del chat de voz"
    override val voiceCreate = "Crear"
    override val voiceAllowMute = "Los participantes pueden silenciar micrófono y sonido"
    override val voiceHostAllowed = "Anfitrión permitido"
    override val voiceHostKicks = "El anfitrión puede expulsar"
    override val voiceFull = "El chat de voz está lleno"
    override val voiceKicked = "Te expulsaron de esta conversación"
    override fun voiceInside(n: Int) = "dentro: $n"
    override fun communityLinkLine(channel: Boolean, title: String, linked: Boolean) =
        (if (channel) "El canal " else "El grupo ") + (if (linked) "entró en" else "salió de") + " la comunidad «$title»"
    override fun voicePinRooms(rooms: Int, talking: Int) =
        "$rooms " + (if (rooms == 1) "chat" else "chats") + if (talking > 0) " · hablan ahora $talking" else ""
    override fun voicePinMine(now: Int, max: Int) = "estás en el chat · $now de $max"
    override fun voiceRoomState(now: Int, max: Int) = if (now > 0) "ahora $now · hasta $max" else "nadie · hasta $max"
    override val voiceYouHere = "estás aquí"
    override val voiceRoomFull = "lleno"
    override val voiceNoRooms = "Aún no hay chats de voz"
    override val manageComposition = "Contenido"
    override val manageCompositionAbout = "añadir lo tuyo, sacar, orden en la carpeta"
    override val compositionInFolder = "En la carpeta — en este orden"
    override val compositionOrderNotSaved = "Orden no guardado — sin conexión"
    override fun voiceMax(n: Int) = "máximo de participantes: $n"
    override val pinnedGroup = "Hay un grupo de mensajes fijado."
    override val pinsDefaultTitle = "Grupo de mensajes"
    override val pinsDeleteGroup = "Eliminar el grupo"
    override val pinsDeleteSome = "Eliminar mensajes"
    override val pinsAdd = "Añadir"
    override val pinsReplace = "Reemplazar"
    override val pinsClearAll = "Eliminar todos"
    override val pinsAlready = "Ya fijado"
    override val pinsFull = "20 fijados: quita alguno"
    override val cancel = "Cancelar"
    override fun pinsDeleteChosen(n: Int) = "Eliminar seleccionados: $n"
    override val makeModerator = "Hacer moderador"
    override val makeAdmin = "Hacer administrador"
    override val makeMember = "Hacer miembro"
    override val banDay = "Bloquear un día"
    override val roleLogTitle = "Registro de roles"
    override val roleLogHint = "Para cambiar un rol, toca a un miembro en la pestaña Miembros."
    override val roleLogEmpty = "Aún no hay registros"
    override val staffNobody = "Nadie aún"
    override fun roleLogAction(action: String, detail: String, mine: Boolean) = when (action) {
        "add" -> "añadió a"
        "remove" -> "expulsó a"
        "ban" -> "bloqueó por ${(detail.toLongOrNull() ?: 0) / 3600} h a"
        "role" -> when (detail) {
            "admin" -> "hizo administrador a"
            "moderator" -> "hizo moderador a"
            else -> "hizo miembro a"
        }
        else -> action
    }
    override fun membersCount(n: Int) = "miembros: $n"
    override fun notifyIn(kind: String, personal: Boolean, secret: Boolean) = "Notificaciones en " + when (kind) {
        "channel" -> if (secret) "el canal secreto" else if (personal) "el canal" else "el canal público"
        "community" -> if (secret) "la comunidad secreta" else "la comunidad"
        else -> if (secret) "el grupo secreto" else if (personal) "el grupo personal" else "el grupo público"
    }
    override fun messagesFrom(kind: String, personal: Boolean, secret: Boolean) = "Mensajes para mí de " + when (kind) {
        "channel" -> if (secret) "el canal secreto" else if (personal) "el canal" else "el canal público"
        "community" -> if (secret) "la comunidad secreta" else "la comunidad"
        else -> if (secret) "el grupo secreto" else if (personal) "el grupo personal" else "el grupo público"
    }
    override fun slowLabel(sec: Int) = when {
        sec <= 0 -> slowOff
        sec < 60 -> "$sec s"
        sec < 3600 -> "${sec / 60} min"
        else -> "${sec / 3600} h"
    }
    override fun subscribersCount(n: Int) = "suscriptores: $n"
    override val you = "Usted"
    override val staffModerators = "Moderadores"
    override val staffAdmins = "Administradores"
    override val staffRemove = "Quitar"
    override val staffAdd = "Añadir"
    override val channelFeed = "Publicaciones del canal"
    override val channelAbout = "Acerca de"
    override val channelSettings = "Ajustes del canal"
    override val communitySettings = "Ajustes de la comunidad"
    override val communityAbout = "Acerca de"
    override val rowSubscribed = "suscrito"
    override val channelEmpty = "Aún no hay publicaciones"
    override val channelPostHint = "Nueva publicación"
    override val channelPublish = "Publicar"
    override fun channelComments(n: Int) = if (n > 0) "Comentarios: $n" else "Comentar"
    override fun emotion(key: String) = when (key) {
        "approval" -> "Aprobación"
        "contempt" -> "Desprecio"
        "laughter" -> "Risa"
        "pain" -> "Dolor"
        "rage" -> "Ira"
        "fear" -> "Miedo"
        "interest" -> "Interés"
        "boredom" -> "Aburrimiento"
        "calm" -> "Calma"
        else -> key
    }
    override fun emotionAxis(axis: Int) = when (axis) {
        0 -> "Estatus"
        1 -> "Descarga"
        2 -> "Amenaza"
        3 -> "Atención"
        4 -> "Reposo"
        else -> ""
    }
    override val rateTitle = "Valoración"
    override val rateHint = "una emoción · se puede cambiar"
    override val rateSubscribers = "Valoran los suscriptores"
    override val rateSubscribeAbout = "Suscríbete al canal para poner emociones y pulgares"
    override val rateAxis = "Eje"
    override val rateMine = "Tu elección"
    override val rateUnset = "Quitar"
    override val rateGiven = "Ya puestas"
    override val voteUp = "Más como esto en mi feed"
    override val voteDown = "Menos como esto en mi feed"
    override val newRecords = "Publicaciones nuevas"
    override val modeFeed = "Feed"
    override val modeArticle = "Artículo"
    override val modeFeedAbout = "publicaciones seguidas"
    override val modeArticleAbout = "una publicación por pantalla"
    override val modeSwitch = "cambiar"
    override val headerButton = "Mostrar botón en la cabecera"
    override val headerButtonAbout = "icono de cambio antes de «⋮» — para todos los canales"
    override val chooseMany = "Seleccionar varias"
    override val recordActions = "Acciones con la publicación"
    override val recordPrev = "Publicación anterior"
    override val recordNext = "Publicación siguiente"
    override val recordBack = "Atrás — a donde venías"
    override val recordDown = "Abajo — a la última publicación"
    override val commentsClosed = "Comentarios cerrados"
    override val showcaseWhole = "Descripción completa"
    override val showcaseWholeHint = "Apagado — recortada: el inicio de cada mensaje con su formato, toque — completa"
    override val showcaseComments = "Comentarios en la descripción"
    override val showcaseCommentsHint = "Tocar un mensaje de la descripción abre comentarios y valoración; escriben los miembros"
}
