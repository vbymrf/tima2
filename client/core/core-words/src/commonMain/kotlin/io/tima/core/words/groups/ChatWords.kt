package io.tima.core.words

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
