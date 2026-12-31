package io.tima.core.words

/**
 * Имена окон: длинное для переключателя и рейки, короткое для собственной шапки.
 *
 * Два имени одного окна — решение макета (`интерфейс.md §1`), и разводить их по разным
 * местам нельзя: разошедшись, они дают окно, называющееся по-разному в двух местах
 * одного экрана.
 */
interface WindowWords {
    /** Окно 0 — звонок. Временное: его видно, только пока звонок идёт. */
    val call: WindowName
    val phone: WindowName
    val social: WindowName
    val media: WindowName
    val activity: WindowName
    val page: WindowName

    /** Окно стенда. Временное: его видно, только пока включён испытательный режим. */
    val bench: WindowName

    /** Подсказка к панели перехода (ПЛАН-(ВО) ВО8): что это, как убрать, кнопки. */
    val navTipTitle: String
    val navTipText: String
    val navTipHow: String
    val navTipOk: String
    val navTipSettings: String

    /** Пункт настроек «Главное окно» (ПЛАН-(ВО) ВО5). */
    val mainSample: String
    val mainLayout: String
    val mainHeaderFixed: String
    val areaTabs: String
    val areaSections: String
    val areaContent: String
    val areaNav: String
    val navShown: String
    val navHidden: String
    val transitionsTitle: String
    val arrivePanel: String
    val arriveSwitcher: String
    val arriveSwipe: String
    val arriveRail: String
    val arrivePoint: String
    val arriveStart: String
    val transitionsAbout: String

    /** Пометка у окна, в котором человек сейчас: цвет здесь занят навигацией. */
    fun youAreHere(about: String): String
    fun cameFrom(window: String): String
    fun cameFromTab(window: String, tab: String): String
}

/**
 * Три имени одного окна — вместе, а не тремя списками.
 *
 * Держать их порознь значит однажды получить окно, которое в переключателе называется
 * одним словом, а в собственной шапке другим. Здесь они физически рядом, и разойтись им
 * негде.
 */
data class WindowName(
    /** Длинное: переключатель окон и рейка. */
    val full: String,
    /** Короткое: собственная шапка окна. «Социум» вместо «Социальная лента». */
    val short: String,
    /** Что внутри — строкой под названием. */
    val about: String,
)
