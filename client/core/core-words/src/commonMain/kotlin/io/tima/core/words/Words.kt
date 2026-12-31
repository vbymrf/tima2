package io.tima.core.words

import kotlin.concurrent.Volatile

/**
 * Словарь надписей (ПЛАН-(Я)-ЯЗЫКА Я1, Я2).
 *
 * ── ПОЧЕМУ СЛОВАРЬ НА KOTLIN, А НЕ ФАЙЛ РЕСУРСОВ ────────────────────────────
 *
 * У нас **тексты сидят в перечислениях**: имя пункта настроек одновременно ключ навигации
 * и надпись. Файл ресурсов такой случай обслуживает плохо, а компилятор, который ловит
 * пропущенный перевод, стоит дороже удобства переводчика — переводчика у нас нет вовсе,
 * переводит агент (решение заказчика 2026-09-08).
 *
 * Пропущенная надпись здесь **не собирается**, а не обнаруживается на экране.
 *
 * ── ПОЧЕМУ ГРУППАМИ, А НЕ ОДНИМ СПИСКОМ ─────────────────────────────────────
 *
 * Надписей около девятисот. Плоский список из девятисот имён невозможно ни прочитать, ни
 * перевести партиями: переводчик (то есть агент) берёт группу целиком и видит её словарь
 * рядом, а не ищет по алфавиту среди чужих слов.
 *
 * Группа = экран или подсистема, а не «строки поменьше»: так перевод одной части не
 * трогает другую, и партия Я2 совпадает с группой.
 *
 * ── ЧТО СЮДА НЕ КЛАДЁТСЯ ────────────────────────────────────────────────────
 *
 * **Журнал и коды журнала, отчёт о проблеме** — они инструмент чинящего, и переведённый
 * журнал перестаёт находиться поиском по коду.
 *
 * **Сообщения `require` и `error`** — они адресованы тому, кто чинит код, а не человеку с
 * телефоном. Их кириллица остаётся и в счётчике не участвует.
 */
interface Words {

    /** Двухбуквенный тег языка: `ru`, `en`, `es`. Он же лежит в настройках. */
    val tag: String

    /** Название языка на нём самом: так его узнают в списке, не зная текущего. */
    val ownName: String

    val common: CommonWords
    val settings: SettingsWords
    val appearance: AppearanceWords
    val comments: CommentWords
    val communities: CommunityWords
    val tabs: TabWords
    val wizard: WizardWords
    val auth: AuthWords
    /** Пин-код и вид «Секретной фразы и устройств» (ПЛАН-(ПН)). */
    val pin: PinWords
    /** Стена, лента друзей, «Подписки», «Сохранить на Стену» (ПЛАН-(ОЛ)-ЛЕНТ). */
    val wall: WallWords
    /** Редактор сообщений (РЕДАКТОР-СООБЩЕНИЙ §10). */
    val editor: EditorWords
    /** Закреплённое и окно «Описание» (ПЛАН-(ЗО)). */
    val showcase: ShowcaseWords
    /** Вид группы — где аватар автора (2026-10-07). */
    val groupLook: GroupLookWords
    val socium: SociumWords
    val suggest: SuggestWords
    val accountList: AccountListWords
    val chat: ChatWords
    val call: CallWords

    /** Групповой звонок (ПЛАН-(ГЗ)-ГРУППОВЫХ-ЗВОНКОВ). */
    val groupCall: GroupCallWords
    val callLog: CallLogWords
    val bench: BenchWords
    val book: BookWords
    val page: PageWords
    val social: SocialWords
    val update: UpdateWords
    val storage: StorageWords
    val windows: WindowWords
    val settings2: SettingsListWords
    val problem: ProblemWords
    val switching: SwitchingWords
    val trouble: TroubleWords
    val notices: NoticeWords
}

/**
 * Слова уведомлений — ПЛАН-(У)-УВЕДОМЛЕНИЙ.md, У5.
 *
 * Их всего три, и они **никогда не содержат сообщения**: решение заказчика 2026-09-24 —
 * показываем «кто и что», а зашифрованное человек увидит, открыв переписку.
 *
 * Свой набор, а не строки из `chat`: там слова для экрана, где уже видно, кто написал.
 * В шторке видно только эту строку, и она обязана быть понятной сама по себе.
 */
interface NoticeWords {
    /** Когда имя ещё не проверено подписью либо назвать человека нечем (У6). */
    val newMessage: String

    /** То же, но имя есть: оно идёт заголовком, а это — второй строкой. */
    val wroteToYou: String

    val incomingCall: String

    /**
     * Строка вкладки «Чаты» в шторке, когда новое от нескольких (ПЛАН-(ЖУ)-ЖУРНАЛА-УВЕДОМЛЕНИЙ.md,
     * ЖУ4): «Сообщения от 2 пользователей». Одна строка на вкладку, а не на сущность.
     */
    fun messagesFrom(people: Int): String

    /** Строка вкладки «Группы»: «Сообщения в 3 группах». */
    fun messagesInGroups(groups: Int): String

    /** Строка группы, когда новое в одной: заголовок — название группы. */
    val newInGroup: String
    /** Лично мне в группе (ПЛАН-(УО) УО-В3): заголовок — название группы, без текста. */
    val repliedToYou: String
    val mentionedYou: String
    /** То же в нескольких группах: «Вам ответили в 3 группах». */
    fun repliedInGroups(groups: Int): String
    /** Новое в канале — без текста поста (ПЛАН-(ОУ) решение 4). */
    val newInChannel: String
    fun postsInChannels(channels: Int): String

    /** Строка вкладки «Звонки», когда не дозвонились несколько: «Пропущенные звонки от 2 человек». */
    fun missedFrom(people: Int): String
}

/**
 * Беды, общие всему приложению (ПЛАН-(Я)-ЯЗЫКА, Я2-беды).
 *
 * «Нет связи» и «сервер отказал» приходят из десятка разных мест и обязаны звучать
 * одинаково: разные слова об одном и том же человек читает как разные поломки.
 *
 * `refused` подставляет причину **как она пришла с сервера** — она не переводится и
 * переводиться не может: это его слова, а не наши.
 */
interface TroubleWords {
    val offline: String
    /** Отказ сервера; код отказа (`device_unproven`) — словами, текст — как есть. */
    fun refused(reason: String): String
    /** Код отказа сервера словами (`ServerRefusals`); незнакомый — общими словами и с кодом. */
    fun reason(code: String): String
    val didNotReach: String
    fun retryIn(seconds: Int): String
    val noConnection: String
}

/**
 * Экран «Сообщить о проблеме» — то, что читает жалующийся.
 *
 * **Тело отчёта сюда не входит и не войдёт.** Факты об устройстве, снимок состояния и
 * журнал остаются по-русски всегда: их читает чинящий, а не тот, кто прислал отчёт
 * (ПЛАН-(Я)-ЯЗЫКА §4). Переведённый отчёт пришлось бы переводить обратно.
 */
interface ProblemWords {
    val whatHappened: String
    val describeHint: String
    val onlyYouKnow: String
    val whenBegan: String
    val today: String
    val thisWeek: String
    val earlier: String
    val whatAbout: String
    val kindMessages: String
    val kindCalls: String
    val kindLooks: String
    val kindOther: String
    val whatGoes: String
    val whatGoesAbout: String
    val crashesSentThemselves: String
    val watch: String
    val stateNow: String
    val whatHappenedLog: String
    val emptyDiary: String
    val reportSent: String
    val sending: String
    val send: String
    val writeAgainHow: String
    val reportNumber: String
    val nameItToSupport: String
    val willSendWhenOnline: String
    val willSendWhenOnlineAbout: String
    val couldNotSend: String
    val writeWhatHappened: String

    // ── Фото к отчёту (ПЛАН-(В)-ВИДЕО.md В6, В8) ────────────────────────────────
    val photos: String
    val photosAbout: String
    val addPhoto: String
    val removePhoto: String
    val photoNotImage: String
    /** Подпись под кадром собеседника, приложенным из окна 0. */
    val callFrame: String
    fun photosGo(count: Int): String
}

/** Переключатель окон: аккаунты, настройки и неотправленное. */
interface SwitchingWords {
    val accounts: String
    val notSent: String
    val virtualAccount: String
    /** «Добавить» в сетке аккаунтов панели переходов — заводит виртуальный аккаунт (2026-10-07). */
    val addAccount: String
    val settingsHelpBugs: String
    val notSentSection: String
    fun waiting(howMany: Int): String
    val waitingAbout: String
    val waitForSending: String
    val leaveNow: String
}

/**
 * Имена окон: длинное для переключателя и рейки, короткое для собственной шапки.
 *
 * Два имени одного окна — решение макета (`интерфейс.md §1`), и разводить их по разным
 * местам нельзя: разошедшись, они дают окно, называющееся по-разному в двух местах
 * одного экрана.
 */
interface WindowWords {
    /** Окно 0 — звонок. Временное: его видно, только пока звонок идёт. */
    val call: WindowName
    val phone: WindowName
    val social: WindowName
    val media: WindowName
    val activity: WindowName
    val page: WindowName

    /** Окно стенда. Временное: его видно, только пока включён испытательный режим. */
    val bench: WindowName

    /** Подсказка к панели перехода (ПЛАН-(ВО) ВО8): что это, как убрать, кнопки. */
    val navTipTitle: String
    val navTipText: String
    val navTipHow: String
    val navTipOk: String
    val navTipSettings: String

    /** Пункт настроек «Главное окно» (ПЛАН-(ВО) ВО5). */
    val mainSample: String
    val mainLayout: String
    val mainHeaderFixed: String
    val areaTabs: String
    val areaSections: String
    val areaContent: String
    val areaNav: String
    val navShown: String
    val navHidden: String
    val transitionsTitle: String
    val arrivePanel: String
    val arriveSwitcher: String
    val arriveSwipe: String
    val arriveRail: String
    val arrivePoint: String
    val arriveStart: String
    val transitionsAbout: String

    /** Пометка у окна, в котором человек сейчас: цвет здесь занят навигацией. */
    fun youAreHere(about: String): String
    fun cameFrom(window: String): String
    fun cameFromTab(window: String, tab: String): String
}

/**
 * Три имени одного окна — вместе, а не тремя списками.
 *
 * Держать их порознь значит однажды получить окно, которое в переключателе называется
 * одним словом, а в собственной шапке другим. Здесь они физически рядом, и разойтись им
 * негде.
 */
data class WindowName(
    /** Длинное: переключатель окон и рейка. */
    val full: String,
    /** Короткое: собственная шапка окна. «Социум» вместо «Социальная лента». */
    val short: String,
    /** Что внутри — строкой под названием. */
    val about: String,
)

/** Список настроек: четыре группы и их пункты. */
interface SettingsListWords {
    val settings: String
    val groupAccount: String
    val groupApplication: String
    val groupBlogger: String
    val groupHelp: String

    val itemProfile: String
    val itemDevices: String
    val itemNotifications: String
    val itemPermissions: String
    val permMicrophone: String
    val permMicrophoneAbout: String
    val permCamera: String
    val permCameraAbout: String
    val permContacts: String
    val permContactsAbout: String
    val itemMedia: String
    val mediaMicrophone: String
    val mediaMicrophoneAbout: String
    val mediaSpeaker: String
    val mediaCamera: String
    val mediaDefault: String
    val mediaVolume: String
    val mediaLevelHint: String
    val mediaTestSound: String
    val mediaNoCamera: String
    val mediaProcessing: String
    val mediaEcho: String
    val mediaNoise: String
    val mediaGain: String
    val mediaProcessingAbout: String
    val mediaNextCall: String
    val mediaListen: String
    /** «Закрыть приложение» — фон останавливается (заказчик 2026-09-30). */
    val exitApp: String
    val exitAbout: String
    /** «Выйти» — уйти с экрана, фон работает (заказчик 2026-09-30). */
    val leaveApp: String
    val leaveAbout: String
    /** Вопрос перед «Закрыть приложение»: закрыть совсем или выйти, оставив фон. */
    val closeQuestion: String
    val closeYes: String
    val permBackground: String
    val permAutostart: String
    val permAutostartAbout: String
    val permAutostartOn: String
    val permAutostartNoProgram: String
    val warnTitle: String
    val warnWhere: String
    // ── Очередь событий (ПЛАН-(СБ)-СОБЫТИЙ, заказчик 2026-09-27) ──────────────────
    val eventsTitle: String
    fun eventsCount(position: Int, total: Int): String
    val eventsNext: String
    val eventsSkipAll: String
    val eventsMore: String
    val eventsNew: String
    val eventsGoToUpdate: String
    val eventsGotIt: String
    /** Короткие названия бед фона — для списка «Ещё», где у всех трёх был бы один заголовок. */
    val eventsLineNotices: String
    val eventsLineCalls: String
    val eventsLineBattery: String

    // ── Экран уведомлений (У1, У14) ─────────────────────────────────────────
    val noticesShow: String
    val noticesWhat: String
    /** Сказано до нажатия: текста сообщения в уведомлении не бывает. */
    val noticesNoText: String
    val noticesAllowed: String
    val noticesAllow: String
    val noticesRefused: String
    val noticesOpenSettings: String
    val noticesAwake: String
    val noticesAwakeAbout: String
    val noticesAwakeAsk: String
    val noticesAwakeDone: String
    /** Честно про оболочки: системного белого списка на realme и Xiaomi не хватает. */
    val noticesVendors: String

    // Канал «Звонки» и полоса «звонки не дойдут» — ВЗ0г (заказчик 2026-09-26).
    val noticesCalls: String
    val noticesCallsAbout: String
    val noticesCallsOn: String
    val noticesCallsOff: String
    val warnNotices: String
    val warnCalls: String
    val warnBattery: String
    val warnFix: String
    val warnLater: String
    /** Право «во весь экран» (Android 14+, ВЗ1). */
    val noticesFullScreenOn: String
    val noticesFullScreenOff: String

    // Звуки — ВЗ4 (заказчик 2026-09-26).
    val soundsTitle: String
    val soundRing: String
    val soundMessage: String
    val soundDefault: String
    val soundSilent: String
    val soundFromSystem: String
    val soundFromFile: String
    /** Строки «Настройки → Уведомления» (заказчик 2026-10-01): что видно, что звучит, пояснения выбора. */
    val noticesSeen: String
    /** «Не показывать по часам» (заказчик 2026-10-01). */
    val quietTitle: String
    val quietAbout: String
    val quietOff: String
    val quietOffAbout: String
    val quietOn: String
    val quietOnAbout: String
    val quietFrom: String
    val quietTo: String
    val quietCalls: String
    val quietCallsAbout: String
    val quietMessages: String
    val quietMessagesAbout: String
    /** «Отключённые» — у чего уведомления отключены (ПЛАН-(ОУ)). */
    val mutedTitle: String
    val unmute: String
    /** «Режимы» — «Не беспокоить» и «Прочитано — через» своим разделом (ПЛАН-(ВУ) решение 22, заказчик 2026-12-17). */
    val modesTitle: String
    /** «Прочитано — через»: сколько смотреть, чтобы считалось прочитанным (заказчик 2026-12-17; до того — всегда 3 с). */
    val seenAfterTitle: String
    val seenAfterAbout: String
    fun seenAfterOf(seconds: Int): String
    // Уведомления внутри приложения (ПЛАН-(ВУ) §5).
    val insideTitle: String
    val insideAbout: String
    val insideOn: String
    val insideOff: String
    /** Как уведомление выглядит в чатах и комментариях: аватар в шапке или блок в одну или две строки (заказчик 2026-12-18). */
    val insideLook: String
    val insideLookAbout: String
    val insideLookFace: String
    val insideLookOne: String
    val insideLookTwo: String
    /** Образец на картинке вида: где, от кого и что. */
    val insideSampleChat: String
    val insideSampleName: String
    val insideSampleText: String
    val insideSeen: String
    val insideSeenAbout: String
    val insideSeenText: String
    val insideSeenName: String
    val insideReplies: String
    val insideRepliesAbout: String
    val insideGroups: String
    val insideGroupsAbout: String
    val insideGroupsOn: String

    /** «Когда снимать» (заказчик 2026-12-18): вход в переписку или только крестик. */
    val insideHold: String
    val insideHoldAbout: String
    val insideHoldOpen: String

    /** То же справа от названия: длинное сжимало пояснение до переноса по буквам (Samsung, 2026-12-18). */
    val insideHoldOpenNow: String
    val insideHoldCrossNow: String
    val insideHoldOpenAbout: String
    val insideHoldCross: String
    val insideHoldCrossAbout: String
    val insideAfter: String
    val insideAfterAbout: String
    val insideAfterTen: String
    val insideAfterChat: String
    val insideAfterChatAbout: String
    val insideAfterApp: String
    val insideAfterAppAbout: String
    val insideClose: String
    fun insideNew(count: Int): String
    val soundRingAbout: String
    val soundMessageAbout: String
    val soundDefaultAbout: String
    val soundFromSystemAbout: String
    val soundFromFileAbout: String
    val soundSilentAbout: String
    val soundTooBig: String
    val soundBadType: String
    val soundsNotSynced: String
    val itemVirtuals: String
    val itemAppearance: String
    /** «Шрифты и размеры» — второй пункт вида (ПЛАН-(Ш)-ШРИФТОВ Ш4, 2026-09-16). */
    val itemText: String
    val itemMainWindow: String
    val itemLanguage: String
    val itemPrivacy: String
    val itemStorage: String

    /** «Звонки» — переключатели аппаратного кодирования (ПЛАН-(В)-ВИДЕО.md В4). */
    val itemCalls: String

    /** Испытательный режим звонков — временный пункт, уйдёт вместе со стендом. */
    val itemCallBench: String
    val itemBlogger: String
    val itemQuestions: String
    val itemProblem: String
    val itemSuggest: String
    val itemUpdate: String
    val itemAbout: String
}

/**
 * Обновление: событие о версии, вкладка настроек и заслон «нужно обновиться».
 *
 * Здесь три текста красным (`Alarm`) — решение заказчика 2026-09-06. Красным то, что
 * человек обязан сделать сам; серым то, что просто происходит. При переводе это различие
 * важнее слов: серая просьба подтвердить установку не выполняется.
 */
interface UpdateWords {
    // Событие о версии.
    val installed: String
    fun runningVersion(version: String): String
    fun whatChanged(notes: String): String
    val broken: String
    fun brokenText(wanted: String, current: String): String
    val version: String
    val chatsUntouched: String
    val importantOut: String
    fun availableVersion(version: String): String
    val oldMayMisbehave: String

    // Вкладка настроек.
    fun installedVersion(version: String): String
    val streamNotDeclared: String
    val askingServer: String
    val notConfigured: String
    fun download(megabytes: String): String
    val install: String
    val notSelfUpdating: String
    fun alienStream(version: String): String
    val latestInstalled: String
    val checkAgain: String

    // Заслон.
    val mustUpdate: String
    val mustUpdateAbout: String
    val notSelfUpdatingLong: String

    // Скачивание, вопрос, исход.
    fun downloading(percent: Int): String
    val dontCloseApp: String
    fun installVersion(version: String): String
    val installNow: String
    /** Кнопка в окне предупреждений: она и качает, и ставит (заказчик 2026-10-29, 1#). */
    val downloadAndInstall: String
    /** Окно системы об установке закрыли — нажатием мимо или «Отмена» (2а#). */
    val installCancelled: String
    val installCancelledAbout: String
    val appWillClose: String
    val confirmSystemAsk: String
    val comeBackAfter: String
    val dataStays: String
    val notNow: String
    val installerStarted: String
    /** Пока окно системы не пришло: на слабом телефоне оно идёт долго (заказчик 2026-10-29, 3#). */
    val waitSystemWindow: String
    val confirmInSystem: String
    val pressAgain: String
    val notDownloaded: String
    val notDownloadedAbout: String
    val badPackage: String
    val badPackageAbout: String
    val noHash: String
    val noHashAbout: String
    val installNotStarted: String
    val tryAgain: String
    val installerDidNotStart: String
    val cannotAskServer: String
}

/**
 * Память и журнал.
 *
 * `keepFor` — **склонение срока**: «1 месяц», «3 недели», «5 недель». Формы живут здесь
 * же, где слова: у английского их две, и хранить тройку в перечислении значило бы
 * записать русскую грамматику в код.
 */
interface StorageWords {
    val weeks: String
    val months: String
    fun keepFor(count: Int, weeks: Boolean): String
    val mediaAndFiles: String
    val mediaAndFilesAbout: String
    /** Разделы папки медиа (Решения §6): фото вне пузыря, файлы, картинки в сообщениях. */
    val mediaPhotos: String
    val mediaFiles: String
    /** Голосовые сообщения — свой раздел папки (ПЛАН-(ВМ) Р17). */
    val mediaVoices: String
    val mediaInline: String
    val mediaInlineAbout: String
    /** Карточки ссылок (Решения §4): запрос к сайту делает телефон отправителя — можно выключить. */
    val linkCards: String
    val linkCardsAbout: String
    val linkCardsOn: String
    val linkCardsOff: String
    /** Файлы по мобильной сети (заказчик 2026-10-22): фото и файлы забираются сами, без входа в переписку. */
    val mobileFiles: String
    val mobileFilesAbout: String
    val always: String
    val clearNow: String
    val messages: String
    val messagesAbout: String
    val diary: String
    val diaryAbout: String
    val occupies: String
    val keep: String
    val butNoMore: String
    fun olderThan(term: String): String
    val whicheverFirst: String
    val clearDiaryNow: String
    val clearDiaryAbout: String
    fun megabytes(value: Int): String
    fun kilobytesOccupied(value: String): String
    fun megabytesOccupied(value: String): String
}

/**
 * Группы, каналы и сообщества: списки, состав и доступ к закрытым записям.
 *
 * Роль названа **от лица человека** — «вы владелец», а не «владелец»: строка стоит под
 * названием группы и отвечает на вопрос «кто я здесь», а не «кто такой владелец».
 */
interface SocialWords {
    /** Заявки новых личностей на место прежних (ДУ6, Р9). */
    val identityClaims: String
    fun identityClaimLine(newName: String, oldName: String): String
    val identityClaimConfirm: String
    // Списки.
    val noGroupsYet: String
    val lookingForGroups: String
    val createFirst: String
    val ifListNeverComes: String
    val create: String
    val noCardsYet: String
    val lookingWhatFriendsOpened: String
    val cardsAbout: String
    val askSent: String
    val asking: String
    val askToJoin: String
    val personalGroup: String
    val publicGroup: String
    val youOwner: String
    val youAdmin: String
    val youModerator: String
    val youMember: String

    // Состав.
    val members: String
    val access: String
    val invite: String
    val readingMembers: String
    val nobodyHereYet: String
    val inviteByPhone: String
    /** Позвать по нику: подпись поля и кнопка списка контактов (заказчик 2026-09-18). */
    val nickField: String
    val fromContacts: String
    val noSuchNickname: String
    val alreadyMember: String
    val exclude: String
    fun bannedUntil(until: String): String
    val owner: String
    val admin: String
    val moderator: String
    val member: String
    val roleUnknown: String

    // Доступ к закрытым записям.
    val closedAccess: String
    val nobodyAsksAccess: String
    val loading: String
    val accessOpen: String
    val accessOpenAbout: String
    val askSentTitle: String
    val askSentAbout: String
    val declined: String
    val declinedAbout: String
    val askAgain: String
    val noAccess: String
    val noAccessAbout: String
    val ask: String
    val asksAccess: String
    val openForever: String
    fun openUntil(epoch: String): String
    val declinedShort: String
    val noAccessShort: String
    val forever: String
    val decline: String
    val deciding: String

    // Сроки доступа: три кнопки и «бессрочно» рядом с ними.
    val month: String
    val threeMonths: String

    // Беды социума.
    val badTerm: String
    val adminOpensAccess: String
    val communityDidNotOpen: String
    val subscriptionNotChanged: String
    fun alreadyInAnother(title: String): String
    val ownerLinks: String
    val couldNotLink: String
    val ownerUnlinks: String
    val couldNotUnlink: String
    fun couldNotAsk(reason: String): String
    val groupsMayBeIncomplete: String
    val cardsMayBeIncomplete: String
    val numberAlreadyListed: String
    val membersMayBeStale: String
    val noSuchNumber: String
    val ownerOrAdminChangesMembers: String
}

/**
 * Книга контактов и подокно «Вид».
 *
 * Пустых состояний здесь четыре, и они разные: нет разрешения, нет книги у платформы,
 * поиск ничего не нашёл, книга прочитана и пуста. Одно слово на все четыре — это
 * «ничего нет» вместо ответа, что делать дальше.
 */
interface BookWords {
    /** Под именем карточки: сколько в ней контактов (заказчик 2026-09-25). */
    fun inCard(count: Int): String
    /** Подсказка поиска по книге. Короткая: строка поиска однострочная (2026-09-19). */
    val search: String

    /** Подсказка поиска по перепискам: ищется имя в шапке и первая строка последнего. */
    val searchChats: String
    val notRead: String

    /**
     * Надпись кнопки разрешения, когда система ещё спросит (Л1).
     *
     * Когда спрашивать уже нечего, там стоит «Открыть настройки» из `problem` — и это
     * **другая надпись**, потому что действие другое: человек уйдёт из приложения.
     */
    val allow: String

    /**
     * «Отказаться» рядом с «Разрешить» (заказчик 2026-10-08): просьба и кнопка уходят, книга
     * показывает то, что в ней уже записано. Спросить снова — «Обновить».
     */
    val refuse: String

    /**
     * Надпись той же кнопки, когда система спрашивать больше не станет.
     *
     * Своя, а не взятая у звонка: `CallWords.openSettings` про микрофон, и правка там
     * молча меняла бы надпись здесь. Один и тот же текст в двух словарях — не
     * дублирование, а независимость экранов.
     */
    val openSettings: String
    val notReadAbout: String
    val addByHand: String
    val noBookHere: String
    val nobodyFound: String
    fun nothingMatches(search: String): String
    val bookEmpty: String
    val bookEmptyAbout: String
    val nameless: String
    val everyone: String
    val commonSection: String
    val phoneSection: String

    // Подокно «Вид».
    val view: String
    /** Пункт «Вид разделов» — вход в подокно с образцом (заказчик 2026-09-18). */
    val sectionsLook: String
    /** Заголовок над образцом в подокнах «Вида»: как будет выглядеть. */
    val lookSample: String
    /** Выдуманные образцы на подокнах вида: разделы, человек, группа, реплика. */
    val sampleSectionWork: String
    val sampleSectionHome: String
    val samplePerson: String
    val samplePersonShort: String
    val sampleGroup: String
    val sampleGroupAbout: String
    val sampleMessage: String
    val subsections: String
    val folders: String
    val foldersAbout: String
    val menu: String
    val menuAbout: String

    // Второй тумблер «Вида»: ярлычки или имена (разделы.md, четыре исполнения).
    val labelsTitle: String
    val labelsIcons: String
    val labelsIconsAbout: String
    val labelsNames: String
    val labelsNamesAbout: String

    // Размер ярлычков в плитке.
    val tileSizeTitle: String
    val tileSmall: String
    val tileNormal: String
    val tileLarge: String

    // «Вид разделов и списка»: строки и отступы списка «Чатов» и «Каталога» (заказчик 2026-11-20).
    val sectionsListLook: String
    val listTitle: String
    val listTwo: String
    val listThree: String
    val listTwoChats: String
    val listThreeChats: String
    val listTwoCatalog: String
    val listThreeCatalog: String
    val padStartTitle: String
    val padEndTitle: String
    val listLook: String
    val pauseTitle: String
    val pauseAbout: String
    val pauseOff: String
    val callsTitle: String
    val mergeCalls: String
    val mergeCallsAbout: String
    val sampleMessageLong: String

    // Пункт «Разделы» и экран управления набором.
    /** Пояснение к «Общему» в управлении разделами (заказчик 2026-09-19). */
    val commonSectionAbout: String
    val sectionsItem: String
    val sectionsItemAbout: String
    val sectionsScreen: String
    val addSection: String
    val newSectionName: String
    val sectionIcon: String
    val noIcon: String
    val removeSection: String
    val removeSectionAbout: String
    val sectionsEmpty: String
    val sectionsEmptyAbout: String
    fun peopleInSection(count: Int): String

    // Тот же экран управления разделами, но для набора СООБЩЕСТВ: там на полках не люди,
    // а группы и каналы, и называть их «человеками» — врать в самом видном месте
    // (заказчик 2026-09-19: механизм один, слова по сущности).
    val sectionsScreenCommunity: String
    val sectionsEmptyAboutCommunity: String
    val removeSectionAboutCommunity: String
    fun groupsInSection(count: Int): String

    // Разделы указателей (ПЛАН-(УК) УК2) и подтверждение «Убрать раздел» — у всех наборов.
    val sectionsScreenPointers: String
    val sectionsEmptyAboutPointers: String
    val removeSectionAboutPointers: String
    fun pointersInSection(count: Int): String
    val removeSectionAsk: String
    val pointersLedgerTitle: String
    val pointersLedgerAbout: String

    // Вкладка «Указатели» окна «Общение» (ПЛАН-(УК) УК3–УК5).
    val pointersEmpty: String
    val pointersEmptyAbout: String
    val pointerKindChat: String
    val pointerKindGroupOpen: String
    val pointerKindGroupClosed: String
    val pointerKindCommunity: String
    val pointerKindChannel: String
    val pointerToSection: String
    val pointerRemove: String
    val pointerOpen: String
    fun pointerRemoveEntityAsk(title: String): String
    val pointerRemoveEntityAbout: String
    val pointerWhereTo: String
    val pointerUnavailable: String
    val pointerLoading: String
    val pointerSearch: String
    val pointerAllKinds: String
    val pointerKindsChats: String
    val pointerKindsGroups: String
    val pointerKindsCommunities: String
    fun pointerChosen(count: Int): String
    val pointerRepeat: String
    val moveUp: String
    val moveDown: String
    val save: String
    val showPersonAs: String

    /** Раздел галочек имени на странице «Отображать пользователя как» (заказчик 2026-10-08). */
    val whichName: String

    /** «Незнакомых показывать как» — раскрывающийся пункт в конце той же страницы. */
    val strangerTitle: String
    val strangerAbout: String
    val strangerWord: String
    val strangerWordAbout: String
    val strangerTinted: String
    val strangerTintedAbout: String
    val strangerPlain: String
    val strangerPlainAbout: String
    val name: String
    val nameAbout: String
    val userName: String
    val userNameAbout: String
    val nickname: String
    val nicknameAbout: String
    val phone: String
    val phoneAbout: String
    val whatToShow: String
    val showOutsiders: String
    val showOutsidersAbout: String

    // ── Четыре списка книги (Л5) ────────────────────────────────────────────
    //
    // Внизу «Вида», а не разделами в самом списке: разделы **группируют показ**, а
    // списки **меняют поведение** — убирают из контактов, рвут дружбу, прячут переписки.
    // Одинаковый вид у двух разных вещей и есть самый дорогой способ их перепутать.

    val listsTitle: String
    val listBook: String
    val listBookAbout: String
    val listTima: String
    val listTimaAbout: String
    val listRemoved: String
    val listRemovedAbout: String
    val listBlocked: String
    val listBlockedAbout: String

    /** Пусто в подокне списка. Не ошибка: «Заблокированных» у большинства нет вовсе. */
    val listEmpty: String

    // Журнал контактов — ВЗ8 (заказчик 2026-09-26).
    val ledgerTitle: String
    val ledgerAbout: String
    val ledgerAll: String
    /** «?» журнала контактов — что делают кнопки (заказчик 2026-10-01). */
    val ledgerHelpTitle: String
    val ledgerHelpToSection: String
    val ledgerHelpRemove: String
    val ledgerHelpBlock: String
    val ledgerHelpRestore: String
    val ledgerHelpSound: String
    val ledgerHelpSelectTitle: String
    val ledgerHelpSelect: String
    val ledgerHelpFiltersTitle: String
    val ledgerHelpFilters: String
    val ledgerOwnSound: String
    val ledgerAllSections: String
    val ledgerSelectAll: String
    val ledgerSelectNone: String
    val ledgerSearch: String
    val ledgerToSection: String
    val ledgerRemove: String
    val ledgerBlock: String
    val ledgerRestore: String
    val ledgerSound: String
    val ledgerPickSection: String
    val ledgerSoundTitle: String
    val ledgerSoundAsSettings: String
    val ledgerSoundOnlyTima: String
    /** Сколько выделено — над полосой действий. */
    fun ledgerSelected(count: Int): String

    /** Подсказка над галками в подокнах «Убранных» и «Заблокированных» (Л6). */
    val listPick: String

    /** Сколько человек в списке — строкой под его именем. */
    fun peopleInList(count: Int): String
}

/** Страница человека: принесённые записи и обсуждения под ними. */
interface PageWords {
    /**
     * Четыре действия на личной странице — ЗВ7.
     *
     * [groupCall] ведёт к **объяснению, а не к звонку**: групповых звонков в проекте нет.
     * Надпись поэтому обычная, а не «скоро»: обещание живёт в тексте, который она
     * открывает, а не в самой кнопке.
     */
    val call: String
    val videoCall: String
    val groupCall: String
    val write: String

    /** Почему групповой звонок не начинается. Открывается нажатием на [groupCall]. */

    val commentsOn: String
    val commentsOff: String
    val turnCommentsOff: String
    val turnCommentsOn: String
    val emptyHere: String
    val emptyMine: String
    val emptyTheirs: String
    val loading: String
    val yourEntry: String
    val carriedByYou: String
    val entryUnavailable: String
    val openDiscussion: String
    val closeDiscussion: String
    val remove: String

    // Личная страница человека — заглушка (заказчик 2026-09-19).
    val guestPage: String
    val whatWeKnow: String
    val subscribe: String
    val unsubscribe: String
    /** Почему «Подписаться» не работает: у ленты человека нет читательской подписки. */
    val subscribeNotYet: String
    val alreadyInContacts: String
    val contactMeansFriend: String
    val nothingKnown: String

    // Дружба: добавил ли ОН меня к себе (заказчик 2026-09-19).
    val theyAddedYou: String
    val theyDidNotAddYou: String
    val friendshipUnknown: String
    val subscribeAsks: String

    // Беды страницы.
    val cannotCarry: String
    val entryGone: String
    val couldNotRemove: String
    val ownerSwitchesPage: String
    val pageGone: String
    val ownerOrModeratorCloses: String

    // Страница «Я» — своя страница (заказчик 2026-09-25).
    val myPage: String
    val account: String
    /**
     * Что аккаунт временный и удаляется через срок после создания — так реализовано на
     * сервере (заказчик 2026-09-25: «так и написать»). Срок — 3 месяца, строка
     * `account_inactive_days` на сервере; сервер об этом клиент не спрашивает.
     */
    val accountTemporary: String
    val editProfile: String

    /**
     * Пояснения в скобках к двум именам на странице человека (заказчик 2026-09-26):
     * «Имя (мной задано)» и «Имя пользователя (как себя назвал)» — чтобы было понятно,
     * какое из двух чьё.
     */
    val nameSetByMe: String
    val nameSelfChosen: String
}

/**
 * Переписка: шапка, пузыри, полосы сообщений и подокна вокруг неё.
 *
 * `replies` — **склонение живёт здесь**, а не на экране (ПЛАН-(Я)-ЯЗЫКА Я3). Правило числа у
 * каждого языка своё: у русского три формы, у английского две, у испанского две с другой
 * границей. Экран знает число, словарь — слово.
 */
/**
 * Звонок — окно 0 (макет `doc/doc_UI/21-call.md`).
 *
 * Слов немного и почти все — подписи кнопок. Отдельный словарь, а не раздел переписки:
 * звонок живёт своим окном, и его надписи не должны разъезжаться с чужими при переводе.
 */
/**
 * Испытательный стенд звонков — ПЛАН-(С)-СТЕНДА-ЗВОНКОВ §3.
 *
 * **Переводится наравне со всем остальным, хотя вещь временная.** Соблазн оставить его
 * по-русски понятен — стенд уйдёт вместе с флагом. Но словарь проверяется полнотой: один
 * непереведённый раздел означает, что проверка полноты выключена для всего словаря, а
 * включить её обратно однажды забудут.
 *
 * Слова здесь **не бытовые**: «дожатие слоёв», «запасной кодек», «деградация» — это
 * термины WebRTC, и читает их тот, кто ведёт испытания. Переводить их описательно нельзя:
 * человек сверяет надпись с документацией LiveKit, а не с обиходом.
 */
interface BenchWords {
    val title: String
    val about: String

    /** Пункт настроек: сам флаг и что он значит. */
    val flag: String
    val flagAbout: String
    fun presetNow(name: String): String

    val sectionHow: String
    val sectionPresets: String
    val sectionRun: String
    val sectionTraffic: String
    val sectionLoad: String
    val sectionRuns: String

    val codec: String
    val backup: String
    val noBackup: String
    val layers: String
    val single: String
    val simulcast: String
    val svc: String
    val scalability: String
    val size: String
    val fps: String
    val bitrate: String
    val degradation: String
    val keepSize: String
    val keepFrames: String
    val asWebrtc: String
    val dynacast: String
    val adaptiveStream: String
    /**
     * Стенд: обрезка кадра до кратного 16; выключить — воспроизвести прежнее (ПЛАН-(В)-ВИДЕО.md
     * В2.3). Называется без отрицания (заказчик 2026-09-30): «без обрезки — вкл» читалось
     * через два «не».
     */
    val crop: String
    /** Стенд: кодер и раскодировщик прогона (заказчик 2026-09-30, 1а). */
    val encoderChoice: String
    val decoderChoice: String
    val asSettings: String

    val sound: String
    val red: String
    val dtx: String
    val stereo: String
    val audioBitrate: String

    val presetName: String
    val remember: String
    val forget: String
    val noPresets: String

    /** Применить набор к идущему звонку. Стоит двух-трёх секунд разговора (С-В5). */
    val apply: String
    val applyAbout: String
    val stop: String
    /** Стенд: проба кодеров по размерам (заказчик 2026-09-30). */
    val sectionProbe: String
    val probeRun: String
    val probeAbout: String
    fun probeGoing(step: String): String
    fun probeSaved(path: String): String
    val runsBySelf: String
    /** «Отключить динамик» (заказчик 2026-10-02): звук с сервера не играет во время прогона. */
    val speakerOff: String
    val speakerOffAbout: String
    val speakerOffNow: String

    /** Вооружить забег: пока не нажато, звонок идёт как обычный. */
    val arm: String
    val disarm: String
    val armAbout: String
    val idleAbout: String

    /** Сколько первых секунд разговора не учитывать — разгон полосы. */
    val skip: String

    /** Какой набор идёт сейчас: «Прогон 3 из 7». */
    fun runAt(at: Int, total: Int): String

    /** Забег кольцом: каждый новый звонок берёт следующий набор. */
    val ringAbout: String
    fun savedTo(path: String): String
    val notSaved: String
    fun going(seconds: Int, samples: Int): String
    val startWhenSettled: String
    val appliesToNextCall: String

    val up: String
    val down: String
    val rtt: String
    val lost: String
    /** «Кодек вверх VP8 П» — кодек ушедшего и кто кодировал (заказчик 2026-09-30, 2а). */
    val codecUp: String
    /** «Кодек вниз VP9 А» — кодек пришедшего и кто раскодировал. */
    val codecDown: String
    /** Буквы «А» — аппаратный, «П» — программный. */
    val hardwareShort: String
    val softwareShort: String
    /** Размеры исходящих копий видео одной строкой. */
    val framesUp: String
    /** Размер входящего кадра. */
    val frameDown: String
    val fpsUp: String
    val qpUp: String
    val fpsDown: String
    val qpDown: String
    /** Ток батареи сейчас. */
    val current: String
    /** Приписка к заряду, когда подключено питание. */
    val onCharger: String
    /** Итог прогона: мА·ч и средний ток. */
    val mahSpent: String
    val currentAverage: String
    /** Единица тока. */
    val milliAmps: String
    val hardware: String
    val software: String
    val phoneSent: String
    val phoneReceived: String

    val cpu: String
    val memory: String
    val heat: String
    val battery: String

    val seconds: String
    val upAverage: String
    val upPeak: String
    val cpuAverage: String
    val cpuPeak: String
    val heatPeak: String
    val batterySpent: String

    val on: String
    val off: String

    /** Единицы: задержка, объём, скорость. */
    val millis: String
    val megabytes: String
    val megabits: String
    val kilobits: String
}

/**
 * Журнал звонков — вкладка «Звонки» окна «Телефон» (Ж2).
 *
 * **Отдельно от [CallWords], хотя слова похожи.** Тот — про звонок, который идёт прямо
 * сейчас: «Ответить», «Положить трубку». Этот — про прошлое, и слова в нём другого
 * времени: «не дозвонился», «отклонён». Сложи их вместе — и однажды кнопка живого
 * звонка возьмёт слово из журнала.
 */
interface CallLogWords {

    // ── Исход строки ────────────────────────────────────────────────────────
    //
    // Слов девять, а состояний на сервере шесть: `missed` и `busy` читаются
    // по-разному у звонившего и у вызываемого, потому что запись в базе одна на обоих.

    /** Состоялся, звонил я. */
    val outgoing: String

    /** Состоялся, звонили мне. */
    val incoming: String

    /** Я звонил — трубку не взяли. Не «пропущенный»: пропустил не я. */
    val notAnswered: String

    /** Звонили мне — я не ответил. */
    val missed: String

    /** Звонивший положил трубку раньше, чем взяли. */
    val cancelled: String

    /** Отбой нажал вызываемый, не ответив. */
    val declined: String

    /** Собеседник говорил с кем-то другим. */
    val busy: String

    /**
     * Звонок оборвался, конец неизвестен.
     *
     * Длительности у такой строки нет и быть не может: время конца поставил уборщик
     * сервера, а ходит он раз в час. «Оборвался» — это и есть весь ответ.
     */
    val lost: String

    /** Строка свежая, звонок ещё идёт. */
    val ringing: String

    // ── Вид звонка ──────────────────────────────────────────────────────────

    val video: String
    val voice: String

    // ── Время ───────────────────────────────────────────────────────────────

    val today: String
    val yesterday: String

    // ── Пустой журнал ───────────────────────────────────────────────────────

    val nothingYet: String
    val nothingYetAbout: String

    /**
     * Журнала нет **и сети нет** — это другое, и сказать надо другое.
     *
     * Пустой журнал у того, кто не звонил, и пустой экран у того, кто в метро, выглядят
     * одинаково. Первому говорить не о чем, второму надо сказать, что дело в связи, —
     * иначе он решит, что журнал потерялся.
     */
    val noConnection: String

    // ── Настройка «Память и трафик» ─────────────────────────────────────────

    val journal: String
    val journalAbout: String

    /** «500 строк» — с падежом по числу. */
    fun rows(count: Int): String

    /** Сколько строк лежит сейчас. */
    fun occupied(rows: String): String
}

interface CallWords {
    val incoming: String
    val outgoing: String
    val calling: String
    val accept: String

    /**
     * Вместо «Принять», когда на этом устройстве нечем говорить (ПК0): движка звонка нет
     * или его библиотека не загрузилась. Звонок при этом видно — кто звонит, человек знает.
     */
    val noEngineHere: String
    val decline: String
    val cancel: String
    val hangUp: String
    val microphoneOn: String
    val microphoneOff: String
    val cameraOn: String
    val cameraOff: String
    val ended: String
    val callAgain: String
    val close: String
    val connecting: String
    val reconnecting: String

    /** Видео остановила нехватка полосы. Человеку это надо сказать: иначе — поломка. */
    val videoPaused: String

    /**
     * Надпись на плашке идущего звонка, видной из любого окна.
     *
     * Рядом с ней на плашке стоит время разговора, поэтому слово короткое: строка целиком
     * читается как «Активный звонок — 4:32».
     */
    val activeCall: String

    /** Панель звонка над шапкой (ПЛАН-(ВО) ВО1, Р11): что со звонком. */
    val stripIncoming: String
    val stripCalling: String
    val stripConnecting: String
    val stripTalking: String
    fun stripPeople(n: Int): String

    // ── «Настройки → Звонки»: аппаратное кодирование (ПЛАН-(В)-ВИДЕО.md В4) ─────
    val codingTitle: String
    val codingAbout: String
    val codingEncode: String
    val codingEncodeAbout: String
    val codingDecode: String
    val codingDecodeAbout: String
    val codingOn: String
    val codingOff: String

    /**
     * «Видео при сворачивании»: пауза (по умолчанию) или продолжать показывать — заказчик
     * 2026-10-01, 1б и 1в.
     */
    val backgroundVideo: String
    val backgroundPause: String
    val backgroundKeep: String
    val backgroundVideoAbout: String

    /**
     * Камеру не разрешили — но звонок продолжается голосом.
     *
     * Не «не удалось включить камеру»: человек только что нажал кнопку, и ему нужно
     * знать, что нажимать дальше, а не что операция не удалась.
     */
    val noCamera: String

    /**
     * Микрофон не разрешён — и звонка поэтому нет вовсе.
     *
     * Не «звук выключен»: без разрешения комната соединяется, собеседник виден, а звука
     * нет ни в одну сторону. Сказать надо и про причину, и про то, где её чинят.
     */
    val noMicrophone: String

    /** Оценка связи от SFU. Своей не считаем. */
    fun quality(level: String): String

    // ── Лента событий звонка (ЗВ10) ─────────────────────────────────────────

    /** Собеседник включил камеру, а наша выключена — зовём показаться. */
    val peerShowsSelf: String

    /** Собеседник перестал показывать себя: пропавшая картинка иначе читается как обрыв. */
    val peerStoppedVideo: String
    /** Собеседник свернул приложение — его видео на паузе, вернётся само (1б). */
    val peerPausedVideo: String
    /** Групповой: у собеседника слабая связь, его телефон выключил своё видео (ПЗ4, ПЗ-В2). */
    val peerWeakVideo: String
    /** Групповой: наша связь слабая, своё видео выключено само и включится само (ПЗ4, ПЗ-В2). */
    val ownWeakVideo: String

    /**
     * Ни одно устройство собеседника не забрало вызов: сейчас он не на связи.
     *
     * **Не «недоступен» и не конец звонка.** Сервер знает ровно то, что подтверждения
     * кадра не пришло; появится устройство — заберёт вызов из журнала само. Надпись
     * обязана говорить это как есть, иначе человек положит трубку раньше времени.
     */
    val peerOffline: String

    /**
     * Звонит или звонят тому, кого нет в книге (заказчик 2026-10-08): слово стоит перед
     * именем или ником светлым оранжевым, как пропущенный.
     */
    val stranger: String

    /**
     * Подписи столбцов панели разговора: «Микрофон», «Камера» (третья — [hangUp]), 2026-10-08.
     * «Звук» стал «Микрофоном» 2026-11-10 (ПЛАН-(ЗН) ЗН0) — и в прежнем окне, и в новом.
     */
    val panelSound: String
    val panelCamera: String

    /** Лист «Настройки звонка» нового окна (ПЛАН-(ЗН) ЗН3, ЗН6). */
    val sheetTitle: String
    val shareScreen: String
    val shareScreenAbout: String
    val saveTraffic: String
    val saveTrafficAbout: String

    /** Пункт настроек «Звонок · Вид» (ПЛАН-(ЗН) ЗН1). */
    val adaptTitle: String
    val adaptAbout: String

    /** «Фильтры» в листе звонка (ПЛАН-(ФЗ) ФЗ7). */
    val filtersTitle: String
    val filtersOn: String
    val filtersBeauty: String
    val filtersColor: String
    val filtersFace: String
    val filtersWrinkles: String
    val filtersReset: String
    val filtersRowAbout: String
    /** «Лицо» и «Морщины» на задней камере не рисуются (ФЗ10) — пояснение в листе. */
    val filtersRearOnly: String
    /** «Настройки → Звонки → Фильтры» (ФЗ12): что это и про камеры. */
    val filtersSettingsAbout: String
    /** Своё изображение для настройки фильтров не открылось. */
    val filtersPreviewTrouble: String
    /** ПК без OpenGL (ФЗ15): фильтры недоступны, звонок идёт без них. */
    val filtersNoGl: String
    /** Помада — пять цветов (ФЗ14). */
    val lipColorTitle: String
    val lipClassic: String
    val lipPink: String
    val lipCoral: String
    val lipBerry: String
    val lipCherry: String
    /** Румяна — четыре стиля и пять цветов (заказчик 2026-11-12). */
    val blushSoft: String
    val blushBright: String
    val blushAnime: String
    val blushStrokes: String
    val blushHeart: String
    val blushPink: String
    val blushCoral: String
    val blushRed: String
    val blushPeach: String
    val blushLilac: String
    /** «Увеличение изображения» в листе звонка (ФЗ11, ФЗ17): выключено. */
    val zoomOff: String
    /** Ступень и рука: «1.3×, обеими». */
    fun zoomNow(step: String, hand: String): String
    /** ПК: ступень и сдвиг в процентах кадра. */
    fun zoomShiftNow(step: String, x: String, y: String): String
    /** Почему строка серая. */
    val zoomPairOnly: String
    val zoomFrontOnly: String
    /** ПК: увеличение кнопками (ФЗ17). */
    val zoomPcAbout: String
    val filterSmooth: String
    val filterWhiten: String
    val filterSharpen: String
    val filterBrightness: String
    val filterContrast: String
    val filterSaturation: String
    val filterWarmth: String
    val filterLookStrength: String
    val lookNone: String
    val lookLight: String
    val lookCustom: String
    val filterThin: String
    val filterEyes: String
    val filterLipstick: String
    val filterBlush: String
    val filterForehead: String
    val filterBrows: String
    val filterUnderEyes: String
    val filterEyeCorners: String
    val filterNasolabial: String

    /** «Звонки → Увеличение изображения» (ПЛАН-(ЗН) ЗН8). */
    val zoomTitle: String
    val zoomAbout: String
    val handTitle: String
    val handRight: String
    val handLeft: String
    val handBoth: String

    /** Над кнопками адаптации: сдвиг в процентах кадра и сколько ушло за край (заказчик 2026-11-10). */
    fun adaptShift(x: String, y: String): String
    fun adaptOver(x: String, y: String): String

    /** Набор публикации сменили посреди разговора: связь прервалась не сама. */
    fun presetApplied(name: String): String

    /** Сервер не дал войти в комнату заново — набор остался прежним, звонок цел. */
    val presetRefused: String

    /** Никто не ответил: звонили и не дозвонились. */
    val noAnswer: String

    /**
     * Собеседник разговаривает с кем-то другим.
     *
     * Отдельно от «не ответил»: человек различает эти случаи и поступает по-разному —
     * не ответившему перезванивают сразу, занятого ждут.
     */
    val peerBusy: String

    /** Вызов дошёл до телефона собеседника — у него звонит (ВЗ0а). */
    val ringing: String

    /** Собеседник отклонил вызов — отдельно от «не ответил» (ВЗ0а). */
    val peerDeclined: String

    /** Нам звонили и не дождались. */
    val missedCall: String

    /**
     * Разговор кончился тем, что собеседник положил трубку.
     *
     * Отдельно от «Звонок завершён»: то говорит, что кончилось, это — **кто кончил**. Без
     * различия человек не знает, оборвалось ли у него самого.
     */
    val peerLeft: String
    /** Собеседник пропал из комнаты, ждём его возврата (беда 2026-11-15). */
    val peerAway: String

    /** Чужое видео мы не принимаем — по своей кнопке. */
    val remoteHidden: String
    /** Видео собеседника нет, хотя он его показывает (заказчик 2026-09-29). */
    val remoteVideoNotArriving: String
    fun remoteVideoNotDecoding(codec: String): String
    fun ownCodecUnsupported(codec: String): String

    /** Уходит не тот кодек, что просили ([io.tima.core.call.CodecCheck]). */
    fun sentCodecDiffers(asked: String, sent: String): String

    /** Кнопки «скрыть чужое видео» и «показать обратно». */
    val hideRemote: String
    val showRemote: String

    /** Развернуть и свернуть строку событий. */
    val expand: String
    val collapse: String

    /**
     * Кнопка события «Открыть настройки».
     *
     * Нужна там, где сказать мало: Android после второго отказа диалог о разрешении
     * больше не показывает, и включить микрофон можно **только** в настройках телефона.
     */
    val openSettings: String

    /** Кнопка события окна 0: открыть отчёт о проблеме с кадром собеседника (ПЛАН-(В)-ВИДЕО.md В7). */
    val report: String

    /** Листание событий в развёрнутом виде. */
    val nextEvent: String
    val previousEvent: String

    /** Которое из скольких: «2 из 5». */
    fun ofTotal(one: Int, total: Int): String

    /** Сколько идёт разговор: `4:32`. Часы появляются только когда они есть. */
    fun duration(seconds: Int): String
}

interface ChatWords {
    /** «Видеозвонок» — пункт меню «•••» личной переписки (ЗВ6). */
    val videoCall: String

    // Шапка и лента.
    val access: String
    val members: String
    val someone: String
    /** Вкладка групп пуста. */
    val noGroups: String
    val noGroupsAbout: String
    fun thread(count: Int): String
    val messageUnavailable: String
    /** Недоступное сообщение личной переписки — с просьбой ключей (2026-10-06). */
    val messageUnavailableAsk: String
    /** У недоступного сообщения (план КК, КК4, Р9): сообщение есть, ключа нет. */
    val notDecrypted: String
    /** Ключа не осталось ни у кого — открыть можно только через фразу (КК4). */
    val notDecryptedLost: String
    /** Окно по нажатию на недоступное — личная переписка (КК4). */
    val keyWaitTitle: String
    /** То же в группе. */
    val keyWaitTitleGroup: String
    val openByPhrase: String
    val openAction: String
    /** Только ПК: попросить свой телефон — он ответит из своих ключей (КК4). */
    val fromPhone: String
    val fromPhoneHint: String
    fun phraseOpened(count: Int): String
    val phraseWrong: String
    val copyMissing: String
    /** Одна просьба фразы на телефоне, когда копии ключей нет (план КК, КК7 б). */
    val noCopyTitle: String
    val noCopyText: String
    val noCopyEnter: String
    /** «Не подтверждено» (план КК, КК13): открыто без проверки подписи автора. */
    val unverifiedMark: String
    /** Пояснение по нажатию на пометку «Не подтверждено». */
    val unverifiedWhy: String
    /** Недоступное сообщение, к которому ключа не осталось ни у кого — просить незачем. */
    val messageKeyLost: String
    val decrypting: String
    val addToSelf: String
    val narrowTo: String
    val narrow: String
    val messageHint: String
    val nameless: String
    val yourNickname: String

    // Беды переписки.
    val onlyNarrow: String
    val secretIsNarrow: String
    val openAlreadyOut: String
    val strangerNarrowsAdmin: String
    val messageGone: String
    val offlineRetryLater: String
    fun offlineRetryIn(seconds: Int): String
    val notMemberAnyMore: String
    fun tooLong(limit: Int): String
    val notAPhone: String
    val ownNumber: String
    fun badPhone(reason: String): String

    // Книга контактов и новый контакт.
    val addToContacts: String
    val foundInTima: String
    /**
     * Добавляют того, кто уже в контактах (заказчик 2026-09-26): сказать, а не
     * перезаписать молча. [name] — как он записан у нас.
     */
    fun alreadyInBook(name: String): String
    val openPersonPage: String
    val notInTima: String

    // ── Поиск по нику в подокне «Новый контакт» (Л10, Л11, Л18) ─────────────
    //
    // Второй вход, равноправный номеру: у виртуальных аккаунтов номера нет вовсе.

    val byNickname: String
    /** Подсказка поля: сколько знаков нужно, сказано до нажатия, а не после отказа. */
    val nicknameHint: String
    val findByNickname: String
    /** Ответили и не нашли — это не «сервер молчит». */
    val nobodyWithNickname: String
    /** Сервер не ответил: выдачи нет, и врать о её пустоте нельзя. */
    val searchFailed: String
    /** Пометки в выдаче: этот человек у нас в списке (Л18). */
    val hitRemoved: String
    val hitBlocked: String

    /**
     * Автоответ заблокированному — Л14, Л15.
     *
     * Едет `CK_SYSTEM`, а не текстом, и рисуется отсюда, словарём **читающего**: иначе
     * фраза уехала бы на языке блокирующего.
     */
    val blockedYou: String

    // Меню «•••» переписки (ПЛАН-(РЗ)-РАЗДЕЛОВ Р5, ПЛАН-(Ч)-ЧАТА Ч2). Заголовок — «Настройка
    // группы» / «Настройка переписки» (заказчик 2026-09-18), а не «Переписка».
    val chatMenu: String
    val groupSettings: String
    val chatSettings: String
    /** «Мой цвет в группе» — выбор оттенка полосы (заказчик 2026-09-19). */
    val myColor: String
    val myColorAbout: String
    val myColorAuto: String
    val myColorTaken: String
    val myColorReset: String
    /** Неотправленное: подокно с причиной (заказчик 2026-09-19). */
    val notSent: String
    /** Ждёт отправки: заголовок подокна и строка про попытки (заказчик 2026-09-19). */
    val waitingTitle: String
    val waitingNoReason: String
    fun waitingAbout(attempts: Int, seconds: Int): String
    val notSentNoReason: String
    val sendAgain: String
    val deleteMessage: String
    val reportProblem: String

    // ── Меню сообщения (doc_mig/РЕДАКТОР-СООБЩЕНИЙ.md §11.1; заказчик 2026-10-18) ──
    val menuReply: String
    /** Своё: одна кнопка с выбором — изменить, удалить у себя, удалить у всех. */
    val menuChange: String
    val menuEdit: String
    val menuDeleteForMe: String
    val menuDeleteForAll: String
    val menuShare: String
    val menuCopy: String
    /** Лист выделения части (долгое нажатие, Решения §11.1). */
    val selectHint: String
    val menuPick: String
    val menuCarry: String
    /** Пометка у исправленного (ADR-0045). */
    val edited: String
    /** Полоса над строкой ввода: идёт правка. */
    val editing: String
    /** Полоса над строкой ввода: идёт ответ. */
    val replyingTo: String
    /** Строка удалённого у всех (Решения §8). */
    val deleted: String
    val copied: String
    val picked: String
    val pickedAlready: String
    val picksFull: String
    val editStructure: String
    val editInEditor: String
    /** Сообщение не выражается ни строкой ввода, ни редактором (фото альбомом и подобное). */
    val editImpossible: String
    /** Ссылки (заказчик 2026-10-19): «Перейти» под абзацем и окно с доменом перед переходом. */
    val linkGo: String

    /** Разделитель дней в ленте (заказчик 2026-11-09): «Сегодня», «Вчера», «29 октября», «29 октября 2025». */
    val feedToday: String
    /** Черта над первым непрочитанным (ПЛАН-(МП) М2). */
    val feedNew: String
    val feedYesterday: String
    /** День и месяц (1–12) словами; [year] — только когда год не нынешний. */
    fun feedDay(day: Int, month: Int, year: Int?): String

    /**
     * Ссылка на видео или звук, которые играют в окне TIMA (заказчик 2026-10-24): «Посмотреть» или
     * «Прослушать» — у нас, «Перейти» — в браузере; подсказка под тем, что по ссылке.
     */
    val linkWatch: String
    val linkListen: String
    fun linkPlayHint(listen: Boolean): String
    val linkAskOpen: String
    val linkCopy: String
    /** Окно перехода к сообщению (заказчик 2026-10-20); в редакторе переход недоступен. */
    val messageAsk: String
    /** Подборка, которая начинается с ряда, списка или таблицы (заказчик 2026-10-20). */
    val refOpen: String
    /** Подкладка «Списком» без имени владельца — заголовок пункта (заказчик 2026-10-20). */
    val refItem: String
    val gateBlocked: String
    /** Меню файла (заказчик 2026-10-20): открыть; открыть нечем. */
    val fileOpen: String
    val fileOpenNone: String
    /** Выбор нескольких сообщений долгим нажатием (заказчик 2026-10-19). */
    fun selected(count: Int): String
    /** Сохранено группой — сколько файлов (заказчик 2026-10-22). */
    fun savedFiles(count: Int): String
    /** В копии на месте вставки, которой нет: сервер не отдал или не получена (заказчик 2026-10-22). */
    val copyUnavailable: String
    val selectPick: String
    val selectCopy: String
    val selectForward: String
    val selectDelete: String
    fun deleteManyTitle(count: Int): String
    fun deleteManyAsk(count: Int): String
    fun pickedMany(count: Int): String
    fun forwarded(count: Int): String
    val forwardNothing: String
    val editLimit: String
    /** Подтверждение «Удалить у всех»: вернуть нельзя. */
    val deleteForAllAsk: String
    val deleteOffline: String
    fun deleteRefused(code: String): String
    // ── Виджеты в сообщении (ADR-0044 §3) ──
    val pictureMissing: String
    fun cloudKind(kind: String): String

    /**
     * Окно файла по ссылке «Облака» (заказчик 2026-10-24): что за файл, опасен ли, «Открыть» — браузером,
     * «Сохранить как», «Скопировать ссылку». [fileKindName] — описание вида (`FileKinds.Kind.key`).
     */
    val cloudFileTitle: String
    fun fileKindName(key: String): String
    val cloudChecking: String
    val cloudNoAnswer: String
    val cloudOpen: String
    val cloudSaving: String
    val cloudSaved: String
    val cloudSaveFailed: String
    /** Android: качает «Загрузчик» системы — ход в шторке, файл в «Загрузках». */
    val cloudSystemDownload: String
    /** Ход загрузки кусками: скачано и, если сервер назвал, всего. */
    fun cloudProgress(done: String, total: String?): String
    val cloudCancel: String
    val cloudCancelled: String
    /** Больше [mb] МБ — качает «Загрузчик» Android в «Загрузки» (заказчик 2026-10-24). */
    fun cloudBigToSystem(mb: Int): String
    /** Обычная ссылка, а по ней файл (2а#): заголовок окна, проверка, строка у отправителя, карточка — кнопкой. */
    val linkIsFile: String
    val linkChecking: String
    fun linkFileIs(kind: String): String
    val cardIsFile: String
    /** Программа — красным: опасность. */
    val fileProgram: String
    /** Архив, документ с макросами, страница, двойное расширение. */
    val fileRisky: String
    /** Подмена: назван одним, а внутри программа. */
    fun fileDisguised(named: String, real: String): String
    /** Наш файл-программа (2а#): «Открыть» нет — установка шла бы от имени TIMA. */
    val fileProgramOwn: String
    /** Форма «Облака» у отправителя — вид файла по ссылке, без предупреждений. */
    fun cloudFileIs(kind: String): String
    val place: String
    val contact: String
    /** Вставленное из другой переписки, которого нет на устройстве. */
    val quotedElsewhere: String
    val continueReading: String
    /** Подкладка, которую сервер не отдал читающему (Решения §11.3). */
    val underlayUnavailable: String
    // ── Строка ввода (Решения §9) ──
    val emojiArea: String
    val attachArea: String
    fun attachItem(tag: String): String

    /** Раздел скрепки «Из облака» (заказчик 2026-10-24): файл, видео, музыка — ссылкой. */
    val attachCloud: String

    /** Поле названия в окне «Из облака»: можно пусто — возьмётся имя файла из ссылки. */
    val cloudTitleHint: String
    fun composedInEditor(rows: Int): String
    val undo: String
    /** Строка списка у сообщения без текста: `PHOTO` — фото, `FILE` — файл с именем. */
    fun mediaSummary(kind: String, count: Int, name: String): String
    val fileDownload: String
    /** Единицы размера файла: байты, килобайты, мегабайты. */
    val sizeUnits: List<String>
    val fileSaveAs: String
    /** Просмотр фото (заказчик 2026-10-18): меню «≡», переслать, информация. */
    val photoForward: String
    val photoForwardTitle: String
    val photoForwarded: String
    val photoInfo: String
    val photoName: String
    val photoNoName: String
    /** Фото не забрано: мобильная сеть, а качать по ней выключено («Память и трафик»), заказчик 2026-10-22. */
    val photoWaitsWifi: String
    // ── Голосовые (ПЛАН-(ВМ) §2.4, §2.5) ──
    val voiceUnavailable: String
    val voiceRecording: String
    val voiceStopped: String
    val voiceDeleteAsk: String
    val voiceDelete: String
    val voiceKeep: String
    val voiceLimitSoon: String
    val voiceNoMic: String
    val voiceNotSent: String
    val voiceArea: String
    val voiceFailed: String
    // ── Окно проигрывания (ПЛАН-(ВМ) §3.1) ──
    val playerLoading: String
    val playerFailed: String
    val playerLive: String
    val playerBrowser: String
    /** Смена движка окна — надпись называет тот, на который переключит (заказчик 2026-10-23). */
    val playerToWeb: String
    val playerToOwn: String
    /** Кнопки-значки окна — подписи для озвучки; «Авто» — качество по сети (заказчик 2026-10-23). */
    val playerRestart: String
    val playerFull: String
    val playerFullExit: String
    val playerAuto: String

    /** Кнопка своего проигрывателя справа вверху (заказчик 2026-10-24): меню — качество и скорость. */
    val playerSettings: String
    val playerQuality: String
    val playerSpeed: String
    val playerMute: String
    val playerUnmute: String
    val playerMarks: String
    // ── «Аудио» и «Поток» (ПЛАН-(ВМ) §3.7, §3.8) ──
    val mediaUnavailable: String
    val streamUnavailable: String
    val streamConnecting: String
    fun streamNow(title: String): String
    fun streamListening(time: String): String
    /** Просмотр и редактор фото (заказчик 2026-10-22, ПЛАН-(ИФ) ИФ5–ИФ7). */
    val photoRotate: String
    val photoEdit: String
    val photoCrop: String
    val photoBrush: String
    val photoArrow: String
    val photoUndo: String
    val photoSave: String
    val photoCancel: String
    val photoThin: String
    val photoThick: String
    val photoEditOnClose: String
    val photoEditSent: String
    val photoEditRefused: String
    val photoLoadFailed: String
    /** Главная кнопка редактора, когда одно фото открыто перед отправкой. */
    val photoSend: String
    /** «Текст» в редакторе фото и переключатель «Текст / Фон» (заказчик 2026-10-22). */
    val photoText: String
    val photoTextInk: String
    val photoTextBack: String
    /**
     * Кнопки начертания надписи — первая буква слова (заказчик 2026-10-22: «Абзац, Жирный, Курсив — букву
     * на первую букву слова, что значат»).
     */
    val photoFaceNormal: String
    val photoFaceBold: String
    val photoFaceItalic: String
    /** Поворот в просмотре — только у себя; почему правку не отправить (заказчик 2026-10-22). */
    val photoTurnLocal: String
    val photoTurnLocalOnly: String
    val photoEditNotMine: String
    val photoEditNotSent: String
    val photoEditLimit: String
    val photoEditKeyChanged: String
    val photoEditGroup: String
    val photoEditAdvice: String
    val photoRedo: String
    val photoApply: String
    val photoCropAbout: String
    val photoSize: String
    val photoPixels: String
    val photoFrom: String
    val photoShareNone: String
    /** «3 из 12» — какое фото переписки открыто. */
    fun photoOf(index: Int, count: Int): String
    val fileGone: String
    /** Срок почтальона прошёл — попросили прислать снова (Решения §6). */
    val fileAsked: String
    val sending: String
    val sendFailed: String
    /** Файл не скачался: связь (ПЛАН-(СВ) §4) — полосой над строкой ввода. */
    val loadFailed: String
    /** То же коротко — на месте файла, рядом с [again]. */
    val notLoaded: String
    /** Кнопка: отправить или скачать ещё раз. */
    val again: String
    val photoTooMany: String
    fun fileRefused(reason: String): String
    val linkAsk: String
    val linkPlace: String
    val placeYandex: String
    val placeGoogle: String
    val placeAsk: String
    val placeNoAccess: String
    val ok: String
    val cancel: String
    /** Причина отказа словами по коду сервера; незнакомый код — `null`, покажется сам код. */
    fun failReason(code: String): String?
    val moveToSection: String
    val moveToSectionAbout: String
    fun inSection(name: String): String

    /**
     * То же, но с номером, который проверяли.
     *
     * **Без номера сообщение неотличимо от опечатки.** 2026-09-17 на стенде контакт был
     * заведён с лишним нулём — `+799900000101` вместо `+79990000101`, — и экран честно
     * сказал «в TIMa его нет». Сказал правду: такого номера в TIMa действительно нет.
     * Человек прочитал это как «у него не стоит приложение» и искал беду в приложении.
     *
     * Поэтому сообщение обязано называть то, что проверялось: номер на экране и номер,
     * ушедший серверу, — разные строки, и расходятся они молча.
     */
    fun notInTimaChecked(phone: String): String

    // Полоса сообщений о ключах и круге.
    fun tooLarge(bytes: Int, limit: Int): String
    fun keysAsked(devices: Int): String
    val keysNoHelpers: String
    val keysNothingMissing: String
    /** Названные сообщения не вернуть: ключа к ним нет ни у одного устройства. */
    fun keysLost(messages: Int): String
    val keysNeedPhrase: String
    fun narrowWarning(circle: String): String
    fun narrowed(circle: String): String
    val noGroupKey: String
    val noGroupKeyAbout: String
    val askKey: String
    val asking: String
    val phraseWords: String
    val storyUnavailable: String

    // Список переписок и новая переписка.
    val write: String
    val noChatsYet: String
    val writeFirst: String
    val messageUnreadable: String

    /** «Отключить уведомления» в «⋯» переписки (ПЛАН-(ОУ)). */
    val notifyOff: String
    val notifyOffAbout: String

    /** Собеседник набирает текст (ПЛАН-(ОП)): в шапке переписки и вместо превью в «Чатах». */
    val typing: String
    /** Приложение собеседника открыто на экране. */
    val online: String
    /** «был(а) сегодня в 14:05»: [day] — «сегодня», «вчера» или число, [time] — часы. */
    fun lastSeen(day: String, time: String): String
    val newMessage: String
    val newChat: String
    val whomToWrite: String

    /** «Позвонить» во вкладке «Звонки» — окно поиска как у «Нового контакта» (заказчик 2026-10-24, 5а#). */
    val whomToCall: String
    val callAudio: String
    val callVideo: String
    val callGroup: String

    /** Найденного — в контакты отдельной кнопкой: само «Написать» и «Позвонить» в книгу не добавляет. */
    val toContacts: String
    val phoneInTima: String
    val noSuchNumber: String
    val searching: String
    val find: String

    // Новый контакт.
    val newContact: String
    val phoneNumber: String
    val nameYouCall: String
    val optional: String
    val section: String
    val commonSection: String
    val newSection: String
    val title: String
    val sectionExample: String
    val moveLater: String
    val createSection: String

    // Приглашение.
    fun notInTima(phone: String): String
    val sendSms: String
    val sendSmsAbout: String
    val call: String
    val callAbout: String
    val share: String
    val shareAbout: String

    // Профиль.
    val profile: String
    val nameNotSetYet: String
    val nameHowShown: String
    val nameExample: String
    val nicknameFound: String
    val saved: String
    val save: String
    /**
     * Почему «Сохранить» не нажимается — красной строкой у кнопки (заказчик 2026-09-26:
     * «щас не видно, почему не активна кнопка»). [rules] — правила ника коротко.
     */
    fun saveNeedsNick(rules: String): String
    val saveNickTaken: String
    val nicknameNeverFreed: String

    /**
     * Ник задаётся один раз на личность (решение заказчика 2026-09-15). Пока не задан —
     * поле и это пояснение; задан — текст вместо поля и [nicknameLocked].
     */
    val nicknameOnce: String
    val nicknameLocked: String
    val phone: String

    /** Аватар: выбрать картинку, обрезать квадратом, убрать (Д8, 2026-09-15). */
    val avatarChange: String
    val avatarRemove: String
    val avatarCrop: String
    val avatarCropHint: String

    /**
     * Кнопка «Повернуть» на подрезке аватара.
     *
     * Нужна даже после того, как метка поворота камеры стала учитываться: метки не бывает
     * у снимков экрана и у картинок, прошедших через чужой редактор, а фотографию,
     * лежащую боком, человеку иначе не выправить — в приложение её уже внесли.
     */
    val avatarRotate: String

    /** Кнопка «Выбрать раздел»: открывает список тех, что уже заведены. */
    val pickSection: String


    /**
     * Кнопка «Создать раздел „X“» — когда набранного раздела ещё нет.
     *
     * Без неё контакт уходил В НЕСУЩЕСТВУЮЩИЙ раздел и пропадал с экрана: строка в книге
     * была, а показать её было негде — списки строятся по заведённым разделам. Ошибки при
     * этом не было никакой. Найдено заказчиком 2026-09-17.
     */
    fun createSectionNamed(name: String): String

    /** Отказ сохранить, пока раздела нет. */
    fun noSuchSection(name: String): String
    val avatarNotImage: String
}

/**
 * Вход, привязка устройства, виртуальные аккаунты и передача аккаунта.
 *
 * Здесь много длинных предупреждений, и они не украшение: экран входа объясняет цену
 * действия до кнопки, а не после. Переводить их придётся целиком — сокращать нельзя.
 *
 * Куски с подстановкой сделаны **функциями**, а не склейкой на экране: в другом языке
 * порядок слов иной, и «Код отправлен на » + номер перевести невозможно.
 */
interface AuthWords {
    /** Номер сборки внизу экрана входа: его спрашивает чинящий, а не человек. */
    fun build(version: String): String

    // Номер и код.
    val welcome: String
    val enterPhone: String
    val sending: String
    val getCode: String
    val alreadyHaveAccount: String
    val connectToAccount: String
    val confirmation: String
    fun codeSentTo(phone: String): String
    fun standSentCode(code: String): String
    val checking: String
    val confirm: String
    val changeNumber: String

    // Привязка второго устройства.
    val connectingDevice: String
    val connectingDeviceAbout: String
    val askingCode: String
    val oldChatsWontMove: String
    val newCode: String

    // Секретная фраза.
    val secretPhrase: String
    val secretPhraseAbout: String
    val wroteDown: String
    val phraseHint: String
    val phraseEntry: String
    fun accountExistsFor(phone: String): String
    val enter: String
    val otherNumber: String
    val noPhrase: String
    val startAnew: String

    // Виртуальный аккаунт.
    val virtualAccount: String
    val newNickname: String
    val newNicknameAbout: String
    val further: String
    val fiveAtMost: String
    val linkNotHiddenFromUs: String
    val yourSecretPhrase: String
    val yourSecretPhraseAbout: String
    val creating: String
    fun createAccount(nickname: String): String
    val wordsGoNowhere: String
    fun phraseOf(nickname: String): String
    val virtualPhraseSaved: String
    val virtualEntryFromYourNumber: String

    // Передача аккаунта.
    val giveAccount: String
    val takeAccount: String
    val whatHappens: String
    val transferTakesAll: String
    val transferCutsFuture: String
    val othersWontNotice: String
    val preparingCode: String
    val issueTransferCode: String
    val transferCode: String
    fun codeLives(minutes: Int): String
    val phraseSeparately: String
    val wrongPhraseCosts: String
    val transferCancelled: String
    val cancelTransfer: String
    val takeAccountAbout: String
    val accountPhrase: String
    val bringCodeHint: String
    val entryFromYourNumber: String
    val accountYours: String
    val accountYoursAbout: String
    val rotateGroupKeys: String
    val enterAccount: String

    // Подтверждение подключения на телефоне.
    val deviceConnected: String
    val deviceConnectedAbout: String
    val notConnectionCode: String
    val notConnectionCodeAbout: String
    val confirmConnection: String
    fun deviceNamed(name: String): String
    val deviceUnnamed: String
    val connectedDeviceCan: String
    val connecting: String
    val trust: String
    val reject: String

    // Список устройств.
    val watching: String
    val listNotCame: String
    val noDevices: String
    val reasonAbove: String
    val emptyListIsOurs: String
    val nameless: String
    val thisDevice: String
    val disconnect: String
    val disconnectDevice: String
    val disconnectAbout: String
    val keep: String

    // Выход из аккаунта и возврат (ПЛАН-(А)-ВЫХОДА-ИЗ-АККАУНТА.md, 2026-09-30).
    val signOut: String

    /** «Фраза и устройства» — ключ копии не получен, просьба фразой (заказчик 2026-09-30). */
    val keyMissingTitle: String
    val keyMissingAbout: String
    val requestKey: String
    val requestKeySend: String
    val requestKeySending: String
    fun requestKeyAsked(devices: Int): String
    val requestKeyNoHelpers: String
    val requestKeyGot: String
    val requestKeyNoAnswer: String
    fun requestKeyFailed(reason: String): String

    /** «Фраза и устройства» — сканер кода подключения (заказчик 2026-09-30, 1б). */
    val scanCode: String
    val scanCodeAbout: String
    val scanTitle: String
    val scanHint: String
    val scanNotOurs: String
    val scanNoCamera: String
    val scanClose: String
    val signOutAbout: String
    val signOutLast: String
    val signOutYes: String
    val revokedTitle: String
    val revokedAbout: String
    val signInAgain: String
    // Потерянный вход (2026-11-20): удалённая личность, только чтение, удалить с телефона.
    fun identityGone(date: String): String
    val signInByPhone: String
    val readChats: String
    val readOnlyNote: String
    val forgetHere: String
    val forgetHereAsk: String
    val lostShort: String
    val otherAccount: String
    val returnTitle: String
    fun returnTo(name: String): String
    val listTimedOut: String
    val retryList: String

    // Виртуальные аккаунты списком.
    // Беды входа.
    fun badPhone(reason: String): String
    val wrongCode: String
    val codeExpired: String
    val timeIsUp: String
    val wrongPhrase: String
    val identityRefused: String
    /** Вход фразой прежней личности после «Начать заново» (Р38). */
    val identityClosed: String
    val codeTermOver: String
    val notYourVirtual: String
    val cancelDidNotReach: String
    val notTransferCode: String
    val needAccountPhrase: String
    val phraseDoesNotFit: String
    val threeTriesBurned: String
    val codeNotValid: String
    val phraseNotMain: String
    val nicknameTaken: String
    val nicknameRules: String
    val nicknameRulesShort: String
    val fiveIsLimit: String
    val virtualHasNoVirtuals: String
    val nicknameFree: String
    val nicknameBusy: String
    val onlyPhoneConfirms: String
    /** Строгий режим доверия, а телефон не подтверждён фразой (ДУ2). */
    val phoneUnproven: String
    /** Доверие к своим устройствам (ДУ5). */
    val deviceCertified: String
    val deviceUncertified: String
    val confirmWithPhrase: String
    val confirmWithPhraseAbout: String
    val confirmWithPhraseSend: String
    val certifyDevice: String
    val trustDone: String
    val trustNoKey: String
    fun trustFailed(reason: String): String
    /** Событие «это устройство не заверено» в «требовать» (отчёт QMTG, заказчик 2026-10-06). */
    val uncertifiedTitle: String
    val uncertifiedText: String
    val uncertifiedConfirm: String
    /** Что не так с фразой — до сервера (отчёт DGAR, 2026-10-06). */
    fun phraseCount(got: Int, need: Int): String
    fun phraseUnknown(list: String): String
    val phraseChecksum: String
    /** Фраза складывается, но от другого ключа личности. */
    val phraseOtherIdentity: String
    /** Отложенные аккаунты на экране входа (заказчик 2026-10-06): с какого дня на устройстве. */
    fun returnSince(date: String): String
    val returnChecking: String
    val returnGone: String
    val forgetAccount: String
    /** «Начать заново» с номера этого аккаунта (ДУ6). */
    val replacedTitle: String
    val replacedAbout: String
    val replacedCancel: String
    val replacedCancelSend: String
    val replacedItsMe: String
    val replacedCancelled: String

    /** Запрет «Начать заново» (ДУ10, Р41). */
    val banTitle: String
    val banAbout: String
    val banSendCode: String
    val banCodeHint: String
    val banConfirm: String
    val bannedTitle: String
    /** М5: сменить ключ копии после отключения устройства. */
    val copyRotateTitle: String
    val copyRotateAbout: String
    val copyRotateSend: String
    val copyRotated: String
    /** Р44: завести копию ключей на работающем устройстве. */
    val copyStartTitle: String
    val copyStartAbout: String
    val copyStartSend: String
    val copyStarted: String
    /** ДУ9, Р34: перерегистрация — тексты §2б. Даты — уже отформатированные. */
    val reregTitle: String
    val reregAbout: String
    val reregStart: String
    val reregEntryTitle: String
    val reregEntryAbout: String
    val reregPhraseAbout: String
    val reregOpen: String
    val reregStale: String
    fun reregNewAbout(from: String, to: String): String
    val reregOldAbout: String
    val reregClaim: String
    val reregClaimed: String
    fun reregClaimedAbout(from: String, to: String): String
    fun reregDisputedNewAbout(from: String, to: String): String
    fun reregWindowNew(to: String): String
    fun reregWindowOld(to: String): String
    val reregConfirm: String
    val reregConfirmed: String
    /** Р53: предел SMS на номер исчерпан. */
    val tooManyCodes: String
    /** Р54: полоса в переписке прежней личности во время перерегистрации. */
    val reregSenderWarn: String
    fun reregConfirmedWait(to: String): String
    val reregOldPhrase: String
    val reregNewPhrase: String
    val reregNotInWindow: String
    /** ДУ9: смена номера аккаунта (смена SIM) — тексты §2б. */
    val phoneChangeTitle: String
    val phoneChangeAbout: String
    val phoneChangeNewHint: String
    val phoneChangeSendOld: String
    val phoneChangeSendNew: String
    val phoneChangeStart: String
    fun phoneChangeFiled(from: String, to: String): String
    fun phoneChangeOthers(phone: String): String
    fun phoneChangeWindow(to: String): String
    val phoneChangeConfirm: String
    fun phoneChangeDone(phone: String): String
    val phoneChangeExpired: String
    val phoneChangeCancelled: String
    val phoneChangeTaken: String
    val phoneChangeReregOpen: String
    val phoneChangeNotMine: String
    /** ДУ8, Р17: в «требовать» новая личность заводится только на телефоне Android. */
    val phoneRequired: String
    val reregNewWon: String
    val reregOldLost: String
    fun reregNewLost(date: String): String
    val reregOldWon: String
    fun reregExtended(from: String, to: String): String
    val revokedReregistered: String
    val revokedDisputed: String
    val reregFight: String
    val reregNewAccount: String
    val peerReregistered: String
    fun peerDisputed(to: String): String
    val peerDisputeOver: String
    val peerBackToOld: String
    /** Р48: к аккаунту добавлено новое устройство — событие в подокне. */
    val deviceAddedTitle: String
    fun deviceAddedText(platform: String): String
    val deviceAddedOpen: String
    val bannedAbout: String
    val banDone: String
    /** Экран входа: владелец закрыл «Начать заново». */
    val startAnewBanned: String
    val nothingToCancel: String
    /** Заверение по QR (Р32). */
    val showCertifyCode: String
    /** Строки переписки о смене личности собеседника (ДУ6, Р8, Р10, Р30). */
    val identityChangedLine: String
    val identityRestoredLine: String
    val identityCancelledMark: String
    val certifyCodeAbout: String
    val certifyTitle: String
    val certifyAsk: String
    val certifyYes: String
    val codeNoLongerValid: String
    val codeReadWrong: String
    val deviceHasNoKey: String
    val tryAgain: String
    val listHasNothing: String
    val lastDevice: String
    val deviceNotDisconnected: String
    val listDidNotCome: String

    val virtualAboutShort: String
    val yourAccounts: String
    val noPhoneFoundByNickname: String
    val give: String
    val noVirtualsYet: String
    val actions: String
    val createVirtual: String
    val fiveAtMostShort: String
    val takeNeedsCodeAndPhrase: String
    val linkNotHiddenLong: String
}

/**
 * Мастер создания: разделы, шаги и их пояснения (ПЛАН-(СО)-СООБЩЕСТВ С5).
 *
 * Названия разделов и способов вступления лежат здесь, а не в перечислениях `Section` и
 * `Joining`: то же решение, что у тем и цветовых мест — перечисление остаётся ключом.
 */
interface WizardWords {
    val create: String
    val creating: String

    // Шаг раздела (ПЛАН-(РЗ)-РАЗДЕЛОВ Р5): в какой раздел набора сообществ положить созданное.
    val shelf: String
    val shelfAbout: String
    val shelfCommon: String
    val newShelfHint: String
    val createShelf: String

    /**
     * Кнопка «Перейти в группу» после создания.
     *
     * Нужна ровно в одном случае: часть номеров не нашлась, экран остался показывать
     * непозванных — и уйти с него было НЕЧЕМ. Кнопка при этом оставалась «Создать», и
     * нажатие на неё заводило ещё одну группу. Без предела. Найдено заказчиком 2026-09-17.
     */
    val goToCreated: String
    val next: String
    val gotIt: String

    // Шаги.
    val whatCreate: String
    val whichGroup: String
    val howJoin: String
    val howFound: String
    val discussable: String
    val naming: String
    val bringing: String

    // Разделы.
    val sectionGroup: String
    val sectionGroupAbout: String
    val sectionChannel: String
    val sectionChannelAbout: String
    val sectionCommunity: String
    val sectionCommunityAbout: String
    val sectionVoice: String
    val sectionVoiceAbout: String

    /** Подпись у раздела, которого ещё нет. Не «скоро»: это решение, а не очередь. */
    val waitsImplementation: String

    // Вид группы.
    val personal: String
    val personalAbout: String
    val personalExplain: String
    val public: String
    val publicAbout: String
    val publicExplain: String
    val kindIsFinal: String

    // Вступление.
    val openJoining: String
    val openJoiningAbout: String
    val closedJoining: String
    val closedJoiningAbout: String
    val noneForPersonal: String
    val openExplain: String
    val closedExplain: String
    val personalAlwaysClosed: String

    // Канал.
    val inCatalogue: String
    val inCatalogueAbout: String
    val inCatalogueExplain: String
    val byLink: String
    val byLinkAbout: String
    val byLinkExplain: String
    val commentsAllowed: String
    val commentsAllowedAbout: String
    val commentsAllowedExplain: String
    val commentsForbidden: String
    val commentsForbiddenAbout: String
    val commentsForbiddenExplain: String

    // Название и приглашения.
    val groupName: String
    val descriptionAbout: String
    val whomInvite: String
    val add: String
    val remove: String
    val numberAlreadyListed: String
    val groupCreatedNotInvited: String
    val communityCreatedNotLinked: String
    val nothingFreeToBring: String
}

/**
 * Названия вкладок, фильтров и режимов окон.
 *
 * Ключ — перечень вкладок в оболочке, слово — здесь. До Я2 вкладка была строкой и служила и тем, и другим:
 * перевести её было нельзя, потому что перевод сменил бы ключ.
 */
interface TabWords {
    // Окно «Телефон».
    val chats: String
    val contacts: String
    val calls: String
    val view: String

    // Фильтры журнала звонков.
    val all: String
    val fromBook: String
    val unknown: String
    val missed: String

    // Окна 2 и 3.
    val common: String
    val friends: String
    val catalogue: String

    // Окно 3: два способа смотреть одно и то же.
    val feed: String
    val slides: String

    // Окно 4.
    val answers: String
    val reactions: String
    val collections: String
    /** Вкладка «Указатели» окна «Общение» — вместо «Коллекций» (ПЛАН-(УК)). */
    val pointers: String

    // Фильтры «Реакций».
    val comments: String
    val marks: String

    // Окно 5.
    val subscribed: String
    val groups: String

    // Подвкладки и контур «Коллекций».
    val media: String
    val messages: String
    val open: String
    val personal: String

    // Окно «Страница» и его «Подписки» (ПЛАН-(ОЛ)-ЛЕНТ).
    val wall: String
    val subscriptions: String
    val channels: String
    val communities: String
    val people: String
}

/** Слова, встречающиеся всюду: кнопки, состояния, беды. */
interface CommonWords {
    val back: String
    val cancel: String
    val ready: String
    val send: String
    val hide: String
    val noConnection: String
    val nothingChosen: String
    /** Первое слово ответа на действие (`Answer`, заказчик 2026-10-06). */
    val answerDone: String
    val answerTrouble: String
    val answerWaiting: String
}

interface SettingsWords {
    val settings: String
    val language: String
    val languageAbout: String
    val appLanguage: String
    val country: String
    val countryAbout: String
    val countryHint: String

    /**
     * **Язык, на котором человек пишет, — не язык приложения** (Я12).
     *
     * Списком из наших трёх словарей он не выражается: сервер держит `lang` свободным
     * текстом, и человек вправе писать по-немецки, хотя немецкого интерфейса у нас нет.
     * Поэтому поле, а не список.
     */
    val writingLanguage: String
    val writingLanguageAbout: String
    val writingLanguageHint: String

    /** Какие языки человек читает. Пусто — только его собственный. */
    val readingLanguages: String
    val readingLanguagesAbout: String
    val readingLanguagesHint: String

    val whatToShow: String
    val onlyMyCountry: String
    val onlyMyLanguages: String
    val filterNotForChats: String
    val on: String
    val off: String
    val chosen: String
    val soon: String

    // Беды настроек языка и страны.
    val localeNotRead: String
    val localeNotSaved: String
}

/**
 * Оформление: названия тем и цветовых мест.
 *
 * **Названия лежат здесь, а не в перечислении.** До Я2 `ThemeChoice` и `ColorSlot` носили
 * их в себе — это ровно тот случай, ради которого выбран словарь на Kotlin: перечисление
 * остаётся ключом, а слово приходит из словаря.
 */
interface AppearanceWords {
    val themeLight: String
    val themeDark: String
    val themeCustom: String
    /** Готовые светлые темы из проб палитр (2026-11-16). */
    val themeOlive: String
    val themeEmerald: String

    val slotNavigation: ColorSlotWords
    val slotActivity: ColorSlotWords
    val slotConfirmed: ColorSlotWords
    val slotSurface: ColorSlotWords
    val slotFunctional: ColorSlotWords
    val slotText: ColorSlotWords
    val slotText2: ColorSlotWords
    val slotText3: ColorSlotWords
    val slotMy: ColorSlotWords
    val slotAuthor: ColorSlotWords
    val slotBorder: ColorSlotWords
    val slotLine: ColorSlotWords
    val slotOnAccent: ColorSlotWords
    val slotOnAmber: ColorSlotWords
    val slotInPlate: ColorSlotWords
    val slotSoftAccent: ColorSlotWords
    val slotQuiet: ColorSlotWords

    /** Единый красный приложения (заказчик 2026-10-08): «Завершить», «Закрыть», заблокированные. */
    val slotAlarm: ColorSlotWords
    /** Цвет ссылок в сообщениях (заказчик 2026-10-19). */
    val slotLink: ColorSlotWords

    /**
     * Беда с набранным цветом — фраза собирается здесь, из частей.
     *
     * Видом беды (`ColorTrouble`) она была до Я-D; вид остался в `core-ui`, где цвет и
     * разбирается, а словарю достались части фразы. Склеивать их на экране нельзя: на
     * другом языке порядок слов другой.
     */
    val colorEmpty: String
    fun colorNotHex(listed: String): String
    fun colorWrongLength(length: Int): String
    val qrTooLong: String
    val qrTooLongAbout: String

    val theme: String
    /** Тип своей темы и полосы авторов — «Цвета» (заказчик 2026-09-19). */
    val themeKind: String
    val themeKindAbout: String
    val authorStrips: String
    val authorStripsAbout: String
    val colors: String
    val palette: String
    val projectColors: String
    val customOnly: String
    val alphaHint: String
    val apply: String
    val takeFromLight: String
    val backToLight: String
    val backToDark: String

    /** Два цвета слились: экран перестал читаться, и «назад» подождёт. */
    val merged: String
    fun mergedAbout(front: String, back: String, ratio: String, where: String): String

    /** Где видна защищаемая пара — словами, которые человек прочтёт в предупреждении. */
    val placePlate: String
    val placeContent: String

    /**
     * Свои сохранённые оформления.
     *
     * Список стоит ПОД готовыми темами: сначала то, что есть у всех, потом собранное
     * самим. Пусто — вместо списка одна строка [savedNone]: пустой заголовок не
     * объясняет ничего, а строка объясняет, откуда список берётся.
     */

    /**
     * Шрифты и размеры — ПЛАН-(Ш)-ШРИФТОВ, решения заказчика 2026-09-15 и 2026-09-16.
     *
     * Размер показывается ЧИСЛОМ точек, а не процентом: в группе несколько кеглей, и
     * число называет главную строку — остальные едут за ней.
     */
    val fontAndSize: String
    val fontChoice: String
    val fontRoboto: String
    val fontOpenSans: String
    val fontSystem: String

    val sizes: String
    val sizeMessages: String
    val sizeTabs: String
    val sizeMenu: String
    val sizeHeaders: String
    val sizeLists: String
    val sizeSample: String
    val sizeSampleAbout: String
    fun points(value: Int): String

    val savedLooks: String
    val savedNone: String
    val saveName: String
    val saveLook: String
    val forgetLook: String

    /** Имя занято: сохранение перезапишет прежнее. Предупреждение, а не отказ. */
    fun saveWillReplace(name: String): String
}

/**
 * Цветовое место: название и пояснение под ним.
 *
 * Вместе по той же причине, что и [WindowName]: пояснение без названия — сирота, и
 * разойтись им негде. У трёх мест пояснение пустое, и это решение, а не пропуск:
 * название говорит само, подпись под ним была бы повтором.
 */
data class ColorSlotWords(val name: String, val about: String)

/** Разговор под записью и ветка в группе (ADR-0024). */
interface CommentWords {
    val comments: String
    val thread: String
    val hint: String
    val reply: String
    val closed: String
    val closedButOldStay: String
    val nobodyWroteYet: String
    val postGone: String
    val postGoneAbout: String
    val loading: String

    // ПЛАН-(КВ): окно комментариев с вложением.
    /** Вторая строка шапки: сколько всего, вместе с ответами. */
    fun count(n: Int): String
    /** Под комментарием: «↳ N ответов». */
    fun replies(n: Int): String
    /** Ветка комментариев (решение 34): «Ветка · N сообщений» — вместе с первым. */
    fun branch(n: Int): String
    /** Новое в ветке, где я писал: карточка и «Общение → Ответы». */
    val branchNews: String
    val hideReplies: String
    val showMore: String
    /** Над строкой ввода: «Ответ: имя». */
    fun answerTo(name: String): String
    val copyText: String
    val delete: String
    /** Плашка под шапкой окна: оценить запись или сменить свою эмоцию. */
    val rate: String
    val rateChange: String
    /** Нельзя написать: комментарии к описанию пишут участники. */
    val onlyMembers: String
    /** «Общение → Ответы»: строка ответа на мой комментарий. */
    val replyToYou: String

    /** Черта над первым новым комментарием (2026-12-09, 2а а). */
    val newComments: String
}

/** Сообщества (ПЛАН-(СО)-СООБЩЕСТВ). */
interface CommunityWords {
    val community: String
    val communities: String
    val subscribe: String
    val unsubscribe: String
    val bring: String
    val takeOut: String
    val bringOwn: String
    val bringingKeepsEverything: String
    val noDescription: String
    val emptyInside: String
    val opening: String
    val channel: String
    val group: String
    val personalGroup: String
    val yourCommunity: String
    val youSubscribed: String
    val youOwner: String
    val youAdmin: String
    val youNotSubscribed: String
    fun inside(howMany: Int, role: String): String
}

/**
 * Русский словарь.
 *
 * Он же образец для остальных: перевод — тот же список имён с другими значениями, и ни
 * одно имя не пропадает. Пропадёт — не соберётся.
 */
object RussianWords : Words {
    override val tag = "ru"
    override val ownName = "Русский"

    override val common = object : CommonWords {
        override val back = "Назад"
        override val cancel = "Отмена"
        override val ready = "Готово"
        override val send = "Отправить"
        override val hide = "Скрыть"
        override val noConnection = "Нет связи с сервером"
        override val nothingChosen = "Ничего не выбрано"
        override val answerDone = "Готово"
        override val answerTrouble = "Не получилось"
        override val answerWaiting = "Подождите…"
    }

    override val settings = object : SettingsWords {
        override val settings = "Настройки"
        override val language = "Язык"
        override val languageAbout = "Язык приложения. Сообщения не переводятся"
        override val appLanguage = "Язык приложения"
        override val country = "Страна"
        override val countryAbout = "Ею сервер отбирает выдачу: своё, а не весь мир. Пусто — показывать всё"
        override val countryHint = "RU"
        override val writingLanguage = "Язык, на котором я пишу"
        override val writingLanguageAbout =
            "По нему вас находят в языковых лентах. Это не язык приложения — их можно " +
                "выбрать разными"
        override val writingLanguageHint = "ru, en, de — код языка"
        override val readingLanguages = "Какие языки читать"
        override val readingLanguagesAbout = "Через запятую. Пусто — только ваш язык"
        override val readingLanguagesHint = "ru, en, es"
        override val whatToShow = "Что показывать"
        override val onlyMyCountry = "Только моя страна"
        override val onlyMyLanguages = "Только мои языки"
        override val filterNotForChats = "Переписки и ленты друзей это не касается"
        override val on = "включено"
        override val off = "выключено"
        override val chosen = "выбран"
        override val localeNotRead = "Не удалось прочитать язык и страну"
        override val localeNotSaved = "Не удалось сохранить — попробуйте позже"
        override val soon = "скоро"
    }

    override val appearance = object : AppearanceWords {
        override val themeLight = "Светлая"
        override val themeDark = "Тёмная"
        override val themeCustom = "Пользовательская"
        override val themeOlive = "Олива"
        override val themeEmerald = "Изумруд"

        override val slotNavigation = ColorSlotWords(
            name = "Навигация и действие",
            about = "логотип, текущее окно, «назад», «отправить»",
        )
        override val slotActivity = ColorSlotWords(
            name = "Активность",
            about = "счётчик непрочитанного",
        )
        override val slotConfirmed = ColorSlotWords(
            name = "Подтверждено",
            about = "доставлено, прочитано, метка E2E",
        )
        override val slotSurface = ColorSlotWords(
            name = "Фон содержимого",
            about = "лента и переписка",
        )
        override val slotFunctional = ColorSlotWords(
            name = "Фон панелей",
            about = "шапка, вкладки, строка ввода",
        )
        override val slotText = ColorSlotWords(
            name = "Текст",
            about = "основной",
        )
        override val slotText2 = ColorSlotWords(
            name = "Текст потише",
            about = "подписи, время",
        )
        override val slotText3 = ColorSlotWords(
            name = "Текст ещё тише",
            about = "третий уровень",
        )
        override val slotMy = ColorSlotWords(
            name = "Фон моих сообщений",
            about = "",
        )
        override val slotAuthor = ColorSlotWords(
            name = "Фон чужих сообщений",
            about = "",
        )
        override val slotBorder = ColorSlotWords(
            name = "Рамка сообщения",
            about = "",
        )
        override val slotLine = ColorSlotWords(
            name = "Линия списка",
            about = "между записями",
        )
        override val slotOnAccent = ColorSlotWords(
            name = "Текст на зелёном",
            about = "на кнопках, вкладках, плашке шапки",
        )
        override val slotOnAmber = ColorSlotWords(
            name = "Текст на янтаре",
            about = "на счётчике непрочитанного",
        )
        override val slotInPlate = ColorSlotWords(
            name = "Внутри плашки",
            about = "логотип и кнопки на салатовом",
        )
        override val slotSoftAccent = ColorSlotWords(
            name = "Тихая подложка",
            about = "невыбранная вкладка, поле ввода",
        )
        override val slotQuiet = ColorSlotWords(
            name = "Нейтральная подложка",
            about = "невыбранная подвкладка, капсула переключателя",
        )
        override val slotAlarm = ColorSlotWords(
            name = "Красный",
            about = "«Завершить», «Закрыть», отклонённый звонок, заблокированные, ошибки",
        )
        override val slotLink = ColorSlotWords(
            name = "Ссылки",
            about = "ссылки в сообщениях и пузырь «Перейти», если в сообщении цвет не задан",
        )

        override val colorEmpty = "Пусто. Наберите цвет: шесть знаков или восемь"
        override fun colorNotHex(listed: String) =
            "Не шестнадцатеричные знаки: $listed. Допустимы 0–9 и A–F"
        override fun colorWrongLength(length: Int) =
            "Знаков $length, а нужно 6 (цвет) или 8 (с непрозрачностью)"
        override val qrTooLong = "Код не показать"
        override val qrTooLongAbout = "Он слишком длинный для QR"

        override val theme = "Тема"
        override val themeKind = "Тип своей темы"
        override val themeKindAbout = "от него зависят цвета полос авторов в группах"
        override val authorStrips = "Цветные полосы авторов"
        override val authorStripsAbout = "в группе у каждого своя; выключено — у всех цвет контура"
        override val colors = "Цвета"
        override val palette = "Палитра"
        override val projectColors = "Цвета проекта"
        override val customOnly =
            "Свои цвета показываются, когда выбрана «Пользовательская». " +
                "Правки в ней сохраняются и при переключении на светлую или тёмную."
        override val alphaHint = "Первые два знака — непрозрачность: FF непрозрачный, 00 невидимый"
        override val apply = "Применить"
        override val takeFromLight = "Взять из светлой"
        override val backToLight = "Вернуть светлую"
        override val backToDark = "Вернуть тёмную"

        override val merged = "Так отсюда не выйти"

        // Фраза собирается целиком, а не склеивается из кусков на экране: на другом языке
        // порядок слов другой, и склейка разваливается первой (ПЛАН-(Я)-ЯЗЫКА §3).
        override val placePlate = "имя окна в шапке и стрелка «назад»"
        override val placeContent = "переключение окон и список настроек"

        override val fontAndSize = "Шрифты и размеры"
        override val fontChoice = "Шрифт"
        override val fontRoboto = "Roboto"
        override val fontOpenSans = "Open Sans"
        override val fontSystem = "Системный"

        override val sizes = "Размер текста"
        override val sizeMessages = "Сообщения"
        override val sizeTabs = "Вкладки окон"
        override val sizeMenu = "Меню и настройки"
        override val sizeHeaders = "Шапки"
        override val sizeLists = "Списки: чаты, контакты, каталоги"
        override val sizeSample = "Как это будет выглядеть"
        override val sizeSampleAbout = "Образец меняется вместе с настройками"
        override fun points(value: Int) = value.toString()

        override val savedLooks = "Сохранённые оформления"
        override val savedNone = "Подберите цвета и сохраните — оформление появится здесь"
        override val saveName = "Название"
        override val saveLook = "Сохранить"
        override val forgetLook = "Убрать"
        override fun saveWillReplace(name: String) = "«" + name + "» будет перезаписано"

        override fun mergedAbout(front: String, back: String, ratio: String, where: String) =
            "«$front» и «$back» слились: $ratio : 1. Этим нарисовано $where — " +
                "без них до оформления уже не дойти, поэтому «назад» подождёт." 
    }

    override val comments = object : CommentWords {
        override val comments = "Комментарии"
        override val thread = "Ветка"
        override val hint = "Написать комментарий…"
        override val reply = "Ответить"
        override val closed = "Обсуждение закрыто"
        override val closedButOldStay = "Обсуждение закрыто. Написанное раньше осталось"
        override val nobodyWroteYet = "Здесь ещё никто не написал"
        override val postGone = "Записи больше нет"
        override val postGoneAbout = "Разговор ушёл вместе с ней"
        override val loading = "Загружаем разговор…"
        override fun count(n: Int) = "$n " + ruPlural(n, "комментарий", "комментария", "комментариев")
        override fun replies(n: Int) = "↳ $n " + ruPlural(n, "ответ", "ответа", "ответов")
        override fun branch(n: Int) = "Ветка · $n " + ruPlural(n, "сообщение", "сообщения", "сообщений")
        override val branchNews = "Новое в ветке"
        override val hideReplies = "скрыть ответы"
        override val showMore = "Показать ещё"
        override fun answerTo(name: String) = "Ответ: $name"
        override val copyText = "Скопировать текст"
        override val delete = "Удалить"
        override val rate = "Оценить"
        override val rateChange = "Изменить"
        override val onlyMembers = "Писать здесь могут участники"
        override val replyToYou = "Ответ на ваш комментарий"
        override val newComments = "Новые комментарии"
    }

    override val trouble = object : TroubleWords {
        override val offline = "Нет связи с сервером"
        override fun refused(reason: String) = if (ServerRefusals.isCode(reason)) reason(reason) else "Сервер отказал: $reason"
        override fun reason(code: String) = ServerRefusals.ru[code]
            ?: "Сервер отказал — попробуйте позже. Повторится — отправьте отчёт о проблеме (код $code)."
        override val didNotReach = "Не дошло до сервера. Попробуйте ещё раз"
        override fun retryIn(seconds: Int) = "Нет связи с сервером — повторим через $seconds с"
        override val noConnection = "Нет связи"
    }

    override val problem = object : ProblemWords {
        override val whatHappened = "Что случилось"
        override val describeHint = "Опишите словами: что делали и что пошло не так"
        override val onlyYouKnow =
            "Журнал покажет, что происходило, но не то, чего вы ждали, — " +
                "это можете сказать только вы."
        override val whenBegan = "Когда это началось"
        override val today = "Сегодня"
        override val thisWeek = "На этой неделе"
        override val earlier = "Раньше"
        override val whatAbout = "О чём это"
        override val kindMessages = "Не приходят / не уходят сообщения"
        override val kindCalls = "Проблемы с звонком"
        override val kindLooks = "Отображение в приложении"
        override val kindOther = "Другое"
        override val whatGoes = "Что приложится"
        override val whatGoesAbout =
            "Переписка и файлы НЕ отправляются. В журнал попадают действия и ошибки — " +
                "что нажимали и что ответил сервер, — а не содержимое сообщений."
        override val crashesSentThemselves =
            "Отчёты о внезапном закрытии приложение отправляет само, тем же составом."
        override val watch = "Смотреть"
        override val stateNow = "Состояние сейчас"
        override val whatHappenedLog = "Что происходило"
        override val emptyDiary = "Журнал пуст"
        override val reportSent = "Отчёт отправлен"
        override val sending = "Отправляем…"
        override val send = "Отправить"
        override val writeAgainHow =
            "Чтобы написать ещё раз, выйдите и снова откройте «Сообщить о проблеме»."
        override val reportNumber = "Отчёт получен, номер:"
        override val nameItToSupport = "Назовите его, если будете общаться с технической поддержкой."
        override val willSendWhenOnline = "Отправим, когда появится связь"
        override val willSendWhenOnlineAbout =
            "Сети сейчас нет, отчёт сохранён на устройстве и уйдёт сам. Приложение " +
                "можно закрыть."
        override val couldNotSend = "Не удалось отправить — попробуйте ещё раз"
        override val writeWhatHappened = "Напишите, что случилось — без этого отчёт не отправить."
        override val photos = "Фото"
        override val photosAbout = "Снимок экрана или фото того, что видно: полосы, рябь, криво нарисованное. До трёх."
        override val addPhoto = "Приложить фото"
        override val removePhoto = "Убрать"
        override val photoNotImage = "Это не картинка — приложить нельзя"
        override val callFrame = "Кадр собеседника из звонка — уходит с отчётом"
        override fun photosGo(count: Int) = "Уйдёт фото: $count."
    }

    override val notices = object : NoticeWords {
        override val newMessage = "Новое сообщение"
        override val wroteToYou = "Написал вам"
        override val incomingCall = "Входящий звонок"

        // После «от» и «в» — родительный и предложный падежи: одна форма у 1, 21, 31…
        // (кроме 11), другая у остальных. «от 2 пользователей», «от 21 пользователя».
        override fun messagesFrom(people: Int) =
            "Сообщения от $people " + if (singular(people)) "пользователя" else "пользователей"

        override fun messagesInGroups(groups: Int) =
            "Сообщения в $groups " + if (singular(groups)) "группе" else "группах"

        override val newInGroup = "Новое в группе"
        override val repliedToYou = "Вам ответили"
        override val mentionedYou = "Вас упомянули"
        override fun repliedInGroups(groups: Int) = "Вам ответили в $groups " + if (singular(groups)) "группе" else "группах"
        override val newInChannel = "Новое в канале"
        override fun postsInChannels(channels: Int) = "Новое в $channels " + if (channels % 10 == 1 && channels % 100 != 11) "канале" else "каналах"

        override fun missedFrom(people: Int) =
            "Пропущенные звонки от $people " + if (singular(people)) "человека" else "человек"

        private fun singular(n: Int) = n % 10 == 1 && n % 100 != 11
    }

    override val switching = object : SwitchingWords {
        override val accounts = "Аккаунты"
        override val notSent = "не отправлено"
        override val virtualAccount = "Виртуальный аккаунт"
        override val addAccount = "Добавить"
        override val settingsHelpBugs = "Настройки, помощь, баги"
        override val notSentSection = "Не отправлено"
        override fun waiting(howMany: Int) = if (howMany == 1) {
            "Одно сообщение ещё не ушло."
        } else {
            "$howMany сообщений ещё не ушли."
        }
        override val waitingAbout =
            "Пока вы в этом аккаунте, они дойдут. Уйдёте — будут ждать вашего " +
                "возвращения: отправить их от имени другого аккаунта нельзя."
        override val waitForSending = "Подождать отправки"
        override val leaveNow = "Уйти сейчас"
    }

    override val bench = object : BenchWords {
        override val title = "Испытательный стенд звонков"
        override val about = "настройки публикации и числа замеров"

        override val flag = "Испытательный режим звонков"
        override val flagAbout =
            "Открывает окно стенда: выбор кодека и слоёв, числа трафика и нагрузки. " +
                "Выключение НЕ сбрасывает выбранный набор — он остаётся обычным поведением приложения."
        override fun presetNow(name: String) = "Звонки идут набором «$name»"

        override val sectionHow = "Как звоним"
        override val sectionPresets = "Наборы"
        override val sectionRun = "Прогон"
        override val sectionTraffic = "Что передаётся"
        override val sectionLoad = "Чем платит телефон"
        override val sectionRuns = "Прошлые прогоны"

        override val codec = "Кодек видео"
        override val backup = "Запасной кодек"
        override val noBackup = "нет"
        override val layers = "Слои"
        override val single = "один слой"
        override val simulcast = "simulcast"
        override val svc = "SVC"
        override val scalability = "Режим SVC"
        override val size = "Размер кадра"
        override val fps = "Кадров в секунду"
        override val bitrate = "Верхний битрейт"
        override val degradation = "Чем жертвовать при нехватке полосы"
        override val keepSize = "держать размер"
        override val keepFrames = "держать частоту"
        override val asWebrtc = "как решит WebRTC"
        override val dynacast = "Dynacast"
        override val crop = "Обрезка до кратного 16"
        override val encoderChoice = "Кодер (отправка)"
        override val decoderChoice = "Раскодировщик (приём)"
        override val asSettings = "как в настройках"
        override val adaptiveStream = "Adaptive Stream"

        override val sound = "Звук"
        override val red = "RED — избыточность"
        override val dtx = "DTX — не кодировать тишину"
        override val stereo = "Стерео"
        override val audioBitrate = "Битрейт звука"

        override val presetName = "Имя набора"
        override val remember = "Запомнить"
        override val forget = "Забыть"
        override val noPresets = "Наборов пока нет. Настройте и запомните под именем — иначе прогоны не с чем сравнивать"

        override val apply = "Применить сейчас"
        override val applyAbout =
            "Набор применится к идущему разговору: комната откроется заново, и связь прервётся на две-три секунды. " +
                "Прогон при этом закрывается — внутри одного прогона не бывает двух наборов"
        override val arm = "Начать прогон"
        override val disarm = "Остановить прогон"
        override val armAbout =
            "Забег идёт: каждый звонок берёт следующий набор, числа пишутся, файл ложится на телефон, " +
                "а в окне звонка видно номер прогона"
        override val idleAbout =
            "Пока не нажато, звонок идёт как обычный: наборы не переключаются, числа не пишутся. " +
                "Публикуется при этом выбранный набор — он и есть обычное поведение приложения"
        override val stop = "Прекратить запись"
        override val sectionProbe = "Проба кодеров"
        override val probeRun = "Проверить кодеры"
        override val probeAbout = "Каждый кодер и раскодировщик телефона сжимает и разворачивает тестовую картинку на всех размерах, которые даёт WebRTC. Около минуты, без звонка"
        override fun probeGoing(step: String) = "Идёт проба: $step"
        override fun probeSaved(path: String) = "Отчёт пробы: $path"
        override val runsBySelf =
            "Запись идёт сама, пока идёт разговор, и файл пишется, когда он кончится"
        override val speakerOff = "Отключить динамик"
        override val speakerOffAbout =
            "Во время прогона звук с сервера принимается и считается, но не играет — телефоны на одном столе не слышат друг друга"
        override val speakerOffNow = "Динамик выключен — звук с сервера не играет"
        override val skip = "Не учитывать первых секунд"
        override fun runAt(at: Int, total: Int) = "Прогон $at из $total"
        override val ringAbout =
            "Каждый новый звонок берёт следующий набор, по кругу. Оба телефона просто считают звонки — " +
                "списки одинаковы, значит идут в ногу; разошлись — видно по номеру здесь и в окне звонка"
        override fun savedTo(path: String) = "Отчёт записан: $path"
        override val notSaved = "Отчёт записать не удалось — смотрите журнал"
        override fun going(seconds: Int, samples: Int) = "Идёт: $seconds с, отсчётов $samples"
        override val startWhenSettled =
            "Начинать через несколько секунд после соединения: первые секунды занимает разгон полосы, и они портят среднее"
        override val appliesToNextCall =
            "Набор применяется к следующему звонку: кодек и слои участвуют в согласовании, и менять их посреди разговора — пересогласование, а иногда разрыв"

        override val up = "Вверх, по дорожкам"
        override val down = "Вниз, по дорожкам"
        override val rtt = "Оборот пакета"
        override val lost = "Потеряно пакетов"
        override val codecUp = "Кодек вверх"
        override val codecDown = "Кодек вниз"
        override val hardwareShort = "А"
        override val softwareShort = "П"
        override val framesUp = "Кадр вверх, по копиям"
        override val frameDown = "Кадр вниз"
        override val fpsUp = "Кадр/с вверх"
        override val qpUp = "QP вверх"
        override val fpsDown = "Кадр/с вниз"
        override val qpDown = "QP вниз"
        override val current = "Ток"
        override val onCharger = "на зарядке"
        override val mahSpent = "Ушло, мА·ч"
        override val currentAverage = "Ток, среднее"
        override val milliAmps = "мА"
        override val hardware = "аппаратный"
        override val software = "программный"
        override val phoneSent = "Телефон отдал"
        override val phoneReceived = "Телефон принял"

        override val cpu = "Процессор"
        override val memory = "Память"
        override val heat = "Нагрев"
        override val battery = "Заряд"

        override val seconds = "Секунд"
        override val upAverage = "Вверх, среднее"
        override val upPeak = "Вверх, потолок"
        override val cpuAverage = "Процессор, среднее"
        override val cpuPeak = "Процессор, потолок"
        override val heatPeak = "Нагрев, потолок"
        override val batterySpent = "Ушло заряда"

        override val on = "вкл"
        override val off = "выкл"
        override val millis = "мс"
        override val megabytes = "МБ"
        override val megabits = "Мбит/с"
        override val kilobits = "кбит/с"
    }

    override val windows = object : WindowWords {

        override val call = WindowName(
            full = "Звонок",
            short = "Звонок",
            about = "идёт разговор",
        )
        override val phone = WindowName(
            full = "Телефон",
            short = "Телефон",
            about = "чаты, книга, звонки",
        )
        override val social = WindowName(
            full = "Социальная лента",
            short = "Социум",
            about = "общая, друзья, каталог",
        )
        override val media = WindowName(
            full = "Медиа-лента",
            short = "Медиа",
            about = "лента и слайды",
        )
        override val activity = WindowName(
            full = "Свободное общение",
            short = "Общение",
            about = "истории, ответы, реакции",
        )
        override val page = WindowName(
            full = "Личная страница",
            short = "Страница",
            about = "профиль, коллекции, роли",
        )
        override val bench = WindowName(
            full = "Стенд звонков",
            short = "Стенд",
            about = "настройки и числа замеров",
        )

        override fun youAreHere(about: String) = "$about · вы здесь"
        override val navTipTitle = "Панель перехода"
        override val navTipText = "Внизу — окна приложения. Число на значке — сколько в окне новых уведомлений."
        override val navTipHow = "Убрать панель или переставить её можно в настройках."
        override val navTipOk = "Понятно"
        override val navTipSettings = "Настройки"
        override val mainSample = "Образец"
        override val mainLayout = "Расположение"
        override val mainHeaderFixed = "Шапка — всегда вверху"
        override val areaTabs = "Вкладки"
        override val areaSections = "Разделы"
        override val areaContent = "— список —"
        override val areaNav = "Панель перехода"
        override val navShown = "показана — уведомлений в шапке нет"
        override val navHidden = "скрыта — уведомления «Телефона» и «Социума» в шапке"
        override val transitionsTitle = "Переходы — куда ведёт вход в окно"
        override val arrivePanel = "Панель перехода"
        override val arriveSwitcher = "Переключение окон (шапка)"
        override val arriveSwipe = "Свайп"
        override val arriveRail = "Рейка окон"
        override val arrivePoint = "В точку окна"
        override val arriveStart = "С начала"
        override val transitionsAbout = "В точку окна — туда, где были в этом окне: вкладка и открытая переписка. С начала — первая вкладка, без открытого."
        override fun cameFrom(window: String) = "Вы пришли из окна «$window»"
        override fun cameFromTab(window: String, tab: String) =
            "Вы пришли из окна «$window», вкладка «$tab»"
    }

    override val settings2 = object : SettingsListWords {
        override val settings = "Настройки"

        override val groupAccount = "Аккаунт"
        override val groupApplication = "Приложение"
        override val groupBlogger = "Блогер"
        override val groupHelp = "Помощь"

        override val itemProfile = "Профиль"
        override val itemDevices = "Секретная фраза и устройства"
        override val itemNotifications = "Уведомления"
        override val itemPermissions = "Разрешения"
        override val permMicrophone = "Микрофон"
        override val permMicrophoneAbout = "Без микрофона звонка нет: собеседник вас не услышит."
        override val permCamera = "Камера"
        override val permCameraAbout = "Нужна для видеозвонка."
        override val permContacts = "Контакты"
        override val permContactsAbout = "Чтобы найти знакомых в TIMa по книге телефона."
        override val itemMedia = "Микрофон и камера"
        override val mediaMicrophone = "Микрофон"
        override val mediaMicrophoneAbout = "Скажите что-нибудь — полоса должна двигаться. Тихо у собеседника — прибавьте громкость."
        override val mediaSpeaker = "Колонки"
        override val mediaCamera = "Камера"
        override val mediaDefault = "Как в системе"
        override val mediaVolume = "Громкость микрофона"
        override val mediaLevelHint = "Уровень"
        override val mediaTestSound = "Проверить звук"
        override val mediaNoCamera = "Камера не показывает"
        override val mediaProcessing = "Обработка звука"
        override val mediaEcho = "Эхоподавление"
        override val mediaNoise = "Шумоподавление"
        override val mediaGain = "Автоусиление"
        override val mediaProcessingAbout = "Выключайте, только если мешает: гарнитура со своим шумодавом, музыка. В наушниках эхоподавление не нужно — его можно выключить. Здесь, в проверке, его не слышно: эхо появляется только в звонке."
        override val mediaNextCall = "Выбор действует со следующего звонка."
        override val mediaListen = "Слушать себя — лучше в наушниках, иначе засвистит"
        override val exitApp = "Закрыть приложение"
        override val exitAbout = "Звонки и сообщения не придут, пока TIMA снова не открыта"
        override val leaveApp = "Выйти"
        override val leaveAbout = "TIMA работает в фоне: звонки и сообщения придут"
        override val closeQuestion = "Закрыть или выйти вы хотите?"
        override val closeYes = "Закрыть"
        override val permBackground = "Работа в фоне"
        override val permAutostart = "Автозагрузка"
        override val permAutostartAbout = "Звонки и сообщения приходят, только пока TIMA запущена. С автозагрузкой она стартует при входе в Windows — сразу в трей, без окна."
        override val permAutostartOn = "Запускать при входе в Windows"
        override val permAutostartNoProgram = "Эта копия запущена не из установленной программы — включить автозагрузку нечем."
        override val warnTitle = "Звонки могут не дойти"
        override val warnWhere = "Исправить — в «Настройки → Разрешения»."
        override val eventsTitle = "События"
        override fun eventsCount(position: Int, total: Int) = "$position из $total"
        override val eventsNext = "Следующее"
        override val eventsSkipAll = "Пропустить все"
        override val eventsMore = "Ещё"
        override val eventsNew = "новое"
        override val eventsGoToUpdate = "Перейти к обновлению"
        override val eventsGotIt = "Понятно"
        override val eventsLineNotices = "Уведомления выключены"
        override val eventsLineCalls = "Канал «Звонки» выключен"
        override val eventsLineBattery = "Экономия батареи ограничивает TIMA"
        override val noticesShow = "Показывать уведомления"
        override val noticesWhat = "В уведомлении видно, кто написал или звонит, — и больше ничего."
        override val noticesNoText =
            "В шторке телефона текста сообщения нет: оно зашифровано, и вы увидите его, открыв переписку."
        override val noticesAllowed = "Разрешено"
        override val noticesAllow = "Разрешить"
        override val noticesRefused =
            "Система больше не спросит. Разрешение включается на странице приложения в настройках."
        override val noticesOpenSettings = "Открыть настройки"
        override val noticesAwake = "Не усыплять приложение"
        override val noticesAwakeAbout =
            "Чтобы сообщения и звонки приходили, когда приложение закрыто, система не должна его останавливать."
        override val noticesAwakeAsk = "Разрешить работу в фоне"
        override val noticesAwakeDone = "Разрешено"
        override val noticesVendors =
            "На телефонах realme, Xiaomi, Huawei и подобных этого мало: у них свои списки " +
                "автозапуска в настройках батареи, и добавить приложение туда можно только руками."
        override val noticesCalls = "Звонки"
        override val noticesCallsAbout =
            "Канал «Звонки» можно выключить отдельно от остальных уведомлений — тогда входящий не покажется."
        override val noticesCallsOn = "Канал «Звонки» включён"
        override val noticesCallsOff = "Канал «Звонки» выключен"
        override val warnNotices = "Уведомления выключены — входящий звонок не покажется и не прозвучит."
        override val warnCalls = "Канал «Звонки» выключен — входящий не покажется и не прозвучит."
        override val warnBattery = "Экономия батареи ограничивает приложение — в фоне его могут остановить, и звонок не дойдёт."
        override val warnFix = "Включить"
        override val warnLater = "Позже"
        override val noticesFullScreenOn = "Входящий на замке — во весь экран"
        override val noticesFullScreenOff = "Входящий на замке покажется строкой: во весь экран запрещено"
        override val soundsTitle = "Звуки"
        override val soundRing = "Мелодия звонка"
        override val soundMessage = "Звук уведомления"
        override val soundDefault = "Как в системе"
        override val soundSilent = "Без звука"
        override val soundFromSystem = "Из стандартных"
        override val soundFromFile = "Загрузить файл"
        override val noticesSeen = "Что видно в уведомлении"
        override val quietTitle = "Не беспокоить, в часы:"
        override val quietAbout = "Что глушить — галочками: звонки, сообщения"
        override val quietOff = "Выключено"
        override val quietOffAbout = "Уведомления в любое время"
        override val quietOn = "Включено"
        override val quietOnAbout = "В эти часы — без строки в шторке и без звука"
        override val quietFrom = "С"
        override val quietTo = "До"
        override val quietCalls = "Звонки"
        override val quietCallsAbout = "Входящий — строкой без мелодии и полного экрана; пропущенные — без строки"
        override val quietMessages = "Сообщения"
        override val quietMessagesAbout = "Личные и групповые — без строки в шторке и без звука"
        override val modesTitle = "Режимы"
        override val seenAfterTitle = "Прочитано — через"
        override val seenAfterAbout = "Сколько переписка должна быть на экране, чтобы сообщения стали прочитанными"
        override fun seenAfterOf(seconds: Int) = "$seconds с"
        override val insideTitle = "Внутри приложения"
        override val insideAbout = "Когда TIMA открыта, а вы в другом месте"
        override val insideOn = "Показывать"
        override val insideOff = "Не показывать"
        override val insideLook = "Вид в чатах и комментариях"
        override val insideLookAbout = "В остальных местах — всегда аватаром в шапке"
        override val insideLookFace = "Только аватар"
        override val insideLookOne = "Блок, 1 строка"
        override val insideLookTwo = "Блок, 2 строки"
        override val insideSampleChat = "Наш двор"
        override val insideSampleName = "Анна"
        override val insideSampleText = "Встречаемся в семь у входа"
        override val insideSeen = "Что видно внутри"
        override val insideSeenAbout = "Имя и текст или только имя"
        override val insideSeenText = "Имя и текст"
        override val insideSeenName = "Только имя"
        override val insideReplies = "Ответы вам"
        override val insideRepliesAbout = "На комментарии, под вашими записями, от каналов, групп и сообществ"
        override val insideGroups = "Группы"
        override val insideGroupsAbout = "Ответ на ваше сообщение или упоминание, даже если уведомления группы отключены"
        override val insideGroupsOn = "Только ответ вам или упоминание"
        override val insideHold = "Когда снимать"
        override val insideHoldAbout = "Другое окно и звонок уведомление не снимают"
        override val insideHoldOpen = "При входе в переписку"
        override val insideHoldOpenNow = "При входе"
        override val insideHoldCrossNow = "Крестиком"
        override val insideHoldOpenAbout = "Или в группу, канал, сообщество"
        override val insideHoldCross = "Только крестиком"
        override val insideHoldCrossAbout = "Или смахнув; до этого список копится, даже если всё прочитано"
        override val insideAfter = "После закрытия"
        override val insideAfterAbout = "Когда показывать новое, если уведомление закрыли"
        override val insideAfterTen = "Через 10 секунд"
        override val insideAfterChat = "Не показывать этот чат"
        override val insideAfterChatAbout = "Пока вы не откроете его или приложение заново"
        override val insideAfterApp = "Не показывать ничего"
        override val insideAfterAppAbout = "До следующего открытия приложения"
        override val insideClose = "Закрыть уведомление"
        override fun insideNew(count: Int) = "Новых: $count"
        override val mutedTitle = "Отключённые"
        override val unmute = "Включить"
        override val soundRingAbout = "Входящий звонок"
        override val soundMessageAbout = "Новое сообщение и пропущенный звонок"
        override val soundDefaultAbout = "Звук, выбранный в настройках телефона"
        override val soundFromSystemAbout = "Одна из мелодий телефона"
        override val soundFromFileAbout = "Свой звуковой файл"
        override val soundSilentAbout = "Уведомление придёт без звука"
        override val soundTooBig = "Файл больше 5 МБ — не взят"
        override val soundBadType = "Нужен звук: mp3, ogg, m4a или wav"
        override val soundsNotSynced = "Выбор у каждого устройства свой и между ними не переносится."
        override val itemVirtuals = "Аккаунты"
        override val itemAppearance = "Цвета"
        override val itemText = "Шрифты и размеры"
        override val itemMainWindow = "Главное окно"
        override val itemLanguage = "Язык"
        override val itemPrivacy = "Приватность и блокировки"
        override val itemStorage = "Память и трафик"
        override val itemCalls = "Звонки"
        override val itemCallBench = "Испытательный режим звонков"
        override val itemBlogger = "Окна блогера"
        override val itemQuestions = "Частые вопросы"
        override val itemProblem = "Сообщить о проблеме"
        override val itemSuggest = "Предложить изменения"
        override val itemUpdate = "Обновление"
        override val itemAbout = "О приложении"
    }

    override val update = object : UpdateWords {
        override val installed = "Обновление установлено"
        override fun runningVersion(version: String) = "Работает версия $version."
        override fun whatChanged(notes: String) = "Что изменилось: $notes"
        override val broken = "Обновление не завершилось"
        override fun brokenText(wanted: String, current: String) =
            "Вы начали ставить $wanted, но установка не дошла до конца — " +
                "работает прежняя $current."
        override val version = "версия"
        override val chatsUntouched = "Переписка и аккаунт не пострадали: установщик их не трогает."
        override val importantOut = "Вышло важное обновление"
        override fun availableVersion(version: String) = "Доступна $version."
        override val oldMayMisbehave = "Старая версия может работать неправильно."

        override fun installedVersion(version: String) = "Установлена $version"
        override val streamNotDeclared = "поток не объявлен"
        override val askingServer = "Спрашиваем сервер…"
        override val notConfigured = "Сервер обновлений не раздаёт"
        override fun download(megabytes: String) = "Скачать $megabytes МБ"
        override val install = "Обновить"
        override val notSelfUpdating =
            "Эта сборка обновляется не сама: поставьте новую версию обычным способом."
        override fun alienStream(version: String) =
            "Сервер предлагает $version — это другая сборка, не для этой версии"
        override val latestInstalled = "Установлена последняя версия"
        override val checkAgain = "Проверить ещё раз"

        override val mustUpdate = "Нужно обновиться"
        override val mustUpdateAbout =
            "Сервер больше не работает с этой версией приложения. Переписка и аккаунт на " +
                "месте — их ничто не трогает, — но отправлять и получать до обновления не выйдет."
        override val notSelfUpdatingLong =
            "Эта сборка обновляется не сама: поставьте новую версию обычным способом — " +
                "тем же, каким ставили эту."

        override fun downloading(percent: Int) = "Скачиваем $percent%"
        override val dontCloseApp = "Не закрывайте приложение, пока идёт скачивание"
        override fun installVersion(version: String) = "Установить $version"
        override val installNow = "Установить"
        override val downloadAndInstall = "Скачать и установить"
        override val installCancelled = "Установка отменена — окно системы закрылось"
        override val installCancelledAbout = "Пакет уже скачан: нажмите «Установить», и окно системы откроется снова."
        override val appWillClose = "Приложение закроется, и запустится установщик. Это займёт минуту."
        override val confirmSystemAsk = "Если система спросит разрешение на установку — подтвердите."
        override val comeBackAfter =
            "Когда установщик запустится, приложение автоматически закроется — войдите заново."
        override val dataStays =
            "Переписка, аккаунт и настройки останутся: они лежат отдельно от программы, и " +
                "установщик их не трогает. Неотправленное дойдёт после запуска новой версии."
        override val notNow = "Не сейчас"
        override val installerStarted = "Установщик запущен"
        override val waitSystemWindow = "Ждём окно системы — на медленных телефонах до минуты."
        override val confirmInSystem = "Подтвердите установку в окне системы."
        override val pressAgain = "Если окно закрылось или вы отказались — нажмите ещё раз."
        override val notDownloaded = "Обновление не скачалось"
        override val notDownloadedAbout = "Связь оборвалась. Попробуйте ещё раз."
        override val badPackage = "Скачанное не совпало с тем, что объявил сервер"
        override val badPackageAbout =
            "Ставить это нельзя: файл либо не докачался, либо подменён. Попробуйте ещё раз."
        override val noHash = "Сервер не объявил, что именно он раздаёт"
        override val noHashAbout =
            "Без этого проверить скачанное нечем, и мы не ставим. Это чинится на сервере."
        override val installNotStarted = "Установка не началась"
        override val tryAgain = "Попробовать ещё раз"
        override val installerDidNotStart = "установщик не запустился"
        override val cannotAskServer = "Не удалось спросить сервер — проверьте связь"
    }

    override val callLog = object : CallLogWords {
        override val outgoing = "исходящий"
        override val incoming = "входящий"
        // «Не дозвонился», а не «пропущенный»: пропустил не я, и поступают тут иначе —
        // перезванивают сразу, а не извиняясь.
        override val notAnswered = "не дозвонился"
        override val missed = "пропущенный"
        override val cancelled = "отменён"
        override val declined = "отклонён"
        override val busy = "занято"
        override val lost = "оборвался"
        override val ringing = "звонит"
        override val video = "видео"
        override val voice = "голос"
        override val today = "сегодня"
        override val yesterday = "вчера"
        override val nothingYet = "Звонков пока нет"
        override val nothingYetAbout =
            "Здесь будут входящие, исходящие и пропущенные — направление стрелкой, вид " +
                "значком. Повтор звонит тем же видом, каким звонили тогда."
        override val noConnection =
            "Журнал живёт на сервере — связи сейчас нет, и показать нечего. Что уже " +
                "приходило, осталось бы здесь; значит, до этого телефона журнал ещё не доезжал."
        override val journal = "Журнал звонков"
        override val journalAbout =
            "Журнал хранится на сервере и не удаляется. Здесь — копия, чтобы вкладка " +
                "открывалась без сети; убранное отсюда всегда доспрашивается заново."
        override fun rows(count: Int): String {
            val hundred = count % 100
            val ten = count % 10
            val form = when {
                hundred in 11..14 -> "строк"
                ten == 1 -> "строка"
                ten in 2..4 -> "строки"
                else -> "строк"
            }
            return "$count $form"
        }
        override fun occupied(rows: String) = "Занимает $rows"
    }

    override val storage = object : StorageWords {
        override val weeks = "Недели"
        override val months = "Месяцы"
        override fun keepFor(count: Int, weeks: Boolean): String {
            val hundred = count % 100
            val ten = count % 10
            val form = when {
                hundred in 11..14 -> if (weeks) "недель" else "месяцев"
                ten == 1 -> if (weeks) "неделя" else "месяц"
                ten in 2..4 -> if (weeks) "недели" else "месяца"
                else -> if (weeks) "недель" else "месяцев"
            }
            return "$count $form"
        }
        override val mediaAndFiles = "Медиа и другие файлы"
        override val mediaAndFilesAbout =
            "Фото и файлы личных переписок лежат на устройстве закрытыми. Удалённое после срока " +
                "почтальона вернуть можно, только если его ещё держит другое устройство."
        override val mediaPhotos = "Фото"
        override val mediaFiles = "Файлы"
        override val mediaVoices = "Голосовые"
        override val mediaInline = "Картинки в сообщениях"
        override val mediaInlineAbout = "Кеш загрузчика: докачиваются сами, пока живо сообщение"
        override val linkCards = "Карточки ссылок"
        override val linkCardsAbout = "Название и картинку для карточки телефон берёт с сайта сам — сайт видит ваш адрес. Выключено — ссылка уходит кнопкой"
        override val linkCardsOn = "Включены"
        override val linkCardsOff = "Выключены"
        override val mobileFiles = "Качать файлы по мобильной сети"
        override val mobileFilesAbout = "Фото и файлы личных переписок скачиваются сами, сразу как пришли, — без входа в переписку. " +
            "Выключено — по мобильной сети ждут Wi-Fi; не дождались срока почтальона — пропадут"
        override val always = "Всегда"
        override val clearNow = "Очистить сейчас"
        override val messages = "Сообщения"
        override val messagesAbout =
            "Срок для переписки не заводим, пока не решено, что значит «удалить». Стереть " +
                "сообщение на устройстве — не то же, что освободить место: вернуть его можно " +
                "только у собеседника, и то если у него оно ещё есть."
        override val diary = "Журнал"
        override val diaryAbout =
            "Что приложение записывает о своей работе — то, что уходит в отчёт о проблеме. " +
                "Переписки в нём нет."
        override val occupies = "Занимает"
        override val keep = "Держать"
        override val butNoMore = "Но не больше"
        override fun olderThan(term: String) = "Записи старше $term удаляются сами, по дням."
        override val whicheverFirst = "Что наступит раньше. Лишнее убирается с самых старых дней."
        override val clearDiaryNow = "Очистить журнал сейчас"
        override val clearDiaryAbout =
            "Журнал нужен, когда что-то сломалось: очищенный придётся набирать заново, и " +
                "отчёт о проблеме до тех пор будет пустым."
        override fun megabytes(value: Int) = "$value МБ"
        override fun kilobytesOccupied(value: String) = "$value КБ"
        override fun megabytesOccupied(value: String) = "$value МБ"
    }

    override val social = object : SocialWords {
        override val identityClaims = "Подтвердите личность"
        override fun identityClaimLine(newName: String, oldName: String) = "$newName начал заново вместо $oldName — номер тот же, ключ новый. Подтвердите, если уверены, что это он: ключ группы сменится"
        override val identityClaimConfirm = "Подтвердить"
        override val noGroupsYet = "Групп пока нет"
        override val lookingForGroups = "Смотрим, какие есть группы…"
        override val createFirst = "Создайте первую: плюс в правом нижнем углу."
        override val ifListNeverComes =
            "Если список не появится, значит не дошли до сервера — тогда здесь будет сказано."
        override val create = "＋ Создать"
        override val noCardsYet = "Карточек пока нет"
        override val lookingWhatFriendsOpened = "Смотрим, что открыли друзья…"
        override val cardsAbout =
            "Здесь появляются группы, которые люди из вашей книги положили себе на страницу."
        override val askSent = "просьба ушла"
        override val asking = "просим…"
        override val askToJoin = "Попроситься"
        override val personalGroup = "Личная группа"
        override val publicGroup = "Публичная группа"
        override val youOwner = "вы владелец"
        override val youAdmin = "вы админ"
        override val youModerator = "вы модератор"
        override val youMember = "вы участник"

        override val members = "Участники"
        override val access = "Доступ"
        override val invite = "Позвать"
        override val readingMembers = "Читаем состав"
        override val nobodyHereYet = "Здесь пока никого"
        override val inviteByPhone = "Позовите людей по номеру телефона"
        override val nickField = "Ник"
        override val fromContacts = "Из контактов"
        override val noSuchNickname = "Никто не занял этот ник"
        override val alreadyMember = "уже в группе"
        override val exclude = "Исключить"
        override fun bannedUntil(until: String) = "заблокирован до $until"
        override val owner = "владелец"
        override val admin = "админ"
        override val moderator = "модератор"
        override val member = "участник"
        override val roleUnknown = "роль неизвестна"

        override val closedAccess = "Доступ к закрытым записям"
        override val nobodyAsksAccess = "Доступ никому не открыт и никто его не просит"
        override val loading = "Загружаем…"
        override val accessOpen = "Доступ открыт"
        override val accessOpenAbout =
            "Вы видите закрытые записи этой группы. Срок покажет админ в описании."
        override val askSentTitle = "Просьба ушла"
        override val askSentAbout = "Админ ответит — ответ придёт сюда же. Повторно просить не нужно."
        override val declined = "Отказано"
        override val declinedAbout = "Админ не открыл доступ. Попросить можно снова — решение не вечно."
        override val askAgain = "Попросить снова"
        override val noAccess = "Доступа нет"
        override val noAccessAbout =
            "Часть записей вам не показана. Их существование не скрыто — скрыто содержимое."
        override val ask = "Попросить"
        override val asksAccess = "просит доступ"
        override val openForever = "доступ открыт · бессрочно"
        override fun openUntil(epoch: String) = "доступ открыт · до $epoch"
        override val declinedShort = "отказано"
        override val noAccessShort = "доступа нет"
        override val forever = "Бессрочно"
        override val decline = "Отказать"
        override val deciding = "решаем…"

        override val month = "Месяц"
        override val threeMonths = "Три месяца"

        override val badTerm = "Срок пишется как 2026-10 — год и месяц"
        override val adminOpensAccess = "Доступ открывает админ группы"
        override val communityDidNotOpen = "Сообщество не открылось"
        override val subscriptionNotChanged = "Не удалось изменить подписку"
        override fun alreadyInAnother(title: String) = "«$title» уже в другом сообществе"
        override val ownerLinks = "Вносить может владелец сообщества и владелец элемента"
        override val couldNotLink = "Не удалось внести"
        override val ownerUnlinks = "Вынимать может владелец сообщества и владелец элемента"
        override val couldNotUnlink = "Не удалось вынуть"
        override fun couldNotAsk(reason: String) = "Не получилось попроситься: $reason"
        override val groupsMayBeIncomplete =
            "Нет связи с сервером — список групп может быть неполным"
        override val cardsMayBeIncomplete =
            "Нет связи с сервером — карточки друзей могут быть неполными"
        override val numberAlreadyListed = "Этот номер уже в списке"
        override val membersMayBeStale = "Нет связи с сервером — список может быть устаревшим"
        override val noSuchNumber = "Этого номера в TIMA нет — позовите человека в мессенджер"
        override val ownerOrAdminChangesMembers = "Менять состав может владелец или админ"
    }

    override val book = object : BookWords {
        override fun inCard(count: Int) = "в карточке: $count"
        override val everyone = "Все"
        override val commonSection = "Общий"
        override val phoneSection = "Телефон"
        override val search = "Имя, ник или номер"
        override val searchChats = "Имя собеседника или текст"
        override val notRead = "Контакты не прочитаны"
        override val allow = "Разрешить"
        override val refuse = "Отказаться"
        override val openSettings = "Открыть настройки"
        override val notReadAbout =
            "Приложение возьмёт из телефонной книги имена и номера, чтобы " +
                "показать, кто из них уже в TIMa. Номера уходят на сервер " +
                "закрытыми: он сверяет их, не читая."
        override val addByHand = "Здесь контакты добавляют вручную"
        override val noBookHere = "Телефонной книги у настольной системы нет — добавьте по номеру."
        override val nobodyFound = "Никого не нашлось"
        override fun nothingMatches(search: String) = "По «$search» в контактах совпадений нет"
        override val bookEmpty = "В контактах пока никого"
        override val bookEmptyAbout = "Прочитаем телефонную книгу или добавьте человека по номеру."
        override val nameless = "Без имени"
        override val view = "Вид"
        override val sectionsLook = "Вид разделов"
        override val lookSample = "Как будет выглядеть"
        override val sampleSectionWork = "Работа"
        override val sampleSectionHome = "Дом"
        override val samplePerson = "Анна Петрова"
        override val samplePersonShort = "Анна"
        override val sampleGroup = "Команда разработки"
        override val sampleGroupAbout = "Планёрки, задачи, релизы"
        override val sampleMessage = "Привет! Собираемся в семь"
        override val subsections = "Отображение подразделов"
        override val folders = "Папки"
        override val foldersAbout = "разделы полосами, сворачиваются"
        override val menu = "Меню"
        override val menuAbout = "разделы строкой под вкладками"

        override val labelsTitle = "Подписи разделов"
        override val labelsIcons = "Ярлычки"
        override val labelsIconsAbout = "разделы значками"
        override val labelsNames = "Имена"
        override val labelsNamesAbout = "разделы словами"

        override val tileSizeTitle = "Размер ярлычков"
        override val tileSmall = "Мелкие"
        override val tileNormal = "Обычные"
        override val tileLarge = "Крупные"

        override val sectionsListLook = "Вид разделов и списка"
        override val listTitle = "Список"
        override val listTwo = "Две строки"
        override val listThree = "Три строки"
        override val listTwoChats = "обычный аватар; в «Чатах» сообщение одной строкой"
        override val listThreeChats = "крупный аватар; в «Чатах» сообщение на двух строках, в «Контактах» — ещё ник"
        override val listTwoCatalog = "название, вид и положение"
        override val listThreeCatalog = "третьей строкой — последнее сообщение, аватар крупнее"
        override val padStartTitle = "Отступ слева от аватара"
        override val padEndTitle = "Отступ справа от даты"
        override val listLook = "Вид списка"
        override val pauseTitle = "Пауза порядка после прокрутки, с"
        override val pauseAbout = "пока листаете и ещё столько секунд строки не переставляются"
        override val pauseOff = "Выкл"
        override val callsTitle = "Звонки"
        override val mergeCalls = "Объединять звонки подряд"
        override val mergeCallsAbout = "соседние звонки с одним человеком — одной строкой с числом"
        override val sampleMessageLong = "Привет! Собираемся в семь у входа в парк, потом к реке. Возьми, пожалуйста, плед и термос — вечером будет прохладно"

        override val commonSectionAbout = "сюда попадают все, кому раздел не выбран; убрать нельзя"
        override val sectionsItem = "Разделы"
        override val sectionsItemAbout = "создать, переименовать, переставить, убрать"
        override val sectionsScreen = "Разделы контактов"
        override val addSection = "Добавить раздел"
        override val newSectionName = "Название"
        override val sectionIcon = "Значок"
        override val noIcon = "без значка"
        override val removeSection = "Убрать раздел"
        override val removeSectionAbout = "люди из него вернутся в «Общий»"
        override val sectionsEmpty = "Разделов пока нет"
        override val sectionsEmptyAbout = "Раздел — полка для контактов: «Работа», «Дом», «Учёба». Заведите первый"
        override val sectionsScreenCommunity = "Разделы сообществ"
        override val sectionsEmptyAboutCommunity =
            "Раздел — полка для групп и каналов: «Работа», «Соседи», «Учёба». Заведите первый"
        override val removeSectionAboutCommunity = "группы из него вернутся в «Общий»"
        override val sectionsScreenPointers = "Разделы указателей"
        override val sectionsEmptyAboutPointers =
            "Раздел — полка для указателей: «Важное», «Работа», «Прочитать». Заведите первый"
        override val removeSectionAboutPointers = "указатели из него вернутся в «Общий»"
        override fun pointersInSection(count: Int): String {
            val ten = count % 10
            val hundred = count % 100
            return when {
                count == 0 -> "пусто"
                ten == 1 && hundred != 11 -> "$count указатель"
                ten in 2..4 && hundred !in 12..14 -> "$count указателя"
                else -> "$count указателей"
            }
        }
        override val removeSectionAsk = "Убрать раздел?"
        override val pointersLedgerTitle = "Журнал указателей"
        override val pointersLedgerAbout = "все указатели разом: в раздел, убрать, перейти"
        override val pointersEmpty = "Указателей пока нет"
        override val pointersEmptyAbout = "Указатель ставится в меню сообщения: «В указатели». Здесь они собраны по группам, сообществам и чатам"
        override val pointerKindChat = "чат"
        override val pointerKindGroupOpen = "группа открытая"
        override val pointerKindGroupClosed = "группа закрытая"
        override val pointerKindCommunity = "сообщество"
        override val pointerKindChannel = "канал открытый"
        override val pointerToSection = "В раздел"
        override val pointerRemove = "Убрать"
        override val pointerOpen = "Перейти"
        override fun pointerRemoveEntityAsk(title: String) = "Убрать все указатели «$title»?"
        override val pointerRemoveEntityAbout = "сами сообщения останутся на месте — уйдут только указатели"
        override val pointerWhereTo = "Куда положить выбранные"
        override val pointerUnavailable = "Сообщение недоступно"
        override val pointerLoading = "Сообщение загружается…"
        override val pointerSearch = "Текст сообщения"
        override val pointerAllKinds = "Все"
        override val pointerKindsChats = "Чаты"
        override val pointerKindsGroups = "Группы"
        override val pointerKindsCommunities = "Сообщества"
        override fun pointerChosen(count: Int) = "Выделено: $count"
        override val pointerRepeat = "назад — туда, куда переходили последний раз"
        override fun groupsInSection(count: Int): String {
            val ten = count % 10
            val hundred = count % 100
            return when {
                count == 0 -> "пусто"
                ten == 1 && hundred != 11 -> "$count группа"
                ten in 2..4 && hundred !in 12..14 -> "$count группы"
                else -> "$count групп"
            }
        }
        override fun peopleInSection(count: Int): String {
            val ten = count % 10
            val hundred = count % 100
            return when {
                count == 0 -> "пусто"
                ten in 2..4 && hundred !in 12..14 -> "$count человека"
                else -> "$count человек"
            }
        }
        override val moveUp = "Выше"
        override val moveDown = "Ниже"
        override val save = "Сохранить"
        override val showPersonAs = "Отображать пользователя как"
        override val whichName = "Какое имя отображать"
        override val strangerTitle = "Незнакомых показывать как"
        override val strangerAbout = "Тех, кого нет в ваших контактах"
        override val strangerWord = "Словом «Незнакомый»"
        override val strangerWordAbout = "Слово светло-оранжевым, за ним — как он назвал себя сам или ник"
        override val strangerTinted = "Выделить имя цветом"
        override val strangerTintedAbout = "Имя, #имя, @ник или «Без имени» — светло-оранжевым"
        override val strangerPlain = "Как обычного пользователя"
        override val strangerPlainAbout = "Цвет обычный, как у ваших контактов"
        override val name = "Имя"
        override val nameAbout = "своё, иначе из телефонной книги"
        override val userName = "#Имя пользователя"
        override val userNameAbout = "как он сам себя назвал"
        override val nickname = "Ник"
        override val nicknameAbout = "если человек его задал"
        override val phone = "Телефон"
        override val phoneAbout = "номер из книги"
        override val whatToShow = "Что показывать"
        override val showOutsiders = "Показывать тех, кого нет в TIMa"
        override val showOutsidersAbout = "раздел «Телефон» в конце списка"

        override val listsTitle = "Списки"
        override val listBook = "Книга"
        override val listBookAbout = "прочитаны из книги телефона"
        override val listTima = "TIMa"
        override val listTimaAbout = "добавлены вами — по номеру или по нику"
        override val listRemoved = "Убранные"
        override val listRemovedAbout = "не в контактах; переписка и звонки как обычно"
        override val listBlocked = "Заблокированные"
        override val listBlockedAbout = "не в контактах; переписки скрыты, звонок молчит"
        override val listEmpty = "Здесь пусто"
        override val ledgerTitle = "Журнал контактов"
        override val ledgerAbout = "раздел, список и своя мелодия — для нескольких сразу"
        override val ledgerAll = "Все списки"
        override val ledgerHelpTitle = "Что делают кнопки"
        override val ledgerHelpToSection = "Переносит выделенных в выбранный раздел — во вкладке «Контакты» они будут там"
        override val ledgerHelpRemove = "Кладёт в «Убранные»: из контактов пропадают, переписка и звонки идут как обычно"
        override val ledgerHelpBlock = "Кладёт в «Заблокированные»: из контактов пропадают, переписки скрыты, звонок молчит"
        override val ledgerHelpRestore = "Возвращает из «Убранных» и «Заблокированных» обратно в контакты"
        override val ledgerHelpSound = "Своя мелодия звонка выделенным: из стандартных, свой файл или «как в настройках»"
        override val ledgerHelpSelectTitle = "Квадрат справа"
        override val ledgerHelpSelect = "Выделяет человека для кнопок внизу. Нажатие на саму строку открывает его страницу"
        override val ledgerHelpFiltersTitle = "Полосы сверху"
        override val ledgerHelpFilters = "Разделы и списки — фильтры; выбранные складываются: «Работа» и «Заблокированные» — заблокированные из «Работы»"
        override val ledgerOwnSound = "Со своей мелодией"
        override val ledgerAllSections = "Все разделы"
        override val ledgerSelectAll = "Выделить все"
        override val ledgerSelectNone = "Сбросить выделение"
        override val ledgerSearch = "Имя или номер"
        override val ledgerToSection = "В раздел"
        override val ledgerRemove = "Убрать"
        override val ledgerBlock = "Заблокировать"
        override val ledgerRestore = "Вернуть"
        override val ledgerSound = "Звук"
        override val ledgerPickSection = "Куда положить выбранных"
        override val ledgerSoundTitle = "Мелодия звонка для выбранных"
        override val ledgerSoundAsSettings = "Как в настройках"
        override val ledgerSoundOnlyTima = "Мелодия — только тем, кто в TIMa: остальные вам не звонят через приложение"
        override fun ledgerSelected(count: Int) = "Выделено: $count"
        override val listPick = "Галочка — человек в списке"
        // Счёт людей тот же, что у разделов: правило склонения одно на словарь.
        override fun peopleInList(count: Int) = peopleInSection(count)
    }

    override val page = object : PageWords {
        override val call = "Позвонить"
        override val videoCall = "Видеозвонок"
        override val groupCall = "Групповой звонок"
        override val write = "Написать"
        override val commentsOn = "Записи можно обсуждать"
        override val commentsOff = "Обсуждения выключены"
        override val turnCommentsOff = "Выключить обсуждения"
        override val turnCommentsOn = "Включить"
        override val emptyHere = "Здесь пока пусто"
        override val emptyMine = "Записи, которые вы принесёте к себе, появятся тут"
        override val emptyTheirs = "Этот человек ещё ничего не показывает"
        override val loading = "Загружаем…"
        override val yourEntry = "Ваша запись"
        override val carriedByYou = "принесено вами"
        override val entryUnavailable = "Запись недоступна"
        override val openDiscussion = "Открыть обсуждение"
        override val closeDiscussion = "Закрыть обсуждение"
        override val remove = "Убрать"

        override val cannotCarry = "Эту запись нельзя унести к себе"
        override val entryGone = "Записи больше нет"
        override val couldNotRemove = "Не удалось убрать запись"
        override val ownerSwitchesPage = "Обсуждения выключает владелец страницы"
        override val pageGone = "Страницы больше нет"
        override val guestPage = "Страница"
        override val whatWeKnow = "Что мы о нём знаем"
        override val subscribe = "Подписаться"
        override val unsubscribe = "Отписаться"
        override val subscribeNotYet = "Пока не работает: у ленты человека нет читательской подписки"
        override val alreadyInContacts = "Уже в контактах"
        override val contactMeansFriend = "Контакт — это друг: на друзей подписка встаёт сама"
        override val nothingKnown = "Мы о нём ничего не знаем — ни имени, ни ника, ни номера"
        override val theyAddedYou = "Он добавил вас — его лента «друзьям» вам открыта"
        override val theyDidNotAddYou = "Он вас не добавил — видно только открытое всем"
        override val friendshipUnknown = "Дружбу выясняем…"
        override val subscribeAsks = "Подписка заберёт его историю и попросит добавить вас в контакты"
        override val ownerOrModeratorCloses = "Обсуждение закрывает владелец или модератор"

        override val myPage = "Моя страница"
        override val account = "Аккаунт"
        override val accountTemporary = "Аккаунт временный: он будет удалён через 3 месяца после создания"
        override val editProfile = "Редактировать профиль"
        override val nameSetByMe = "мной задано"
        override val nameSelfChosen = "как себя назвал"
    }

    override val groupCall: GroupCallWords = RussianGroupCall
    override val call = object : CallWords {
        override val incoming = "Входящий вызов"
        override val outgoing = "Вызов"
        override val calling = "Вызов…"
        override val accept = "Принять"
        override val noEngineHere = "На этом устройстве звонки пока не работают — ответьте на телефоне"
        override val decline = "Отклонить"
        override val cancel = "Отменить"
        override val hangUp = "Завершить"
        override val microphoneOn = "Микрофон включён"
        override val microphoneOff = "Микрофон выключен"
        override val cameraOn = "Камера включена"
        override val cameraOff = "Камера выключена"
        override val ended = "Звонок завершён"
        override val callAgain = "Перезвонить"
        override val close = "Закрыть"
        override val connecting = "Соединяем…"
        override val reconnecting = "Связь пропала, возвращаемся…"
        override val videoPaused = "Видео выключено: не хватает связи. Звук идёт"
        override val noMicrophone = "Нет доступа к микрофону — звонок без него не идёт. Разрешение включается в настройках устройства"
        override val noCamera = "Камера не разрешена — разговор идёт голосом. Разрешение включается в настройках устройства"
        override val activeCall = "Активный звонок"
        override val stripIncoming = "входящий звонок"
        override val stripCalling = "вызов…"
        override val stripConnecting = "соединяется…"
        override val stripTalking = "идёт"
        override fun stripPeople(n: Int) = "участников: $n"
        override val codingTitle = "Видео в звонке"
        override val codingAbout = "Видео кодирует и раскодирует чип телефона. Если картинка идёт с полосами или рябью, " +
            "выключите нужный переключатель — телефон перейдёт на программный. Действует сразу, и в идущем звонке."
        override val codingEncode = "Аппаратное кодирование"
        override val codingEncodeAbout = "Как вас видит собеседник. Выключено — ваше видео кодирует программа; " +
            "H.264 тогда недоступен, уходит VP8."
        override val codingDecode = "Аппаратное раскодирование"
        override val codingDecodeAbout = "Как вы видите собеседника. Выключено — его видео раскодирует программа."
        override val codingOn = "Включено"
        override val codingOff = "Выключено"
        override val backgroundVideo = "Видео при сворачивании"
        override val backgroundPause = "Пауза"
        override val backgroundKeep = "Продолжать показывать"
        override val backgroundVideoAbout = "Пауза — свернули приложение, и через 2 секунды ваше видео встаёт на паузу: собеседник видит, что вы свернули, вернётесь — видео пойдёт снова. Продолжать показывать — камера работает и в свёрнутом приложении, на телефоне горит значок камеры."
        override val peerShowsSelf = "Собеседник показывает себя, наша камера выключена — нажмите камеру, чтобы показать себя"
        override val peerStoppedVideo = "Собеседник перестал показывать себя"
        override val peerPausedVideo = "Собеседник свернул приложение — его видео на паузе"
        override val peerWeakVideo = "У собеседника слабая связь — видео выключено, звук идёт"
        override val ownWeakVideo = "Ваше видео выключено: слабая связь"
        override val peerLeft = "Собеседник положил трубку"
        override val peerAway = "Собеседник переподключается…"
        override fun presetApplied(name: String) =
            "Набор «$name» применён — связь прервалась на пару секунд не сама"
        override val presetRefused =
            "Набор не применён: сервер не дал войти заново. Разговор продолжается прежним набором"
        override val peerOffline = "Телефон собеседника не на связи — звонок придёт, когда он появится"
        override val stranger = "Незнакомый"
        override val panelSound = "Микрофон"
        override val panelCamera = "Камера"
        override val sheetTitle = "Настройки звонка"
        override val shareScreen = "Показать экран устройства"
        override val shareScreenAbout = "Собеседник видит ваш экран вместо камеры"
        override val saveTraffic = "Экономить трафик"
        override val saveTrafficAbout = "Видео собеседника не принимается, ваша камера гаснет; выключили — камера возвращается как была"
        override val adaptTitle = "Режим адаптации изображения"
        override fun adaptShift(x: String, y: String) = "сдвиг $x $y"
        override val filtersTitle = "Фильтры"
        override val filtersOn = "Включены"
        override val filtersBeauty = "Красота"
        override val filtersColor = "Цвет"
        override val filtersFace = "Лицо"
        override val filtersWrinkles = "Морщины"
        override val filtersReset = "Сбросить"
        override val filtersRowAbout = "Сглаживание, цвет, лицо, морщины — собеседник видит так же"
        override val filtersRearOnly = "«Лицо» и «Морщины» — только с передней камерой"
        override val filtersSettingsAbout = "Настроить без звонка: своё изображение и те же ползунки. «Лицо» и «Морщины» действуют только с передней камерой; «Красота» и «Цвет» — с обеими. Собеседник видит так же."
        override val filtersPreviewTrouble = "Камера не открылась — фильтры можно настроить, но не видно, как они выглядят"
        override val filtersNoGl = "Фильтры недоступны: видеокарта не даёт OpenGL. Звонок идёт без них"
        override val lipColorTitle = "Цвет помады"
        override val lipClassic = "Классический"
        override val lipPink = "Розовый"
        override val lipCoral = "Коралловый"
        override val lipBerry = "Ягодный"
        override val lipCherry = "Вишнёвый"
        override val blushSoft = "Мягкие"
        override val blushBright = "Яркие"
        override val blushAnime = "Аниме"
        override val blushStrokes = "Аниме-штрихи"
        override val blushHeart = "Сердечко"
        override val blushPink = "Розовые"
        override val blushCoral = "Коралловые"
        override val blushRed = "Красные"
        override val blushPeach = "Персиковые"
        override val blushLilac = "Сиреневые"
        override val zoomOff = "выключено"
        override fun zoomNow(step: String, hand: String) = "$step, ${hand.lowercase()}"
        override fun zoomShiftNow(step: String, x: String, y: String) = "$step, сдвиг $x / $y"
        override val zoomPairOnly = "Только в звонке на двоих"
        override val zoomFrontOnly = "Только с передней камерой"
        override val zoomPcAbout = "Своё изображение с начала звонка приближается и сдвигается кнопками — что видно в окошке, то видит собеседник. Не дальше края кадра, до 2×. В звонке меняется из «Настроек звонка» и запоминается."
        override val filterSmooth = "Сглаживание"
        override val filterWhiten = "Осветление"
        override val filterSharpen = "Резкость"
        override val filterBrightness = "Яркость"
        override val filterContrast = "Контраст"
        override val filterSaturation = "Насыщенность"
        override val filterWarmth = "Тепло"
        override val filterLookStrength = "Сила набора"
        override val lookNone = "Без набора"
        override val lookLight = "Светлый"
        override val lookCustom = "Свой"
        override val filterThin = "Тоньше лицо"
        override val filterEyes = "Глаза больше"
        override val filterLipstick = "Помада"
        override val filterBlush = "Румяна"
        override val filterForehead = "Лоб"
        override val filterBrows = "Между бровями"
        override val filterUnderEyes = "Под глазами"
        override val filterEyeCorners = "Уголки глаз"
        override val filterNasolabial = "Носогубные"
        override val zoomTitle = "Увеличение изображения"
        override val zoomAbout = "Своё изображение с начала звонка приближается и сдвигается к лицу: вниз и в сторону от руки, в которой телефон. Собеседник видит так же. Только передняя камера и звонок на двоих."
        override val handTitle = "Телефон в руке"
        override val handRight = "Правой"
        override val handLeft = "Левой"
        override val handBoth = "Обеими"
        override fun adaptOver(x: String, y: String) = "за краем $x $y"
        override val adaptAbout = "Поверх изображения — кнопки: приблизить своё изображение до 3× и сдвинуть его в любую сторону. Собеседник видит то же, что ваше окошко. Только в новом виде и в звонке на двоих; к следующему звонку — снова весь кадр."
        override val noAnswer = "Не дозвонились: никто не ответил"
        override val peerBusy = "Собеседник занят другим звонком"
        override val ringing = "Звонит…"
        override val peerDeclined = "Собеседник отклонил вызов"
        override val missedCall = "Пропущенный звонок"
        override val remoteHidden = "Видео собеседника скрыто — оно не принимается и трафик на него не идёт"
        override val remoteVideoNotArriving = "Видео собеседника не приходит — он его показывает, но до вас не доходит ни кадра"
        override fun remoteVideoNotDecoding(codec: String) = "Не можем показать видео. Видео собеседника приходит в $codec, но этот телефон не может его показать."
        override fun ownCodecUnsupported(codec: String) = "Собеседник вас не увидит: набор стенда требует $codec, а этот телефон его не кодирует"
        override fun sentCodecDiffers(asked: String, sent: String) = "Видео уходит в $sent, а просили $asked: телефон не отдал просимый кодек. Собеседник может не увидеть видео"
        override val hideRemote = "Скрыть видео"
        override val showRemote = "Показать видео"
        override val expand = "Развернуть"
        override val collapse = "Свернуть"
        override val openSettings = "Открыть настройки"
        override val report = "Пожаловаться"
        override val nextEvent = "Далее"
        override val previousEvent = "Назад"
        override fun ofTotal(one: Int, total: Int) = "$one из $total"
        override fun quality(level: String) = when (level) {
            "Excellent" -> "связь отличная"
            "Good" -> "связь хорошая"
            "Poor" -> "связь плохая"
            "Lost" -> "связи нет"
            else -> "связь выясняем"
        }
        override fun duration(seconds: Int): String {
            val s = seconds.coerceAtLeast(0)
            val m = s / 60
            val rest = s % 60
            return if (m < 60) {
                m.toString() + ":" + rest.toString().padStart(2, '0')
            } else {
                (m / 60).toString() + ":" + (m % 60).toString().padStart(2, '0') +
                    ":" + rest.toString().padStart(2, '0')
            }
        }
    }

    override val chat = object : ChatWords {
        override val videoCall = "Видеозвонок"
        override val yourNickname = "Ваш ник"

        override val onlyNarrow = "Круг можно только сузить — расширить нельзя"
        override val secretIsNarrow =
            "Зашифрованное сообщение читают только участники — сужать нечего"
        override val openAlreadyOut =
            "Открытое сообщение уже разошлось — зашифровать его задним числом нельзя"
        override val strangerNarrowsAdmin = "Чужое сообщение сужает админ группы"
        override val messageGone = "Сообщения больше нет в группе"
        override val offlineRetryLater = "Нет связи с сервером — повторите позже"
        override fun offlineRetryIn(seconds: Int) =
            "Нет связи с сервером — повторите через $seconds с"
        override val notMemberAnyMore = "Вы больше не участник этой группы"
        override fun tooLong(limit: Int) = "Слишком длинно: до $limit знаков"
        override val notAPhone = "Из этого номера не выходит телефона"
        override val ownNumber = "Это ваш собственный номер"
        override fun badPhone(reason: String) = "Номер не тот: $reason"

        override val addToContacts = "Добавить в контакты"
        override val foundInTima = "Найден в TIMa — подписка на его ленту оформится сама"
        override fun alreadyInBook(name: String) = "Уже в ваших контактах: $name"
        override val openPersonPage = "Открыть его страницу"
        override val notInTima = "В TIMa его нет. Контакт сохранится — позвонить можно телефоном"
        override val byNickname = "По нику"
        override val nicknameHint = "часть ника, от трёх знаков"
        override val findByNickname = "Найти"
        override val nobodyWithNickname = "С таким ником никого нет"
        override val searchFailed = "Не удалось спросить сервер"
        override val hitRemoved = "у вас в «Убранных»"
        override val hitBlocked = "у вас в «Заблокированных»"
        override val blockedYou = "Пользователь вас заблокировал"
        override val chatMenu = "Переписка"
        override val groupSettings = "Настройка группы"
        override val chatSettings = "Настройка переписки"
        override val myColor = "Мой цвет в группе"
        override val myColorAbout = "полоса у моих реплик — как её видят остальные"
        override val myColorAuto = "автоматический"
        override val myColorTaken = "занят"
        override val myColorReset = "Сбросить — автоматический"
        override val notSent = "Не отправлено"
        override val waitingTitle = "Ждёт отправки"
        override val waitingNoReason = "Ждёт очереди — попыток ещё не было"
        override fun waitingAbout(attempts: Int, seconds: Int): String {
            val tries = if (attempts == 0) "попыток ещё не было" else "попыток: $attempts"
            val next = when {
                seconds <= 0 -> "следующая — при ближайшем проходе"
                seconds < 60 -> "следующая через $seconds с"
                else -> "следующая через ${seconds / 60} мин"
            }
            return "$tries · $next"
        }
        override val notSentNoReason = "Причина не сохранилась — сообщение старше этой сборки"
        override val sendAgain = "Отправить ещё раз"
        override val deleteMessage = "Удалить"
        override val reportProblem = "Сообщить о проблеме"
        override val menuReply = "Ответить"
        override val menuChange = "Изменить или удалить"
        override val menuEdit = "Изменить"
        override val menuDeleteForMe = "Удалить у себя"
        override val menuDeleteForAll = "Удалить у всех"
        override val menuShare = "Поделиться"
        override val menuCopy = "Скопировать текст"
        override val selectHint = "Выделите нужное и скопируйте — или весь текст кнопкой"
        override val menuPick = "В указатели"
        override val menuCarry = "Перенести себе"
        override val edited = "изменено"
        override val editing = "Изменение"
        override val replyingTo = "Ответ"
        override val deleted = "Сообщение удалено"
        override val copied = "Текст скопирован"
        override val picked = "Добавлено в указатели"
        override val pickedAlready = "Уже в указателях"
        override val picksFull = "Здесь уже 100 указателей — лишние уберите во вкладке «Указатели»"
        override val editStructure = "Правка меняет только текст: строки, заголовки и списки остаются"
        override val editInEditor = "Такое сообщение правится в редакторе"
        override val editImpossible = "Это сообщение изменить нельзя"
        override val linkGo = "Перейти"
        override val feedToday = "Сегодня"
        override val feedNew = "Новые сообщения"
        override val feedYesterday = "Вчера"
        override fun feedDay(day: Int, month: Int, year: Int?) =
            "$day ${RU_MONTHS[month - 1]}" + (year?.let { " $it" } ?: "")
        override val linkWatch = "Посмотреть"
        override val linkListen = "Прослушать"
        override fun linkPlayHint(listen: Boolean) =
            if (listen) "«Прослушать» — в окне TIMA, «Перейти» — в браузере" else "«Посмотреть» — в окне TIMA, «Перейти» — в браузере"
        override val linkAskOpen = "Перейти по ссылке? Проверьте сайт:"
        override val linkCopy = "Скопировать ссылку"
        override val messageAsk = "Перейти к сообщению?"
        override val refOpen = "Откройте сообщение"
        override val refItem = "Сообщение"
        override val gateBlocked = "В редакторе переход недоступен"
        override val fileOpen = "Открыть"
        override val fileOpenNone = "Открыть нечем — сохраните файл"
        override fun selected(count: Int) = "Выбрано: $count"
        override val copyUnavailable = "[сообщение недоступно]"
        override fun savedFiles(count: Int) = if (count == 0) "Ничего не сохранено" else "Сохранено файлов: $count"
        override val selectPick = "В указатели"
        override val selectCopy = "Скопировать"
        override val selectForward = "Переслать"
        override val selectDelete = "Удалить"
        override fun deleteManyTitle(count: Int) = "Удалить выбранные ($count)"
        override fun deleteManyAsk(count: Int) = "Удалить у всех: $count? Вернуть будет нельзя"
        override fun pickedMany(count: Int) = "Добавлено в указатели: $count"
        override fun forwarded(count: Int) = "Переслано: $count"
        override val forwardNothing = "Пересылать нечего: файлы — через «Сохранить как»"
        override val editLimit = "Сообщение уже исправлено три раза"
        override val deleteForAllAsk = "Удалить у всех? Вернуть будет нельзя"
        override val deleteOffline = "Нет связи — сообщение не удалено"
        override fun deleteRefused(code: String) = when (code) {
            "not_allowed" -> "Удалить у всех может только автор"
            else -> "Не удалено: $code"
        }
        override val pictureMissing = "Картинка не загрузилась"
        override val cloudFileTitle = "Файл по ссылке"
        override fun fileKindName(key: String) = when (key) {
            "program-android" -> "Программа Android"
            "program-windows" -> "Программа Windows"
            "program-mac" -> "Программа macOS"
            "program-linux" -> "Программа Linux"
            "program-script" -> "Скрипт — программа"
            "document-macro" -> "Документ с макросами"
            "archive" -> "Архив"
            "pdf" -> "Документ PDF"
            "document" -> "Документ"
            "table" -> "Таблица"
            "slides" -> "Презентация"
            "image" -> "Картинка"
            "audio" -> "Звук"
            "video" -> "Видео"
            "page" -> "Веб-страница"
            else -> "Файл"
        }
        override val cloudChecking = "Проверяем файл…"
        override val cloudNoAnswer = "Сервер файла не ответил — вид известен только по имени"
        override val cloudOpen = "Открыть в браузере"
        override val cloudSaving = "Скачиваем…"
        override val cloudSaved = "Сохранено"
        override val cloudSaveFailed = "Не скачалось — откройте в браузере"
        override val cloudSystemDownload = "Скачивание пошло — ход в шторке, файл ляжет в «Загрузки»"
        override fun cloudProgress(done: String, total: String?) = if (total != null) "Скачано $done из $total" else "Скачано $done"
        override val cloudCancel = "Отменить скачивание"
        override val cloudCancelled = "Скачивание отменено"
        override fun cloudBigToSystem(mb: Int) = "Файл больше $mb МБ — его скачивает «Загрузчик» Android в «Загрузки», ход в шторке"
        override val linkIsFile = "По ссылке не страница, а файл"
        override val linkChecking = "Проверяем, что по ссылке…"
        override fun linkFileIs(kind: String) = "По ссылке — файл: $kind"
        override val cardIsFile = "По ссылке файл, а не страница — вставлено кнопкой"
        override val fileProgram = "Это программа. Открывайте, только если доверяете отправителю"
        override val fileRisky = "Может быть опасным: внутри бывает программа"
        override fun fileDisguised(named: String, real: String) = "Файл назван как «$named», а на деле это «$real». Не открывайте"
        override val fileProgramOwn = "Программу TIMA не открывает: «Сохранить как», затем установите из приложения «Файлы» — Android спросит разрешение"
        override fun cloudFileIs(kind: String) = "Вид файла: $kind"
        override fun cloudKind(kind: String) = when (kind) {
            "document" -> "Документ"
            "audio" -> "Аудио"
            "video" -> "Видео"
            else -> "Файл"
        }
        override val place = "Место на карте"
        override val contact = "Контакт"
        override val quotedElsewhere = "Сообщение из другой переписки"
        override val continueReading = "Продолжить чтение"
        override val underlayUnavailable = "Недоступно — вступите в группу или попросите доступ у админа"
        override val emojiArea = "Эмоджи"
        override val attachArea = "Прикрепить"
        override fun attachItem(tag: String) = when (tag) {
            "file" -> "Файл"
            "document" -> "Документ"
            "picture" -> "Картинка"
            "camera" -> "Камера"
            "audio" -> "Аудио"
            "video" -> "Видео"
            "contact" -> "Контакты"
            "place" -> "Карта"
            "cloud.file" -> "Файл"
            "cloud.video" -> "Видео"
            "cloud.audio" -> "Музыка"
            else -> "Ссылка"
        }
        override val attachCloud = "Из облака"
        override val cloudTitleHint = "Название — можно пусто: возьмём имя файла"
        override fun composedInEditor(rows: Int) = "Оформлено в редакторе · " + when {
            rows % 10 == 1 && rows % 100 != 11 -> "$rows ряд"
            rows % 10 in 2..4 && rows % 100 !in 12..14 -> "$rows ряда"
            else -> "$rows рядов"
        }
        override val undo = "Вернуть"
        override fun mediaSummary(kind: String, count: Int, name: String) = when (kind) {
            "PHOTO" -> if (count > 1) "Фото · $count" else "Фото"
            "CONTACT" -> "Контакт" + name.ifBlank { null }?.let { ": $it" }.orEmpty()
            "PLACE" -> "Место" + name.ifBlank { null }?.let { ": $it" }.orEmpty()
            "LINK" -> "Ссылка" + name.ifBlank { null }?.let { ": $it" }.orEmpty()
            "VOICE" -> "Голосовое" + name.ifBlank { null }?.let { " $it" }.orEmpty()
            else -> "Файл: " + name.ifBlank { "без имени" }
        }
        override val fileDownload = "Скачать"
        override val sizeUnits = listOf("Б", "КБ", "МБ")
        override val fileSaveAs = "Сохранить как"
        override val photoForward = "Переслать"
        override val photoForwardTitle = "Переслать в переписку"
        override val photoForwarded = "Фото переслано"
        override val photoInfo = "Информация"
        override val photoName = "Имя"
        override val photoNoName = "не указано"
        override val photoWaitsWifi = "Ждёт Wi-Fi: по мобильной сети файлы не скачиваются — «Память и трафик»"
        override val voiceUnavailable = "Голосовое недоступно"
        override val voiceRecording = "идёт запись · стоп — послушать перед отправкой"
        override val voiceStopped = "послушайте и отправьте или удалите"
        override val voiceDeleteAsk = "Удалить запись?"
        override val voiceDelete = "Удалить"
        override val voiceKeep = "Оставить"
        override val voiceLimitSoon = "Осталось 30 секунд: запись идёт до 10 минут"
        override val voiceNoMic = "Микрофон недоступен — разрешите его в настройках телефона"
        override val voiceNotSent = "Голосовое не отправилось — нет связи"
        override val voiceArea = "Голосовое"
        override val voiceFailed = "Не играет: колонки недоступны"
        override val playerLoading = "Загрузка…"
        override val playerFailed = "Здесь не играет — откройте в браузере"
        override val playerLive = "● В эфире"
        override val playerBrowser = "Открыть в браузере"
        override val playerToWeb = "Браузерный проигрыватель"
        override val playerToOwn = "Встроенный проигрыватель"
        override val playerRestart = "Перезапустить видео"
        override val playerFull = "На весь экран"
        override val playerFullExit = "Выйти из полного экрана"
        override val playerAuto = "Авто"
        override val playerSettings = "Качество и скорость"
        override val playerQuality = "Качество"
        override val playerSpeed = "Скорость"
        override val playerMute = "Выключить звук"
        override val playerUnmute = "Включить звук"
        override val playerMarks = "Метки"
        override val mediaUnavailable = "недоступно"
        override val streamUnavailable = "поток недоступен"
        override val streamConnecting = "подключение…"
        override fun streamNow(title: String) = "Сейчас: $title"
        override fun streamListening(time: String) = "слушаете $time"
        override val photoRotate = "Повернуть"
        override val photoEdit = "Изменить"
        override val photoCrop = "Обрезать"
        override val photoBrush = "Кисть"
        override val photoArrow = "Стрелка"
        override val photoUndo = "Отменить"
        override val photoSave = "Сохранить"
        override val photoCancel = "Отмена"
        override val photoThin = "Тонко"
        override val photoThick = "Толсто"
        override val photoEditOnClose = "Изменённое фото уйдёт, когда закроете просмотр: одна правка на все изменения"
        override val photoEditSent = "Изменённое фото отправлено — у получателя на том же месте, с пометкой «изменено»"
        override val photoEditRefused = "Изменённое фото не ушло: правка больше не принимается (три правки или ключ сменился)"
        override val photoLoadFailed = "Фото не загрузилось — изменить не из чего"
        override val photoSend = "Отправить"
        override val photoText = "Текст"
        override val photoTextInk = "Текст"
        override val photoTextBack = "Фон"
        override val photoFaceNormal = "А"
        override val photoFaceBold = "Ж"
        override val photoFaceItalic = "К"
        override val photoTurnLocal = "Изменённая здесь — только у вас. Измените через редактор — отправим собеседнику (кнопка «Изменить»)."
        override val photoTurnLocalOnly = "Изменённая здесь — только у вас: «Сохранить как» или «Переслать»."
        override val photoEditNotMine = "Изменить и отправить можно только своё фото."
        override val photoEditNotSent = "Фото ещё не отправлено — изменить можно после отправки."
        override val photoEditLimit = "Это фото уже изменяли три раза — больше нельзя."
        override val photoEditKeyChanged = "Ключ переписки сменился с новым месяцем — прежнее фото больше не изменить."
        override val photoEditGroup = "В группе изменять фото пока нельзя."
        override val photoEditAdvice = "Отправьте фото заново или нажмите «Переслать»."
        override val photoRedo = "Повторить"
        override val photoApply = "Выполнить"
        override val photoCropAbout = "Растяните рамку пальцем, потом тяните любой угол. Галочка — обрезать"
        override val photoSize = "Размер"
        override val photoPixels = "Точек"
        override val photoFrom = "Прислал(а)"
        override val photoShareNone = "Отсюда поделиться нельзя — сохраните фото и отправьте файлом"
        override fun photoOf(index: Int, count: Int) = "$index из $count"
        override val fileGone = "Файла на сервере уже нет — попросить прислать снова"
        override val fileAsked = "Файла у сервера уже нет — попросили прислать снова; откроется, когда его загрузят"
        override val sending = "Отправляется…"
        override val sendFailed = "Не отправлено: нет связи с сервером"
        override val loadFailed = "Не загрузилось: нет связи с сервером"
        override val notLoaded = "Не загрузилось"
        override val again = "Повторить"
        override val photoTooMany = "Не больше 10 фото в одном сообщении"
        override fun fileRefused(reason: String) = when (reason) {
            "large" -> "Файл больше 10 МБ (себе — 50 МБ)"
            "type" -> "Такие файлы не отправляются: исполняемые, .html, .svg"
            "archive" -> "Архив или установщик: получатель увидит предупреждение"
            else -> "Файл не отправлен"
        }
        override val linkAsk = "Ссылка"
        override val linkPlace = "Ссылка на файл в облаке"
        override val placeYandex = "Яндекс Карты"
        override val placeGoogle = "Google Карты"
        override val placeAsk = "Координаты или ссылка на карту"
        override val placeNoAccess = "Нет доступа к местоположению — укажите точку вручную"
        override val ok = "Готово"
        override val cancel = "Отмена"
        override fun failReason(code: String): String? = when (code) {
            "level_in_private" -> "в личной группе такого круга нет — только «Зашифровано» и «Всем и всегда»"
            "secret_in_public" -> "публичная группа не шифруется — выберите открытый круг"
            "banned" -> "вы заблокированы в этой группе"
            "edit_limit" -> "у сообщения уже три правки"
            "edit_closed" -> "ключ сменился — исправить уже нельзя"
            "edit_not_author" -> "исправить может только автор"
            "edit_missing" -> "исправляемого сообщения больше нет"
            "edit_of_edit" -> "правку не правят — правится исходное"
            "payload_too_large" -> "сообщение слишком большое"
            "bad_level" -> "круг вне допустимых"
            "unknown_gk_version" -> "сервер не знает нашей версии ключа группы"
            "no_gk_version" -> "у зашифрованного сообщения нет версии ключа"
            "not_member" -> "вы не участник этой группы"
            else -> null
        }
        override val moveToSection = "Перенести в раздел"
        override val moveToSectionAbout = "куда положить эту группу"
        override fun inSection(name: String) = "сейчас — «$name»"
        override fun notInTimaChecked(phone: String) =
            "В TIMa нет номера $phone. Контакт сохранится — позвонить можно телефоном. " +
                "Если человек в TIMa есть, проверьте номер"

        override val access = "Доступность"
        override val members = "Участники"
        override val someone = "Участник"
        override val noGroups = "Групп пока нет"
        override val noGroupsAbout =
            "Здесь будут группы, которыми вы владеете, которые ведёте и в которых состоите. " +
                "Создание группы — из каталога окна «Социум»."
        override fun thread(count: Int): String {
            val tens = count % 100
            val word = if (tens in 11..14) {
                "ответов"
            } else {
                when (count % 10) {
                    1 -> "ответ"
                    2, 3, 4 -> "ответа"
                    else -> "ответов"
                }
            }
            return "ветка · $count $word"
        }
        override val messageUnavailable = "сообщение недоступно"
        override val messageUnavailableAsk = "Сообщение недоступно, запросить"
        override val noCopyTitle = "Копии ключей нет"
        override val noCopyText = "Введите фразу, чтобы история не пропала при потере телефона"
        override val noCopyEnter = "Ввести фразу"
        override val notDecrypted = "Не расшифровано"
        override val notDecryptedLost = "Не расшифровано: ключа не осталось"
        override val keyWaitTitle = "Ждём ключ от ваших устройств и собеседника"
        override val keyWaitTitleGroup = "Ждём ключ от ваших устройств и участников"
        override val openByPhrase = "Открыть через фразу"
        override val openAction = "Открыть"
        override val fromPhone = "Передать с телефона"
        override val fromPhoneHint = "Откройте приложение на телефоне — он передаст ключи"
        override fun phraseOpened(count: Int) = "Открыто через фразу: $count"
        override val phraseWrong = "Фраза не подошла"
        override val copyMissing = "Копии ключей нет — открыть через фразу нечего"
        override val unverifiedMark = "Не подтверждено: подпись автора не проверена"
        override val unverifiedWhy = "Ключа подписи устройства автора нет ни у кого. Автора и время назвал сервер — проверить их подписью нельзя. Когда ключ найдётся, пометка снимется сама."
        override val messageKeyLost = "Сообщение недоступно: ключа не осталось"
        override val decrypting = "расшифровывается…"
        override val addToSelf = "Добавить себе"
        override val narrowTo = "сузить до"
        override val narrow = "Сузить"
        override val messageHint = "Сообщение"
        override val nameless = "Без имени"

        override fun tooLarge(bytes: Int, limit: Int) =
            "Слишком большое: $bytes байт при пределе $limit"
        override fun keysAsked(devices: Int) =
            "Ключ запрошен у $devices устройств — история появится, когда кто-то ответит"
        override val keysNoHelpers =
            "Этих ключей нет ни у кого из участников — история до вашего прихода утрачена"
        override val keysNothingMissing =
            "Все ключи уже у вас: сообщение не читается по другой причине"
        override fun keysLost(messages: Int) =
            "Сообщений, которые не вернуть: $messages — ключа к ним не осталось ни у одного устройства"
        override val keysNeedPhrase =
            "Нужна секретная фраза: ею аккаунт защищён от угона номера. " +
                "Не знаете её здесь — напишите в группу с другого своего устройства: " +
                "ключ сменится, и новые сообщения откроются. Прежние — только по фразе"
        override fun narrowWarning(circle: String) =
            "Сузить до «$circle»? У тех, кто уже унёс сообщение к себе, оно останется"
        override fun narrowed(circle: String) = "Круг сужен: теперь «$circle»"
        override val noGroupKey = "Ключа этой группы на устройстве нет — поэтому она пуста"
        override val noGroupKeyAbout =
            "Сообщения есть, но открыть их нечем. Попросите ключ у участников или напишите " +
                "в группу с другого своего устройства: ключ сменится, и группа откроется вперёд."
        override val askKey = "Запросить ключ"
        override val asking = "Просим…"
        override val phraseWords = "Двенадцать слов через пробел"
        override val storyUnavailable = "Часть истории недоступна: она была до вашего прихода"

        override val write = "Написать"
        override val noChatsYet = "Переписок пока нет"
        override val writeFirst = "Напишите первому собеседнику"
        override val messageUnreadable = "сообщение не читается"
        override val typing = "печатает…"
        override val notifyOff = "Отключить уведомления"
        override val notifyOffAbout = "Без звука и строки в шторке — на всех ваших устройствах"
        override val online = "в сети"
        override fun lastSeen(day: String, time: String) = "был(а) $day в $time"
        override val newMessage = "новое сообщение"
        override val newChat = "Новая переписка"
        override val whomToWrite = "Кому написать"
        override val whomToCall = "Кому позвонить"
        override val callAudio = "Аудио"
        override val callVideo = "Видео"
        override val callGroup = "Групповой"
        override val toContacts = "В контакты"
        override val phoneInTima = "Номер телефона в TIMA"
        override val noSuchNumber = "Этого номера в TIMA нет — позовите человека"
        override val searching = "Ищем…"
        override val find = "Найти"

        override val newContact = "Новый контакт"
        override val phoneNumber = "Номер телефона"
        override val nameYouCall = "Имя — как будете звать его вы"
        override val optional = "необязательно"
        override val section = "Раздел"
        override val commonSection = "Общий"
        override val newSection = "Новый раздел"
        override val title = "Название"
        override val sectionExample = "Дача"
        override val moveLater = "Людей переложите в него потом — из строки контакта."
        override val createSection = "Создать раздел"

        override fun notInTima(phone: String) = "$phone · нет в TIMa"
        override val sendSms = "Отправить СМС"
        override val sendSmsAbout = "откроется приложение сообщений с готовым текстом"
        override val call = "Позвонить"
        override val callAbout = "обычный звонок телефоном"
        override val share = "Поделиться"
        override val shareAbout = "ссылка в любое приложение на телефоне"

        override val profile = "Профиль"
        override val nameNotSetYet = "Пока имя не задано, собеседники видят ваш номер."
        override val nameHowShown = "Имя — как вас показывать другим"
        override val nameExample = "Пётр Смирнов"
        override val nicknameFound = "Ник — по нему вас найдут"
        override val saved = "Сохранено"
        override val save = "Сохранить"
        override fun saveNeedsNick(rules: String) = "Запись невозможна — заполните ник: $rules"
        override val saveNickTaken = "Запись невозможна — ник занят, придумайте другой"
        override val nicknameNeverFreed =
            "Занятый ник не освобождается: сменив его, вы не отдадите прежний."
        override val nicknameOnce =
            "Ник задаётся один раз. Сменить его можно будет только с новой секретной фразой."
        override val nicknameLocked =
            "Ник задан и закреплён за этой фразой. Начнёте заново с другой — сможете сменить его или оставить."
        override val phone = "Телефон"
        override val avatarChange = "Сменить фото"
        override val avatarRemove = "Убрать фото"
        override val avatarCrop = "Обрезать"
        override val avatarCropHint = "Двигайте и растягивайте: в квадрат попадёт то, что видно"
        override val avatarRotate = "Повернуть"
        override val pickSection = "Выбрать раздел"
        override fun createSectionNamed(name: String) = "Создать раздел «$name»"
        override fun noSuchSection(name: String) =
            "Раздела «$name» нет. Создайте его или выберите из списка — иначе контакт " +
                "попадёт туда, где его не видно"
        override val avatarNotImage = "Это не картинка или файл повреждён"
    }

    override val pin: PinWords = RussianPinWords
    override val wall: WallWords = RussianWallWords
    override val editor: EditorWords = RussianEditorWords
    override val showcase: ShowcaseWords = RussianShowcaseWords
    override val groupLook: GroupLookWords = RussianGroupLookWords
    override val socium: SociumWords = RussianSociumWords
    override val suggest: SuggestWords = RussianSuggestWords
    override val accountList: AccountListWords = RussianAccountListWords

    override val auth = object : AuthWords {
        override fun build(version: String) = "сборка $version"

        override val welcome = "Добро пожаловать"
        override val enterPhone = "Введите номер телефона — пришлём код"
        override val sending = "Отправляем…"
        override val getCode = "Получить код"
        override val alreadyHaveAccount =
            "Аккаунт уже есть на телефоне? Это устройство можно подключить к нему — " +
                "код подтвердите телефоном."
        override val connectToAccount = "Подключить к аккаунту"
        override val confirmation = "Подтверждение"
        override fun codeSentTo(phone: String) = "Код отправлен на $phone"
        override fun standSentCode(code: String) = "Стенд прислал код в ответе: $code"
        override val checking = "Проверяем…"
        override val confirm = "Подтвердить"
        override val changeNumber = "Изменить номер"

        override val connectingDevice = "Подключение устройства"
        override val connectingDeviceAbout =
            "Откройте камеру на телефоне, где вы уже вошли, и наведите её на этот код. " +
                "Телефон спросит подтверждение — код действует пять минут."
        override val askingCode = "Просим код у сервера…"
        override val oldChatsWontMove =
            "Прежняя переписка на это устройство не переедет: ключи старых сообщений " +
                "оборачивались на другие устройства. Новые письма будут приходить на оба."
        override val newCode = "Новый код"

        override val secretPhrase = "Секретная фраза"
        override val secretPhraseAbout =
            "Двенадцать слов — единственный способ вернуться в аккаунт, если телефон " +
                "потерян. Запишите их по порядку и держите отдельно от телефона."
        override val wroteDown = "Записал"
        override val phraseHint = "слово слово слово…"
        override val phraseEntry = "Вход по фразе"
        override fun accountExistsFor(phone: String) =
            "У номера $phone уже есть аккаунт. Введите его секретную фразу — " +
                "двенадцать слов через пробел."
        override val enter = "Войти"
        override val otherNumber = "Другой номер"
        override val noPhrase =
            "Фразы нет? Можно начать заново: прежняя переписка не вернётся, а собеседники " +
                "увидят предупреждение о смене ключа личности."
        override val startAnew = "Начать заново"

        override val virtualAccount = "Виртуальный аккаунт"
        override val newNickname = "Ник нового аккаунта"
        override val newNicknameAbout =
            "Это отдельный пользователь: своя переписка, свои ключи, своя секретная фраза. " +
                "Телефона у него нет — находят его только по нику, поэтому ник обязателен."
        override val further = "Дальше"
        override val fiveAtMost =
            "Виртуальных аккаунтов на один номер — не больше пяти. Занятый ник не " +
                "освобождается никогда."
        override val linkNotHiddenFromUs =
            "Собеседники не увидят связи с вашим основным аккаунтом. От нас она не скрыта: " +
                "привязка хранится на сервере."
        override val yourSecretPhrase = "Ваша секретная фраза"
        override val yourSecretPhraseAbout =
            "Новый аккаунт заводится вашей подписью: телефона у него нет, и код на него не " +
                "придёт. Введите двенадцать слов вашего основного аккаунта — через пробел."
        override val creating = "Заводим…"
        override fun createAccount(nickname: String) = "Завести аккаунт «$nickname»"
        override val wordsGoNowhere =
            "Слова никуда не отправляются: из них считается подпись, и на этом они забываются."
        override fun phraseOf(nickname: String) = "Фраза аккаунта «$nickname»"
        override val virtualPhraseSaved =
            "Аккаунт заведён. Эти двенадцать слов — единственный способ вернуться в него. " +
                "Запишите их по порядку: показать второй раз будет нечем."
        override val virtualEntryFromYourNumber =
            "Войти в этот аккаунт заново можно только с вашего номера: своего телефона у " +
                "него нет, и код придёт вам."

        override val giveAccount = "Передать аккаунт"
        override val takeAccount = "Принять аккаунт"
        override val whatHappens = "Что произойдёт"
        override val transferTakesAll =
            "Аккаунт уйдёт целиком: переписка, группы, каналы, роли и владение. Ваши " +
                "устройства в нём будут отключены, и войти в него вы больше не сможете — " +
                "код на вход приходит владельцу, а владельцем станет другой человек."
        override val transferCutsFuture =
            "Передача отрезает будущее, а не прошлое: всё, что вы уже прочитали, осталось " +
                "на вашем телефоне, и передача этого не стирает."
        override val othersWontNotice =
            "Собеседники ничего не заметят: у аккаунта нет телефона, и они с самого начала " +
                "разговаривают с ником, а не с номером."
        override val preparingCode = "Готовим код…"
        override val issueTransferCode = "Выдать код передачи"
        override val transferCode = "Код передачи"
        override fun codeLives(minutes: Int) =
            "Покажите его тому, кому передаёте: он наведёт камеру. Код живёт " +
                "$minutes минут и годится один раз."
        override val phraseSeparately =
            "Фразу аккаунта передайте ОТДЕЛЬНО и другим путём — не тем сообщением, что код. " +
                "Вместе они и есть аккаунт: перехвативший одну переписку получит оба."
        override val wrongPhraseCosts =
            "Неверная фраза тратит попытку: после третьей код сгорит, и придётся выдать новый."
        override val transferCancelled = "Передача отменена — код больше не действует"
        override val cancelTransfer = "Отменить передачу"
        override val takeAccountAbout =
            "Нужны две вещи, и обе от того, кто передаёт: код и секретная фраза аккаунта. " +
                "Одного кода мало — он ничего не открывает без фразы."
        override val accountPhrase = "Секретная фраза аккаунта"
        override val bringCodeHint = "наведите камеру или вставьте код"
        override val entryFromYourNumber =
            "Дальше входить в этот аккаунт вы будете со своего номера: своего телефона у " +
                "него нет, и код придёт вам."
        override val accountYours = "Аккаунт ваш"
        override val accountYoursAbout =
            "Устройства прежнего владельца отключены, и вход в аккаунт теперь ваш. " +
                "Фразу смените: прежнюю знает тот, кто вам её дал."
        override val rotateGroupKeys =
            "В группах этого аккаунта нужно сменить ключ: до этого прежний владелец " +
                "продолжит читать в них новое. Откройте состав группы и смените ключ."
        override val enterAccount = "Войти в аккаунт"

        override val deviceConnected = "Устройство подключено"
        override val deviceConnectedAbout =
            "Новые сообщения будут приходить и на него. Прежняя переписка туда не " +
                "переедет: ключи старых сообщений оборачивались на другие устройства."
        override val notConnectionCode = "Это не код подключения"
        override val notConnectionCodeAbout =
            "Отсканирован другой код. Откройте на компьютере «Подключить к аккаунту» " +
                "и наведите камеру на код оттуда."
        override val confirmConnection = "Подтвердить подключение?"
        override fun deviceNamed(name: String) = "Устройство: $name"
        override val deviceUnnamed = "Устройство себя не назвало"
        override val connectedDeviceCan =
            "Подключённое устройство сможет читать новые сообщения этого аккаунта и писать " +
                "от вашего имени. Отключить его можно в списке устройств."
        override val connecting = "Подключаем…"
        override val trust = "Доверить"
        override val reject = "Отклонить"

        override val watching = "Смотрим…"
        override val listNotCame = "Список не пришёл"
        override val noDevices = "Устройств нет"
        override val reasonAbove = "Причина выше. Это не значит, что устройств нет"
        override val emptyListIsOurs =
            "Сервер пустой список не отдаёт — значит дело на этой стороне"
        override val nameless = "Без имени"
        override val thisDevice = "это устройство"
        override val disconnect = "Отключить"
        override val disconnectDevice = "Отключить устройство?"
        override val disconnectAbout =
            "Оно перестанет получать сообщения и потеряет доступ к аккаунту. Вернуть его " +
                "нельзя — на нём придётся подключаться заново."
        override val keep = "Оставить"
        override val signOut = "Выйти из аккаунта на этом устройстве"
        override val keyMissingTitle = "Ключ копии контактов не получен"
        override val keyMissingAbout =
            "Без него контакты и разделы с других ваших устройств сюда не придут. Ключ отдаст любое " +
                "ваше устройство, которое сейчас на связи, — подпишите просьбу секретной фразой."
        override val requestKey = "Запросить ключ"
        override val requestKeySend = "Отправить просьбу"
        override val requestKeySending = "Отправляем…"
        override fun requestKeyAsked(devices: Int) =
            "Просьба ушла, ждём ответа ваших устройств на связи: $devices. Это до трёх минут."
        override val requestKeyNoHelpers =
            "Ответить некому: других ваших устройств на связи нет. Откройте приложение на телефоне и попробуйте снова."
        override val requestKeyGot = "Ключ получен — контакты подтягиваются."
        override val requestKeyNoAnswer =
            "Ключ за три минуты не пришёл. Откройте приложение на телефоне и попробуйте снова."
        override fun requestKeyFailed(reason: String) =
            if (ServerRefusals.isCode(reason)) "Просьба не ушла. " + trouble.reason(reason) else "Просьба не ушла: $reason"
        override val scanCode = "Сканировать код"
        override val scanCodeAbout = "Подключить компьютер или телефон: код показан на его экране"
        override val scanTitle = "Код подключения"
        override val scanHint = "Наведите камеру на код с экрана нового устройства"
        override val scanNotOurs = "Это не код подключения TIMA"
        override val scanNoCamera = "Нет доступа к камере — разрешите его в настройках телефона"
        override val scanClose = "Закрыть"
        override val signOutAbout = "Аккаунт будет отложен: переписка и ключи останутся на устройстве. Вернуться — кнопкой «Вернуть прежний аккаунт» на экране входа"
        override val signOutLast = "Это последнее устройство аккаунта. Войти в него снова можно и по номеру телефона с секретной фразой"
        override val signOutYes = "Выйти"
        override val revokedTitle = "Это устройство отключено от аккаунта"
        override val revokedAbout = "Сервер больше не признаёт это устройство. Войдите снова: по QR-коду с телефона, где вы уже вошли, или по номеру телефона"
        override val signInAgain = "Войти снова"
        override fun identityGone(date: String) =
            "Личность этого аккаунта удалена" + (if (date.isNotBlank()) " $date" else "") +
                ". Восстановить нельзя, можно войти заново по номеру — это будет новая личность"
        override val signInByPhone = "Войти заново по номеру"
        override val readChats = "Читать переписки"
        override val readOnlyNote = "Только чтение — вход потерян"
        override val forgetHere = "Удалить с телефона"
        override val forgetHereAsk = "Удалить аккаунт с этого телефона? Его переписки и ключи на телефоне сотрутся"
        override val lostShort = "вход потерян"
        override val otherAccount = "Другой аккаунт"
        override val returnTitle = "Вернуть прежний аккаунт"
        override fun returnTo(name: String) = "Вернуть: $name"
        override val listTimedOut = "Список не пришёл за 20 секунд"
        override val retryList = "Повторить"

        override fun badPhone(reason: String) = "Номер не тот: $reason"
        override val wrongCode = "Код неверен или просрочен"
        override val codeExpired = "Код просрочен — запросите новый"
        override val timeIsUp = "Время истекло — запросите код заново"
        override val wrongPhrase = "Фраза не та — проверьте запись"
        override val identityRefused = "Сервер отказал в смене ключа личности"
        override val identityClosed =
            "Это фраза прежнего ключа личности: с этого номера начали заново. Вернуть её можно отменой " +
                "нового ключа личности с прежнего устройства или перерегистрацией."
        override val codeTermOver = "Срок кода вышел — попросите новый"
        override val notYourVirtual = "Это не ваш виртуальный аккаунт"
        override val cancelDidNotReach =
            "Отмена не дошла до сервера. Код ещё действует — попробуйте ещё раз"
        override val notTransferCode = "Это не код передачи — проверьте, что вставили целиком"
        override val needAccountPhrase =
            "Нужна фраза передаваемого аккаунта — её даёт тот, кто передаёт"
        override val phraseDoesNotFit =
            "Фраза не подходит. Осталось меньше попыток — после третьей код придётся выдать заново"
        override val threeTriesBurned = "Три неверные попытки — код сгорел. Попросите новый"
        override val codeNotValid = "Код не действует: он погашен, отменён или ему больше получаса"
        override val phraseNotMain =
            "Фраза не подошла. Это фраза вашего основного аккаунта — двенадцать слов через пробел"
        override val nicknameTaken = "Этот ник уже занят — придумайте другой"
        override val nicknameRules = "Ник — от 10 до 20 знаков: латиница, цифры, подчёркивание"
        override val nicknameRulesShort = "10…20 знаков: латиница, цифры, подчёркивание"
        override val fiveIsLimit = "Больше пяти виртуальных аккаунтов на номер нельзя"
        override val virtualHasNoVirtuals = "Виртуальный аккаунт не заводит виртуальных"
        override val nicknameFree = "Свободен"
        override val nicknameBusy = "Занят"
        override val onlyPhoneConfirms =
            "Подтвердить подключение может только телефон — на компьютере это не работает"
        override val phoneUnproven =
            "Сначала подтвердите этот телефон секретной фразой: «Настройки» → «Устройства» → «Подтвердить фразой»"
        override val deviceCertified = "заверено"
        override val deviceUncertified = "не заверено"
        override val confirmWithPhrase = "Подтвердить фразой"
        override val confirmWithPhraseAbout = "Это устройство ещё не заверено. Введите секретную фразу — тогда собеседники будут знать, что оно ваше. На телефоне фраза нужна один раз: дальше он сам заверяет ваши новые устройства."
        override val confirmWithPhraseSend = "Подтвердить"
        override val certifyDevice = "Заверить"
        override val trustDone = "Готово: устройство заверено"
        override val trustNoKey = "Сначала подтвердите этот телефон фразой"
        override fun trustFailed(reason: String) =
            if (ServerRefusals.isCode(reason)) trouble.reason(reason) else "Не получилось: $reason"
        override val uncertifiedTitle = "Это устройство не заверено"
        override val uncertifiedText =
            "Собеседники не могут прочитать сообщения с него, а их сообщения сюда не приходят. " +
                "Введите секретную фразу — один раз: после обновлений просить больше не будем. " +
                "Компьютер можно заверить и с телефона: «Показать код заверения» и сканировать его телефоном."
        override val uncertifiedConfirm = "Подтвердить фразой"
        override fun phraseCount(got: Int, need: Int) =
            "Введено слов: $got, а во фразе их $need. Проверьте, не слились ли два слова и не пропущено ли одно."
        override fun phraseUnknown(list: String) =
            "Таких слов нет в списке фраз: $list. Проверьте написание: только латинские буквы."
        override val phraseChecksum =
            "Все слова из списка, но фраза не сходится. Проверьте порядок и каждое слово: одна буква меняет слово."
        override val phraseOtherIdentity =
            "Фраза настоящая, но не от этого аккаунта. Возможно, в одном слове опечатка, которая дала другое " +
                "слово из списка, — сверьте с записью по буквам. Если с номера начинали заново, прежняя фраза не подходит."
        override fun returnSince(date: String) = "с $date"
        override val returnChecking = "Проверяю аккаунт…"
        override val returnGone = "Этого аккаунта на сервере больше нет: устройство отключено или аккаунт удалён."
        override val forgetAccount = "Забыть"
        override val replacedTitle = "С вашего номера начали заново"
        override val replacedAbout = "На другом устройстве завели новый ключ личности вашего аккаунта — так бывает, когда теряют телефон и фразу или перевыпускают SIM-карту. Собеседники пишут теперь ей, а не вам. Если это не вы — отмените: понадобится секретная фраза."
        override val replacedCancel = "Отменить новый ключ личности"
        override val replacedCancelSend = "Отменить"
        override val replacedItsMe = "Это я"
        override val replacedCancelled = "Новый ключ личности отменён: его устройства отключены, вы снова главный"
        override val banTitle = "Запретить «Начать заново без фразы»"
        override val banAbout =
            "Тогда войти в аккаунт без секретной фразы будет нельзя — даже с SIM-картой этого номера. " +
                "Запрет навсегда: снять его нельзя."
        override val banSendCode = "Получить код"
        override val banCodeHint = "Код из SMS"
        override val banConfirm = "Запретить навсегда"
        override val bannedTitle = "«Начать заново» запрещено"
        override val copyRotateTitle = "Сменить ключ копии"
        override val copyRotateAbout =
            "Вы отключили устройство — оно могло унести ключ копии вашей переписки. Введите секретную фразу: " +
                "копия перейдёт на новый ключ, и отключённое устройство её больше не откроет."
        override val copyRotateSend = "Сменить ключ"
        override val copyRotated = "Копия переведена на новый ключ"
        override val copyStartTitle = "Завести копию переписки"
        override val copyStartAbout =
            "Копия ключей хранит вашу переписку зашифрованной на сервере: новый телефон с секретной фразой поднимет её сам. " +
                "Введите фразу один раз — дальше копия пополняется сама."
        override val copyStartSend = "Завести копию"
        override val copyStarted = "Копия переписки заведена"
        override val reregTitle = "Перерегистрация"
        override val reregAbout =
            "Если доступ к аккаунту есть у кого-то ещё: прежняя фраза и код из SMS заведут новый ключ личности с новой фразой. " +
                "Прежние заверения снимутся, затем откроется окно подтверждения."
        override val reregStart = "Перерегистрировать"
        override val reregEntryTitle = "Перерегистрация аккаунта"
        override val reregEntryAbout = "Подтвердите номер аккаунта кодом из SMS — заведётся новый ключ личности с новой секретной фразой."
        override val reregPhraseAbout =
            "Аккаунт перерегистрирован на новый ключ личности. Прежние заверения сняты: работают только телефоны с секретной фразой. " +
                "В окне подтверждения — его даты в «Секретная фраза и устройства» — подтвердите перерегистрацию: прежняя фраза, " +
                "новая фраза и код из SMS. Не подтвердите — новый ключ личности будет удалён."
        override val reregOpen = "Идёт перерегистрация аккаунта: новый ключ личности до её исхода завести нельзя."
        override val reregStale = "Прежняя фраза не подтвердилась — начните перерегистрацию заново в «Секретная фраза и устройства»."
        override fun reregNewAbout(from: String, to: String) =
            "Аккаунт перерегистрирован на новый ключ личности. Прежние заверения сняты: работают только телефоны с секретной фразой. " +
                "С $from по $to подтвердите перерегистрацию — прежняя фраза, новая фраза и код из SMS. " +
                "Не подтвердите — новый ключ личности будет удалён."
        override val reregOldAbout =
            "С вашего аккаунта запущена перерегистрация на новый ключ личности. Если это не вы — подайте заявку «Аккаунт украден»: " +
                "нужны фраза и код из SMS. Если это вы — ничего делать не нужно."
        override val reregClaim = "Аккаунт украден"
        override val reregClaimed = "Заявка принята"
        override fun reregClaimedAbout(from: String, to: String) =
            "Заявка принята. Идёт спор за аккаунт до $to: заверять устройства и заводить новый ключ личности сейчас нельзя никому. " +
                "С $from по $to подтвердите заявку фразой и кодом из SMS."
        override fun reregDisputedNewAbout(from: String, to: String) =
            "Идёт спор за аккаунт до $to: подана заявка «Аккаунт украден». Заверять устройства сейчас нельзя. " +
                "С $from по $to подтвердите перерегистрацию — две фразы и код из SMS."
        override fun reregWindowNew(to: String) =
            "Пора подтвердить перерегистрацию: до $to введите прежнюю и новую фразы и код из SMS. Не подтвердите — новый ключ личности будет удалён."
        override fun reregWindowOld(to: String) = "Пора подтвердить заявку «Аккаунт украден»: до $to введите фразу и код из SMS."
        override val reregConfirm = "Подтвердить"
        override val reregConfirmed = "Подтверждение принято"
        override val reregSenderWarn = "Идёт перерегистрация аккаунта: собеседники пишут новому ключу личности — ответ на ваше сообщение придёт не сюда."
        override val tooManyCodes = "На этот номер уже отправили несколько кодов подряд — подождите немного и попробуйте снова."
        override fun reregConfirmedWait(to: String) = "Ваше подтверждение принято. Исход — после $to, когда закроется окно подтверждения."
        override val reregOldPhrase = "прежняя фраза"
        override val reregNewPhrase = "новая фраза"
        override val reregNotInWindow = "Подтверждение принимается только в окне подтверждения."
        override val phoneChangeTitle = "Смена номера"
        override val phoneChangeAbout =
            "Новый телефон или SIM-карта. Заявка — фраза и код на прежний номер. Через 3 месяца подтвердите её фразой и кодом на новый номер — тогда номер аккаунта сменится."
        override val phoneChangeNewHint = "новый номер, +79991234567"
        override val phoneChangeSendOld = "Отправить код на прежний номер"
        override val phoneChangeSendNew = "Отправить код на новый номер"
        override val phoneChangeStart = "Подать заявку"
        override fun phoneChangeFiled(from: String, to: String) =
            "Заявка на смену номера принята. С $from по $to подтвердите её фразой и кодом из SMS на новый номер."
        override fun phoneChangeOthers(phone: String) =
            "Номер аккаунта меняется на $phone. Если это не вы, у кого-то тоже есть доступ к вашему аккаунту: для защиты запустите перерегистрацию в «Секретная фраза и устройства» — код придёт на прежний номер."
        override fun phoneChangeWindow(to: String) =
            "Пора подтвердить смену номера: до $to введите фразу и код из SMS на новый номер. Не подтвердите — номер останется прежним."
        override val phoneChangeConfirm = "Подтвердить смену номера"
        override fun phoneChangeDone(phone: String) = "Номер аккаунта сменён на $phone."
        override val phoneChangeExpired = "Смена номера не подтверждена — номер аккаунта остаётся прежним."
        override val phoneChangeCancelled =
            "Заявка на смену номера отменена: запущена перерегистрация. Подать её заново можно, когда спор за аккаунт кончится."
        override val phoneChangeTaken = "Этот номер уже привязан к другому аккаунту."
        override val phoneChangeReregOpen = "Идёт перерегистрация аккаунта: сменить номер можно, когда спор кончится."
        override val phoneChangeNotMine = "Подтвердить смену номера может только ключ личности, подавший заявку."
        override val phoneRequired = "Новый аккаунт и новый ключ личности заводятся только на телефоне Android с приложением TIMA."
        override val reregNewWon = "Перерегистрация подтверждена. Прежний ключ личности удалён, ограничения сняты — заверяйте свои устройства как обычно."
        override val reregOldLost =
            "Ваш ключ личности удалён: перерегистрация подтверждена. Можно бороться за аккаунт — подать заявку заново — или завести новый аккаунт на другой номер."
        override fun reregNewLost(date: String) =
            "Перерегистрация не подтверждена. Ваш ключ личности будет удалён $date, аккаунт остаётся за прежним. " +
                "Можно повторить процедуру или завести новый аккаунт на другой номер."
        override val reregOldWon = "Перерегистрация отменена: аккаунт снова ваш, ограничения сняты."
        override fun reregExtended(from: String, to: String) =
            "Подтверждения пришли от обеих сторон. Спор продлён: новое окно подтверждения — с $from по $to."
        override val revokedReregistered = "Это устройство отключено: аккаунт перерегистрирован. Заверьте его заново с телефона по QR."
        override val revokedDisputed = "Это устройство отключено: подана заявка «Аккаунт украден». Заверять устройства до конца спора нельзя."
        override val reregFight = "Бороться за аккаунт"
        override val reregNewAccount = "Новый аккаунт"
        override val peerReregistered =
            "Собеседник перерегистрировал аккаунт: ключ личности сменился. Прежние сообщения у вас остались. Если сомневаетесь, что это он, — уточните."
        override fun peerDisputed(to: String) = "Аккаунт собеседника оспаривается до $to: подана заявка о краже."
        override val peerDisputeOver = "Спор за аккаунт собеседника завершён."
        override val peerBackToOld = "Собеседник вернулся к прежнему ключу личности — переписка снова с ним."
        override val deviceAddedTitle = "Добавлено новое устройство"
        override fun deviceAddedText(platform: String): String {
            val what = when (platform) {
                "android" -> "телефон Android"
                "ios" -> "iPhone"
                "desktop" -> "компьютер"
                else -> "устройство"
            }
            return "К вашему аккаунту подключили $what. Обычно это смена телефона. Если это не вы — отключите его в «Секретная фраза и устройства»."
        }
        override val deviceAddedOpen = "Открыть устройства"
        override val bannedAbout = "Войти в аккаунт можно только по секретной фразе. Снять запрет нельзя."
        override val banDone = "Запрет поставлен"
        override val startAnewBanned = "Владелец запретил «Начать заново» на этом аккаунте. Войти можно только по секретной фразе."
        override val nothingToCancel = "Отменять нечего"
        override val showCertifyCode = "Показать код заверения"
        override val identityChangedLine = "Собеседник сменил ключ личности: начал заново с того же номера. Прежние сообщения у вас остались, у него — нет. Если сомневаетесь, что это он, — уточните."
        override val identityRestoredLine = "Новый ключ личности собеседника отменён владельцем — переписка снова с прежним."
        override val identityCancelledMark = "ключ личности отменён владельцем"
        override val certifyCodeAbout = "Откройте на своём телефоне «Секретная фраза и устройства» → «Сканировать код» и наведите камеру на этот код"
        override val certifyTitle = "Заверить устройство"
        override val certifyAsk = "Устройство перед камерой станет доверенным: собеседники начнут писать и ему. Заверяйте только своё."
        override val certifyYes = "Заверить"
        override val codeNoLongerValid = "Код больше не действует — попросите на том устройстве новый"
        override val codeReadWrong = "Код прочитан неверно — отсканируйте заново"
        override val deviceHasNoKey = "Это устройство не может подтверждать: у него нет своего ключа"
        override val tryAgain = "Нет связи — попробуйте ещё раз"
        override val listHasNothing = "Нет связи — список показать не из чего"
        override val lastDevice = "Это единственное устройство аккаунта — отключить его нельзя"
        override val deviceNotDisconnected = "Нет связи — устройство не отключено"
        override val listDidNotCome = "Список не дошёл — нет связи с сервером"

        override val virtualAboutShort =
            "Виртуальный аккаунт — отдельный пользователь: своя переписка, свои ключи, " +
                "своя секретная фраза. Телефона у него нет, находят его по нику."
        override val yourAccounts = "Ваши аккаунты"
        override val noPhoneFoundByNickname = "нет телефона · находят по нику"
        override val give = "Передать"
        override val noVirtualsYet = "Виртуальных аккаунтов пока нет."
        override val actions = "Действия"
        override val createVirtual = "Завести виртуальный аккаунт"
        override val fiveAtMostShort = "не больше пяти на номер"
        override val takeNeedsCodeAndPhrase = "нужны код и фраза от того, кто передаёт"
        override val linkNotHiddenLong =
            "Связь с вашим основным аккаунтом не видна собеседникам. От нас она не " +
                "скрыта: привязка хранится на сервере — иначе её нечем было бы проверять."
    }

    override val wizard = object : WizardWords {
        override val create = "Создать"
        override val creating = "Создаём…"
        override val goToCreated = "Перейти в группу"
        override val shelf = "Раздел"
        override val shelfAbout = "куда положить: перенести можно потом через «•••»"
        override val shelfCommon = "Общий"
        override val newShelfHint = "новый раздел"
        override val createShelf = "Создать"
        override val next = "Далее"
        override val gotIt = "Понятно"

        override val whatCreate = "Что создаём?"
        override val whichGroup = "Какая группа?"
        override val howJoin = "Как вступают?"
        override val howFound = "Как находят канал?"
        override val discussable = "Записи можно обсуждать?"
        override val naming = "Название и описание"
        override val bringing = "Что вносим?"

        override val sectionGroup = "Группа"
        override val sectionGroupAbout = "Общение нескольких участников. Личная или публичная"
        override val sectionChannel = "Канал"
        override val sectionChannelAbout = "Публикации для подписчиков"
        override val sectionCommunity = "Сообщество"
        override val sectionCommunityAbout =
            "Контейнер: группы и каналы. Связывает готовое, а не создаёт новое"
        override val sectionVoice = "Звуковой чат"
        override val sectionVoiceAbout = "Голосовая комната. Ждёт реализации"
        override val waitsImplementation = "ждёт реализации"

        override val personal = "Личная"
        override val personalAbout = "Сообщения зашифрованы. Поиском не находится — зовут по знакомству"
        override val personalExplain =
            "Личная группа: сквозное шифрование, сервер переписки не видит. " +
                "Поиском не находится — о ней узнают по цепочке знакомств."
        override val public = "Публичная"
        override val publicAbout = "Находится поиском. Открытый и закрытый доступ участников"
        override val publicExplain =
            "Публичная группа: открытое общение, находится поиском и каталогом. " +
                "Шифрования переписки нет."
        override val kindIsFinal = "Вид не меняется после создания: от него зависит шифрование"

        override val openJoining = "Открытая"
        override val openJoiningAbout = "Нашёл и вступил сам"
        override val closedJoining = "Закрытая"
        override val closedJoiningAbout = "Подал заявку, админ разрешил"
        override val noneForPersonal = "у личной нет"
        override val openExplain = "Открытая: человек находит группу и вступает сам."
        override val closedExplain = "Закрытая: человек подаёт заявку, админ разрешает."
        override val personalAlwaysClosed =
            "Личная группа всегда закрытая: её не находят поиском, и вступить самому некуда"

        override val inCatalogue = "Открытый"
        override val inCatalogueAbout = "Виден в каталоге, подписаться может любой"
        override val inCatalogueExplain = "Открытый канал. Виден в каталоге, подписаться может любой"
        override val byLink = "По подписке"
        override val byLinkAbout = "В каталоге не показывается — находят по ссылке"
        override val byLinkExplain = "По подписке. Канала нет в каталоге, его находят по ссылке"
        override val commentsAllowed = "Можно"
        override val commentsAllowedAbout =
            "Под записью открывается разговор. Комментирует тот, кто видит запись"
        override val commentsAllowedExplain =
            "Комментирует тот, кто видит запись: отдельного права нет"
        override val commentsForbidden = "Нельзя"
        override val commentsForbiddenAbout = "Канал без обсуждений. Это можно поменять потом"
        override val commentsForbiddenExplain =
            "Выключено значит «новых не принимаем»: написанное раньше остаётся"

        override val groupName = "Название группы"
        override val descriptionAbout = "Описание — его видят все, кому открыта карточка"
        override val whomInvite = "Кого позвать"
        override val add = "Добавить"
        override val remove = "убрать"
        override val numberAlreadyListed = "Этот номер уже в списке"
        override val groupCreatedNotInvited =
            "Группа создана. Этих номеров в TIMA нет — позовите людей:"
        override val communityCreatedNotLinked =
            "Сообщество создано. Это внести не удалось — они уже в другом:"
        override val nothingFreeToBring =
            "Своих групп и каналов, свободных для внесения, нет. Сообщество можно создать пустым"
    }

    override val tabs = object : TabWords {
        override val chats = "Чаты"
        override val contacts = "Контакты"
        override val calls = "Звонки"
        override val view = "Вид"

        override val all = "Все"
        override val fromBook = "Контактов"
        override val unknown = "Незнакомые"
        override val missed = "Пропущенные"

        // «Общая» → «Мир» (ПЛАН-(ОЛ), решение 1а 2026-12-31).
        override val common = "Мир"
        override val friends = "Друзья"
        override val catalogue = "Каталог"

        override val feed = "Лента"
        override val slides = "Слайды"

        override val answers = "Ответы"
        override val reactions = "Реакции"
        override val collections = "Коллекции"
        override val pointers = "Указатели"

        override val comments = "Комментарии"
        override val marks = "Оценки"

        override val subscribed = "Подписан"
        override val groups = "Группы"

        override val media = "Медиа"
        override val messages = "Сообщения"
        override val open = "Открытое"
        override val personal = "Личное"

        override val wall = "Стена"
        override val subscriptions = "Подписки"
        override val channels = "Каналы"
        override val communities = "Сообщества"
        override val people = "Люди"
    }

    override val communities = object : CommunityWords {
        override val community = "Сообщество"
        override val communities = "Сообщества"
        override val subscribe = "Подписаться"
        override val unsubscribe = "Отписаться"
        override val bring = "Внести"
        override val takeOut = "Вынуть"
        override val bringOwn = "Внести своё"
        override val bringingKeepsEverything =
            "Переписка, участники и ключи не меняются — меняется одна ссылка"
        override val noDescription = "Описания пока нет"
        override val emptyInside = "В сообществе пока ничего нет"
        override val opening = "Открываем сообщество…"
        override val channel = "канал"
        override val group = "группа"
        override val personalGroup = "личная группа"
        override val yourCommunity = "ваше сообщество"
        override val youSubscribed = "вы подписаны"
        override val youOwner = "вы владелец"
        override val youAdmin = "вы админ"
        override val youNotSubscribed = "вы не подписаны"
        override fun inside(howMany: Int, role: String) = "$howMany внутри · $role"
    }
}

/**
 * Языки приложения.
 *
 * Три: русский, английский, испанский — решение заказчика 2026-09-08. Английский и
 * испанский заводятся вместе со своими словарями (Я9, Я10); до тех пор список знает о них,
 * но выбрать можно лишь то, у чего словарь есть — [available].
 */
enum class Language(
    val tag: String,
    val ownName: String,
    /**
     * Способ получить словарь, а не сам словарь.
     *
     * Перечисление создаётся целиком при первом обращении, и держи оно словари
     * значением — запуск собирал бы каждый, включая те два, которых человек не увидит
     * (замер 2026-09-08: 10 мс на словарь, холодная JVM). Лямбда собирает только
     * выбранный.
     */
    private val dictionary: (() -> Words)?,
) {
    Russian("ru", "Русский", { RussianWords }),
    English("en", "English", { EnglishWords }),
    Spanish("es", "Español", { SpanishWords });

    /** Словарь языка. `null` — словаря ещё нет. */
    val words: Words? get() = dictionary?.invoke()

    /** Есть ли словарь. Выбирать язык без словаря — обещать надписи, которых нет. */
    val available: Boolean get() = dictionary != null

    companion object {
        /** По тегу из настроек. Незнакомый тег — русский: приложение обязано открыться. */
        fun of(tag: String): Language = entries.firstOrNull { it.tag == tag } ?: Russian
    }
}

/**
 * Текущий словарь для тех, кто **не рисует** (ПЛАН-(Я)-ЯЗЫКА, Я2-беды).
 *
 * Store — обычный класс, не `@Composable`, и `LocalWords` из `core-ui` ему недоступен —
 * да и Compose здесь нет вовсе (Я-D). Он получает
 * словарь **ссылкой** — `words: () -> Words`, — и умолчанием этой ссылки служит вот это
 * поле: лямбда читает его в момент беды, а не при создании store, поэтому язык всегда
 * текущий.
 *
 * **Пишет сюда один [io.tima.shared.Root]** — там же, где выбранный язык уходит в
 * `TimaTheme`, и из того же значения. Второго писателя быть не должно: `TimaTheme` зовут
 * и с готовым набором цветов ради предпросмотра оформления, и запись оттуда сбрасывала бы
 * язык на русский.
 *
 * Глобальное состояние здесь законно: язык приложения один на процесс, и другого у него
 * не бывает.
 */
object CurrentWords {
    @Volatile
    var value: Words = RussianWords
}

/** Месяцы в родительном падеже — «29 октября». */
private val RU_MONTHS = listOf(
    "января", "февраля", "марта", "апреля", "мая", "июня",
    "июля", "августа", "сентября", "октября", "ноября", "декабря",
)

/** Русское число: 1 комментарий, 2 комментария, 5 комментариев (11–14 — как 5). */
internal fun ruPlural(n: Int, one: String, few: String, many: String): String {
    val tens = n % 100
    if (tens in 11..14) return many
    return when (n % 10) {
        1 -> one
        2, 3, 4 -> few
        else -> many
    }
}
