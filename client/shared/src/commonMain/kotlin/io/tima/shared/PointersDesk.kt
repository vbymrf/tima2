package io.tima.shared

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import io.tima.core.diag.Journal
import io.tima.core.diag.LogCode
import io.tima.core.ui.Tima
import io.tima.core.ui.words
import io.tima.domain.chat.ChatLine
import io.tima.domain.chat.GroupKind
import io.tima.domain.chat.common
import io.tima.domain.chat.line
import io.tima.feature.chat.BookView
import io.tima.feature.chat.BookViewSheet
import io.tima.feature.chat.COMMON_SECTION
import io.tima.feature.chat.PERSON_FIRST_LINE
import io.tima.feature.chat.SectionsScreen
import io.tima.feature.chat.asLine
import io.tima.feature.chat.orderedSections
import io.tima.feature.shell.Window
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * **Указатели** — держатель темы (ПЛАН-(РК) РК2): подборка устройства, свои разделы и свой «Вид»,
 * найденные сообщения и последний переход по указателю.
 */
@Stable
internal class PointersDesk(val core: AppCore) : CoreNames by core {
    // ── Указатели (ПЛАН-(УК)): подборка устройства, свои разделы и свой «Вид» под префиксом `pointers` ──
    private val pointerListWarm = Warm(environment.picks.pointers(), emptyList())
    val pointerList get() = pointerListWarm.value
    private val pointerShelfRowsWarm = Warm(environment.pointerSections.sections(), emptyList())
    val pointerShelfRows get() = pointerShelfRowsWarm.value
    val pointerShelves get() = pointerShelfRows.filterNot { it.common }
    val pointerCommon get() = pointerShelfRows.firstOrNull { it.common }
    var pointerView by mutableStateOf(BookView())
    var pointerViewSheet by mutableStateOf(false)
    var pointerSectionsScreen by mutableStateOf(false)
    var pointerSection by mutableStateOf("")
    var pointerOpened by mutableStateOf<String?>(null)
    // Найденные сообщения указателей: ключ — «переписка/номер».
    val pointerFound = androidx.compose.runtime.mutableStateMapOf<String, io.tima.domain.chat.FoundMessage>()
    // Последний переход по указателю — «назад» вкладки повторяет его (заказчик 2026-10-21); помнится один.
    var pointerLast by mutableStateOf<io.tima.domain.chat.Pointer?>(null)

    /** Держать подписки на подборку и разделы — зовётся при создании держателя. */
    @Composable
    fun hold() {
        pointerListWarm.hold()
        pointerShelfRowsWarm.hold()
    }
}

/** Держатель указателей — один на `App`. */
@Composable
internal fun rememberPointersDesk(core: AppCore): PointersDesk {
    val desk = remember(core) { PointersDesk(core) }
    desk.hold()
    return desk
}

/** «Вид» указателей читается из настроек устройства. */
@Composable
internal fun PointersDesk.Effects() {
    LaunchedEffect(environment) {
        environment.settings.all().collect { pointerView = BookView.from(it, BookView.POINTERS) }
    }
}

/**
 * Подокно «Вид» указателей с их журналом.
 *
 * Сущности указателей, строка сообщения и переход по указателю пока приходят параметрами: они считаются в
 * `App` из книги, Социума и переходов (ПЛАН-(РК), правило 6).
 *
 * @return `true` — окно на экране, и корень дальше не рисуется.
 */
@Composable
internal fun PointersDesk.ViewOverlay(looks: PointerLooks, place: String): Boolean {
    val pointerEntities = looks.pointerEntities
    val pointerLineOf = looks.pointerLineOf
    val lookUpPointers = looks.lookUpPointers
    val openPointer = looks.openPointer
    val pointerAuthorOf = looks.pointerAuthorOf
    if (pointerViewSheet) {
        BookViewSheet(
            view = pointerView,
            onChange = { changed ->
                pointerView = changed
                scope.launch { changed.save(environment.settings, BookView.POINTERS) }
            },
            onClose = { pointerViewSheet = false },
            onSections = {
                pointerViewSheet = false
                pointerSectionsScreen = true
            },
            forPeople = false,
            pointersLedger = { mod ->
                LaunchedEffect(pointerList) { lookUpPointers(pointerList) }
                io.tima.feature.chat.PointersLedgerPage(
                    entities = pointerEntities,
                    sections = pointerShelves,
                    common = pointerCommon,
                    lineOf = pointerLineOf,
                    onMove = { list, to -> scope.launch { environment.picks.moveTo(list, to) } },
                    onRemove = { list -> scope.launch { environment.picks.remove(list) } },
                    onJump = openPointer,
                    modifier = mod,
                    authorOf = pointerAuthorOf,
                )
            },
        )
        ScreenMarks(place, PopupCode.POINTER_VIEW)
        return true
    }
    return false
}

/**
 * Управление разделами указателей.
 *
 * @return `true` — окно на экране, и корень дальше не рисуется.
 */
@Composable
internal fun PointersDesk.SectionsOverlay(commonName: String, place: String): Boolean {
    // Разделы указателей — тот же экран, третий набор (ПЛАН-(УК) УК2).
    if (pointerSectionsScreen) {
        val shelves = environment.pointerSections
        SectionsScreen(
            sections = pointerShelves,
            countOf = { key -> pointerList.count { it.sectionId.ifEmpty { COMMON_SECTION } == key } },
            onAdd = { name, icon -> scope.launch { shelves.add(name.trim(), icon) } },
            onRename = { id, name, icon -> scope.launch { shelves.rename(id, name.trim(), icon) } },
            onMove = { id, up ->
                val list = orderedSections(pointerShelves, pointerCommon, commonName)
                val at = list.indexOfFirst { it.id == id }
                val to = if (up) at - 1 else at + 1
                if (at >= 0 && to in list.indices) {
                    val moved = list.toMutableList().apply { add(to, removeAt(at)) }
                    scope.launch {
                        if (pointerCommon == null && moved.last().id != COMMON_SECTION) shelves.setCommon(commonName, 0)
                        moved.forEachIndexed { place, section -> shelves.place(section.id, place) }
                    }
                }
            },
            onRemove = { id ->
                scope.launch { shelves.remove(id) }
                if (pointerSection == id) pointerSection = ""
            },
            onBack = { pointerSectionsScreen = false },
            forPeople = false,
            forPointers = true,
            common = pointerCommon,
            onRenameCommon = { name, icon -> scope.launch { shelves.setCommon(name.trim(), icon) } },
        )
        ScreenMarks(place, PopupCode.POINTER_SECTIONS)
        return true
    }
    return false
}

/** Указатель на запись канала: и уровень, и место — «channel:номер» (`FeedRoutes`). */
internal const val CHANNEL_LEVEL = "channel:"

/** Указатель на запись Стены: уровень — «wall:человек», место — канал его Стены (ПЛАН-(ОЛ) §3.4). */
internal const val WALL_LEVEL = "wall:"

/** То, что окна показывают про указатели: сущности, строка сообщения, поиск сообщений и переход по указателю. */
internal class PointerLooks(
    val pointerEntities: List<io.tima.feature.chat.PointerEntity>,
    val pointerLineOf: (io.tima.domain.chat.Pointer) -> ChatLine,
    val lookUpPointers: (List<io.tima.domain.chat.Pointer>) -> Unit,
    val openPointer: (io.tima.domain.chat.Pointer) -> Unit,
    val pointerAuthorOf: (ChatLine) -> String?,
)

/**
 * Сущности указателей (ПЛАН-(УК) УК3) — сообщество, группа, личная переписка: имя и что это, — и действия над
 * указателем. Считается в композиции: названия видов берутся из словаря, а имена — из книги и Социума.
 */
@Composable
internal fun PointersDesk.rememberPointerLooks(
    bookDesk: BookDesk,
    catalogDesk: CatalogDesk,
    chatsDesk: ChatsDesk,
    navDesk: NavDesk,
    sociumDesk: SociumDesk,
    wallDesk: WallDesk,
): PointerLooks {
    // Сущности указателей (ПЛАН-(УК) УК3): сообщество, группа, личная переписка — имя и что это.
    val pointerWords = Tima.words.book
    val channelWord = Tima.words.socium.channel
    val wallWord = Tima.words.tabs.wall
    val yourWall = Tima.words.wall.yourWall
    val nameless = Tima.words.chat.nameless
    val wallOwners = pointerList.map { it.level }.filter { it.startsWith(WALL_LEVEL) }.map { it.removePrefix(WALL_LEVEL) }.distinct()
    LaunchedEffect(wallOwners) { if (wallOwners.isNotEmpty()) people.want(wallOwners) }
    val wallTitle: (String) -> String = { id ->
        if (id == session.userId) yourWall else bookDesk.feedNameOf(id)?.takeIf { it.isNotBlank() } ?: nameless
    }
    val pointerEntities: List<io.tima.feature.chat.PointerEntity> = pointerList.groupBy { it.level }.map { (level, list) ->
        val id = level.substringAfter(':')
        when {
            level.startsWith("community:") -> io.tima.feature.chat.PointerEntity(
                level,
                sociumDesk.socialState.communities.firstOrNull { it.communityId == id }?.title ?: pointerWords.pointerKindCommunity,
                pointerWords.pointerKindCommunity,
                null,
                list,
            )
            level.startsWith(CHANNEL_LEVEL) -> io.tima.feature.chat.PointerEntity(
                level,
                sociumDesk.socialState.channels.firstOrNull { it.channelId == id }?.title ?: channelWord,
                channelWord,
                null,
                list,
            )
            level.startsWith(WALL_LEVEL) -> io.tima.feature.chat.PointerEntity(level, wallTitle(id), wallWord, null, list)
            level.startsWith("group:") -> {
                val g = sociumDesk.socialState.mine.firstOrNull { it.groupId == id }
                io.tima.feature.chat.PointerEntity(
                    level,
                    g?.title ?: chatsDesk.listState.chats.firstOrNull { it.chatId == id }?.title ?: nameless,
                    if (g?.kind == io.tima.domain.chat.GroupKind.Public) pointerWords.pointerKindGroupOpen else pointerWords.pointerKindGroupClosed,
                    null,
                    list,
                )
            }
            else -> {
                val chat = chatsDesk.listState.chats.firstOrNull { it.chatId == id }
                io.tima.feature.chat.PointerEntity(
                    level,
                    chat?.let { bookDesk.personOfChat(it)?.line(bookDesk.bookStateForChats.view.look(), PERSON_FIRST_LINE) ?: it.title } ?: nameless,
                    pointerWords.pointerKindChat,
                    chat?.let(bookDesk.faceOfChat),
                    list,
                )
            }
        }
    }.sortedByDescending { e -> e.pointers.maxOf { it.atMs } }
    // Подпись над сообщением указателя: автор; у сообщества — ещё и группа (ПЛАН-(УК) УК3).
    // У записи Стены — то же имя, что в лентах и в заголовке, а не «Вид» сообществ.
    val wallPlaces = pointerList.filter { it.level.startsWith(WALL_LEVEL) }.associate { it.chatId to it.level.removePrefix(WALL_LEVEL) }
    val pointerAuthorOf: (ChatLine) -> String? = { line ->
        val who = wallPlaces[line.chatId]?.let(wallTitle) ?: line.senderId?.let { peopleCards[it] }?.line(catalogDesk.communityView.look(), PERSON_FIRST_LINE)
        val group = sociumDesk.socialState.mine.firstOrNull { it.groupId == line.chatId }?.takeIf { it.communityId != null }?.title
        listOfNotNull(if (line.outgoing) null else who, group).joinToString(" · ").ifBlank { null }
    }
    val pointerLoading = pointerWords.pointerLoading
    val pointerUnavailable = pointerWords.pointerUnavailable
    val pointerLineOf: (io.tima.domain.chat.Pointer) -> ChatLine = { p ->
        p.asLine(pointerFound["${p.chatId}/${p.serverId}"], pointerLoading, pointerUnavailable)
    }
    // Найти сообщения указателей: база устройства, сохранённая копия, сервер (ПЛАН-(УК) УК1).
    val lookUpPointers: (List<io.tima.domain.chat.Pointer>) -> Unit = { wanted ->
        for (p in wanted) {
            val key = "${p.chatId}/${p.serverId}"
            val known = pointerFound[key]
            if (known != null && known !is io.tima.domain.chat.FoundMessage.Offline) continue
            scope.launch {
                val kind = when {
                    p.level.startsWith(io.tima.domain.chat.MessagePicks.PERSONAL) -> "personal"
                    p.chatId.startsWith(CHANNEL_LEVEL) -> "channel"
                    else -> "group"
                }
                // Запись Стены лежит в лентах устройства: подписчику и без связи сервер её по номеру не отдаст.
                val owner = p.level.takeIf { it.startsWith(WALL_LEVEL) }?.removePrefix(WALL_LEVEL)
                val found = owner?.let { runCatching { wallDesk.feedShelf.found(it, p.chatId, p.serverId) }.getOrNull() }
                    ?: runCatching { assembled.receiver.pointerFinder.find(kind, p.chatId.removePrefix(CHANNEL_LEVEL), p.serverId) }
                        .getOrDefault(io.tima.domain.chat.FoundMessage.Offline)
                pointerFound[key] = found
            }
        }
    }
    // Переход по указателю: в буфер сущности — «из Указателей» и «куда» (ПЛАН-(БП)), переписку — открыть.
    val openPointer: (io.tima.domain.chat.Pointer) -> Unit = { p ->
        pointerLast = p
        navDesk.jumpBuffers.let { buffers ->
            buffers.of(p.level).jumped(
                io.tima.domain.chat.JumpPoint("", 0, io.tima.domain.chat.JumpKind.POINTERS),
                io.tima.domain.chat.JumpPoint(p.chatId, p.serverId, io.tima.domain.chat.JumpKind.TO),
            )
            buffers.save(p.level)
        }
        Journal.note(LogCode.JUMP, "из указателей", "буфер" to p.level.substringBefore(':'))
        pointerViewSheet = false
        val channel = p.chatId.takeIf { it.startsWith(CHANNEL_LEVEL) }?.removePrefix(CHANNEL_LEVEL)
        val owner = p.level.takeIf { it.startsWith(WALL_LEVEL) }?.removePrefix(WALL_LEVEL)
        if (owner == session.userId) {
            navDesk.windowTabs.state(Window.Page, io.tima.feature.shell.WindowTab.Wall).value = io.tima.feature.shell.WindowTab.Wall
            wallDesk.minePane.jumpTo(p.serverId)
            navDesk.goToWindow(Window.Page, Via.Pointer)
        } else navigator.open(
            if (owner != null) Where.PersonWall(owner, wallTitle(owner), jumpTo = p.serverId) else
            if (channel == null) Where.Chat(p.chatId, null, jumpTo = p.serverId)
            else Where.ChannelFeed(channel, sociumDesk.socialState.channels.firstOrNull { it.channelId == channel }?.title.orEmpty(), jumpTo = p.serverId),
            Via.Pointer,
        )
    }
    return PointerLooks(pointerEntities, pointerLineOf, lookUpPointers, openPointer, pointerAuthorOf)
}
