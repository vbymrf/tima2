package io.tima.core.words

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
