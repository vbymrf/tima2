package io.tima.core.words

/**
 * Слова группового звонка (ПЛАН-(ГЗ)-ГРУППОВЫХ-ЗВОНКОВ.md, решения заказчика 2026-10-01).
 *
 * Отдельным файлом, а не строками в `CallWords`: их много, и все про одно — групповой
 * звонок, его настройку, журнал звонка и приглашение. Три языка рядом: новое слово не
 * забудется ни в одном.
 */
interface GroupCallWords {
    /** «Групповой звонок» — заголовок настройки, имя временной группы, пункт меню. */
    val title: String

    // ── Настройка звонка (решения 3, 3б) ──
    val ring: String
    val ringAbout: String
    val video: String
    val videoAbout: String
    val pickFromContacts: String
    val pickFromContactsAbout: String
    val pickFromGroup: String
    val pickFromGroupAbout: String
    val createChat: String
    val createChatAbout: String
    val noRights: String

    // ── Журнал звонка (решение 8) ──
    val ledgerTitle: String
    val participants: String
    val allContacts: String
    val groupMembers: String
    fun picked(count: Int, max: Int): String
    fun tooMany(max: Int): String
    val callNow: String
    val createChatNow: String
    val add: String
    val remove: String
    val mic: String
    val camera: String
    val pause: String
    val resume: String
    val stop: String
    val onlyCreator: String
    val stateIn: String
    val stateInvited: String
    val stateSelf: String
    val stateLeft: String
    val stateRemoved: String
    val stateAdded: String
    val creator: String
    val nobody: String

    // «?» журнала звонка — что делает каждая кнопка.
    val helpTitle: String
    val helpAdd: String
    val helpRemove: String
    val helpMic: String
    val helpCamera: String
    val helpPause: String
    val helpStop: String
    val helpRow: String
    val helpRowTitle: String
    val helpSections: String
    val helpSectionsTitle: String

    // ── Окно звонка ──
    fun count(count: Int, max: Int): String
    val leave: String
    val stopAll: String
    val hangUpQuestion: String
    val alone: String
    val pausedBanner: String
    fun voiceOnly(upTo: Int): String
    val pausedWait: String
    val paused: String
    val resumed: String
    val controlFailed: String
    val stopped: String
    val mutedMic: String
    val mutedVideo: String
    val allowedMic: String
    val allowedVideo: String
    val watching: String
    val forbiddenMic: String
    val forbiddenVideo: String
    val removed: String

    // Журнал стенда группового звонка (заказчик 2026-10-01, 5а).
    val benchJournal: String
    val benchSet: String
    val benchReceive: String
    val benchFrame: String
    val benchCodec: String
    val benchKbit: String
    val benchDecodeMs: String
    val benchDropped: String
    val benchFreezes: String
    val benchUnknown: String
    val benchNothing: String

    // Строки звонка в переписке группы — рисует телефон сам (заказчик 2026-10-01, 8б).
    /** «Звонок начат в 14:32: кто» — с временем (заказчик 2026-11-12: «нужно добавить время»). */
    fun lineStarted(who: String, time: String): String
    fun lineParticipants(who: String): String
    fun lineEnded(time: String): String
    val linePaused: String
    val lineResumed: String
    val lineRemoved: String

    // Вид окна группового (заказчик 2026-10-01).
    val viewButton: String
    val viewOne: String
    val viewTwo: String
    val viewFour: String
    val viewSelf: String
    val back: String
    val voiceTitle: String
    val viewSpeaker: String
    val viewGrid: String
    /** Значок группы звонка поверх аватара создателя (заказчик 2026-10-02). */
    val badge: String
    val collapse: String
    val viewVertical: String
    val viewHorizontal: String
    val viewVerticalAbout: String
    val viewHorizontalAbout: String
    val viewType: String
    val viewSpeakerAbout: String
    val viewGridAbout: String
    val viewSelfAbout: String
    val createCall: String
    val benchFps: String
    val benchQp: String
    val viewAbout: String
    val viewSelfOn: String
    val viewSelfOff: String
    val voiceButton: String
    val voiceForbidden: String
    val pinnedMark: String

    // Клетка участника: его видео пропало (заказчик 2026-10-01).
    val tileVideoNotArriving: String
    fun tileVideoNotDecoding(codec: String): String

    // ── Группа и приглашение (решения 3а, 10, 11) ──
    val start: String
    val join: String
    fun live(inRoom: Int, minutes: Int): String
    val livePaused: String
    fun inviteLine(title: String): String
    val inviteEnded: String
    val inviteChecking: String
    fun ttl(hours: Int): String
    val full: String
    val removedCantJoin: String
    val created: String
    val createFailed: String

    // ── Строка группового звонка во вкладке «Звонки» и в его чате (заказчик 2026-10-08) ──
    /** Автору — повторить звонок в той же группе: в чате звонка и кнопкой в строке. */
    val repeat: String
    /** Чата звонка больше нет (временная группа удалена) — нажатие на строку или кнопку. */
    val chatDeleted: String
    /** Участнику: звонок сейчас не идёт — войти не во что. */
    val notGoing: String
}
