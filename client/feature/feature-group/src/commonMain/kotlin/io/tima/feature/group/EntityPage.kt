package io.tima.feature.group

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.tima.core.ui.Avatar
import io.tima.core.ui.AvatarSize
import io.tima.core.ui.Button
import io.tima.core.ui.ButtonKind
import io.tima.core.ui.Caption
import io.tima.core.ui.CheckMark
import io.tima.core.ui.Counter
import io.tima.core.ui.ExpandMark
import io.tima.core.ui.ListLine
import io.tima.core.ui.ProvidePlace
import io.tima.core.ui.Secondary
import io.tima.core.ui.SubwindowHeader
import io.tima.core.ui.Tab
import io.tima.core.ui.Tertiary
import io.tima.core.ui.TextPlace
import io.tima.core.ui.Tima
import io.tima.core.ui.TimaSpacing
import io.tima.core.ui.TimaType
import io.tima.core.ui.words
import io.tima.domain.chat.EntityType
import io.tima.domain.chat.GroupRole

/**
 * Страница сущности — вариант В (doc_mig/ПЛАН-(СЦ)-СОЦИУМА.md §3, СЦ4–СЦ6): вкладки «Описание · Участники ·
 * Управление». Читатель видит одну «Описание» — тогда полосы вкладок нет вовсе. Вкладки ведут в свои подокна, у
 * каждого сверху та же полоса.
 */
enum class PageTab(val tag: String) {
    About("page:tab:about"),
    Members("page:tab:members"),
    Content("page:tab:content"),
    Manage("page:tab:manage"),
}

/**
 * Какие вкладки видит человек с этой ролью (§3): «Участники» («Подписчики» у канала и сообщества) — команде всегда,
 * участнику — если у сущности включено «Показывать участников» (СЦ19); «Содержимое» — кто видит сообщения, у группы и
 * канала (СЦ20); «Управление» — владельцу, админу, модератору. Одна «Описание» — полосы нет.
 */
fun pageTabs(role: GroupRole?, hasMembers: Boolean, showMembers: Boolean = false, content: Boolean = false): List<PageTab> {
    val staff = role == GroupRole.Owner || role == GroupRole.Admin || role == GroupRole.Moderator
    val tabs = listOfNotNull(
        PageTab.About,
        PageTab.Members.takeIf { hasMembers && (staff || showMembers) },
        PageTab.Content.takeIf { content },
        PageTab.Manage.takeIf { staff },
    )
    return if (tabs.size > 1) tabs else emptyList()
}

/** Полоса вкладок страницы; пусто — полосы нет. */
@Composable
fun EntityTabsBar(
    tabs: List<PageTab>,
    current: PageTab,
    onTab: (PageTab) -> Unit,
    badge: Int = 0,
    /** Канал и сообщество: вкладка «Участники» зовётся «Подписчики» (ПЛАН-(ВС) 16, СЦ19). */
    subscribers: Boolean = false,
) {
    if (tabs.isEmpty()) return
    val w = Tima.words.socium
    // Переносом, а не в одну строку: четыре вкладки («Содержимое», СЦ20) на узком экране сжимали последнюю в столбик
    // букв (живьём на realme, 274, 2026-11-23). Поле — цветом шапки (заказчик 2026-11-23): шапка и вкладки одним
    // блоком; размер — «Вкладки окон», как у ряда вкладок окна.
    ProvidePlace(TextPlace.TABS) {
    FlowRow(
        Modifier.fillMaxWidth().background(Tima.colors.functional).padding(horizontal = TimaSpacing.about3, vertical = TimaSpacing.about2),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        for (tab in tabs) {
            val label = when (tab) {
                PageTab.About -> w.tabAbout
                PageTab.Members -> if (subscribers) w.tabSubscribers else w.tabMembers
                PageTab.Content -> w.tabContent
                PageTab.Manage -> w.tabManage
            }
            Tab(label, current = tab == current, onClick = { onTab(tab) }, count = if (tab == PageTab.Manage) badge else 0, modifier = Modifier.testTag(tab.tag))
        }
    }
    }
    Box(Modifier.fillMaxWidth().height(1.dp).background(Tima.colors.line))
}

/** Состояние уведомлений сущности у меня (§1.2, 6; §1.5, 7). */
enum class NotifyState { On, Off, Blocked }

/** Метки верха страницы — для сценариев. */
object PageTags {
    const val JOIN = "page:join"
    const val NOTIFY = "page:notify"
    const val LEAVE = "page:leave"
    const val WRITE = "page:write"
    const val SHARE = "page:share"
    const val LEVELS = "page:levels"
    const val FIND = "page:find"
    const val ABOUT = "page:about-text"
    /** Полоса положения и уведомлений (2026-12-09). */
    const val STATE = "page:state"
    /** «Ещё» панели и лист под ней: «Написать», «Найти» (2026-12-09). */
    const val MORE = "page:more"
    const val MORE_LIST = "page:more-list"
    /** Строка под панелью: «Поделиться» без связи (2026-12-09). */
    const val NOTE = "page:note"
}

/**
 * Слово плашки членства в «Описании». Команда видит свою роль, а не «Подписан» / «Участник» (заказчик 2026-11-30:
 * «владелец — Подписан… нужно писать модератор и т. д.»); участник и подписчик — как прежде.
 */
internal fun membershipWord(role: GroupRole?, inside: Boolean, group: Boolean, w: io.tima.core.words.SociumWords): String =
    when (role) {
        GroupRole.Owner -> w.pillOwner
        GroupRole.Admin -> w.pillAdmin
        GroupRole.Moderator -> w.pillModerator
        else -> if (group) (if (inside) w.member else w.notMember) else (if (inside) w.subscribed else w.notSubscribed)
    }

/**
 * Верх вкладки «Описание» (СЦ4): аватар, название, тип словами; описание; полоса положения и уведомлений; панель
 * кнопок (2026-12-09, вариант А); галочка «Показывать уровень сообщений» — у участника (§1.7, 2). Суперсообщение и
 * уровень 0 — ниже, своим окном.
 */
@Composable
fun EntityAboutTop(
    title: String,
    type: EntityType,
    role: GroupRole?,
    /** Подписан (сообщество, канал) или участник (группа). */
    inside: Boolean,
    group: Boolean,
    notify: NotifyState,
    onJoin: (() -> Unit)?,
    onNotify: (() -> Unit)?,
    onLeave: (() -> Unit)?,
    onWrite: (() -> Unit)?,
    onShare: (() -> Unit)?,
    showLevels: Boolean?,
    onShowLevels: (Boolean) -> Unit,
    avatarPicture: String? = null,
    /** «участников: N» или «подписчиков: N» под типом (§4б п. 9); `null` — не знаем. */
    count: String? = null,
    /** Под кнопками — у сообщества звуковые чаты (СЦ7); `null` — ничего. */
    extra: (@Composable () -> Unit)? = null,
    /** Переписка с сущностью заблокирована мной (СЦ16): к пузырю уведомлений дописывается «сообщения заблокированы». */
    threadBlocked: Boolean = false,
    /** «Найти» — после «Настройки» (заказчик 2026-11-23): поиск по сообщениям сущности; `null` — кнопки нет. */
    onFind: (() -> Unit)? = null,
    /** Описание сущности из «Управление → Основное»; пусто или `null` — строки нет. */
    about: String? = null,
    /** Поле окна по бокам: полоса состояния выходит на него до краёв экрана. */
    bleed: Dp = TimaSpacing.about4,
    /** Строка под панелью — что не вышло («Поделиться» без связи); `null` — строки нет. */
    note: String? = null,
) {
    val w = Tima.words.socium
    val colors = Tima.colors
    Column(verticalArrangement = Arrangement.spacedBy(TimaSpacing.about3)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(TimaSpacing.about4)) {
            Avatar(letters = title.take(2).uppercase(), size = AvatarSize.Big, picture = avatarPicture)
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                val own = role == GroupRole.Owner || role == GroupRole.Admin || role == GroupRole.Moderator
                Caption(title, fontSize = TimaType.sz3, weight = FontWeight.Bold, color = if (own) colors.confirmed else colors.text, maxLines = 2)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    // Как в строке списка: метка (замок, шар) — рядом со значком, а не поверх (заказчик 2026-11-24).
                    TypeIcon(type, 18.dp, markBeside = true)
                    Secondary(type.words(w))
                }
                count?.let { Tertiary(it) }
            }
        }
        // Описание сущности — отдельной строкой между аватаром и пузырями, целиком (заказчик 2026-11-24); прежде оно
        // было видно только второй строкой в списке «Социума».
        about?.takeIf { it.isNotBlank() }?.let {
            Caption(it, Modifier.fillMaxWidth().testTag(PageTags.ABOUT), fontSize = TimaType.sz4)
        }
        // Положение и уведомления — полосой во всю ширину экрана (заказчик 2026-12-09, вариант А макета
        // `пробы-социум/описание-сущности.html`): серая строка, части через черту, у каждой точка; «Подписан» и
        // «Уведомления включены» — зелёным, выключено — серым, заблокировано — красным. Не нажимается.
        val staff = role == GroupRole.Owner || role == GroupRole.Admin || role == GroupRole.Moderator
        val states = buildList {
            add(membershipWord(role, inside, group, w) to if (inside || staff) NotifyState.On else NotifyState.Off)
            if (inside) {
                val state = when (notify) {
                    NotifyState.On -> w.notifyOn
                    NotifyState.Off -> w.notifyOff
                    NotifyState.Blocked -> w.notifyBlocked
                }
                // Состояние сущности; заблокирована переписка — дописывается (СЦ16, §1.10, 2).
                add((if (threadBlocked) state + " · " + w.messagesBlockedMark else state) to notify)
            } else if (threadBlocked) {
                add(w.messagesBlockedMark to NotifyState.Blocked)
            }
        }
        // Полоса и панель — размером «Шапок», а не «Списков» (заказчик 2026-12-09: «привязку шрифтов для кнопок и
        // Подписан… к размерам шапки»).
        ProvidePlace(TextPlace.HEADERS) { StateStrip(states, bleed) }
        // Кнопки — одной панелью (вариант А), порядок всегда один (заказчик 2026-12-09): вступить или подписаться
        // (выйти или отписаться, если уже внутри), «Поделиться», «Настройки», «Ещё» — всё остальное. Вступить и
        // подписаться — зелёным, остальное — цветом текста темы. Чего у страницы нет — ячейки нет, порядок тот же.
        var moreOpen by remember { mutableStateOf(false) }
        val rest = listOfNotNull(
            onWrite?.let { PageAction(w.write, PageGlyphs.write, PageTags.WRITE, it) },
            onFind?.let { PageAction(w.findTitle, PageGlyphs.find, PageTags.FIND, it) },
        )
        val cells = panelCells(
            join = onJoin?.let { PageAction(Tima.words.showcase.let { s -> if (group) s.join else s.subscribe }, PageGlyphs.join, PageTags.JOIN, it, main = true) },
            // Из группы — «Выйти», из канала и сообщества — «Отписаться»: пара к «Подписаться» (2026-12-09).
            leave = onLeave?.let { PageAction(if (group) w.leave else w.unsubscribe, PageGlyphs.leave, PageTags.LEAVE, it) },
            share = onShare?.let { PageAction(w.share, PageGlyphs.share, PageTags.SHARE, it) },
            // «Настройки» (§1.14, 2): уведомления, сообщения от сущности, «Показывать уровень сообщений».
            settings = onNotify?.let { PageAction(w.settingsTitle, PageGlyphs.settings, PageTags.NOTIFY, it) },
            more = PageAction(w.pageMore, PageGlyphs.more, PageTags.MORE, { moreOpen = !moreOpen }).takeIf { rest.isNotEmpty() },
        )
        ProvidePlace(TextPlace.HEADERS) { ActionPanel(cells) }
        if (moreOpen) MoreList(rest) { moreOpen = false }
        note?.let { io.tima.core.ui.Trouble(it, Modifier.testTag(PageTags.NOTE)) }
        if (showLevels != null) {
            Row(
                Modifier.fillMaxWidth().clickable { onShowLevels(!showLevels) }.testTag(PageTags.LEVELS),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(TimaSpacing.about3),
            ) {
                CheckMark(showLevels)
                Secondary(w.showLevels)
            }
        }
        extra?.invoke()
        // Разделитель под кнопками — дальше описание (СЦ28, §1.13, 8).
        Box(Modifier.fillMaxWidth().height(1.dp).background(colors.line))
    }
}

/** Ячейка панели «Описания» или строка листа «Ещё». [main] — зелёная: вступить, подписаться. */
internal class PageAction(val label: String, val glyph: PageGlyph, val tag: String, val onClick: () -> Unit, val main: Boolean = false)

/**
 * Ячейки панели — порядок всегда один (заказчик 2026-12-09): вступить или подписаться, а если уже внутри — выйти
 * или отписаться; «Поделиться»; «Настройки»; «Ещё». Чего нет — пропускается, остальные не меняются местами.
 */
internal fun panelCells(join: PageAction?, leave: PageAction?, share: PageAction?, settings: PageAction?, more: PageAction?): List<PageAction> =
    listOfNotNull(join ?: leave, share, settings, more)

/** Цвет части полосы: включено — зелёный, выключено — серый, заблокировано — красный. */
@Composable
private fun stateInk(tone: NotifyState) = when (tone) {
    NotifyState.On -> Tima.colors.confirmed
    NotifyState.Off -> Tima.colors.text2
    NotifyState.Blocked -> Tima.colors.alarm
}

/** Полоса положения и уведомлений (вариант А): во всю ширину экрана, серым полем, части через черту. */
@Composable
private fun StateStrip(parts: List<Pair<String, NotifyState>>, bleed: Dp) {
    val colors = Tima.colors
    Column(Modifier.bleed(bleed).background(colors.functional).testTag(PageTags.STATE)) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(colors.line))
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), verticalAlignment = Alignment.CenterVertically) {
            parts.forEachIndexed { i, (text, tone) ->
                if (i > 0) Box(Modifier.width(1.dp).fillMaxHeight().background(colors.line))
                val ink = stateInk(tone)
                Row(
                    (if (i == parts.lastIndex) Modifier.weight(1f) else Modifier)
                        .padding(horizontal = TimaSpacing.about4, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    Box(Modifier.size(8.dp).background(if (tone == NotifyState.Off) colors.text3 else ink, CircleShape))
                    Caption(text, fontSize = TimaType.sz5, weight = FontWeight.Bold, color = ink)
                }
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(colors.line))
    }
}

/** Панель кнопок (вариант А): одна плашка, ячейки поровну, значок над подписью. */
@Composable
private fun ActionPanel(cells: List<PageAction>) {
    if (cells.isEmpty()) return
    val colors = Tima.colors
    val shape = RoundedCornerShape(14.dp)
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min).clip(shape).background(colors.quiet)) {
        cells.forEachIndexed { i, cell ->
            if (i > 0) Box(Modifier.width(1.dp).fillMaxHeight().background(colors.line))
            val ink = if (cell.main) colors.confirmed else colors.text
            Column(
                Modifier.weight(1f).fillMaxHeight().clickable(onClick = cell.onClick)
                    .padding(start = 2.dp, end = 2.dp, top = 9.dp, bottom = 8.dp).testTag(cell.tag),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                LineGlyph(cell.glyph, ink, 22.dp)
                // Одной строкой: не поместилось — обрезается многоточием, ячейка не растёт (заказчик 2026-12-09).
                Caption(
                    cell.label, fontSize = TimaType.sz6, weight = FontWeight.Bold, color = ink, lineOne = true,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
            }
        }
    }
}

/** Лист «Ещё» под панелью: остальные действия страницы строками; нажатие закрывает лист. */
@Composable
internal fun MoreList(items: List<PageAction>, onClose: () -> Unit) {
    val colors = Tima.colors
    val shape = RoundedCornerShape(14.dp)
    ProvidePlace(TextPlace.MENU) {
        Column(Modifier.fillMaxWidth().clip(shape).border(1.dp, colors.line, shape).background(colors.surface).testTag(PageTags.MORE_LIST)) {
            items.forEachIndexed { i, item ->
                if (i > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(colors.line))
                Row(
                    Modifier.fillMaxWidth().clickable { onClose(); item.onClick() }
                        .padding(horizontal = TimaSpacing.about4, vertical = 12.dp).testTag(item.tag),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(TimaSpacing.about3),
                ) {
                    LineGlyph(item.glyph, colors.text, 20.dp)
                    Caption(item.label, fontSize = TimaType.sz4)
                }
            }
        }
    }
}

/** Шире родителя на [side] с каждой стороны: полоса выходит на поля окна до краёв экрана. */
private fun Modifier.bleed(side: Dp): Modifier = layout { measurable, constraints ->
    if (!constraints.hasBoundedWidth || side == 0.dp) {
        val placeable = measurable.measure(constraints)
        return@layout layout(placeable.width, placeable.height) { placeable.place(0, 0) }
    }
    val extra = side.roundToPx()
    val width = constraints.maxWidth + extra * 2
    val placeable = measurable.measure(constraints.copy(minWidth = width, maxWidth = width))
    layout(constraints.maxWidth, placeable.height) { placeable.place(-extra, 0) }
}

/** Значок линией — контуры пути (24×24), как в макете (lucide). */
internal class PageGlyph(vararg val paths: String)

internal object PageGlyphs {
    val join = PageGlyph("M12 5v14", "M5 12h14")
    // Пара к «+»: длинный минус (заказчик 2026-12-09: «если подписаться плюс, значит длинный минус — отписаться»).
    val leave = PageGlyph("M3 12h18")
    val share = PageGlyph("M4 12v8a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2v-8", "m16 6-4-4-4 4", "M12 2v13")
    val settings = PageGlyph(
        "M20 7h-9", "M14 17H5",
        "M17 14a3 3 0 1 0 0 6a3 3 0 1 0 0-6Z",
        "M7 4a3 3 0 1 0 0 6a3 3 0 1 0 0-6Z",
    )
    // Три точки кружками: точка линией нулевой длины выходила толщиной линии — меньше двух точек экрана.
    val more = PageGlyph(
        "M5 10.7a1.3 1.3 0 1 0 0 2.6a1.3 1.3 0 1 0 0-2.6Z",
        "M12 10.7a1.3 1.3 0 1 0 0 2.6a1.3 1.3 0 1 0 0-2.6Z",
        "M19 10.7a1.3 1.3 0 1 0 0 2.6a1.3 1.3 0 1 0 0-2.6Z",
    )
    val write = PageGlyph("M4 5h16v11H9l-5 4z")
    val find = PageGlyph("M10.5 4.5a6 6 0 1 0 0 12a6 6 0 1 0 0-12Z", "M15 15l5 5")
}

/** Значок [glyph] линией цветом [color]: вектор строится этим цветом, а не перекрашивается. */
@Composable
private fun LineGlyph(glyph: PageGlyph, color: Color, size: Dp) {
    val vector = remember(glyph, color) {
        val b = ImageVector.Builder(defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
        for (d in glyph.paths) {
            b.addPath(
                pathData = addPathNodes(d),
                stroke = SolidColor(color),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
        }
        b.build()
    }
    Image(painter = rememberVectorPainter(vector), contentDescription = null, modifier = Modifier.size(size))
}

/** Раздел «Управления» (§3): у каждого — кому он открыт; закрытые не показываются вовсе. */
enum class ManageSection(val tag: String) {
    Main("manage:main"),
    /** Состав папки сообщества (2026-12-10): внести, вынуть, порядок. */
    Composition("manage:composition"),
    Roles("manage:roles"),
    Requests("manage:requests"),
    Access("manage:access"),
    Messages("manage:messages"),
    Voice("manage:voice"),
    Appeals("manage:appeals"),
    Danger("manage:danger"),
}

/**
 * Разделы «Управления» по роли (§3): основное, заявки и доступ — владелец и админ; роли — владелец (админ —
 * модераторов); сообщения — и модератор; звуковые чаты — у сообщества; обращения — все, кто распоряжается; опасное —
 * владелец.
 */
fun manageSections(role: GroupRole?, kind: io.tima.domain.chat.EntityKind): List<ManageSection> {
    val owner = role == GroupRole.Owner
    val admin = owner || role == GroupRole.Admin
    val mod = admin || role == GroupRole.Moderator
    if (!mod) return emptyList()
    val community = kind == io.tima.domain.chat.EntityKind.Community
    return listOfNotNull(
        ManageSection.Main.takeIf { admin },
        // Сообщество (заказчик 2026-12-10: «все настройки вынесем в страницу сообщества Управление»): состав папки —
        // владелец (вносить может только он); звуковые чаты — владелец и админ. Сразу за «Основным», как в макете.
        ManageSection.Composition.takeIf { owner && community },
        ManageSection.Voice.takeIf { admin && community },
        // Роли: у группы и канала — владелец и админ (админ — модераторов, СЦ21); у сообщества раздаёт владелец.
        ManageSection.Roles.takeIf { if (kind == io.tima.domain.chat.EntityKind.Community) owner else admin },
        ManageSection.Requests.takeIf { admin && kind == io.tima.domain.chat.EntityKind.Group },
        ManageSection.Access.takeIf { admin && kind == io.tima.domain.chat.EntityKind.Group },
        ManageSection.Messages,
        ManageSection.Appeals,
        ManageSection.Danger.takeIf { owner },
    )
}

/** Вкладка «Управление» (СЦ5): разделы строками, нажатие — подокно раздела. */
@Composable
fun ManageScreen(
    title: String,
    tabs: @Composable () -> Unit,
    sections: List<ManageSection>,
    counts: (ManageSection) -> Int,
    onSection: (ManageSection) -> Unit,
    onBack: () -> Unit,
) {
    val w = Tima.words.socium
    // Разделы — «Меню и настройки» «Шрифтов и размеров» (заказчик 2026-11-23); шапка и вкладки ставят своё.
    ProvidePlace(TextPlace.MENU) {
    Column(Modifier.fillMaxSize().background(Tima.colors.surface)) {
        SubwindowHeader(title = title, onBack = onBack, caption = w.tabManage, avatar = title.take(2).uppercase())
        tabs()
        // С прокруткой (заказчик 2026-12-10: «проверь все меню в сущностях — чтобы была прокрутка»): разделов до восьми.
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())) {
        for (s in sections) {
            val (name, about) = when (s) {
                ManageSection.Main -> w.manageMain to w.manageMainAbout
                ManageSection.Composition -> w.manageComposition to w.manageCompositionAbout
                ManageSection.Roles -> w.manageRoles to w.manageRolesAbout
                ManageSection.Requests -> w.manageRequests to w.manageRequestsAbout
                ManageSection.Access -> w.manageAccess to w.manageAccessAbout
                ManageSection.Messages -> w.manageMessages to w.manageMessagesAbout
                ManageSection.Voice -> w.manageVoice to w.manageVoiceAbout
                ManageSection.Appeals -> w.manageAppeals to w.manageAppealsAbout
                ManageSection.Danger -> w.manageDanger to w.manageDangerAbout
            }
            ListLine(
                modifier = Modifier.testTag(s.tag),
                onClick = { onSection(s) },
                right = {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Counter(counts(s))
                        ExpandMark()
                    }
                },
                middle = {
                    Caption(name, fontSize = TimaType.sz4, weight = FontWeight.Bold, color = if (s == ManageSection.Danger) Tima.colors.alarm else Tima.colors.text, lineOne = true)
                    Tertiary(about)
                },
            )
        }
        }
    }
    }
}

/** Метки «Основного» — для сценариев. */
object ManageMainTags {
    const val SHOW_MEMBERS = "manage:main:show-members"
    const val SHOWCASE_WHOLE = "manage:main:showcase-whole"
    const val SHOWCASE_COMMENTS = "manage:main:showcase-comments"
    const val TITLE = "manage:main:title"
    const val ABOUT = "manage:main:about"
    const val SECRET = "manage:main:secret"
    const val SAVE = "manage:main:save"
}

/**
 * «Управление → Основное» (СЦ5): аватар, название, описание, «секретная». Название и описание — у всех видов с
 * 2026-11-20 (ПЛАН-(ВС) 10); прежде название правилось только у группы, описания не было.
 *
 * «Сохранить» — в шапке, справа (заказчик 2026-12-10: «кнопка сохранить бывает уходит ниже и до неё не добраться. И её
 * перенеси наверх самый»): прежде стояла последней в колонке без прокрутки — под клавиатурой или за краем экрана её не
 * было. Содержимое теперь прокручивается.
 */
@Composable
fun ManageMainScreen(
    title: String,
    secret: Boolean,
    renamable: Boolean,
    saved: Boolean?,
    onTitle: (String) -> Unit,
    /** Описание; `null` — поля нет. */
    about: String? = null,
    onAbout: (String) -> Unit = {},
    onSecret: (Boolean) -> Unit,
    onSave: () -> Unit,
    onBack: () -> Unit,
    /** Аватар (СЦ5): картинка сейчас и кнопки «Сменить» / «Убрать»; `null` — блока нет. */
    avatar: (@Composable () -> Unit)? = null,
    /** «Показывать участников» (СЦ19): `null` — ещё не знаем; меняется сразу, без «Сохранить». */
    showMembers: Boolean? = null,
    onShowMembers: (Boolean) -> Unit = {},
    /** «Описание целиком» (ПЛАН-(СЦ) §1.18, 11): выключено — обрезкой; `null` — ещё не знаем. Меняется сразу. */
    showcaseWhole: Boolean? = null,
    onShowcaseWhole: (Boolean) -> Unit = {},
    /** «Комментарии к описанию» (§1.18, 11): нажатие на сообщение «Описания» — комментарии и оценка. */
    showcaseComments: Boolean? = null,
    onShowcaseComments: (Boolean) -> Unit = {},
) {
    val w = Tima.words.socium
    ProvidePlace(TextPlace.MENU) {
    Column(Modifier.fillMaxSize().background(Tima.colors.surface)) {
        SubwindowHeader(
            title = w.manageMain,
            onBack = onBack,
            caption = title,
            right = { Button(w.save, onClick = onSave, modifier = Modifier.testTag(ManageMainTags.SAVE)) },
        )
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(TimaSpacing.about5),
            verticalArrangement = Arrangement.spacedBy(TimaSpacing.about4),
        ) {
            // Итог сохранения — сверху, у кнопки: внизу его не видно так же, как не было видно кнопки.
            when (saved) {
                true -> Secondary(w.saved)
                false -> Secondary(Tima.words.trouble.offline)
                null -> Unit
            }
            avatar?.invoke()
            if (renamable) io.tima.core.ui.Field(title, onTitle, modifier = Modifier.testTag(ManageMainTags.TITLE), hint = w.titleHint, sentences = true)
            if (about != null) io.tima.core.ui.Field(about, onAbout, modifier = Modifier.testTag(ManageMainTags.ABOUT), hint = w.aboutHint, sentences = true)
            Row(
                Modifier.fillMaxWidth().clickable { onSecret(!secret) }.testTag(ManageMainTags.SECRET),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(TimaSpacing.about3),
            ) {
                CheckMark(secret)
                Column {
                    Caption(w.secret, fontSize = TimaType.sz5, weight = FontWeight.Bold)
                    Secondary(w.secretAbout)
                }
            }
            if (showMembers != null) {
                Row(
                    Modifier.fillMaxWidth().clickable { onShowMembers(!showMembers) }.testTag(ManageMainTags.SHOW_MEMBERS),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(TimaSpacing.about3),
                ) {
                    CheckMark(showMembers)
                    Column {
                        Caption(w.showMembers, fontSize = TimaType.sz5, weight = FontWeight.Bold)
                        Secondary(w.showMembersHint)
                    }
                }
            }
            for ((on, set, label, hint, tag) in listOf(
                SettingRow(showcaseWhole, onShowcaseWhole, w.showcaseWhole, w.showcaseWholeHint, ManageMainTags.SHOWCASE_WHOLE),
                SettingRow(showcaseComments, onShowcaseComments, w.showcaseComments, w.showcaseCommentsHint, ManageMainTags.SHOWCASE_COMMENTS),
            )) {
                if (on == null) continue
                Row(
                    Modifier.fillMaxWidth().clickable { set(!on) }.testTag(tag),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(TimaSpacing.about3),
                ) {
                    CheckMark(on)
                    Column {
                        Caption(label, fontSize = TimaType.sz5, weight = FontWeight.Bold)
                        Secondary(hint)
                    }
                }
            }
        }
    }
    }
}

/** Строка-галочка «Основного»: значение (`null` — не знаем), смена, надпись, пояснение, метка. */
private data class SettingRow(val on: Boolean?, val set: (Boolean) -> Unit, val label: String, val hint: String, val tag: String)

/** Метки «Подписчиков» — для сценариев. */
object SubscribersTags {
    const val ROW = "subscribers:row"
    const val EXCLUDE = "subscribers:exclude"
    const val BAN = "subscribers:ban"
    const val UNBAN = "subscribers:unban"
}

/**
 * «Подписчики» канала и сообщества, «Участники» участнику (ПЛАН-(ВС) 16; СЦ19, СЦ21, СЦ23). Команде — роли, «Исключить»
 * (может подписаться снова) и «Забанить» (не может, пока не снимут) у тех, кто ниже рангом, и список забаненных со
 * «Снять бан». Участнику — только имена. Опасные кнопки — двумя нажатиями: второе подтверждает.
 */
@Composable
fun SubscribersScreen(
    title: String,
    tabs: @Composable () -> Unit,
    /** Строки; `null` — нет связи или прав. */
    people: List<SubscriberLine>?,
    onExclude: (String) -> Unit,
    onBack: () -> Unit,
    onBan: (String) -> Unit = {},
    /** Забаненные (только команде); пусто — раздела нет. */
    banned: List<SubscriberLine> = emptyList(),
    onUnban: (String) -> Unit = {},
    /** Заголовок: «Подписчики» или «Участники». */
    caption: String = Tima.words.socium.tabSubscribers,
    /** Нажатие на человека — его страница, как из переписки (заказчик 2026-11-23); себя не открывает. */
    onPerson: ((String) -> Unit)? = null,
    me: String = "",
) {
    val w = Tima.words.socium
    var asked by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<Pair<String, Boolean>?>(null) }
    // Список — «Списки» «Шрифтов и размеров» (заказчик 2026-11-23); шапка и вкладки ставят своё.
    ProvidePlace(TextPlace.LISTS) {
    Column(Modifier.fillMaxSize().background(Tima.colors.surface)) {
        SubwindowHeader(title = title, onBack = onBack, caption = caption, avatar = title.take(2).uppercase())
        tabs()
        when {
            people == null -> Secondary(Tima.words.trouble.offline, Modifier.padding(TimaSpacing.about5))
            people.isEmpty() && banned.isEmpty() -> Tertiary(w.subscribersNone, Modifier.padding(TimaSpacing.about5))
            else -> androidx.compose.foundation.lazy.LazyColumn(Modifier.fillMaxSize()) {
                items(people.size, key = { people[it].userId }) { i ->
                    val p = people[i]
                    Column {
                        io.tima.core.ui.ListLine(
                            modifier = Modifier.testTag(SubscribersTags.ROW),
                            onClick = onPerson?.takeIf { p.userId != me }?.let { open -> { open(p.userId) } },
                            left = { io.tima.core.ui.Avatar(letters = p.name.take(1).uppercase()) },
                            middle = {
                                io.tima.core.ui.Name(p.name)
                                if (p.role.isNotEmpty()) Tertiary(p.role, lineOne = true)
                            },
                        )
                        if (p.excludable) {
                            val sure = asked?.takeIf { it.first == p.userId }
                            FlowRow(
                                Modifier.padding(start = TimaSpacing.about5, end = TimaSpacing.about4, bottom = TimaSpacing.about2),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Button(
                                    if (sure?.second == false) w.excludeSure else w.excludeSubscriber,
                                    onClick = { if (sure?.second == false) { asked = null; onExclude(p.userId) } else asked = p.userId to false },
                                    kind = if (sure?.second == false) ButtonKind.Dangerous else ButtonKind.Quiet,
                                    modifier = Modifier.testTag(SubscribersTags.EXCLUDE),
                                )
                                Button(
                                    if (sure?.second == true) w.banSure else w.banSubscriber,
                                    onClick = { if (sure?.second == true) { asked = null; onBan(p.userId) } else asked = p.userId to true },
                                    kind = if (sure?.second == true) ButtonKind.Dangerous else ButtonKind.Quiet,
                                    modifier = Modifier.testTag(SubscribersTags.BAN),
                                )
                            }
                        }
                    }
                }
                if (banned.isNotEmpty()) {
                    item(key = "banned:title") { io.tima.core.ui.Name(w.bannedTitle, Modifier.padding(TimaSpacing.about4)) }
                    items(banned.size, key = { "banned:" + banned[it].userId }) { i ->
                        val p = banned[i]
                        io.tima.core.ui.ListLine(
                            onClick = onPerson?.takeIf { p.userId != me }?.let { open -> { open(p.userId) } },
                            left = { io.tima.core.ui.Avatar(letters = p.name.take(1).uppercase()) },
                            middle = { io.tima.core.ui.Name(p.name) },
                            right = { Button(w.unbanSubscriber, onClick = { onUnban(p.userId) }, kind = ButtonKind.Quiet, modifier = Modifier.testTag(SubscribersTags.UNBAN)) },
                        )
                    }
                }
            }
        }
    }
    }
}

/** Строка «Подписчиков»: кто, как назвать, роль словом (участнику — пусто), можно ли исключить и забанить. */
data class SubscriberLine(val userId: String, val name: String, val role: String, val excludable: Boolean)
