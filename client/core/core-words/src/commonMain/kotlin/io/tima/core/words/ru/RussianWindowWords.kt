package io.tima.core.words

/** Русские надписи группы [WindowWords] — `RussianWords.windows`. */
internal object RussianWindowWords : WindowWords {

    override val call = WindowName(
        full = "Звонок",
        short = "Звонок",
        about = "идёт разговор",
    )
    override val phone = WindowName(
        full = "Телефон",
        short = "Телефон",
        about = "чаты, книга, звонки",
    )
    override val social = WindowName(
        full = "Социальная лента",
        short = "Социум",
        about = "общая, друзья, каталог",
    )
    override val media = WindowName(
        full = "Медиа-лента",
        short = "Медиа",
        about = "лента и слайды",
    )
    override val activity = WindowName(
        full = "Свободное общение",
        short = "Общение",
        about = "истории, ответы, реакции",
    )
    override val page = WindowName(
        full = "Личная страница",
        short = "Страница",
        about = "профиль, коллекции, роли",
    )
    override val bench = WindowName(
        full = "Стенд звонков",
        short = "Стенд",
        about = "настройки и числа замеров",
    )

    override fun youAreHere(about: String) = "$about · вы здесь"
    override val navTipTitle = "Панель перехода"
    override val navTipText = "Внизу — окна приложения. Число на значке — сколько в окне новых уведомлений."
    override val navTipHow = "Убрать панель или переставить её можно в настройках."
    override val navTipOk = "Понятно"
    override val navTipSettings = "Настройки"
    override val mainSample = "Образец"
    override val mainLayout = "Расположение"
    override val mainHeaderFixed = "Шапка — всегда вверху"
    override val areaTabs = "Вкладки"
    override val areaSections = "Разделы"
    override val areaContent = "— список —"
    override val areaNav = "Панель перехода"
    override val navShown = "показана — уведомлений в шапке нет"
    override val navHidden = "скрыта — уведомления «Телефона» и «Социума» в шапке"
    override val transitionsTitle = "Переходы — куда ведёт вход в окно"
    override val arrivePanel = "Панель перехода"
    override val arriveSwitcher = "Переключение окон (шапка)"
    override val arriveSwipe = "Свайп"
    override val arriveRail = "Рейка окон"
    override val arrivePoint = "В точку окна"
    override val arriveStart = "С начала"
    override val transitionsAbout = "В точку окна — туда, где были в этом окне: вкладка и открытая переписка. С начала — первая вкладка, без открытого."
    override fun cameFrom(window: String) = "Вы пришли из окна «$window»"
    override fun cameFromTab(window: String, tab: String) =
        "Вы пришли из окна «$window», вкладка «$tab»"
}
