package io.tima.shared

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.tima.core.ui.Avatar
import io.tima.core.ui.Caption
import io.tima.core.ui.Chip
import io.tima.core.ui.ChipKind
import io.tima.core.ui.IconButton
import io.tima.core.ui.ListLine
import io.tima.core.ui.Name
import io.tima.core.ui.ProvidePlace
import io.tima.core.ui.Secondary
import io.tima.core.ui.Tab
import io.tima.core.ui.Tertiary
import io.tima.core.ui.TextPlace
import io.tima.core.ui.Tima
import io.tima.core.ui.TimaSpacing
import io.tima.core.ui.TimaType
import io.tima.core.ui.TimaZones
import io.tima.core.ui.words
import io.tima.domain.chat.WallFriend
import io.tima.domain.chat.WallStep
import kotlinx.coroutines.launch

/** Метки вкладки «Подписки» — для сценариев (СЦЕНАРИИ-ПО-ОКНАМ). */
object SubscriptionTags {
    const val SECTIONS = "subs:sections"
    fun section(key: String) = "subs:section.$key"
    fun header(key: String) = "subs:header.$key"
    const val ROW = "subs:row"
    const val MENU = "subs:menu"
    const val MENU_OPEN = "subs:menu.open"
    const val MENU_NOTIFY = "subs:menu.notify"
    const val MENU_LEAVE = "subs:menu.leave"
    const val MENU_REMOVE_FRIEND = "subs:menu.remove.friend"
}

/** Строка «Подписок»: что это, куда ведёт аватар и строка, что в меню. */
internal class SubscriptionRow(
    val key: String,
    val kind: String,
    val id: String,
    val title: String,
    val about: String,
    /** Отметка справа; пусто — её нет (сообщество у читателя: подписки на папку нет). */
    val chip: String,
    val chipAccent: Boolean = false,
    /** Уведомления: `true` включены, `false` отключены, `null` — колокольчика нет (люди, друзья — Р31; сообщество — папка). */
    val bell: Boolean? = null,
)

/**
 * Вкладка «Подписки» окна «Страница» (ПЛАН-(ОЛ) §3.7, макет `пробы-ленты/подписки.html`): подразделы Каналы ·
 * Группы · Сообщества · Друзья · Люди, и разделы списка в том же порядке; внутри — по имени. Аватар — страница
 * сущности, остальная строка — открыть; длительное нажатие — меню по виду строки.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun SubscriptionsTab(
    channels: List<SubscriptionRow>,
    groups: List<SubscriptionRow>,
    communities: List<SubscriptionRow>,
    friends: List<SubscriptionRow>,
    people: List<SubscriptionRow>,
    loaded: Boolean,
    onAvatar: (SubscriptionRow) -> Unit,
    onOpen: (SubscriptionRow) -> Unit,
    onMute: (SubscriptionRow, Boolean) -> Unit,
    onUnsubscribe: (SubscriptionRow) -> Unit,
    onLeaveGroup: (SubscriptionRow) -> Unit,
    onRemoveFriend: (SubscriptionRow) -> Unit,
) = ProvidePlace(TextPlace.LISTS) {
    val colors = Tima.colors
    val w = Tima.words.wall
    val tabs = Tima.words.tabs
    val sections = listOf(
        Triple("channels", tabs.channels, channels.sortedBy { it.title.lowercase() }),
        Triple("groups", tabs.groups, groups.sortedBy { it.title.lowercase() }),
        Triple("communities", tabs.communities, communities.sortedBy { it.title.lowercase() }),
        Triple("friends", tabs.friends, friends.sortedBy { it.title.lowercase() }),
        Triple("people", tabs.people, people.sortedBy { it.title.lowercase() }),
    )
    var menu by remember { mutableStateOf<SubscriptionRow?>(null) }
    Column(Modifier.fillMaxSize().background(colors.surface)) {
        if (loaded && sections.all { it.third.isEmpty() }) {
            Column(Modifier.fillMaxSize().padding(TimaSpacing.about5), horizontalAlignment = Alignment.CenterHorizontally) {
                Name(w.subscriptionsEmpty)
                Spacer(Modifier.height(TimaSpacing.about2))
                Secondary(w.subscriptionsEmptyAbout)
            }
            return@Column
        }
        // Номер строки заголовка каждого раздела — для перехода по подразделу и выделения раздела на экране.
        val headers = remember(sections) {
            var at = 0
            sections.associate { (key, _, rows) -> (key to at).also { at += 1 + rows.size } }
        }
        val listState = rememberLazyListState()
        val scope = rememberCoroutineScope()
        val onTop by remember(headers) {
            derivedStateOf {
                val first = listState.firstVisibleItemIndex
                headers.entries.filter { it.value <= first }.maxByOrNull { it.value }?.key ?: "channels"
            }
        }
        // Нажатый подраздел выделен сразу и пока список к нему едет: иначе выделение пробегало бы по промежуточным.
        var chosen by remember { mutableStateOf<String?>(null) }
        val current = chosen ?: onTop
        // Под последним подразделом — пустое место: его название встаёт к верху, даже если строк под ним мало или нет
        // (заказчик 2027-01-01). Ровно столько, чтобы встать к верху, — дальше список не тянется.
        val tail = remember { SectionTail() }
        val last = sections.last()
        // Подразделы: нажатие ведёт к разделу, список остаётся целиком (Р32).
        Row(
            Modifier.fillMaxWidth().background(colors.surface).horizontalScroll(rememberScrollState())
                .padding(horizontal = TimaSpacing.about3, vertical = 6.dp).testTag(SubscriptionTags.SECTIONS),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            for ((key, title, _) in sections) {
                // Выделенный виден целиком: на узком экране ряд длиннее окна, и «Люди» стояли обрезанными по краю.
                val whole = remember(key) { BringIntoViewRequester() }
                LaunchedEffect(key == current) { if (key == current) whole.bringIntoView() }
                Tab(
                    label = title, current = key == current,
                    onClick = {
                        chosen = key
                        scope.launch {
                            try {
                                listState.animateScrollToItem(headers[key] ?: 0)
                            } finally {
                                // Доехали или повели пальцем — дальше выделяет сам список. Нажали другой — он уже выбран.
                                if (chosen == key) chosen = null
                            }
                        }
                    },
                    modifier = Modifier.bringIntoViewRequester(whole).testTag(SubscriptionTags.section(key)),
                )
            }
        }
        LazyColumn(Modifier.weight(1f).fillMaxWidth().onSizeChanged { tail.viewport = it.height }, state = listState) {
            for ((key, title, rows) in sections) {
                val measured: (String) -> Modifier = { row -> if (key == last.first) Modifier.onSizeChanged { tail.heights[row] = it.height } else Modifier }
                item(key = "h:$key") {
                    Caption(
                        title.uppercase() + " · " + rows.size, fontSize = TimaType.sz6, weight = FontWeight.ExtraBold, color = colors.text3,
                        modifier = measured("h:$key").testTag(SubscriptionTags.header(key))
                            .padding(start = TimaSpacing.about4, top = TimaSpacing.about4, bottom = TimaSpacing.about2),
                    )
                }
                items(rows.size, key = { i -> "r:${rows[i].key}" }) { i ->
                    val r = rows[i]
                    ListLine(
                        modifier = measured("r:${r.key}").combinedClickable(onClick = { onOpen(r) }, onLongClick = { menu = r }).testTag(SubscriptionTags.ROW),
                        left = { Avatar(letters = r.title.take(2).uppercase(), modifier = Modifier.clickable { onAvatar(r) }) },
                        middle = {
                            Column {
                                Name(r.title)
                                Tertiary(r.about, lineOne = true)
                            }
                        },
                        right = {
                            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                if (r.chip.isNotEmpty()) Chip(r.chip, kind = if (r.chipAccent) ChipKind.Selected else ChipKind.Neutral)
                                r.bell?.let { on -> Caption(if (on) "🔔" else "🔕", fontSize = TimaType.sz6) }
                            }
                        },
                    )
                }
            }
            item(key = "tail") {
                val room = tail.room(listOf("h:${last.first}") + last.third.map { "r:${it.key}" })
                Spacer(Modifier.height(with(LocalDensity.current) { room.toDp() }))
            }
        }
    }
    menu?.let { r ->
        SubscriptionMenu(
            row = r,
            onClose = { menu = null },
            onOpen = { menu = null; onOpen(r) },
            onMute = r.bell?.let { on -> { menu = null; onMute(r, on) } },
            onUnsubscribe = if (r.kind == "channel" || r.kind == "person") ({ menu = null; onUnsubscribe(r) }) else null,
            onLeaveGroup = if (r.kind == "group" && !r.chipAccent) ({ menu = null; onLeaveGroup(r) }) else null,
            onRemoveFriend = if (r.kind == "friend") ({ menu = null; onRemoveFriend(r) }) else null,
        )
    }
}

/**
 * Место под последним подразделом. Высоты его названия и строк — с экрана, а не числом: шрифт у человека свой. Строка, до
 * которой ещё не дошли, не измерена — но и место под списком тогда ещё не видно.
 */
private class SectionTail {
    var viewport by mutableStateOf(0)
    val heights = mutableStateMapOf<String, Int>()

    fun room(rows: List<String>): Int = (viewport - rows.sumOf { heights[it] ?: 0 }).coerceAtLeast(0)
}

@Composable
private fun SubscriptionMenu(
    row: SubscriptionRow,
    onClose: () -> Unit,
    onOpen: () -> Unit,
    onMute: (() -> Unit)?,
    onUnsubscribe: (() -> Unit)?,
    onLeaveGroup: (() -> Unit)?,
    onRemoveFriend: (() -> Unit)?,
) = ProvidePlace(TextPlace.MENU) {
    val colors = Tima.colors
    val w = Tima.words.wall
    Box(
        Modifier.fillMaxSize().background(colors.text.copy(alpha = 0.45f)).clickable(onClick = onClose),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Column(Modifier.fillMaxWidth().padding(top = TimaZones.zone1).background(colors.surface).clickable(enabled = false) {}.testTag(SubscriptionTags.MENU)) {
            Row(
                Modifier.fillMaxWidth().background(colors.functional).padding(horizontal = TimaSpacing.about4, vertical = TimaSpacing.about2),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Caption(row.title, fontSize = TimaType.sz4, weight = FontWeight.ExtraBold, modifier = Modifier.weight(1f))
                IconButton(glyph = "✕", onClick = onClose)
            }
            MenuLine(w.open, null, SubscriptionTags.MENU_OPEN, onOpen)
            // «Отключить уведомления» — та же настройка, что в «⋯» переписки и в описании сущности.
            onMute?.let { MenuLine(if (row.bell == true) Tima.words.chat.notifyOff else w.notifyOn, null, SubscriptionTags.MENU_NOTIFY, it) }
            onUnsubscribe?.let { MenuLine(w.unsubscribe, null, SubscriptionTags.MENU_LEAVE, it) }
            onLeaveGroup?.let { MenuLine(w.leaveGroup, null, SubscriptionTags.MENU_LEAVE, it) }
            onRemoveFriend?.let { MenuLine(w.removeFriend, w.removeFriendAbout, SubscriptionTags.MENU_REMOVE_FRIEND, it) }
            Spacer(Modifier.height(TimaSpacing.about3))
        }
    }
}

@Composable
private fun MenuLine(title: String, about: String?, tag: String, onClick: () -> Unit) {
    ListLine(
        modifier = Modifier.clickable(onClick = onClick).testTag(tag),
        middle = {
            Column {
                Name(title)
                about?.let { Tertiary(it) }
            }
        },
        right = { Caption("›", fontSize = TimaType.sz4, color = Tima.colors.text3) },
    )
}

/** Мои друзья и мои подписки на Стены — для «Подписок» (ПЛАН-(ОЛ) §3.7). */
internal class WallCircles(val friends: List<WallFriend>, val following: List<String>)

/** Прочитать друзей и подписки; `null` — не дошли до сервера. */
internal suspend fun loadWallCircles(walls: io.tima.domain.chat.Walls?): WallCircles? {
    val w = walls ?: return null
    val friends = (w.friends() as? WallStep.Ok)?.value ?: return null
    val following = (w.following() as? WallStep.Ok)?.value ?: return null
    return WallCircles(friends, following)
}
