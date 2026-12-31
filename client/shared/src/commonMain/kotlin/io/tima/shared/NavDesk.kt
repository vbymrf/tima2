package io.tima.shared

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import io.tima.core.diag.Journal
import io.tima.core.diag.LogCode
import io.tima.core.words.RussianWords
import io.tima.feature.shell.InSide
import io.tima.feature.shell.Origin
import io.tima.feature.shell.Window
import io.tima.feature.shell.WindowSwitchClock
import io.tima.feature.shell.WindowTab
import io.tima.feature.shell.item
import io.tima.feature.shell.label
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * **Переходы и раскладка** — держатель темы (ПЛАН-(РК) РК6): вид главного окна, восстановление места после
 * запуска, вкладки окон, вход в окно каждым способом, «в настройки» с памятью «откуда», переключение окон с
 * часами и буфер переходов по сообщениям.
 *
 * Сами цепочки переходов — у [Navigator], он в ядре. Здесь то, что стояло вокруг него в `App`.
 */
@Stable
internal class NavDesk(val core: AppCore) : CoreNames by core {
    // Вид главного окна (ПЛАН-(ВО)): панель перехода — показана, пока настройка не сказала «0» (Р2).
    private val layoutNavWarm = Warm(environment.settings.all().map { it[MainLayoutKeys.NAV] != "0" }.distinctUntilChanged(), true)
    val layoutNav get() = layoutNavWarm.value
    // Раскладка главного окна (ПЛАН-(ВО) ВО4): где вкладки, разделы и панель перехода относительно списка.
    private val layoutOrderWarm = Warm(environment.settings.all().map { io.tima.feature.shell.layoutOf(it[MainLayoutKeys.ORDER]) }.distinctUntilChanged(), io.tima.feature.shell.DEFAULT_LAYOUT)
    val layoutOrder get() = layoutOrderWarm.value
    // Настройка «Переходы» (ПЛАН-(МП) М5): куда ведёт вход в окно каждым способом.
    private val arriveStoredWarm = Warm(
        environment.settings.all().map { all -> all.filterKeys { it.startsWith(MainLayoutKeys.ARRIVE) } }.distinctUntilChanged(),
        emptyMap(),
    )
    val arriveStored get() = arriveStoredWarm.value
    // Цепочки переходов переживают перезапуск (ПЛАН-(МП) М6, М19): читаются один раз — после снятия замка, чтобы
    // переписка не мелькнула до пин-кода (М13), и только если человек ещё никуда не перешёл (ссылка, уведомление).
    // Пишутся при каждой смене, с выдержкой: уход в фон и выход из окна записи не теряют.
    var navStored by mutableStateOf<String?>(null)
    var navRestored by mutableStateOf(false)
    // Подсказка к панели перехода (ВО8) показана? `null` — ещё не прочли настройки: не мигать подсказкой.
    private val navTipSeenWarm = Warm(environment.settings.all().map { it[MainLayoutKeys.NAV_TIP] == "1" }.distinctUntilChanged(), null)
    val navTipSeen get() = navTipSeenWarm.value
    // Буферы переходов (ПЛАН-(БП)): на устройстве, в настройках; читаются один раз — дальше живут здесь.
    var jumpStored by mutableStateOf<Map<String, String>?>(null)
    private val jumpBuffersMemo = Keyed<io.tima.feature.chat.JumpBuffers?>()
    val jumpBuffers: io.tima.feature.chat.JumpBuffers?
        get() = jumpBuffersMemo.get(jumpStored != null) {
            jumpStored?.let { stored ->
                io.tima.feature.chat.JumpBuffers(stored) { k, v -> scope.launch { runCatching { environment.settings.put(k, v) } } }
            }
        }
    /** Вкладка Социума — здесь, чтобы пережить подокно «Вид» (оно перестраивает окно). */
    // «Социум» открывается на «Каталоге» — он первый (заказчик 2026-10-05).
    // Вкладки окон — правило состава журнала («открытие окна, вкладки»); до 2026-10-08 их не
    // было, и «открыл Звонки» приходилось угадывать по запросу `calls/seen`.
    // Вкладки всех окон — одно место (беда 2026-10-08); у «Социума» и «Телефона» — оно же.
    val windowTabs = io.tima.feature.shell.WindowTabs()
    // Нажали строку уведомления (ПЛАН-(МП) М8): одна переписка — в неё, несколько — на вкладку; «откуда» запоминается.
    // Ждём восстановления цепочек и снятия замка: иначе восстановленное перекрыло бы переход.
    private val noticeTapWarm = Warm(NoticeTaps.pending)
    val noticeTap get() = noticeTapWarm.value
    var socialTab by windowTabs.state(Window.Social, WindowTab.Catalogue)
    var phoneTab by windowTabs.state(Window.Phone, WindowTab.Chats)
    // Откуда ушли в настройки (ПЛАН-(Б)-ОТЛАДКИ.md, Б2). Запоминается ЗДЕСЬ, в момент
    // перехода: к моменту отправки отчёта «текущее окно» будет «Настройки», то есть
    // бесполезным. Вкладка есть только у окна «Телефон» — у остальных её пока нет, и
    // выдумывать нечего.
    var cameFrom by mutableStateOf<Origin?>(null)
    val toSettings: () -> Unit = {
        cameFrom = Origin(
            window,
            // Вкладка в отчёте называется ПО-РУССКИ и всегда: отчёт читает тот, кто
            // чинит, и переведённый он перестаёт совпадать с тем, что ищут поиском
            // (ПЛАН-(Я)-ЯЗЫКА, «что не переводится»).
            if (window == Window.Phone) RussianWords.tabs.label(phoneTab) else "",
        )
        where = Where.Settings()
    }
    // Свайп по средней зоне ведёт к соседнему окну в порядке переключателя, и ряд
    // **замкнут в кольцо**: с последнего окна свайп ведёт на первое и обратно.
    //
    // ── ЭТО ОБРАТНОЕ ПРЕЖНЕМУ РЕШЕНИЮ, И ВОТ ПОЧЕМУ ─────────────────────────
    //
    // Здесь стояло «края не заворачиваются: человек, дойдя до края, видит, что край
    // есть». Довод был не пустой, но его перевесило то, что временные окна стоят по
    // разным концам ряда: звонок первым, стенд последним. Без кольца из окна звонка до
    // стенда пять свайпов — ровно в тот момент, когда нужен один (заказчик 2026-09-21).
    //
    // Кольцо при этом ничего не прячет: переключатель окон показывает весь ряд целиком,
    // и где он кончается, видно там.
    // ── ПЕСОЧНЫЕ ЧАСЫ ПРИ СМЕНЕ ОКНА (ПЛАН-(БС) Э4, заказчик 2026-10-08) ─────
    //
    // Окно строится с нуля, и на слабом телефоне кадр перехода долгий: экран стоял, человек
    // свайпал ещё раз и проскакивал дальше. Теперь переход — в два кадра: первым рисуются
    // часы поверх прежнего окна, вторым строится новое. Часы снимаются, когда новое окно
    // нарисовано. После быстрого перехода часов нет — окно меняется сразу, без лишнего кадра.
    //
    // Ожидаемое окно корень **не читает** — ни в теле, ни ключом эффекта: иначе показ и снятие
    // часов перестраивали бы весь корень, а это ровно та работа, которую часы прикрывают
    // (Redmi 2026-10-09: два лишних кадра по 140 мс на переход). Читает его только слой часов.
    val windowAwaited = mutableStateOf<Window?>(null)
    val switchClock = WindowSwitchClock()
    // Вход в окно — способом (ПЛАН-(МП) М3): свайп — в точку окна, переключатель — в начальное положение, то есть
    // цепочка окна пустеет и вкладка — первая. Способ ждущего перехода — рядом с ним, не состоянием: часы его не читают.
    val awaitedBy = arrayOf(Via.Switcher)
    val arriveAt: (Window, Via) -> Unit = { target, by ->
        if (navigator.enter(target, by) == Arrive.Start && (by == Via.Switcher || by == Via.Panel)) windowTabs.reset(target)
    }
    val goToWindow: (Window, Via) -> Unit = { target, by ->
        when {
            target == window -> arriveAt(target, by)
            switchClock.needed -> {
                awaitedBy[0] = by
                windowAwaited.value = target
            }
            else -> {
                switchClock.started()
                arriveAt(target, by)
            }
        }
    }
    fun switchWindow(callDesk: CallDesk, where_: InSide) {
        // По показанным окнам, а не по перечню: окно 0 есть только во время звонка, и
        // свайпом в него попадать, когда его нет в переключателе, было бы странно.
        val order = Window.shown(callDesk.callHost.active, callDesk.benchState.on)
        val at = order.indexOf(window)
        if (at >= 0) {
            // Прибавляем размер до остатка: у отрицательного числа остаток в Kotlin
            // отрицателен, и свайп с первого окна ушёл бы в -1, то есть никуда.
            val step = if (where_ == InSide.Next) 1 else -1
            Journal.note(LogCode.SCREEN_OPEN, "swipe", "из" to window.name, "куда" to where_.name)
            goToWindow(order[(at + step + order.size) % order.size], Via.Swipe)
        }
    }
    // Пара меток для сценариев (ПЛАН-(МО)-МЕТОК-ОКОН): место считается здесь, подокно — в каждой
    // ветке ниже, у которой свой `return`: такое подокно подменяет весь экран, и места под ним
    // в дереве нет. Место в паре — то, куда вернёмся, закрыв подокно.
    fun place(callHost: CallHost): String = placeCode(window, where, callHost) { w ->
        when (w) {
            Window.Phone -> phoneTab
            Window.Social -> socialTab
            Window.Media -> windowTabs.state(Window.Media, WindowTab.Common).value
            Window.Activity -> windowTabs.state(Window.Activity, WindowTab.Answers).value
            Window.Page -> windowTabs.state(Window.Page, WindowTab.Feed).value
            else -> null
        }
    }

    /** Держать подписки — зовётся при создании держателя. */
    @Composable
    fun hold() {
        layoutNavWarm.hold()
        layoutOrderWarm.hold()
        arriveStoredWarm.hold()
        navTipSeenWarm.hold()
        noticeTapWarm.hold()
    }
}

/** Держатель переходов — один на `App`. */
@Composable
internal fun rememberNavDesk(core: AppCore): NavDesk {
    val desk = remember(core) { NavDesk(core) }
    desk.hold()
    return desk
}

/** Куда ведёт вход в окно, восстановление цепочек после запуска и их запись, буфер переходов по сообщениям. */
@Composable
internal fun NavDesk.RestoreJobs(locked: Boolean) {
    // Значение читается в композиции, а не внутри SideEffect: иначе смена настройки «Переходы» функцию не
    // перерисует, и вход в окно остался бы прежним до другой причины.
    val arrive = arriveStored
    SideEffect { navigator.arriveBy = arriveFrom(arrive) }
    LaunchedEffect(Unit) {
        navStored = runCatching { environment.settings.all().first()[MainLayoutKeys.CHAINS] }.getOrNull().orEmpty()
    }
    LaunchedEffect(navStored, locked) {
        val text = navStored ?: return@LaunchedEffect
        if (navRestored || locked) return@LaunchedEffect
        navRestored = true
        if (text.isNotEmpty() && navigator.untouched) {
            val (chains, origins) = NavStore.decode(text)
            navigator.restore(chains, origins)
            Journal.note(LogCode.NAV, "восстановлено", "окон" to chains.count { it.value.isNotEmpty() }, "откуда" to origins.size)
        }
    }
    LaunchedEffect(navRestored) {
        if (!navRestored) return@LaunchedEffect
        @OptIn(kotlinx.coroutines.FlowPreview::class)
        snapshotFlow { navigator.stored() }.distinctUntilChanged().debounce(600).collect { text ->
            runCatching { environment.settings.put(MainLayoutKeys.CHAINS, text) }
        }
    }
    LaunchedEffect(Unit) {
        jumpStored = runCatching { environment.settings.all().first() }.getOrDefault(emptyMap())
    }
}

/** Журнал: что открыто поверх окна и какое окно. */
@Composable
internal fun NavDesk.PlaceJournal() {
    // Куда человек ходил — второй вопрос правила журнала («что он делал»). Пишется смена,
    // а не каждая перерисовка: журнал должен читаться, а не разбухать.
    // Кодом, а не названием (заказчик 2026-09-27): код один на любом языке и находится
    // поиском в любом отчёте. Что значит код — в РЕЕСТР, для человека.
    LaunchedEffect(where) { Journal.note(LogCode.SCREEN_OPEN, whereCode(where)) }
    // Смена окна — тоже «что человек делал»: половина жалоб про конкретное окно.
    // В журнал — ключ, а не надпись: журнал читает чинящий, и запись не должна менять
    // вид от языка приложения.
    // Номер — тот, которым окна зовёт заказчик: окно 0 — звонок, окно 6 — стенд.
    LaunchedEffect(window) { Journal.note(LogCode.WINDOW_OPEN, window.name, "номер" to window.ordinal) }
}

/** Нажатие на системное уведомление, системная «Назад», журнал вкладки «Социума». */
@Composable
internal fun NavDesk.TapJobs(locked: Boolean, accountsDesk: AccountsDesk) {
    LaunchedEffect(noticeTap, navRestored, locked) {
        val code = noticeTap ?: return@LaunchedEffect
        if (!navRestored || locked) return@LaunchedEffect
        NoticeTaps.pending.value = null
        val (tab, entity) = NoticeTaps.parse(code) ?: return@LaunchedEffect
        val target = noticeWindowOf(tab)
        navigator.enter(target, Via.SystemNotice)
        windowTabs.choose(target, windowTabOf(tab))
        if (entity != null && (tab == io.tima.domain.chat.NoticeTab.Chats || tab == io.tima.domain.chat.NoticeTab.Groups)) {
            navigator.open(Where.Chat(entity, null), Via.SystemNotice)
        }
    }
    // Системная «Назад» (ПЛАН-(МП) М7): сначала закрыть переключатель окон, потом — по цепочке переходов.
    DisposableEffect(navigator) {
        SystemBack.handle = {
            val top = navigator.where
            when {
                SystemBack.inner?.invoke() == true -> true
                accountsDesk.windowSwitcher -> {
                    accountsDesk.windowSwitcher = false
                    true
                }
                // Пункт настроек — назад в их список, как кнопкой в шапке пункта: настройки — одно звено цепочки.
                top is Where.Settings && top.item != null -> {
                    navigator.open(Where.Settings(), Via.Open)
                    true
                }
                else -> navigator.back()
            }
        }
        onDispose { SystemBack.handle = null }
    }
    LaunchedEffect(socialTab) { Journal.note(LogCode.SCREEN_OPEN, "tab", "окно" to Window.Social.name, "вкладка" to socialTab.name) }
}

/** Выключенное окно возвращает в «Телефон»; журнал вкладки «Телефона». */
@Composable
internal fun NavDesk.TabJobs() {
    // Звонок кончился и окно закрыли — уходим туда, откуда пришли. Оставить человека в
    // окне, которого больше нет, нельзя: свайп и переключатель его уже не показывают.
    // Отключённое окно (Медиа, 2026-10-08) могло остаться открытым с прошлого запуска — в нём
    // не задерживаемся: ни свайпом, ни переключателем оттуда не уйти в понятное место.
    LaunchedEffect(window) { if (window in Window.OFF) window = Window.Phone }
    LaunchedEffect(phoneTab) { Journal.note(LogCode.SCREEN_OPEN, "tab", "окно" to Window.Phone.name, "вкладка" to phoneTab.name) }
}

/** Смена окна с часами: сначала кадр с часами, потом переход; время постройки окна — в журнал. */
@Composable
internal fun NavDesk.SwitchJobs() {
    LaunchedEffect(Unit) {
        snapshotFlow { windowAwaited.value }.collect { target ->
            if (target == null) return@collect
            withFrameNanos { } // кадр с часами нарисован
            switchClock.started()
            arriveAt(target, awaitedBy[0])
        }
    }
    LaunchedEffect(window) {
        withFrameNanos { } // новое окно нарисовано
        switchClock.finished()?.let { ms -> Journal.note(LogCode.SCREEN_OPEN, "окно построено", "окно" to window.name, "мс" to ms) }
        windowAwaited.value = null
    }
}
