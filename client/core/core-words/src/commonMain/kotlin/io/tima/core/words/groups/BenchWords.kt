package io.tima.core.words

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
