package io.tima.core.words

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
