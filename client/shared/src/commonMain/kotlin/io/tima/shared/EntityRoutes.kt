package io.tima.shared

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import io.tima.core.diag.Journal
import io.tima.core.diag.LogCode
import io.tima.core.notify.wire
import io.tima.core.ui.Tima
import io.tima.core.ui.words
import io.tima.domain.chat.ChatPerson
import io.tima.domain.chat.CommunityKinds
import io.tima.domain.chat.PersonLook
import io.tima.domain.chat.line
import io.tima.feature.chat.ChatMenuSheet
import io.tima.feature.chat.InviteScreen
import io.tima.feature.chat.PERSON_FIRST_LINE
import io.tima.feature.group.AccessScreen
import io.tima.feature.group.AccessStore
import io.tima.feature.group.CommunityScreen
import io.tima.feature.group.CommunityStore
import io.tima.feature.group.InviteCandidate
import io.tima.feature.shell.item
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/*
 * Страница сущности: сообщество, содержимое, поиск, состав, подписчики, доступ, приглашение.
 *
 * Маршруты подокон (ПЛАН-(РК) §3, §5): получатель — ядро, параметры — держатели тем, которые нужны подокну.
 */

/** Подокно `Where.Invite` — перенесено из `App` дословно (ПЛАН-(РК) РК7). */
@Composable
internal fun AppCore.InviteRoute(current: Where.Invite) {
    val store = remember(current) { io.tima.feature.group.InviteStore(network.invites, scope, current.inviteId) }
    val inviteState by store.state.collectAsState()
    LaunchedEffect(current) { store.refresh() }
    io.tima.feature.group.InviteScreen(
        state = inviteState,
        onAccept = { Journal.note(LogCode.NAV, "приглашение", "итог" to "accept"); store.answer(true) },
        onDecline = { Journal.note(LogCode.NAV, "приглашение", "итог" to "decline"); store.answer(false) },
        onTell = store::tell,
        onOpen = { inv ->
            where = when (inv.kind) {
                io.tima.domain.chat.EntityKind.Community -> Where.Community(inv.entityId)
                io.tima.domain.chat.EntityKind.Group -> Where.Chat(inv.entityId, inv.title)
                else -> Where.Showcase(inv.kind.wire, inv.entityId, inv.title)
            }
        },
        onBack = { where = Where.Nothing },
    )
}

/** Подокно `Where.LinkMissing` — перенесено из `App` дословно (ПЛАН-(РК) РК7). */
@Composable
internal fun AppCore.LinkMissingRoute(current: Where.LinkMissing) {
    io.tima.feature.group.LinkMissingScreen(current.link, current.offline, onBack = { where = Where.Nothing })
}

/** Подокно `Where.Community` — перенесено из `App` дословно (ПЛАН-(РК) РК7). */
@Composable
internal fun AppCore.CommunityRoute(
    current: Where.Community,
    catalogDesk: CatalogDesk,
    sociumDesk: SociumDesk,
    voiceDesk: VoiceDesk,
) {
    val store = remember(current) {
        CommunityStore(network.communities, scope, current.communityId)
    }
    val communityState by store.state.collectAsState()
    LaunchedEffect(current) { store.refresh() }
    // «⋮» сообщества (ПЛАН-(ВС) 15): раздел каталога и уведомления, как у канала.
    var communityMenu by remember(current) { mutableStateOf(false) }
    val openCommunityItem: (io.tima.domain.chat.CommunityItem) -> Unit = { item ->
        if (item.kind == CommunityKinds.GROUP) {
            // Не вступившему — «Описание», а не пустая переписка (ПЛАН-(ЗО) ЗО4).
            where = if (sociumDesk.socialState.mine.any { it.groupId == item.id }) {
                Where.Chat(item.id, item.title)
            } else {
                Where.Showcase("group", item.id, item.title)
            }
        } else if (item.kind == CommunityKinds.CHANNEL) {
            // Канал внутри сообщества — его лента, как из каталога (ПЛАН-(ВС) 13).
            where = Where.ChannelFeed(item.id, item.title)
        }
    }
    Box(Modifier.fillMaxSize()) {
    // Закрепление «Звуковые чаты» (2026-12-10): чаты сообщества — при входе, при входе и выходе из чата и
    // раз в 10 с; прежний список грузился раз при открытии, и вышедший оставался «внутри» (беда 2026-12-10).
    var folderRooms by remember(current) { mutableStateOf<List<io.tima.core.network.VoiceChatInfo>?>(null) }
    if (voiceDesk.voice != null) {
        LaunchedEffect(current, voiceDesk.voiceState?.inside, voiceDesk.voiceState?.chat?.roomId) {
            while (true) {
                network.voiceChats.list(current.communityId)?.let { folderRooms = it }
                kotlinx.coroutines.delay(10_000)
            }
        }
    }
    val myRoomHere = voiceDesk.voiceState?.takeIf { it.inside }?.chat?.takeIf { it.communityId == current.communityId }
    val pin = folderRooms?.takeIf { it.isNotEmpty() }?.let { list ->
        val mine = myRoomHere?.let { m -> list.firstOrNull { it.roomId == m.roomId } ?: m }
        io.tima.feature.group.VoicePin(
            rooms = list.size,
            talking = list.sumOf { it.present.size },
            mine = mine?.title?.ifBlank { voiceDesk.voiceState?.title.orEmpty() },
            mineNow = mine?.present?.size ?: 0,
            mineMax = mine?.maxParticipants ?: 0,
        )
    }
    CommunityScreen(
        onMenu = { communityMenu = true },
        state = communityState,
        onBack = { where = Where.Nothing },
        // Строка — та же, что в «Каталоге» (2026-12-10: «отображение как в общей ленте Социум Каталог»).
        itemRow = { item ->
            val type = sociumDesk.typeOf(item.kind, item.id).let { t0 ->
                if (item.personal && !sociumDesk.insideOf(item.kind, item.id)) t0.copy(reach = io.tima.domain.chat.EntityReach.Personal) else t0
            }
            val look = sociumDesk.sociumLook(item.kind, item.id)
            io.tima.feature.group.EntityRow(
                title = item.title,
                type = type,
                role = sociumDesk.roleOf(item.kind, item.id),
                look = look,
                onClick = { openCommunityItem(item) },
                avatar = {
                    io.tima.core.ui.Avatar(
                        letters = item.title.take(2).uppercase(),
                        picture = look.picture,
                        size = io.tima.core.ui.LocalListLook.current.avatar,
                    )
                },
            )
        },
        // Элемент состава открывается тем же экраном, что и обычно: сообщество ничем не владеет.
        onOpenItem = { item -> openCommunityItem(item) },
        onAbout = { where = Where.Showcase("community", current.communityId, communityState.title) },
        avatarPicture = sociumDesk.entityAvatars["community:${current.communityId}"]?.let { "tima-media://$it" },
        voicePin = pin,
        onVoicePin = { where = Where.VoiceRooms(current.communityId, communityState.title) },
    )
    if (communityMenu) {
        val key = "community:${current.communityId}"
        io.tima.feature.chat.ChatMenuSheet(
            sections = catalogDesk.communityShelves,
            currentSection = sociumDesk.entitySections[key].orEmpty(),
            onMoveTo = { sectionId -> sociumDesk.moveEntityTo(key, sectionId) },
            onClose = { communityMenu = false },
            group = true,
            notifyOff = assembled.liveStates?.let { key in sociumDesk.mutedAll },
            onNotifyOff = assembled.liveStates?.let { l -> { off: Boolean -> l.mute("community", current.communityId, off) } },
            title = Tima.words.socium.communitySettings,
        )
    }
    }
}

/** Подокно `Where.Subscribers` — перенесено из `App` дословно (ПЛАН-(РК) РК7). */
@Composable
internal fun AppCore.SubscribersRoute(current: Where.Subscribers, sociumDesk: SociumDesk) {
    // Подписчики канала и сообщества (ПЛАН-(ВС) 16, СЦ19, СЦ21, СЦ23): команде — роли, «Исключить»,
    // «Забанить», забаненные; участнику — только имена, если включено «Показывать участников».
    val kind = io.tima.domain.chat.EntityKind.fromWire(current.kind) ?: io.tima.domain.chat.EntityKind.Channel
    var got by remember(current) { mutableStateOf<io.tima.core.network.ChannelSubscribers?>(null) }
    var loaded by remember(current) { mutableStateOf(false) }
    var tick by remember(current) { mutableStateOf(0) }
    LaunchedEffect(current, tick) {
        got = network.invites.entitySubscribers(kind, current.channelId)
        loaded = true
        got?.let { people.want(it.subscribers + it.banned) }
    }
    val me = session.userId
    val socialWords = Tima.words.social
    val list = got
    val youWord = Tima.words.socium.you
    val nameOf: (String) -> String = { uid ->
        if (uid == me) youWord else peopleCards[uid]?.line(PersonLook.DEFAULT, PERSON_FIRST_LINE)?.takeIf { it.isNotBlank() } ?: uid.take(8)
    }
    // Ранг для правила «ниже меня»: владелец 3, админ 2, модератор 1, подписчик 0 (то же на сервере).
    fun rankIn(s: io.tima.core.network.ChannelSubscribers, uid: String): Int = when {
        uid == s.ownerId -> 3
        uid in s.admins -> 2
        uid in s.moderators -> 1
        else -> 0
    }
    val act: (String, suspend () -> Boolean) -> Unit = { what, call ->
        scope.launch {
            val ok = call()
            Journal.note(LogCode.NAV, "подписчики: $what", "вид" to current.kind, "вышло" to ok)
            tick++
        }
    }
    io.tima.feature.group.SubscribersScreen(
        title = current.title,
        tabs = { sociumDesk.pageTabBar(current.kind, current.channelId, current.title, io.tima.feature.group.PageTab.Members) },
        people = if (!loaded) emptyList() else list?.let { s ->
            val myRank = rankIn(s, me)
            s.subscribers.map { uid ->
                io.tima.feature.group.SubscriberLine(
                    userId = uid,
                    name = nameOf(uid),
                    role = if (!s.team) "" else when (rankIn(s, uid)) {
                        3 -> socialWords.owner
                        2 -> Tima.words.socium.roleAdminShort
                        1 -> socialWords.moderator
                        else -> ""
                    },
                    excludable = s.team && uid != me && rankIn(s, uid) < myRank,
                )
            }.sortedBy { if (it.role.isEmpty()) 1 else 0 }
        },
        onExclude = { uid -> act("исключить") { network.invites.removeSubscriber(kind, current.channelId, uid) } },
        onBan = { uid -> act("забанить") { network.invites.banSubscriber(kind, current.channelId, uid, true) } },
        banned = list?.takeIf { it.team }?.banned.orEmpty().map { uid ->
            io.tima.feature.group.SubscriberLine(uid, nameOf(uid), "", excludable = false)
        },
        onUnban = { uid -> act("снять бан") { network.invites.banSubscriber(kind, current.channelId, uid, false) } },
        caption = Tima.words.socium.tabSubscribers,
        onBack = { where = Where.Nothing },
        // Нажатие на подписчика — его страница, как из переписки (2026-11-23).
        onPerson = { uid -> where = Where.Person(uid) },
        me = me,
    )
}

/** Подокно `Where.EntityContent` — перенесено из `App` дословно (ПЛАН-(РК) РК7). */
@Composable
internal fun AppCore.EntityContentRoute(current: Where.EntityContent, sociumDesk: SociumDesk) {
    // «Содержимое» (СЦ20): указатель на устройстве; первое открытие разбирает сохранённое (группа —
    // переписку, канал — сохранённую ленту) под «Собирается…», дальше — только новее разобранного.
    val key = "${current.kind}:${current.id}"
    val cache = environment.socialCache
    var items by remember(current) { mutableStateOf<List<io.tima.domain.chat.ContentItem>?>(null) }
    var collecting by remember(current) { mutableStateOf(false) }
    var section by remember(current) { mutableStateOf(io.tima.domain.chat.ContentSection.Photo) }
    LaunchedEffect(current) {
        val upTo = cache.scannedUpTo(key)
        items = cache.items(key)
        collecting = upTo < 0
        val started = msNow()
        val fresh = mutableListOf<io.tima.domain.chat.ContentItem>()
        var top = upTo.coerceAtLeast(0)
        if (current.kind == "group") {
            val lines = environment.chatLines(current.id, if (upTo < 0) 100_000 else 2_000)
            for (l in lines) {
                if (l.serverId <= upTo.coerceAtLeast(0) || l.serverId <= 0) continue
                fresh += io.tima.domain.chat.ContentIndex.of(l.serverId, l.atMs, l.rich, l.text, l.senderId.orEmpty())
                top = maxOf(top, l.serverId)
            }
        } else {
            for ((id, at, raw) in cache.postsAfter(current.id, upTo.coerceAtLeast(0))) {
                val p = io.tima.core.network.channelPostOf(raw) ?: continue
                fresh += io.tima.domain.chat.ContentIndex.of(id, at, channelRich(p), p.text, p.authorId)
                top = maxOf(top, id)
            }
        }
        cache.put(key, fresh, top)
        items = cache.items(key)
        collecting = false
        Journal.note(LogCode.NAV, "содержимое", "вид" to current.kind, "первый раз" to (upTo < 0), "новых" to fresh.size, "мс" to (msNow() - started))
    }
    val uri = androidx.compose.ui.platform.LocalUriHandler.current
    val showIt: (io.tima.domain.chat.ContentItem) -> Unit = { it ->
        // Группа — переписка, канал — лента на месте записи (2026-11-23; прежде — комментарии без самой записи).
        where = if (current.kind == "group") Where.Chat(current.id, current.title, jumpTo = it.messageId) else Where.ChannelFeed(current.id, current.title, jumpTo = it.messageId)
    }
    io.tima.feature.group.EntityContentScreen(
        title = current.title,
        tabs = { sociumDesk.pageTabBar(current.kind, current.id, current.title, io.tima.feature.group.PageTab.Content) },
        items = items,
        collecting = collecting,
        section = section,
        onSection = { section = it },
        onOpen = { it ->
            if (it.section == io.tima.domain.chat.ContentSection.Link) runCatching { uri.openUri(it.url) } else showIt(it)
        },
        onShow = showIt,
        time = { ms -> if (ms > 0) sociumTime(ms) else "" },
        onBack = { where = Where.Nothing },
        preview = { it ->
            val rich = remember(it.messageId, it.index) {
                val block = when (it.section) {
                    io.tima.domain.chat.ContentSection.Photo -> io.tima.domain.chat.RichBlock.Image(0)
                    io.tima.domain.chat.ContentSection.Voice -> io.tima.domain.chat.RichBlock.Voice(0)
                    else -> io.tima.domain.chat.RichBlock.File(0)
                }
                io.tima.domain.chat.RichContent(blocks = listOf(block), media = listOf(it.media()))
            }
            io.tima.feature.chat.RichBody(rich)
        },
    )
}

/** Подокно `Where.EntitySearch` — перенесено из `App` дословно (ПЛАН-(РК) РК7). */
@Composable
internal fun AppCore.EntitySearchRoute(current: Where.EntitySearch, sociumDesk: SociumDesk) {
    // «Найти» (2026-11-23): что есть на этом телефоне — переписка группы, сохранённая лента канала — и
    // сообщения уровня 0 страницы. Читается один раз при входе; набор сужает прочитанное, не спрашивая
    // заново. Нажатие — к найденному: в переписке на его месте, у канала — запись с комментариями,
    // уровень 0 — «Описание».
    var found by remember(current) { mutableStateOf<List<io.tima.feature.group.FoundLine>?>(null) }
    val queryKey = "${current.kind}:${current.id}"
    LaunchedEffect(current) {
        val started = msNow()
        val got = mutableListOf<io.tima.feature.group.FoundLine>()
        val inside = sociumDesk.insideOf(current.kind, current.id)
        if (current.kind == "group" && inside) {
            for (l in environment.chatLines(current.id, 100_000)) {
                val text = l.text?.takeIf { it.isNotBlank() } ?: continue
                if (l.serverId > 0) got += io.tima.feature.group.FoundLine(io.tima.feature.group.FoundIn.Chat, l.serverId, l.atMs, text)
            }
        } else if (current.kind == "channel") {
            for ((postId, at, raw) in environment.socialCache.posts(current.id, 100_000)) {
                val post = io.tima.core.network.channelPostOf(raw) ?: continue
                if (post.text.isNotBlank()) got += io.tima.feature.group.FoundLine(io.tima.feature.group.FoundIn.Post, postId, at, post.text)
            }
        }
        val zero = runCatching { assembled.receiver.showcase.page(io.tima.domain.chat.ShowcaseOf(current.kind, current.id)) }.getOrNull()
        val inChat = got.mapTo(HashSet()) { it.number }
        zero?.lines.orEmpty().filterNot { it.onlyContinuation }.forEach { z ->
            val text = z.line.text
            // Уровень 0 группы и канала лежит и в переписке или ленте — один раз (живьём 278: запись канала дважды).
            if (text.isNotBlank() && z.serverId !in inChat) {
                got += io.tima.feature.group.FoundLine(io.tima.feature.group.FoundIn.Zero, z.serverId, z.atMs, text)
            }
        }
        found = got.sortedByDescending { it.atMs }
        Journal.note(LogCode.NAV, "найти: прочитано", "вид" to current.kind, "строк" to got.size, "мс" to (msNow() - started))
    }
    io.tima.feature.group.EntitySearchScreen(
        title = current.title,
        query = sociumDesk.findQueries[queryKey].orEmpty(),
        onQuery = { sociumDesk.findQueries[queryKey] = it },
        found = found,
        time = { ms -> if (ms > 0) sociumTime(ms) else "" },
        onOpen = { f ->
            Journal.note(LogCode.NAV, "найти: открыть", "где" to f.place.name)
            where = when (f.place) {
                io.tima.feature.group.FoundIn.Chat -> Where.Chat(current.id, current.title, jumpTo = f.number)
                // Запись канала — в ленте на её месте (живьём 278: комментарии саму запись не показывают).
                io.tima.feature.group.FoundIn.Post -> Where.ChannelFeed(current.id, current.title, jumpTo = f.number)
                io.tima.feature.group.FoundIn.Zero -> Where.Showcase(current.kind, current.id, current.title)
            }
        },
        onBack = { where = Where.Nothing },
    )
}

/** Подокно `Where.Members` — перенесено из `App` дословно (ПЛАН-(РК) РК7). */
@Composable
internal fun AppCore.MembersRoute(
    current: Where.Members,
    bookDesk: BookDesk,
    catalogDesk: CatalogDesk,
    chatsDesk: ChatsDesk,
    sociumDesk: SociumDesk,
) {
    // Кандидаты из книги — кто в TIMa; «уже в группе» отмечает сам экран.
    LaunchedEffect(bookDesk.bookStateForChats.all) { people.want(bookDesk.bookStateForChats.all.mapNotNull { it.userId }) }
    Members(
        environment = environment,
        network = network,
        session = session,
        groupId = current.groupId,
        scope = scope,
        // «Назад» — закрыть звено (беда 2026-11-18, отчёт Q248): «Состав» открывают и из события
        // «заявка новой личности», чата под ним тогда нет — «открыть чат» клал его сверху, а «назад»
        // чата возвращал сюда же, по кругу.
        onBack = { where = Where.Nothing },
        onAccess = { where = Where.Access(current.groupId, current.name) },
        groupKind = chatsDesk.listState.chats.firstOrNull { it.chatId == current.groupId }?.groupKind,
        people = people,
        look = catalogDesk.communityView.look(),
        contacts = bookDesk.bookStateForChats.all.filter { it.inTima }.map { entry ->
            InviteCandidate(entry.userId!!, (peopleCards[entry.userId!!] ?: ChatPerson()).withBookName(entry.name, entry.phone))
        },
        tabs = { sociumDesk.pageTabBar("group", current.groupId, current.name.orEmpty(), io.tima.feature.group.PageTab.Members) },
        // Нажатие на участника — его страница, как из переписки (2026-11-23).
        onPerson = { uid -> where = Where.Person(uid) },
        // Участник без роли — только список имён (СЦ19).
        namesOnly = sociumDesk.roleOf("group", current.groupId).let {
            it != io.tima.domain.chat.GroupRole.Owner && it != io.tima.domain.chat.GroupRole.Admin && it != io.tima.domain.chat.GroupRole.Moderator
        },
        // Секретная (СЦ2): приглашение на сервере и черновик-карточка в личной переписке с приглашённым —
        // отправляет её сам пригласивший; заблокировал его получатель — не дойдёт, как любое его сообщение.
        onInviteCard = if (sociumDesk.socialState.mine.firstOrNull { it.groupId == current.groupId }?.secret == true) {
            { uid ->
                scope.launch {
                    val step = network.invites.invite(io.tima.domain.chat.EntityKind.Group, current.groupId, uid)
                    Journal.note(LogCode.NAV, "приглашение", "итог" to (step::class.simpleName ?: "?"))
                    if (step is io.tima.domain.chat.InviteStep.Sent) {
                        val card = peopleCards[uid]
                        val chatId = bookDesk.openPersonalChat(uid, card?.name, card?.phone, "invite")
                        val title = current.name ?: step.invite.title
                        runCatching {
                            environment.drafts.save(chatId, sociumDesk.wordsNowSocium.inviteCard(title) + "\n" +
                                io.tima.domain.chat.EntityInvites.inviteLink(step.invite.inviteId))
                        }
                        where = Where.Chat(chatId, card?.name)
                    }
                }
            }
        } else {
            null
        },
    )
}

/** Подокно `Where.Access` — перенесено из `App` дословно (ПЛАН-(РК) РК7). */
@Composable
internal fun AppCore.AccessRoute(current: Where.Access) {
    // Store живёт столько, сколько открыто подокно, и ключ ему — группа:
    // доступ у каждой группы свой, и остатки чужого состояния тут опасны.
    val store = remember(current.groupId) {
        AccessStore(
            port = network.access,
            groupId = current.groupId,
            scope = scope,
            epochAfter = ::epochAfter,
        )
    }
    val state by store.state.collectAsState()
    LaunchedEffect(current.groupId) { store.refresh() }
    AccessScreen(
        state = state,
        onAsk = store::ask,
        onDecide = store::decide,
        onCloseTrouble = store::troubleDismissed,
        // «Назад» — закрыть звено (беда 2026-11-18), а не открыть «Состав» по имени.
        onBack = { where = Where.Nothing },
    )
}
