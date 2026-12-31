package io.tima.core.words

/**
 * Редактор сообщений (doc_mig/РЕДАКТОР-СООБЩЕНИЙ.md §10, ПЛАН-(РС) РС6). Подписи кнопок — по
 * ключу: ключ латиницей живёт в коде и в метке `editor:<ключ>`, подпись — здесь.
 */
interface EditorWords {
    val title: String
    /** Подпись под названием, пока показ «глазами получателя». */
    val previewOn: String
    /** Разделы: `text`, `insert`, `layout`, `style`. */
    fun tab(key: String): String
    /** Подпись кнопки ленты по её ключу. */
    fun button(key: String): String
    /** Буква на кнопке оформления — `bold`, `italic`, `underline`, `strike`, `highlight`; у остальных `null`. */
    fun letter(key: String): String?
    /** «Абзац ▾»: `PARAGRAPH`, `HEADING1`…`HEADING3`, `QUOTE`, `LIST`, `LIST2`, `CODE`. */
    fun paragraph(kind: String): String
    /** Области «Символ»: `recent`, `signs`, `arrows`, `currency`. */
    fun symbols(group: String): String
    val recentEmpty: String
    val nbsp: String
    val levelTitle: String
    /** Строка в разделителе: что выбрано — `text`, `row`, `cell`, `widget`. */
    fun selected(what: String): String
    val cannotSend: String
    /** Раздел ещё не сделан — следующим срезом. */
    val soon: String

    // ── Вставка (§10.4) ──
    /** Вид ссылки: `plain`, `button`, `card`. */
    fun linkMode(key: String): String
    val linkAddress: String
    val linkTitle: String
    val cardFailed: String
    val pictureFailed: String
    val replyTitle: String
    val replyEmpty: String
    val picksTitle: String
    val picksEmpty: String
    /** Сообщение из подборки, которого нет на этом устройстве. */
    fun pickElsewhere(serverId: Long): String
    /** Пометка на кнопке ссылки без шифрования (`http://`). */
    val unsafeLink: String

    // ── Стиль (§10.2) ──
    /** Имя цвета палитры: `amber-soft` и прочие (`MarkupRules.PALETTE`). */
    fun paletteName(key: String): String
    /** Ступень свойства: `size` — `smaller`…, `align`, `valign`, `padding`, `divider`. */
    fun stepName(key: String, value: String): String
    val none: String
    val apply: String
    val jsonBad: String
    fun tableTooWide(max: Int): String
    /** Ряд не помещается (заказчик 2026-10-18): ячейке узко для её содержимого. */
    val rowTooNarrow: String
    /** «Разметка → Ряд»: сколько строк и столбцов (заказчик 2026-10-18). */
    val gridLines: String
    val gridColumns: String
    val gridInsert: String
    /** Слить нельзя: прямоугольник задел бы другое слитое лишь частью, или сливать не с чем. */
    val joinRefused: String
    /** Список (ADR-0049): пункт ступени без родителя — над ним этот; правится как любой текст. */
    val untitled: String
    /** Подсказка под пунктом: что можно положить в пункт. */
    val listContent: String
    /** Пункт списка не помещается: виджету узко с отступом пункта. */
    val listTooNarrow: String
    /** «Разметка → Список» (ADR-0049 §3): свойства всего списка. */
    val listOpen: String
    val listFlat: String
    /** «Список» нажат вне списка. */
    val listChoose: String
    /** «Стиль → Свойства»: у выбранного своих свойств нет (ADR-0050 §2). */
    val noProps: String
    /** Свойства подборки и подкладки (ADR-0050 §1). */
    val linesAll: String
    /** Переход (заказчик 2026-10-20): пусто — нет, `tap` — само сообщение, `default`, `blank` — стрелка, `custom`. */
    fun moreMode(mode: String): String
    /** «Подкладка»: несколько сообщений; «Списком» — до 100 списком подборок. */
    val asList: String
    val insertPicked: String
    fun pickedOf(n: Int, max: Int): String
    /** «Разметка → Виджет» (ПЛАН-(ВД)): виджеты с особым действием. */
    /** «Абзац ▾», второй ряд: «Список: 1 2 3 уровень» (заказчик 2026-10-19). */
    val listRow: String
    /** «Абзац ▾»: «Заголовок: 1 2 3» (заказчик 2026-10-20). */
    val headingRow: String
    val levelWord: String
    val widgetPoll: String
    val widgetEvent: String
    val widgetAudio: String
    val widgetSoon: String
    // ── Видео, звук и метки по ссылке (ПЛАН-(ВМ) §3.6–§3.8) ──
    val widgetVideo: String
    val widgetMarks: String
    val widgetStream: String
    val askVideo: String
    val askAudio: String
    val askStream: String
    val askMarks: String
    val askUrl: String
    val askDescription: String
    val lookPicture: String
    val lookFrame: String
    val showTitle: String
    val ownPicture: String
    val ownPictureChosen: String
    val marksCount: String
    val needDescription: String
    val needUrl: String
    val isAudio: String
    val isVideo: String
    val isStream: String

    /** Ссылка в форме «Видео» не играет в окне TIMA — уйдёт кнопкой-ссылкой (заказчик 2026-10-23). */
    val notVideo: String

    /** «Облако» с видом «Видео» или «Аудио»: после вставки — форма меток (заказчик 2026-10-24). */
    val cloudMarks: String
    val isService: String
    val notStream: String
    val probing: String
    val tooMany: String
    val marksFor: String
    val marksNoTarget: String
    val marksTime: String
    val marksText: String
    val marksAdd: String
    val marksAtNow: String
    val marksBadTime: String
    val marksMax: String

    /** Поля времени метки — час, минута, секунда (заказчик 2026-10-24). */
    val markHour: String
    val markMinute: String
    val markSecond: String

    /** Метки «Не показывать в сообщении» — только в проигрывателе (заказчик 2026-10-24). */
    val marksHidden: String

    /** «Свойства» видео, аудио и меток → окно меток. */
    val marksEdit: String

    /** «Удалить» в окне меток — убрать метки к видео. */
    val marksDelete: String

    /** «Готово» в окне без единой метки. */
    val marksNeed: String

    /**
     * Что по ссылке в форме «Видео», «Аудио», «Поток» — после ухода с поля (заказчик 2026-10-24). [key] —
     * `youtube`, `rutube`, `vk`, `video`, `audio`, `stream`; [ext] — окончание файла.
     */
    fun linkPlays(key: String, ext: String): String
    fun listFound(n: Int): String
    fun skipped(n: Int): String
    fun duration(time: String): String
    /** Вставленное из подборки: `full`, `cut`. */
    fun cutName(key: String): String
    val authorShown: String
    val nothingChosen: String
    /** Перетащили файл в редактор группы: файлы там — только ссылкой на облако (Решения §2). */
    val filesByLink: String
    /** Перетащенный файл ушёл отдельным сообщением вне пузыря (Решения §2). */
    fun fileSentApart(name: String): String

    // ── Личная страница (§10.2) ──
    val pageWrite: String
    val pageHasFiles: String
    val pagePublished: String
    val pageNoPictures: String

    // ── Подкладка и продолжение (§11.3) ──
    val underlayNew: String
    val underlayNewAbout: String
    fun continuationMarker(level: Int): String
    val continuationSent: String
    fun underlayLines(n: Int): String
}
