package io.tima.shared

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import io.tima.core.diag.Journal
import io.tima.core.diag.LogCode
import io.tima.core.encryption.ComposedBodiesOverKodium
import io.tima.core.ui.Tima
import io.tima.core.ui.words
import io.tima.domain.chat.ComposedDoc
import io.tima.domain.chat.EntityReach
import io.tima.domain.chat.FeedSearch
import io.tima.domain.chat.MessagePicks
import io.tima.domain.chat.PageEntry
import io.tima.domain.chat.PickResult
import io.tima.feature.chat.PageStore
import io.tima.feature.chat.SelectionBar
import io.tima.feature.chat.WallConfirmDelete
import io.tima.feature.chat.WallRecordMenu
import io.tima.feature.chat.WallScreen
import io.tima.feature.chat.WallSearchField
import io.tima.feature.chat.WallSelection
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Какая лента на экране — от этого меню записи (ПЛАН-(ОЛ) §3.4, §7) и что делать с выбранным. */
internal enum class WallPlace { Mine, Friends, Person }

/** Открытое поверх ленты: поиск, меню записи, выбор нескольких, эмоции, вопрос. У каждой ленты своё. */
@Stable
internal class WallPane {
    /** Строка поиска; `null` — поиск закрыт. */
    var query by mutableStateOf<String?>(null)
        private set

    /** Найденное на устройстве; `null` — показывается сама лента. */
    var found by mutableStateOf<List<PageEntry>?>(null)
    var menu by mutableStateOf<PageEntry?>(null)
    var rate by mutableStateOf<PageEntry?>(null)
    var chosen by mutableStateOf<Set<Long>>(emptySet())

    /** Спрашиваем «Удалить запись?» — про эти. */
    var confirm by mutableStateOf<List<PageEntry>>(emptyList())

    /** Чем кончилось действие: «Сохранено на Стену», «Текст скопирован». */
    var said by mutableStateOf<String?>(null)

    /** К какой записи перейти — из указателя или с полосы закреплённой; дошли — `null`. */
    var jump by mutableStateOf<Long?>(null)
        private set

    /** Перейти к записи: поиск закрывается — в найденном её может не быть. */
    fun jumpTo(postId: Long?) {
        if (query != null) searching(false)
        jump = postId
    }

    val open: Boolean get() = rate != null || confirm.isNotEmpty() || menu != null || chosen.isNotEmpty() || query != null

    fun searching(on: Boolean) {
        query = if (on) "" else null
        found = null
        chosen = emptySet()
    }

    fun type(text: String) {
        query = text
    }

    /** Закрыть верхнее. */
    fun back() {
        when {
            rate != null -> rate = null
            confirm.isNotEmpty() -> confirm = emptyList()
            menu != null -> menu = null
            chosen.isNotEmpty() -> chosen = emptySet()
            else -> searching(false)
        }
    }
}

/**
 * Лента записей со всем, что над ней открывается, — одна на «Стену», «Друзей» и «Всю Стену» человека.
 *
 * @param shelfKey под каким ключом лента лежит на устройстве: по нему идёт поиск (Р27).
 * @param channelId канал Стены — адрес эмоций и комментариев; в «Друзьях» он у каждой записи свой.
 * @param page хранилище своей Стены: править, закреплять, убирать; у чужих лент `null`.
 */
@Composable
internal fun AppCore.WallFeed(
    pane: WallPane,
    place: WallPlace,
    shelfKey: String,
    entries: List<PageEntry>,
    loaded: Boolean,
    trouble: String?,
    onCloseTrouble: () -> Unit,
    older: Boolean,
    onOlder: () -> Unit,
    wallDesk: WallDesk,
    sociumDesk: SociumDesk,
    bookDesk: BookDesk,
    channelId: String = "",
    commentsOn: Boolean = true,
    page: PageStore? = null,
    pinnedPostId: Long = 0,
) {
    val w = Tima.words
    val youWord = w.socium.you
    val nameOf: (String) -> String = { uid ->
        if (uid == session.userId) youWord
        else bookDesk.feedNameOf(uid)?.takeIf { it.isNotBlank() } ?: w.chat.nameless
    }
    val channelOf: (PageEntry) -> String = { e -> channelId.ifBlank { e.channelId } }
    val shown = (pane.found ?: entries).map { e -> wallDesk.wallReactions[e.postId]?.let { e.copy(reactions = it) } ?: e }
    LaunchedEffect(pane.found, entries) {
        people.want((pane.found ?: entries).flatMap { listOf(it.wallOwner, it.authorId, it.carriedBy) }.filter { it.isNotBlank() }.distinct())
    }
    LaunchedEffect(pane.query, entries) {
        val q = pane.query.orEmpty()
        if (FeedSearch.words(q).isEmpty()) {
            pane.found = null
            return@LaunchedEffect
        }
        delay(SEARCH_PAUSE_MS)
        val hits = wallDesk.feedShelf.search(shelfKey, q) { e -> listOf(e.wallOwner, e.authorId).filter { it.isNotBlank() }.map(nameOf) }
        Journal.note(LogCode.NAV, "поиск по ленте", "лента" to place.name, "найдено" to hits.size)
        pane.found = hits
    }
    BackCloses(pane.open, pane::back)
    InnerPopup(PopupCode.SEARCH, pane.query != null)
    // Записи среди показанных нет — подгружаем старое, пока не дойдём; не дождались — её уже убрали.
    val gone = w.book.pointerUnavailable
    LaunchedEffect(pane.jump, entries) {
        val to = pane.jump ?: return@LaunchedEffect
        if (entries.any { it.postId == to }) return@LaunchedEffect
        if (entries.isNotEmpty() && entries.minOf { it.postId } > to) onOlder()
        delay(JUMP_WAIT_MS)
        Journal.note(LogCode.NAV, "запись ленты не нашлась", "лента" to place.name)
        pane.jumpTo(null)
        pane.said = gone
    }
    val acts = rememberWallActs(pane, wallDesk, sociumDesk, page, channelOf)
    Column(Modifier.fillMaxSize()) {
        pane.query?.let { q ->
            WallSearchField(
                q, if (place == WallPlace.Friends) w.wall.friendsSearchHint else w.wall.wallSearchHint,
                onQuery = pane::type, onClose = { pane.searching(false) },
            )
        }
        // Найденное — другой список: место прокрутки ленты он не занимает.
        key(pane.found != null) {
            WallScreen(
                entries = shown,
                loaded = loaded || pane.found != null,
                modifier = Modifier.weight(1f),
                mine = place == WallPlace.Mine,
                friends = place == WallPlace.Friends,
                nameOf = nameOf,
                trouble = pane.said ?: trouble,
                onCloseTrouble = { if (pane.said != null) pane.said = null else onCloseTrouble() },
                pinnedPostId = pinnedPostId,
                emptyTitle = w.wall.searchNothing.takeIf { pane.found != null },
                emptyAbout = w.wall.searchNothingAbout.takeIf { pane.found != null },
                onRemove = if (page != null) ({ e -> acts.remove(listOf(e)) }) else null,
                onMenu = { e -> if (place == WallPlace.Mine || !e.isEvent) pane.menu = e },
                onEmotions = { e -> pane.rate = e },
                onComments = if (commentsOn) ({ e ->
                    val ch = channelOf(e)
                    if (ch.isNotBlank() && (!e.commentsClosed || e.comments > 0)) where = Where.Comments(ch, e.postId)
                }) else null,
                onOpenOriginal = acts.openOriginal,
                onOpenGroup = acts.openGroup,
                onGroupPage = { e -> where = Where.Showcase("group", e.eventGroupId, e.eventGroupTitle) },
                onAsk = { e ->
                    sociumDesk.joinAsk = JoinAsk(e.eventGroupId, e.eventGroupTitle, open = e.eventGroupKind != "private", onSent = { bad -> pane.said = bad })
                },
                asked = sociumDesk.socialState.asked,
                onOwner = { uid -> where = Where.Person(uid) },
                onOlder = onOlder.takeIf { pane.found == null },
                olderLoading = older && pane.found == null,
                onPinned = pane::jumpTo,
                jumpTo = pane.jump,
                onJumped = { pane.jumpTo(null) },
                selection = shown.filter { it.postId in pane.chosen }.takeIf { it.isNotEmpty() }?.let { picked ->
                    WallSelection(
                        chosen = pane.chosen,
                        toggle = { e -> pane.chosen = if (e.postId in pane.chosen) pane.chosen - e.postId else pane.chosen + e.postId },
                        canChoose = { e -> place == WallPlace.Mine || !e.isEvent },
                        bar = { WallChosenBar(picked, pane, place, acts) },
                    )
                },
            )
        }
    }
    pane.menu?.let { e -> WallEntryMenu(e, pane, place, acts, page, pinnedPostId, commentsOn) }
    pane.confirm.takeIf { it.isNotEmpty() }?.let { list ->
        WallConfirmDelete(
            count = list.size,
            onCancel = { pane.confirm = emptyList() },
            onDelete = {
                page?.remove(list.map { it.postId })
                pane.confirm = emptyList()
                pane.chosen = emptySet()
                Journal.note(LogCode.NAV, "удалить свою запись Стены", "сколько" to list.size)
            },
        )
    }
    pane.rate?.let { e ->
        val before = wallDesk.wallReactions[e.postId] ?: e.reactions
        io.tima.feature.chat.EmotionSheet(
            reactions = before,
            onPick = { em ->
                wallDesk.wallReactions[e.postId] = before.with(em)
                scope.launch {
                    val after = network.reactions.react("channel", channelOf(e), e.postId, em)
                    wallDesk.wallReactions[e.postId] = after ?: before
                }
            },
            onClose = { pane.rate = null },
        )
    }
}

/** Действия над записями ленты — одни у меню записи и у полосы выбора. */
@Stable
private class WallActs(
    val openOriginal: (PageEntry) -> Unit,
    val openGroup: (PageEntry) -> Unit,
    /** Убрать со своей Стены: есть своя запись — спросить, другой копии нет (Р16); ссылки и события — сразу. */
    val remove: (List<PageEntry>) -> Unit,
    val copy: (List<PageEntry>) -> Unit,
    val share: (PageEntry) -> Unit,
    /** «В указатели»: у сохранённой — оригинал, у написанной — сама запись на Стене её автора ([pointerPlace]). */
    val pick: (List<PageEntry>) -> Unit,
    val save: (List<PageEntry>) -> Unit,
)

@Composable
private fun AppCore.rememberWallActs(
    pane: WallPane,
    wallDesk: WallDesk,
    sociumDesk: SociumDesk,
    page: PageStore?,
    channelOf: (PageEntry) -> String,
): WallActs {
    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
    val shareOut = remember { io.tima.core.contacts.platformInvite() }
    val chat = Tima.words.chat
    val copy: (List<PageEntry>) -> Unit = { list ->
        clipboard.setText(AnnotatedString(list.sortedBy { it.atMs }.mapNotNull { it.text?.takeIf(String::isNotBlank) }.joinToString("\n\n")))
        pane.said = chat.copied
    }
    return WallActs(
        openOriginal = { e ->
            where = if (e.refKind == "channel") Where.ChannelFeed(e.refContainerId, e.sourceTitle, jumpTo = e.refMessageId)
            else Where.Chat(e.refContainerId, e.sourceTitle, jumpTo = e.refMessageId)
        },
        openGroup = { e -> where = Where.Chat(e.eventGroupId, e.eventGroupTitle) },
        remove = { list ->
            if (list.any { it.isOwn }) {
                pane.confirm = list
            } else {
                page?.remove(list.map { it.postId })
                pane.chosen = emptySet()
            }
        },
        copy = copy,
        // Системного «Поделиться» нет (ПК) — текст в буфере, как в канале.
        share = { e -> if (!shareOut.share(e.text.orEmpty())) copy(listOf(e)) },
        pick = { list ->
            scope.launch {
                val results = list.mapNotNull { e ->
                    pointerPlace(e, channelOf(e)) { group -> sociumDesk.socialState.mine.firstOrNull { it.groupId == group }?.communityId }
                }.map { p -> runCatching { environment.picks.add(p.level, p.place, p.number) }.getOrNull() }
                val added = results.count { it == PickResult.Added }
                pane.said = when {
                    added > 1 -> chat.pickedMany(added)
                    added == 1 -> chat.picked
                    PickResult.Full in results -> chat.picksFull
                    else -> chat.pickedAlready
                }
            }
        },
        save = { list -> scope.launch { wallDesk.wallKit.saveEntries(list)?.let { pane.said = it } } },
    )
}

/** Куда ведёт указатель на запись ленты: подборка, место в ней и номер. */
internal data class PointerPlace(val level: String, val place: String, val number: Long)

/**
 * Указатель на запись ленты: у сохранённой — на оригинал в группе или канале, у написанной — на неё саму, на Стене
 * автора ([channelId] — канал Стены). У события указателя нет: это карточка, а не запись.
 */
internal fun pointerPlace(e: PageEntry, channelId: String, communityOf: (String) -> String?): PointerPlace? = when {
    e.isEvent -> null
    e.refKind == "channel" -> (CHANNEL_LEVEL + e.refContainerId).let { PointerPlace(it, it, e.refMessageId) }
    e.refKind.isNotEmpty() ->
        PointerPlace(MessagePicks.levelOf(e.refContainerId, group = true, community = communityOf(e.refContainerId)), e.refContainerId, e.refMessageId)
    channelId.isBlank() || e.authorId.isBlank() -> null
    else -> PointerPlace(WALL_LEVEL + e.authorId, CHANNEL_LEVEL + channelId, e.postId)
}

/** Меню записи: что в нём есть — по ленте и по виду записи (§3.4, §7). */
@Composable
private fun WallEntryMenu(
    e: PageEntry,
    pane: WallPane,
    place: WallPlace,
    acts: WallActs,
    page: PageStore?,
    pinnedPostId: Long,
    commentsOn: Boolean,
) {
    val own = page != null && e.isOwn
    val copied = e.isOwn && remember(e) { wallCopyOf(e) } != null
    val hasText = !e.text.isNullOrBlank()
    // Что редактор не выразит, то он не покажет: правка такой записи стёрла бы лишнее молча — пункта нет.
    val doc: ComposedDoc? = remember(e) {
        if (own) io.tima.core.network.openBodyOfEntry(e.raw)?.let { (nodes, markup) -> ComposedBodiesOverKodium.openDoc(nodes, markup) } else null
    }
    fun then(act: () -> Unit): () -> Unit = { pane.menu = null; act() }
    WallRecordMenu(
        entry = e,
        pinned = pinnedPostId == e.postId,
        onClose = { pane.menu = null },
        onOpenOriginal = then { acts.openOriginal(e) },
        onOpenGroup = then { acts.openGroup(e) },
        onEdit = doc?.let { d -> then { page?.editEntry(e.postId, d) } },
        onPin = if (own) then { page?.pin(if (pinnedPostId == e.postId) null else e.postId) } else null,
        onComments = if (own && commentsOn) then { page?.commentsOnPost(e.postId, closed = !e.commentsClosed) } else null,
        onShare = if (hasText) then { acts.share(e) } else null,
        onCopy = if (hasText) then { acts.copy(listOf(e)) } else null,
        onPick = if (e.isEvent) null else then { acts.pick(listOf(e)) },
        onSave = if (place != WallPlace.Mine && (copied || e.refKind.isNotEmpty())) then { acts.save(listOf(e)) } else null,
        saveWarning = if (copied) Tima.words.wall.saveCopyAbout else null,
        onRemove = if (page != null) then { acts.remove(listOf(e)) } else null,
        onChoose = if (e.isEvent) null else then { pane.chosen = setOf(e.postId) },
    )
}

/** Полоса под лентой, пока идёт выбор: те же действия, что в меню, — над всеми выбранными. */
@Composable
private fun WallChosenBar(picked: List<PageEntry>, pane: WallPane, place: WallPlace, acts: WallActs) {
    val records = picked.filter { !it.isEvent }
    fun then(act: () -> Unit): () -> Unit = { act(); pane.chosen = emptySet() }
    SelectionBar(
        count = picked.size,
        onPick = if (records.isNotEmpty()) then { acts.pick(records) } else null,
        onCopy = if (picked.any { !it.text.isNullOrBlank() }) then { acts.copy(picked) } else null,
        onForward = null,
        onToWall = if (records.isNotEmpty() && place != WallPlace.Mine) then { acts.save(records) } else null,
        // Выбор снимается, когда убрали: «Отмена» в вопросе оставляет его как был.
        onDelete = if (place == WallPlace.Mine) ({ acts.remove(picked) }) else null,
        deleteLabel = Tima.words.wall.removeFromWall,
        onClose = { pane.chosen = emptySet() },
    )
}

/** Сколько ждать записи, к которой переходим: дольше — её на Стене уже нет. */
private const val JUMP_WAIT_MS = 10_000L
