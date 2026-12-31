package io.tima.core.words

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
