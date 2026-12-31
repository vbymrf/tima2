package io.tima.core.words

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
