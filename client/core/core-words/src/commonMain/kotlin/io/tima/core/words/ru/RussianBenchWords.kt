package io.tima.core.words

/** Русские надписи группы [BenchWords] — `RussianWords.bench`. */
internal object RussianBenchWords : BenchWords {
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
