package io.tima.feature.chat

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.border
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.tima.core.ui.Avatar
import io.tima.core.ui.AvatarSize
import io.tima.core.ui.Button
import io.tima.core.ui.ButtonKind
import io.tima.core.ui.Caption
import io.tima.core.ui.CheckMark
import io.tima.core.ui.Chip
import io.tima.core.ui.ChipKind
import io.tima.core.ui.ConfirmPlate
import io.tima.core.ui.IconButton
import io.tima.core.ui.ListLine
import io.tima.core.ui.Name
import io.tima.core.ui.ProvidePlace
import io.tima.core.ui.RadioMark
import io.tima.core.ui.Secondary
import io.tima.core.ui.SubwindowHeader
import io.tima.core.ui.Tertiary
import io.tima.core.ui.TextPlace
import io.tima.core.ui.Tima
import io.tima.core.ui.TimaSpacing
import io.tima.core.ui.TimaType
import io.tima.core.ui.TimaZones
import io.tima.core.ui.words
import io.tima.domain.chat.ChatLine
import io.tima.domain.chat.MessageDisplay
import io.tima.domain.chat.PageEntry
import io.tima.domain.chat.WallFollower
import io.tima.domain.chat.WallSettings
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

/**
 * Стена и лента друзей (ПЛАН-(ОЛ)-ЛЕНТ ОЛ13, ОЛ16; макеты `пробы-ленты/стена.html`, `друзья.html`).
 *
 * **Всё — от ленты канала** (заказчик 2026-12-31, Р2): запись во всю ширину без пузыря, черта со временем, тело
 * тем же рисованием, что запись канала ([RecordBody]), плашка откликов ([ReactionBand]), новые — внизу, стрелка
 * «вниз». Добавлено одно: **на месте пальцев канала — корзина «Убрать со Стены»** на своей Стене.
 *
 * Сохранённое — строкой «из группы · автор» и полосой слева; событие — карточкой группы. В ленте друзей над
 * записью — строка владельца Стены: аватар, имя, что сделал(а), «подписка», если Стена здесь по подписке.
 */
object WallTags {
    const val LIST = "wall:list"
    const val RECORD = "wall:record"
    const val REMOVE = "wall:remove"
    const val SOURCE = "wall:source"
    const val EVENT = "wall:event"
    const val EVENT_BUTTON = "wall:event.button"
    const val OWNER = "wall:owner"
    const val DOWN = "wall:down"
    const val PINNED = "wall:pinned"
    const val SHEET = "wall:sheet"
    const val SHEET_ADD = "wall:sheet.add"
    const val SHEET_FOLLOWERS = "wall:sheet.followers"
    const val SHEET_SHOW = "wall:sheet.show"
    const val SHEET_COMMENTS = "wall:sheet.comments"
    const val SHOW_NOBODY = "wall:show.nobody"
    const val SHOW_FRIENDS = "wall:show.friends"
    const val SHOW_SUBSCRIBERS = "wall:show.subscribers"
    const val FOLLOWER = "wall:follower"
    const val FOLLOWER_REMOVE = "wall:follower.remove"
    const val FOLLOWER_BAN = "wall:follower.ban"
    const val MENU = "wall:menu"
    const val MENU_PIN = "wall:menu.pin"
    const val MENU_COPY = "wall:menu.copy"
    const val MENU_REMOVE = "wall:menu.remove"
    const val MENU_ORIGINAL = "wall:menu.original"
    const val MENU_GROUP = "wall:menu.group"
    const val MENU_EDIT = "wall:menu.edit"
    const val MENU_COMMENTS = "wall:menu.comments"
    const val MENU_SHARE = "wall:menu.share"
    const val MENU_PICK = "wall:menu.pick"
    const val MENU_SAVE = "wall:menu.save"
    const val MENU_CHOOSE = "wall:menu.choose"
    const val OLDER = "wall:older"
    const val CONFIRM_DELETE = "wall:confirm.delete"
}

/** Запись Стены — строкой переписки для общего рисования тела записи канала. */
internal fun chatLineOf(entry: PageEntry): ChatLine = ChatLine(
    dedupKey = "wall:${entry.postId}",
    chatId = entry.channelId,
    display = MessageDisplay.RECEIVED,
    text = entry.text,
    rich = entry.rich,
    outgoing = false,
    atMs = entry.atMs,
    localId = entry.postId,
    serverId = entry.postId,
    senderId = entry.authorId,
    level = entry.level,
)

/**
 * Выбор нескольких записей (§3.4): [chosen] — номера выбранных, [bar] — полоса с действиями под лентой. Пока выбор
 * идёт, нажатие на запись ставит и снимает галочку.
 */
class WallSelection(
    val chosen: Set<Long>,
    val toggle: (PageEntry) -> Unit,
    /** Событие о группе у чужой Стены выбирать не для чего: ни скопировать, ни сохранить. */
    val canChoose: (PageEntry) -> Boolean = { true },
    val bar: @Composable () -> Unit,
)

/**
 * Лента записей Стены или ленты друзей.
 *
 * @param mine своя Стена: у записей корзина и меню; у чужой и ленты друзей — нет.
 * @param friends лента друзей: над записью — строка владельца Стены.
 * @param onOlder докрутили до самой старой из показанных — подгрузить ещё (ОЛ20); `null` — подгружать нечего.
 * @param onGroupPage нажатие на карточку события — «Описание» группы (§7).
 */
@Composable
fun WallScreen(
    entries: List<PageEntry>,
    loaded: Boolean,
    modifier: Modifier = Modifier,
    mine: Boolean = false,
    friends: Boolean = false,
    nameOf: (String) -> String = { it.take(8) },
    trouble: String? = null,
    onCloseTrouble: () -> Unit = {},
    pinnedPostId: Long = 0,
    emptyTitle: String? = null,
    emptyAbout: String? = null,
    onRemove: ((PageEntry) -> Unit)? = null,
    onMenu: ((PageEntry) -> Unit)? = null,
    onEmotions: (PageEntry) -> Unit = {},
    onComments: ((PageEntry) -> Unit)? = null,
    onOpenOriginal: (PageEntry) -> Unit = {},
    onOpenGroup: (PageEntry) -> Unit = {},
    onAsk: ((PageEntry) -> Unit)? = null,
    asked: Set<String> = emptySet(),
    onOwner: (String) -> Unit = {},
    onPinned: (Long) -> Unit = {},
    onGroupPage: ((PageEntry) -> Unit)? = null,
    onOlder: (() -> Unit)? = null,
    olderLoading: Boolean = false,
    selection: WallSelection? = null,
    /** Перейти к записи — из указателя или с полосы закреплённой; дошли — [onJumped]. */
    jumpTo: Long? = null,
    onJumped: () -> Unit = {},
) = ProvidePlace(TextPlace.LISTS) {
    val colors = Tima.colors
    val w = Tima.words.wall
    Column(modifier.fillMaxSize().background(colors.surface)) {
        trouble?.let { text ->
            Row(
                Modifier.fillMaxWidth().padding(TimaSpacing.about3),
                horizontalArrangement = Arrangement.spacedBy(TimaSpacing.about2),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Caption(text, fontSize = TimaType.sz5, modifier = Modifier.weight(1f))
                Chip(Tima.words.common.hide, kind = ChipKind.Quiet, onClick = onCloseTrouble)
            }
        }
        // Закреплённая запись — полосой под вкладками, как в канале (Р24).
        entries.firstOrNull { it.postId == pinnedPostId && pinnedPostId > 0 }?.let { p ->
            Row(
                Modifier.fillMaxWidth().background(colors.functional).clickable { onPinned(p.postId) }
                    .padding(horizontal = TimaSpacing.about4, vertical = TimaSpacing.about2).testTag(WallTags.PINNED),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.width(3.dp).height(30.dp).background(colors.line))
                Spacer(Modifier.width(TimaSpacing.about3))
                Column(Modifier.weight(1f)) {
                    Tertiary(w.pinned, lineOne = true)
                    Caption(p.text.orEmpty().replace('\n', ' '), fontSize = TimaType.sz5, maxLines = 1)
                }
            }
        }
        if (entries.isEmpty()) {
            Column(Modifier.fillMaxSize().padding(TimaSpacing.about5), horizontalAlignment = Alignment.CenterHorizontally) {
                if (!loaded) {
                    Tertiary(if (friends) w.friendsLooking else w.wallLooking)
                } else {
                    Name(emptyTitle ?: if (friends) w.friendsEmpty else w.wallEmpty)
                    Spacer(Modifier.height(TimaSpacing.about2))
                    Secondary(emptyAbout ?: if (friends) w.friendsEmptyAbout else w.wallEmptyAbout)
                }
            }
            return@Column
        }
        val listState = rememberLazyListState()
        val scope = rememberCoroutineScope()
        val away by remember { derivedStateOf { listState.firstVisibleItemIndex > 1 } }
        // Стоял у нижнего края — там и остаётся: список держит прежнюю запись на месте, и новая вставала под краем —
        // число на «Друзьях» уже погасло, а показать нечего (2027-01-01). Листал старое — место не трогаем.
        val newest = entries.maxOf { it.postId }
        var last by remember { mutableLongStateOf(newest) }
        var marked by remember { mutableLongStateOf(0L) }
        // Подсветка — коротко, как в переписке; место держится и после неё.
        var lit by remember { mutableLongStateOf(0L) }
        LaunchedEffect(lit) {
            if (lit == 0L) return@LaunchedEffect
            delay(FeedJumps.FLASH_MS)
            lit = 0L
        }
        LaunchedEffect(newest) {
            val added = entries.count { it.postId > last }
            // Пришли к записи и стоим на ней — новое снизу с неё не уводит.
            val held = marked != 0L && listState.firstVisibleItemIndex > 0
            if (added > 0 && !held && listState.firstVisibleItemIndex <= added) listState.scrollToItem(0)
            last = newest
        }
        LaunchedEffect(jumpTo, entries) {
            val to = jumpTo ?: return@LaunchedEffect
            val at = entries.sortedByDescending { it.postId }.indexOfFirst { it.postId == to }
            if (at < 0) return@LaunchedEffect
            marked = to
            lit = to
            listState.scrollToItem(at)
            onJumped()
        }
        if (onOlder != null) {
            val more by rememberUpdatedState(onOlder)
            val size by rememberUpdatedState(entries.size)
            // Строка «Смотрим, что было раньше» в счёт не идёт: без сети она появлялась бы и пропадала, и каждый раз
            // это был бы новый запрос. Так повтор — только когда прокрутили ещё раз.
            LaunchedEffect(listState) {
                snapshotFlow { minOf(listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0, size - 1) to size }
                    .distinctUntilChanged()
                    .collect { (lastSeen, count) -> if (count > 0 && lastSeen >= count - WALL_OLDER_AHEAD) more() }
            }
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            // Новые — внизу, как в канале (Р2): список перевёрнут, свежая запись у нижнего края.
            LazyColumn(Modifier.fillMaxSize().testTag(WallTags.LIST), state = listState, reverseLayout = true) {
                items(entries.sortedByDescending { it.postId }, key = { it.postId }) { e ->
                    WallRecord(
                        entry = e, mine = mine, friends = friends, nameOf = nameOf,
                        onRemove = onRemove, onMenu = onMenu, onEmotions = onEmotions, onComments = onComments,
                        onOpenOriginal = onOpenOriginal, onOpenGroup = onOpenGroup, onAsk = onAsk,
                        asked = e.eventGroupId in asked, onOwner = onOwner, onGroupPage = onGroupPage,
                        selection = selection?.takeIf { it.canChoose(e) }, lit = e.postId == lit,
                    )
                }
                if (olderLoading) item(key = WallTags.OLDER) {
                    Tertiary(w.olderLooking, Modifier.padding(TimaSpacing.about4).testTag(WallTags.OLDER))
                }
            }
            // Стрелка «вниз» — к последней записи, как в канале.
            if (away) {
                Box(
                    Modifier.align(Alignment.BottomEnd).padding(TimaSpacing.about3).size(42.dp)
                        .background(colors.functional, CircleShape).border(1.dp, colors.line, CircleShape)
                        .clickable { scope.launch { listState.animateScrollToItem(0) } }.testTag(WallTags.DOWN),
                    contentAlignment = Alignment.Center,
                ) { Caption("↓", fontSize = TimaType.sz3, weight = FontWeight.Bold) }
            }
        }
        selection?.bar?.invoke()
    }
}

/** За сколько записей до самой старой начинать подгрузку: чтобы край не успел показаться. */
private const val WALL_OLDER_AHEAD = 5

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun WallRecord(
    entry: PageEntry,
    mine: Boolean,
    friends: Boolean,
    nameOf: (String) -> String,
    onRemove: ((PageEntry) -> Unit)?,
    onMenu: ((PageEntry) -> Unit)?,
    onEmotions: (PageEntry) -> Unit,
    onComments: ((PageEntry) -> Unit)?,
    onOpenOriginal: (PageEntry) -> Unit,
    onOpenGroup: (PageEntry) -> Unit,
    onAsk: ((PageEntry) -> Unit)?,
    asked: Boolean,
    onOwner: (String) -> Unit,
    onGroupPage: ((PageEntry) -> Unit)?,
    selection: WallSelection?,
    lit: Boolean,
) {
    val colors = Tima.colors
    val w = Tima.words.wall
    val quiet = remember { MutableInteractionSource() }
    Column(
        Modifier.fillMaxWidth()
            .combinedClickable(
                interactionSource = quiet, indication = null,
                onClick = { if (selection != null) selection.toggle(entry) else if (entry.carriedBy.isNotEmpty()) onOpenOriginal(entry) },
                onLongClick = { if (selection != null) selection.toggle(entry) else onMenu?.invoke(entry) },
            )
            // Сюда перешли — видно, на какой записи стоим.
            .then(if (lit) Modifier.background(colors.activity.copy(alpha = 0.22f)) else Modifier)
            .testTag(WallTags.RECORD),
    ) {
        RecordTimeLine(entry.atMs, isNew = false, mark = selection?.let { entry.postId in it.chosen }) { selection?.toggle?.invoke(entry) }
        Column(Modifier.fillMaxWidth().padding(start = TimaSpacing.about4, end = TimaSpacing.about4, top = 4.dp, bottom = 12.dp)) {
            if (friends && entry.wallOwner.isNotEmpty()) {
                val who = nameOf(entry.wallOwner)
                val what = when {
                    entry.eventKind == "joined" -> w.joined
                    entry.eventKind == "created" -> w.created
                    entry.carriedBy.isNotEmpty() -> w.saved
                    else -> w.wrote
                }
                Row(
                    Modifier.fillMaxWidth().clickable { onOwner(entry.wallOwner) }.padding(bottom = 8.dp).testTag(WallTags.OWNER),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Avatar(letters = who.take(2).uppercase(), size = AvatarSize.Small)
                    Caption(who, fontSize = TimaType.sz5, weight = FontWeight.ExtraBold, lineOne = true)
                    Caption(what, fontSize = TimaType.sz5, color = colors.text3, lineOne = true, modifier = Modifier.weight(1f))
                    if (entry.via == "follow") Chip(w.viaFollow, kind = ChipKind.Neutral)
                }
            }
            when {
                entry.isEvent -> {
                    if (!friends) Caption(eventTitle(entry, mine, w, nameOf), fontSize = TimaType.sz5, weight = FontWeight.Bold, modifier = Modifier.padding(bottom = 8.dp))
                    EventCard(entry, mine = mine, asked = asked, onOpenGroup = onOpenGroup, onAsk = onAsk, onPage = onGroupPage)
                }
                else -> {
                    if (entry.carriedBy.isNotEmpty()) {
                        val where = if (entry.refKind == "channel") w.fromChannel(entry.sourceTitle) else w.fromGroup(entry.sourceTitle)
                        val author = if (entry.refKind == "channel") "" else " · " + nameOf(entry.authorId)
                        Caption(
                            where + author, fontSize = TimaType.sz6, weight = FontWeight.Bold, color = colors.text3, lineOne = true,
                            modifier = Modifier.padding(bottom = 6.dp).clickable { onOpenOriginal(entry) }.testTag(WallTags.SOURCE),
                        )
                    }
                    // Сохранённое — с полосой слева: запись не своя, она принесена.
                    Row(Modifier.fillMaxWidth()) {
                        if (entry.carriedBy.isNotEmpty()) {
                            Box(Modifier.width(3.dp).height(40.dp).background(colors.line))
                            Spacer(Modifier.width(10.dp))
                        }
                        Box(Modifier.weight(1f)) { RecordBody(chatLineOf(entry)) }
                    }
                }
            }
        }
        // Плашка откликов — как у записи канала; на месте пальцев — корзина на своей Стене (Р2).
        val commentsOpen = onComments != null && (!entry.commentsClosed || entry.comments > 0)
        ReactionBand(
            reactions = entry.reactions,
            onEmotions = { onEmotions(entry) },
            comments = if (commentsOpen) entry.comments else null,
            closed = entry.commentsClosed,
            onComments = { onComments?.invoke(entry) },
            trailing = if (mine && onRemove != null) {
                {
                    Box(
                        Modifier.size(34.dp).background(colors.surface, CircleShape).border(1.5.dp, colors.line, CircleShape)
                            .clickable { onRemove(entry) }.testTag(WallTags.REMOVE),
                        contentAlignment = Alignment.Center,
                    ) { RecordIcon(RecordIcons.trash, colors.text2, size = 18.dp) }
                }
            } else {
                null
            },
        )
    }
}

/** Карточка группы события: аватар, название, вид и число участников; кнопка смотрящего. */
@Composable
private fun EventCard(
    entry: PageEntry,
    mine: Boolean,
    asked: Boolean,
    onOpenGroup: (PageEntry) -> Unit,
    onAsk: ((PageEntry) -> Unit)?,
    onPage: ((PageEntry) -> Unit)?,
) {
    val colors = Tima.colors
    val w = Tima.words.wall
    val shape = RoundedCornerShape(12.dp)
    Row(
        Modifier.fillMaxWidth().border(1.dp, colors.line, shape)
            .then(if (onPage == null) Modifier else Modifier.clip(shape).clickable { onPage(entry) })
            .padding(12.dp).testTag(WallTags.EVENT),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Avatar(letters = entry.eventGroupTitle.take(2).uppercase())
        Column(Modifier.weight(1f)) {
            Name(entry.eventGroupTitle)
            val kind = if (entry.eventGroupKind == "private") w.privateGroup else w.publicGroup
            Tertiary(kind + " · " + w.members(entry.eventGroupMembers))
            if (entry.level >= 2 && mine) Chip(w.friendsOnly, kind = ChipKind.Neutral)
        }
        when {
            entry.eventViewerMember || mine -> Button(w.open, onClick = { onOpenGroup(entry) }, kind = ButtonKind.Quiet, modifier = Modifier.testTag(WallTags.EVENT_BUTTON))
            asked -> Chip(w.asked, kind = ChipKind.Neutral)
            // Публичная — «Вступить», личная — «Попроситься» (§5); просьбу в обе принимает админ.
            onAsk != null -> Button(if (entry.eventGroupKind == "private") w.ask else w.join, onClick = { onAsk(entry) }, modifier = Modifier.testTag(WallTags.EVENT_BUTTON))
        }
    }
}

/** Лист снизу поверх окна — как меню сообщения. */
@Composable
private fun WallSheetFrame(onClose: () -> Unit, tag: String, content: @Composable () -> Unit) = ProvidePlace(TextPlace.MENU) {
    val colors = Tima.colors
    Box(
        Modifier.fillMaxSize().background(colors.text.copy(alpha = 0.45f)).clickable(onClick = onClose),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Column(
            Modifier.fillMaxWidth().padding(top = TimaZones.zone1).background(colors.surface)
                .clickable(enabled = false) {}.testTag(tag),
        ) { content() }
    }
}

@Composable
private fun SheetHead(title: String, onClose: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().background(Tima.colors.functional).padding(horizontal = TimaSpacing.about4, vertical = TimaSpacing.about2),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Caption(title, fontSize = TimaType.sz4, weight = FontWeight.ExtraBold, modifier = Modifier.weight(1f))
        IconButton(glyph = "✕", onClick = onClose)
    }
}

/** «Вы создали группу» — только на своей Стене: на чужой событие было подписано «Вы» тому, кто её читает (2027-01-01). */
internal fun eventTitle(e: PageEntry, mine: Boolean, w: io.tima.core.words.WallWords, nameOf: (String) -> String): String {
    val created = e.eventKind == "created"
    if (mine) return if (created) w.youCreated else w.youJoined
    return nameOf(e.authorId) + " " + if (created) w.created else w.joined
}

@Composable
private fun SheetItem(
    title: String,
    about: String? = null,
    tag: String,
    trailing: (@Composable () -> Unit)? = null,
    /** Строка под пунктом — красным: `опасно` палитры. */
    alarm: Boolean = false,
    onClick: () -> Unit,
) {
    ListLine(
        modifier = Modifier.clickable(onClick = onClick).testTag(tag),
        middle = {
            Column {
                Name(title)
                about?.let {
                    if (alarm) Caption(it, fontSize = TimaType.sz6, weight = FontWeight.Bold, color = Tima.colors.alarm) else Tertiary(it)
                }
            }
        },
        right = trailing ?: { Caption("›", fontSize = TimaType.sz4, color = Tima.colors.text3) },
    )
}

/**
 * Лист Стены («⚙ Стена», §3.5): «На вашей ленте:», выделенная «Добавить на стену», «Подписчики», «Показывать»,
 * «Обсуждение записей».
 */
@Composable
fun WallSheet(
    settings: WallSettings?,
    onClose: () -> Unit,
    onAdd: (() -> Unit)?,
    onFollowers: () -> Unit,
    onShowTo: () -> Unit,
    onComments: (Boolean) -> Unit,
) = WallSheetFrame(onClose, WallTags.SHEET) {
    val w = Tima.words.wall
    val s = settings ?: WallSettings()
    SheetHead(w.sheetTitle, onClose)
    onAdd?.let {
        Box(Modifier.fillMaxWidth().padding(horizontal = TimaSpacing.about4, vertical = TimaSpacing.about3)) {
            Button("＋ " + w.addToWall, onClick = it, modifier = Modifier.fillMaxWidth().testTag(WallTags.SHEET_ADD))
        }
    }
    SheetItem(
        w.followers(s.followers), if (s.followersNew > 0) w.followersNew(s.followersNew) else null, WallTags.SHEET_FOLLOWERS,
        trailing = if (s.followersNew > 0) ({ io.tima.core.ui.Counter(s.followersNew) }) else null,
        onClick = onFollowers,
    )
    SheetItem(w.showLabel(s.showTo), null, WallTags.SHEET_SHOW, onClick = onShowTo)
    SheetItem(w.comments, w.commentsAbout, WallTags.SHEET_COMMENTS, trailing = { CheckMark(s.commentsEnabled) }) { onComments(!s.commentsEnabled) }
    Spacer(Modifier.height(TimaSpacing.about3))
}

private class ShowChoice(val value: Int, val title: String, val about: String, val tag: String)

/** «Показывать»: никому · друзьям · друзьям и подписчикам — доступ всей Стены (§3.3). */
@Composable
fun WallShowToSheet(current: Int, onPick: (Int) -> Unit, onClose: () -> Unit) = WallSheetFrame(onClose, WallTags.SHEET) {
    val w = Tima.words.wall
    // Одно нажатие: второй выбор, пока первый идёт на сервер, не шлёт второй запрос.
    val once = io.tima.core.ui.rememberOnePress(WallTags.SHEET_SHOW)
    SheetHead(w.showTitle, onClose)
    for (c in listOf(
        ShowChoice(WallSettings.SHOW_NOBODY, w.showNobody, w.showNobodyAbout, WallTags.SHOW_NOBODY),
        ShowChoice(WallSettings.SHOW_FRIENDS, w.showFriends, w.showFriendsAbout, WallTags.SHOW_FRIENDS),
        ShowChoice(WallSettings.SHOW_SUBSCRIBERS, w.showSubscribers, w.showSubscribersAbout, WallTags.SHOW_SUBSCRIBERS),
    )) {
        SheetItem(c.title, c.about, c.tag, trailing = { RadioMark(current == c.value) }) { once.press { onPick(c.value) } }
    }
    Tertiary(w.showAbout, Modifier.padding(TimaSpacing.about4))
}

/**
 * Меню записи (§3.4 — своя Стена, §7 — «Друзья»): порядок один, чего у записи нет — `null`, и пункта нет.
 */
@Composable
fun WallRecordMenu(
    entry: PageEntry,
    pinned: Boolean,
    onClose: () -> Unit,
    onPin: (() -> Unit)? = null,
    onCopy: (() -> Unit)? = null,
    onRemove: (() -> Unit)? = null,
    onOpenOriginal: () -> Unit = {},
    onOpenGroup: () -> Unit = {},
    onEdit: (() -> Unit)? = null,
    /** «Закрыть обсуждение» или «Открыть» — когда обсуждение Стены включено. */
    onComments: (() -> Unit)? = null,
    onShare: (() -> Unit)? = null,
    /** «В указатели»: у сохранённого указатель ведёт к оригиналу, у написанного — на Стену, где запись лежит. */
    onPick: (() -> Unit)? = null,
    /** «Сохранить на Стену» — у чужой записи. */
    onSave: (() -> Unit)? = null,
    /** Красная строка под «Сохранить на Стену» — запись уйдёт копией (§4); `null` — ссылкой, строки нет. */
    saveWarning: String? = null,
    onChoose: (() -> Unit)? = null,
) = WallSheetFrame(onClose, WallTags.MENU) {
    val chat = Tima.words.chat
    val w = Tima.words.wall
    SheetHead(entry.text?.take(80)?.let { "«$it»" } ?: entry.eventGroupTitle, onClose)
    if (entry.isEvent) {
        SheetItem(w.openGroup, null, WallTags.MENU_GROUP, onClick = onOpenGroup)
    } else {
        if (entry.carriedBy.isNotEmpty()) SheetItem(w.openOriginal, null, WallTags.MENU_ORIGINAL, onClick = onOpenOriginal)
        onEdit?.let { SheetItem(chat.menuEdit, null, WallTags.MENU_EDIT, onClick = it) }
        onPin?.let { SheetItem(if (pinned) w.unpin else w.pin, null, WallTags.MENU_PIN, onClick = it) }
        onComments?.let { SheetItem(if (entry.commentsClosed) Tima.words.page.openDiscussion else Tima.words.page.closeDiscussion, null, WallTags.MENU_COMMENTS, onClick = it) }
        onShare?.let { SheetItem(chat.menuShare, null, WallTags.MENU_SHARE, onClick = it) }
        onCopy?.let { SheetItem(chat.menuCopy, null, WallTags.MENU_COPY, onClick = it) }
        onPick?.let { SheetItem(chat.menuPick, null, WallTags.MENU_PICK, onClick = it) }
        onSave?.let { SheetItem(w.saveToWall, saveWarning, WallTags.MENU_SAVE, alarm = true, onClick = it) }
    }
    onRemove?.let { SheetItem(w.removeFromWall, null, WallTags.MENU_REMOVE, onClick = it) }
    onChoose?.let { SheetItem(Tima.words.socium.chooseMany, null, WallTags.MENU_CHOOSE, onClick = it) }
    Spacer(Modifier.height(TimaSpacing.about3))
}

/** «Удалить запись?» — у своей записи: другой копии нет (Р16). [count] — сколько выбрано, когда их несколько. */
@Composable
fun WallConfirmDelete(onCancel: () -> Unit, onDelete: () -> Unit, count: Int = 1) = io.tima.core.ui.ProvidePlace(io.tima.core.ui.TextPlace.MENU) {
    val w = Tima.words.wall
    Box(
        Modifier.fillMaxSize().background(Tima.colors.text.copy(alpha = 0.45f)).clickable(onClick = onCancel).testTag(WallTags.CONFIRM_DELETE),
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.padding(TimaSpacing.about4).clickable(enabled = false) {}) {
            ConfirmPlate(
                title = if (count > 1) w.deleteManySure(count) else w.deleteOwnSure,
                text = if (count > 1) w.deleteManyAbout else w.deleteOwnAbout,
                cancel = Tima.words.common.cancel, action = w.delete,
                danger = true, onCancel = onCancel, onAction = onDelete,
            )
        }
    }
}

/** Подписчики Стены: новые отмечены; у каждого «Убрать» и «Запретить» (Р12). */
@Composable
fun WallFollowersScreen(
    followers: List<WallFollower>?,
    nameOf: (String) -> String,
    onBack: () -> Unit,
    onRemove: (String, Boolean) -> Unit,
    onPerson: (String) -> Unit = {},
) = ProvidePlace(TextPlace.LISTS) {
    val w = Tima.words.wall
    Column(Modifier.fillMaxSize().background(Tima.colors.surface)) {
        SubwindowHeader(title = w.followersTitle, onBack = onBack)
        when {
            followers == null -> Tertiary(w.wallLooking, Modifier.padding(TimaSpacing.about5))
            followers.isEmpty() -> Secondary(w.followersNone, Modifier.padding(TimaSpacing.about5))
            else -> LazyColumn(Modifier.weight(1f)) {
                items(followers, key = { it.userId }) { f ->
                    val name = nameOf(f.userId)
                    ListLine(
                        modifier = Modifier.testTag(WallTags.FOLLOWER),
                        left = { Avatar(letters = name.take(2).uppercase(), modifier = Modifier.clickable { onPerson(f.userId) }) },
                        middle = {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Name(name)
                                if (f.isNew) Chip(w.followerNew, kind = ChipKind.Selected)
                            }
                        },
                        right = {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Chip(w.removeFollower, onClick = { onRemove(f.userId, false) }, modifier = Modifier.testTag(WallTags.FOLLOWER_REMOVE))
                                Chip(w.banFollower, onClick = { onRemove(f.userId, true) }, modifier = Modifier.testTag(WallTags.FOLLOWER_BAN))
                            }
                        },
                    )
                }
            }
        }
        Tertiary(w.removeAbout, Modifier.padding(TimaSpacing.about4))
    }
}
