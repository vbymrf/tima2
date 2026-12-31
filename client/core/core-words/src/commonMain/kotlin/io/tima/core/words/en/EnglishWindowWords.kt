package io.tima.core.words

/** Английские надписи группы [WindowWords] — `EnglishWords.windows`. */
internal object EnglishWindowWords : WindowWords {

    override val call = WindowName(
        full = "Call",
        short = "Call",
        about = "a call is in progress",
    )
    override val phone = WindowName(
        full = "Phone",
        short = "Phone",
        about = "chats, contacts, calls",
    )
    override val social = WindowName(
        full = "Social feed",
        short = "Social",
        about = "common, friends, catalogue",
    )
    override val media = WindowName(
        full = "Media feed",
        short = "Media",
        about = "feed and slides",
    )
    override val activity = WindowName(
        full = "Open conversation",
        short = "Talk",
        about = "stories, answers, reactions",
    )
    override val page = WindowName(
        full = "Personal page",
        short = "Page",
        about = "profile, collections, roles",
    )
    override val bench = WindowName(
        full = "Call bench",
        short = "Bench",
        about = "settings and measured numbers",
    )

    override fun youAreHere(about: String) = "$about · you are here"
    override val navTipTitle = "Navigation bar"
    override val navTipText = "The app's windows are at the bottom. The number on an icon is how many new notifications the window has."
    override val navTipHow = "You can hide or move the bar in settings."
    override val navTipOk = "Got it"
    override val navTipSettings = "Settings"
    override val mainSample = "Preview"
    override val mainLayout = "Layout"
    override val mainHeaderFixed = "Header — always on top"
    override val areaTabs = "Tabs"
    override val areaSections = "Sections"
    override val areaContent = "— list —"
    override val areaNav = "Navigation bar"
    override val navShown = "shown — no notifications in the header"
    override val navHidden = "hidden — Phone and Social notifications in the header"
    override val transitionsTitle = "Transitions — where entering a window leads"
    override val arrivePanel = "Navigation bar"
    override val arriveSwitcher = "Window switcher (header)"
    override val arriveSwipe = "Swipe"
    override val arriveRail = "Window rail"
    override val arrivePoint = "Where I was"
    override val arriveStart = "From the start"
    override val transitionsAbout = "Where I was — the tab and the open chat in that window. From the start — the first tab, nothing open."
    override fun cameFrom(window: String) = "You came from the «$window» window"
    override fun cameFromTab(window: String, tab: String) =
        "You came from the «$window» window, «$tab» tab"
}
