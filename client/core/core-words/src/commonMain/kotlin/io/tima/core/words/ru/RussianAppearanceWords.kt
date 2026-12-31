package io.tima.core.words

/** Русские надписи группы [AppearanceWords] — `RussianWords.appearance`. */
internal object RussianAppearanceWords : AppearanceWords {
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
