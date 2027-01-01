package io.tima.shared

import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import io.tima.core.contacts.platformInvite
import io.tima.core.diag.Journal
import io.tima.core.diag.LogCode
import io.tima.core.ui.Button
import io.tima.core.ui.ButtonKind
import io.tima.core.ui.Tima
import io.tima.core.ui.TimaSpacing
import io.tima.core.ui.words
import io.tima.domain.chat.ChatLine
import io.tima.domain.chat.MessageDisplay
import io.tima.domain.chat.line
import io.tima.feature.chat.ChatMenuSheet
import io.tima.feature.shell.Window
import io.tima.feature.shell.notice
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/*
 * Лента канала и окно «Описание».
 *
 * Маршруты подокон (ПЛАН-(РК) §3, §5): получатель — ядро, параметры — держатели тем, которые нужны подокну.
 */

/** Подокно `Where.ChannelFeed` — перенесено из `App` дословно (ПЛАН-(РК) РК7). */
@Composable
internal fun AppCore.ChannelFeedRoute(
    current: Where.ChannelFeed,
    catalogDesk: CatalogDesk,
    chatsDesk: ChatsDesk,
    navDesk: NavDesk,
    sociumDesk: SociumDesk,
    wallDesk: WallDesk,
) {
    // Лента канала (СЦ27, §1.13, 6; §1.14, 4) — без пузыря (ПЛАН-(СЦ) §1.18, СЦ37–СЦ38): «Лента» или «Статья»,
    // та же панель у команды; шапка ведёт на страницу канала, как у группы («О канале» нет). Хранится на
    // устройстве (СЦ22): сохранённое — сразу, пришедший отрезок заменяет сохранённый.
    var posts by remember(current) { mutableStateOf<List<io.tima.domain.chat.ChannelFeedPost>?>(null) }
    // Ответ сервера получен (или его не будет — нет связи): по нему, а не по сохранённому, ищется первая
    // непрочитанная (живьём на Samsung, 283, 2026-11-25: сохранённое без новой записи — черты не было).
    var loaded by remember(current) { mutableStateOf(false) }
    var tick by remember(current) { mutableStateOf(0) }
    // Открыли на записи («Найти», «Показать в переписке») — сохранённое целиком, чтобы запись была в ленте.
    var shown by remember(current) { mutableStateOf(if (current.jumpTo != null) 100_000 else 50) }
    var said by remember(current) { mutableStateOf<String?>(null) }
    var editor by remember(current) { mutableStateOf<EditorRequest?>(null) }
    val cache = environment.socialCache
    val keep: suspend (List<io.tima.domain.chat.ChannelFeedPost>, Long) -> Unit = { got, before ->
        val from = got.minOfOrNull { it.postId } ?: 0L
        val to = if (before > 0) before - 1 else Long.MAX_VALUE
        cache.putPosts(current.channelId, if (got.size < 50) 1L else from, to, got.map { Triple(it.postId, it.atMs, it.raw) })
    }
    LaunchedEffect(current, tick, shown) {
        val saved = cache.posts(current.channelId, shown).mapNotNull { io.tima.core.network.channelPostOf(it.third) }
        if (saved.isNotEmpty()) posts = saved
        val got = network.invites.channelPosts(current.channelId)
        if (got != null) {
            keep(got, 0L)
            posts = cache.posts(current.channelId, shown).mapNotNull { io.tima.core.network.channelPostOf(it.third) }.ifEmpty { got }
        } else if (saved.isEmpty()) {
            posts = emptyList()
        }
        loaded = true
        Journal.note(LogCode.NAV, "лента канала", "сохранено" to saved.size, "с сервера" to (got?.size ?: -1))
    }
    val role = sociumDesk.roleOf("channel", current.channelId)
    val staffHere = role == io.tima.domain.chat.GroupRole.Owner || role == io.tima.domain.chat.GroupRole.Moderator || role == io.tima.domain.chat.GroupRole.Admin
    // Роль есть — канал в своих, то есть подписан (владелец подписан всегда). Нет — оценивать нельзя (3а#).
    val subscribedHere = role != null
    val w = Tima.words.socium
    val offlineWord = Tima.words.trouble.offline
    val of = io.tima.domain.chat.ShowcaseOf("channel", current.channelId)
    val publish: suspend (ByteArray?, String) -> Boolean = { body, text ->
        val ok = network.invites.channelPublish(current.channelId, text, body = body, nodes = listOf(text))
        Journal.note(LogCode.NAV, "запись в канал", "тело" to (body != null), "вышло" to ok)
        tick++
        ok
    }
    val uploads = remember(current) { SealedUploads({ network.media }) }
    val sink = remember(current) {
        BodySink(scope, uploads, "channel", current.channelId, w.threadPhoto, w.contentVoice, offlineWord, { said = it }) { body, preview -> publish(body, preview) }
    }
    var channelMenu by remember(current) { mutableStateOf(false) }
    val list = posts.orEmpty()
    val byId = remember(list) { list.associateBy { it.postId } }
    val lines = remember(list) {
        // От новых к старым — как у переписки (лента снизу вверх).
        list.sortedByDescending { it.postId }.map { p ->
            val line = entityLine("channel:" + current.channelId, p.postId, p.text, channelRich(p), false, p.atMs, p.authorId, replies = p.comments, level = p.level)
            // Служебная запись (2026-12-10, «В2а») — строкой по центру, без откликов.
            if (p.system.isEmpty()) line else line.copy(
                display = io.tima.domain.chat.MessageDisplay.SYSTEM, rich = null,
                text = sociumDesk.wordsNowSocium.communityLinkLine(channel = true, title = p.text, linked = p.system == "community_linked"),
            )
        }
    }
    // «Лента» или «Статья» — своя у каждого канала, новый канал — «Лентой»; «Показать кнопку в шапке» — одна на
    // все каналы (§1.18, 8).
    val looks by remember { environment.settings.all() }.collectAsState(emptyMap())
    val article = looks[ChannelLookKeys.MODE + current.channelId] == ChannelLookKeys.ARTICLE
    val headerButton = looks[ChannelLookKeys.BUTTON] == "1"
    val setArticle: (Boolean) -> Unit = { on ->
        scope.launch { runCatching { environment.settings.put(ChannelLookKeys.MODE + current.channelId, if (on) ChannelLookKeys.ARTICLE else ChannelLookKeys.FEED) } }
        Journal.note(LogCode.NAV, "вид канала", "статья" to on)
    }
    // Эмоции и пальцы меняются нажатием сразу; сервер отвечает — его ответ главнее.
    val reactionsNow = remember(current) { androidx.compose.runtime.mutableStateMapOf<Long, io.tima.domain.chat.Reactions>() }
    val votesNow = remember(current) { androidx.compose.runtime.mutableStateMapOf<Long, Int>() }
    var rateFor by remember(current) { mutableStateOf<ChatLine?>(null) }
    var askSubscribe by remember(current) { mutableStateOf(false) }
    var chosen by remember(current) { mutableStateOf<List<ChatLine>>(emptyList()) }
    var forwardChosen by remember(current) { mutableStateOf(false) }
    var pinnedId by remember(current) { mutableStateOf(0L) }
    LaunchedEffect(current) { network.reactions.channelPin(current.channelId)?.let { pinnedId = it } }
    // Первая непрочитанная — по последней записи, которую это устройство уже показывало (§1.18, 10).
    // Считается один раз за открытие, по ответу сервера; отметка «показано» идёт за новыми записями, пока
    // лента открыта, — пришедшее при открытой ленте в следующий раз новым не считается.
    var firstUnread by remember(current) { mutableStateOf(-1L) }
    val newest = list.maxOfOrNull { it.postId } ?: 0L
    LaunchedEffect(current, loaded, newest) {
        if (!loaded || newest <= 0) return@LaunchedEffect
        val key = ChannelLookKeys.SEEN + current.channelId
        if (firstUnread < 0) {
            val seen = runCatching { environment.settings.all().first()[key] }.getOrNull()?.toLongOrNull() ?: 0L
            firstUnread = if (seen <= 0) 0L else list.filter { it.postId > seen }.minOfOrNull { it.postId } ?: 0L
        }
        runCatching { environment.settings.put(key, newest.toString()) }
    }
    // Число канала гаснет, когда его ленту увидели (заказчик 2026-11-30, «1а#»): столько же на экране, как у группы.
    // Пока лента на экране — новое в ней не уведомляет, а пришедшая запись подгружается в ленту.
    val feedSeen = rememberSeen(current.channelId)
    DisposableEffect(current.channelId, feedSeen) {
        if (feedSeen) assembled.notices.watching(current.channelId)
        onDispose { if (feedSeen) assembled.notices.watching(null) }
    }
    val liveTop = sociumDesk.sociumTops["channel:${current.channelId}"]?.topId ?: 0L
    LaunchedEffect(current.channelId, liveTop) {
        if (loaded && liveTop > newest && newest > 0) tick++
    }
    LaunchedEffect(current.channelId, feedSeen, loaded, newest) {
        if (!feedSeen || !loaded || newest <= 0) return@LaunchedEffect
        assembled.liveStates?.readEntity("channel", current.channelId, newest)
        assembled.notices.channelViewed(current.channelId, "лента канала просмотрена")
    }
    val reactionsOf: (ChatLine) -> io.tima.domain.chat.Reactions = { line ->
        reactionsNow[line.serverId]
            ?: byId[line.serverId]?.let { io.tima.domain.chat.Reactions(it.reactions, it.myEmotion) }
            ?: io.tima.domain.chat.Reactions()
    }
    val records = io.tima.feature.chat.RecordLook(
        reactions = reactionsOf,
        vote = { line -> votesNow[line.serverId] ?: byId[line.serverId]?.myVote ?: 0 },
        // Пальцы — подписчику; команда свой канал себе не подбирает.
        voting = !staffHere,
        comments = { line -> byId[line.serverId]?.let { it.comments to it.commentsClosed } ?: (0 to false) },
        onEmotions = { line -> if (subscribedHere) rateFor = line else askSubscribe = true },
        onComments = { line ->
            val post = byId[line.serverId]
            sociumDesk.commentsTop = CommentsTop(
                kind = "channel", entityId = current.channelId, postId = line.serverId, title = current.title,
                reactions = reactionsOf(line),
                vote = if (staffHere) null else votesNow[line.serverId] ?: post?.myVote ?: 0,
                count = post?.comments ?: 0, closed = post?.commentsClosed ?: false,
            )
            where = Where.Comments(current.channelId, line.serverId)
        },
        onVote = { line, v ->
            if (!subscribedHere) {
                askSubscribe = true
            } else {
                val was = votesNow[line.serverId] ?: byId[line.serverId]?.myVote ?: 0
                votesNow[line.serverId] = v
                scope.launch { if (!network.reactions.vote(current.channelId, line.serverId, v)) votesNow[line.serverId] = was }
                Journal.note(LogCode.NAV, "палец записи", "оценка" to v)
            }
        },
        onMenu = {},
        article = article,
    )
    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
    val shareOut = remember { io.tima.core.contacts.platformInvite() }
    val chatWords = Tima.words.chat
    val pickLevel = "channel:" + current.channelId
    val pickOne: (ChatLine) -> Unit = { line ->
        scope.launch {
            val result = runCatching { environment.picks.add(pickLevel, "channel:" + current.channelId, line.serverId) }.getOrNull()
            said = when (result) {
                io.tima.domain.chat.PickResult.Added -> chatWords.picked
                io.tima.domain.chat.PickResult.Already -> chatWords.pickedAlready
                io.tima.domain.chat.PickResult.Full -> chatWords.picksFull
                else -> null
            }
        }
    }
    Box(Modifier.fillMaxSize()) {
        EntityChat(
            title = current.title,
            caption = sociumDesk.typeOf("channel", current.channelId).let { t ->
                if (t.secret) w.secretChannel else if (t.reach == io.tima.domain.chat.EntityReach.Public) w.publicChannel else w.channel
            },
            lines = lines,
            environment = environment,
            uploads = uploads,
            scope = scope,
            sink = sink,
            sendText = { text -> publish(io.tima.core.encryption.TextBodyCodec.encodeTyped(text), text) },
            sendDoc = { d ->
                val body = io.tima.core.encryption.ComposedBodiesOverKodium.encode(d, null)
                body != null && publish(body, io.tima.core.encryption.ComposedBodiesOverKodium.content(d).displayText())
            },
            onBack = { where = Where.Nothing },
            canWrite = staffHere,
            onHeader = { where = Where.Showcase("channel", current.channelId, current.title) },
            onMore = { channelMenu = true },
            // Комментарии — областью плашки под записью (§1.18, 8), а не строкой «Комментарии · N».
            onThread = { postId ->
                val post = byId[postId]
                sociumDesk.commentsTop = CommentsTop(
                    kind = "channel", entityId = current.channelId, postId = postId, title = current.title,
                    reactions = reactionsNow[postId]
                        ?: post?.let { io.tima.domain.chat.Reactions(it.reactions, it.myEmotion) }
                        ?: io.tima.domain.chat.Reactions(),
                    vote = if (staffHere) null else votesNow[postId] ?: post?.myVote ?: 0,
                    count = post?.comments ?: 0, closed = post?.commentsClosed ?: false,
                )
                where = Where.Comments(current.channelId, postId)
            },
            banner = if (list.size >= shown) ({
                io.tima.core.ui.Button(
                    w.channelMore,
                    onClick = {
                        scope.launch {
                            val oldest = list.minOfOrNull { it.postId } ?: return@launch
                            network.invites.channelPosts(current.channelId, before = oldest)?.let { keep(it, oldest) }
                            shown += 50
                        }
                    },
                    kind = io.tima.core.ui.ButtonKind.Quiet,
                    modifier = androidx.compose.ui.Modifier.padding(horizontal = io.tima.core.ui.TimaSpacing.about3).testTag(io.tima.feature.group.ChannelFeedTags.MORE),
                )
            }) else null,
            // Меню записи — у всех (§1.18, 8): своих и чужих записей у канала нет — модератор и выше правит и
            // удаляет любую, закрепляет; подписчику — поделиться, скопировать, в указатели, выбрать несколько.
            menu = { line ->
                val p = byId[line.serverId]
                EntityMenu(
                    own = staffHere,
                    onShare = line.text?.takeIf { it.isNotBlank() }?.let { text ->
                        {
                            if (!shareOut.share(text)) {
                                clipboard.setText(androidx.compose.ui.text.AnnotatedString(text))
                                said = chatWords.copied
                            }
                        }
                    },
                    onPick = { pickOne(line) },
                    onChoose = { chosen = listOf(line) },
                    // «Сохранить на Стену» — ссылкой на запись канала; секретный канал — нельзя (ПЛАН-(ОЛ) §4).
                    onSaveToWall = if (sociumDesk.socialState.channels.firstOrNull { it.channelId == current.channelId }?.secret == true || line.serverId <= 0) null else ({
                        scope.launch { wallDesk.wallKit.saveRefs("channel", current.channelId, listOf(line))?.let { said = it } }
                    }),
                    onPin = if (staffHere) ({
                        val next = if (pinnedId == line.serverId) null else line.serverId
                        scope.launch { if (network.reactions.setChannelPin(current.channelId, next)) pinnedId = next ?: 0L }
                    }) else null,
                    pinned = pinnedId == line.serverId,
                    onEdit = p?.takeIf { staffHere }?.let { post ->
                        val doc = post.bodyB64.takeIf { it.isNotEmpty() }?.let { b ->
                            runCatching {
                                io.tima.core.encryption.TextBodyCodec.editDoc(
                                    kotlin.io.encoding.Base64.UrlSafe.withPadding(kotlin.io.encoding.Base64.PaddingOption.ABSENT_OPTIONAL).decode(b), emptyList(),
                                )
                            }.getOrNull()
                        } ?: io.tima.core.encryption.ComposedBodiesOverKodium.openDoc(post.nodes, post.markup)
                        doc?.let { d0 ->
                            {
                                editor = EditorRequest(d0, title = w.editingTitle) { d ->
                                    val text = io.tima.core.encryption.ComposedBodiesOverKodium.content(d).displayText()
                                    network.showcase.editOpen(of, post.postId, io.tima.domain.chat.OpenBody(text, listOf(text), ""),
                                        io.tima.core.encryption.ComposedBodiesOverKodium.encode(d, null)).also { tick++ }
                                }
                            }
                        }
                    },
                    onDelete = if (staffHere) ({ scope.launch { network.showcase.deleteOpen(of, line.serverId); tick++ } }) else null,
                )
            },
            records = records,
            firstUnread = firstUnread.coerceAtLeast(0L),
            // Значок в шапке — режим, в который переключит (3а#), по настройке «Показать кнопку в шапке».
            headerExtra = if (headerButton) ({
                Box(
                    Modifier.size(io.tima.core.ui.TimaSizes.iconButton)
                        .background(Tima.colors.text.copy(alpha = 0.06f), androidx.compose.foundation.shape.CircleShape)
                        .clickable { setArticle(!article) }
                        .testTag(io.tima.feature.chat.RecordTags.MODE),
                    contentAlignment = androidx.compose.ui.Alignment.Center,
                ) { io.tima.feature.chat.RecordIcon(io.tima.feature.chat.modeIcon(toArticle = !article), Tima.colors.text) }
            }) else null,
            choosing = EntityChoosing(
                chosen = chosen.map { it.dedupKey }.toSet(),
                toggle = { line ->
                    chosen = if (chosen.any { it.dedupKey == line.dedupKey }) chosen.filterNot { it.dedupKey == line.dedupKey } else chosen + line
                },
                bar = {
                    io.tima.feature.chat.SelectionBar(
                        count = chosen.size,
                        onPick = { chosen.forEach(pickOne); chosen = emptyList() },
                        onCopy = chosen.filter { !it.text.isNullOrBlank() }.takeIf { it.isNotEmpty() }?.let { texts ->
                            {
                                clipboard.setText(androidx.compose.ui.text.AnnotatedString(texts.sortedBy { it.atMs }.mapNotNull { it.text }.joinToString("\n\n")))
                                said = chatWords.copied
                                chosen = emptyList()
                            }
                        },
                        onForward = if (chatsDesk.listState.chats.isNotEmpty()) ({ forwardChosen = true }) else null,
                        onDelete = if (staffHere) ({
                            val ids = chosen.map { it.serverId }
                            chosen = emptyList()
                            scope.launch { ids.forEach { network.showcase.deleteOpen(of, it) }; tick++ }
                        }) else null,
                        onClose = { chosen = emptyList() },
                    )
                },
                clear = { chosen = emptyList() },
            ),
            onInnerBack = {
                when {
                    rateFor != null -> { rateFor = null; true }
                    askSubscribe -> { askSubscribe = false; true }
                    forwardChosen -> { forwardChosen = false; true }
                    else -> false
                }
            },
            pins = EntityPins(
                ids = listOfNotNull(pinnedId.takeIf { it > 0 }),
                may = staffHere,
                onUnpin = if (staffHere) ({ scope.launch { if (network.reactions.setChannelPin(current.channelId, null)) pinnedId = 0L } }) else null,
            ),
            editorRequest = editor,
            onEditorClosed = { editor = null },
            notice = said,
            jumpPlace = current.jumpTo?.let { target ->
                navDesk.jumpBuffers.let { buffers ->
                    val chat = "channel:" + current.channelId
                    io.tima.feature.chat.JumpPlace(
                        buffers = buffers,
                        chatId = chat,
                        key = io.tima.domain.chat.JumpBuffer.keyOf(chat, false),
                        jumpTo = target,
                    )
                }
            },
        )
        if (channelMenu) {
            val key = "channel:${current.channelId}"
            io.tima.feature.chat.ChatMenuSheet(
                sections = catalogDesk.communityShelves,
                currentSection = sociumDesk.entitySections[key].orEmpty(),
                onMoveTo = { sectionId -> sociumDesk.moveEntityTo(key, sectionId) },
                onClose = { channelMenu = false },
                group = true,
                notifyOff = assembled.liveStates?.let { key in sociumDesk.mutedAll },
                onNotifyOff = assembled.liveStates?.let { l -> { off: Boolean -> l.mute("channel", current.channelId, off) } },
                title = Tima.words.socium.channelSettings,
                // «Лента» ↔ «Статья» — первым и крупнее; «Показать кнопку в шапке» — одна на все каналы (§1.18, 8).
                mode = io.tima.feature.chat.ModeTile(
                    title = if (article) w.modeFeed else w.modeArticle,
                    about = (if (article) w.modeFeedAbout else w.modeArticleAbout) + " — " + w.modeSwitch,
                    icon = io.tima.feature.chat.modeIcon(toArticle = !article),
                    onClick = { setArticle(!article) },
                ),
                headerButton = headerButton,
                onHeaderButton = { on -> scope.launch { runCatching { environment.settings.put(ChannelLookKeys.BUTTON, if (on) "1" else "0") } } },
            )
        }
        // «Оценка» (§1.18, 9): одна эмоция, можно сменить или снять; ниже — все, что уже поставлены.
        rateFor?.let { line ->
            io.tima.feature.chat.EmotionSheet(
                reactions = reactionsOf(line),
                onPick = { e ->
                    val before = reactionsOf(line)
                    reactionsNow[line.serverId] = before.with(e)
                    scope.launch {
                        val after = network.reactions.react("channel", current.channelId, line.serverId, e)
                        reactionsNow[line.serverId] = after ?: before
                    }
                    Journal.note(LogCode.NAV, "эмоция записи", "эмоция" to (e ?: "снята"))
                },
                onClose = { rateFor = null },
            )
        }
        // Не подписчик нажал эмоции или палец — объяснение и «Подписаться» (3а#).
        if (askSubscribe) {
            io.tima.feature.chat.SubscribeAsk(
                onSubscribe = {
                    scope.launch {
                        val ok = network.channels.subscribe(current.channelId, true)
                        Journal.note(LogCode.NAV, "подписаться на канал", "откуда" to "оценка", "итог" to ok.toString())
                        sociumDesk.social.refresh()
                    }
                },
                onClose = { askSubscribe = false },
            )
        }
        // Переслать выбранное — в переписку из списка, текстом (§1.18, 8).
        if (forwardChosen) {
            val targets = chatsDesk.listState.chats.map { it.chatId to (it.title ?: chatWords.nameless) }
            io.tima.feature.chat.ChoiceSheet(
                title = chatWords.photoForwardTitle,
                items = targets.map { io.tima.feature.chat.Choice(title = it.second) },
                empty = chatWords.photoForwardTitle,
                onCancel = { forwardChosen = false },
                onPick = { i ->
                    val (target, title) = targets[i]
                    val items = chosen.sortedBy { it.atMs }.mapNotNull { l -> l.text?.takeIf { it.isNotBlank() }?.let { io.tima.feature.chat.Forwarded.Text(it, marks = false) } }
                    forwardChosen = false
                    chosen = emptyList()
                    if (items.isNotEmpty()) {
                        sociumDesk.forwardItems = target to items
                        where = Where.Chat(target, title)
                    }
                },
            )
        }
    }
}

/** Подокно `Where.Showcase` — перенесено из `App` дословно (ПЛАН-(РК) РК7). */
@Composable
internal fun AppCore.ShowcaseRoute(
    current: Where.Showcase,
    bookDesk: BookDesk,
    navDesk: NavDesk,
    sociumDesk: SociumDesk,
) {
    // Открыто ссылкой — названия в переходе нет (2026-11-25: шапка была пустой): с сервера, у несекретных.
    var linkTitle by remember(current.kind, current.id) { mutableStateOf("") }
    LaunchedEffect(current.kind, current.id, current.title) {
        if (current.title.isBlank()) {
            val k = io.tima.domain.chat.EntityKind.fromWire(current.kind) ?: io.tima.domain.chat.EntityKind.Group
            network.invites.titles(k, listOf(current.id))[current.id]?.let { linkTitle = it }
        }
    }
    val shownTitle = current.title.ifBlank { linkTitle }
    // Подписка на канал (2026-11-25: «Подписаться» у канала молчала — ветки не было).
    val subscribeChannel: (String, Boolean) -> Unit = { channelId, on ->
        scope.launch {
            val ok = network.channels.subscribe(channelId, on)
            Journal.note(LogCode.NAV, if (on) "подписаться на канал" else "отписаться от канала", "итог" to ok.toString())
            sociumDesk.social.refresh()
        }
    }
    ShowcaseWindow(
        of = io.tima.domain.chat.ShowcaseOf(current.kind, current.id),
        title = shownTitle,
        source = assembled.receiver.showcase,
        showcaseApi = network.showcase,
        scope = scope,
        // Своё положение: группа — в составе ли, сообщество — подписан ли; владелец.
        member = when (current.kind) {
            "group" -> sociumDesk.socialState.mine.any { it.groupId == current.id }
            "community" -> sociumDesk.socialState.communities.any { it.communityId == current.id }
            else -> true
        },
        owner = when (current.kind) {
            "group" -> sociumDesk.socialState.mine.firstOrNull { it.groupId == current.id }?.myRole == io.tima.domain.chat.GroupRole.Owner
            "community" -> sociumDesk.socialState.communities.firstOrNull { it.communityId == current.id }?.owner == true
            else -> false
        },
        onJoin = {
            when (current.kind) {
                "group" -> sociumDesk.social.ask(current.id, tell = false)
                "channel" -> subscribeChannel(current.id, true)
            }
        },
        // Группа — переписка с редактором; сообщество — редактор здесь же.
        onGroupSuper = { doc ->
            sociumDesk.superDraft = current.id to io.tima.domain.chat.ShowcaseDraft(doc)
            where = Where.Chat(current.id, shownTitle)
        },
        onBack = { where = Where.Nothing },
        // Комментарии и оценка сообщения «Описания» — по настройке сущности (§1.18, 11).
        onComments = { line, extra ->
            sociumDesk.showcaseOpen = line to extra
            val teamHere = sociumDesk.roleOf(current.kind, current.id).let { r ->
                r == io.tima.domain.chat.GroupRole.Owner || r == io.tima.domain.chat.GroupRole.Admin ||
                    r == io.tima.domain.chat.GroupRole.Moderator
            }
            sociumDesk.commentsTop = CommentsTop(
                // Название — показанное (живьём 297: «Описание», открытое ссылкой, давало шапке комментариев пустое — «+»).
                kind = current.kind, entityId = current.id, postId = line.serverId, title = shownTitle,
                reactions = extra?.reactions ?: io.tima.domain.chat.Reactions(),
                // Пальцы — только у канала и не команде (§1.18, 4а).
                vote = if (current.kind == "channel" && !teamHere) extra?.myVote ?: 0 else null,
                count = extra?.comments ?: 0, closed = extra?.commentsClosed ?: false,
            )
            Journal.note(LogCode.SHOWCASE, "комментарии описания", "вид" to current.kind)
            where = Where.Comments(current.id, line.serverId, kind = current.kind, fromShowcase = true)
        },
        tabs = { sociumDesk.pageTabBar(current.kind, current.id, shownTitle, io.tima.feature.group.PageTab.About) },
        jumpTo = current.jumpTo,
        // Шапка — туда же, куда строка сущности в «Социуме» (заказчик 2026-12-09: «из описания попасть туда
        // нельзя никак»): группа — переписка, канал — лента, сообщество — его страница. Группа — только
        // участнику, закрытый канал — подписчику: остальным там ничего не покажут. Под «Описанием» уже
        // есть это место — навигатор возвращает к нему, цепочка не растёт.
        onHeader = when (current.kind) {
            "group" -> if (sociumDesk.insideOf("group", current.id)) ({
                Journal.note(LogCode.NAV, "описание: шапка", "к" to "переписке")
                where = Where.Chat(current.id, shownTitle)
            }) else null
            "channel" -> if (sociumDesk.insideOf("channel", current.id) ||
                sociumDesk.typeOf("channel", current.id).reach == io.tima.domain.chat.EntityReach.Public
            ) ({
                Journal.note(LogCode.NAV, "описание: шапка", "к" to "ленте")
                where = Where.ChannelFeed(current.id, shownTitle)
            }) else null
            else -> ({
                Journal.note(LogCode.NAV, "описание: шапка", "к" to "сообществу")
                where = Where.Community(current.id)
            })
        },
        top = {
            val kind = current.kind
            val id = current.id
            val role = sociumDesk.roleOf(kind, id)
            // Число участников или подписчиков (§4б п. 9) — с сервера при входе на страницу.
            val inside = when (kind) {
                "group" -> sociumDesk.socialState.mine.any { it.groupId == id }
                "community" -> sociumDesk.socialState.communities.any { it.communityId == id }
                else -> sociumDesk.socialState.channels.any { it.channelId == id }
            }
            // Сущности нет в списках «Социума» (только что создана, открыта ссылкой сразу после) — списки
            // заново: иначе владелец видел «Не подписан» и «Подписаться» (живьём 300, 2026-12-09).
            LaunchedEffect(kind, id) {
                if (!inside && role == null) {
                    Journal.note(LogCode.NAV, "описание: списки заново", "вид" to kind)
                    sociumDesk.social.refresh()
                }
            }
            // Вступил или вышел — число заново (2026-11-25: после «Подписаться» оставалось прежним).
            var pageCount by remember(kind, id) { mutableStateOf<Int?>(null) }
            LaunchedEffect(kind, id, inside) {
                val k = io.tima.domain.chat.EntityKind.fromWire(kind) ?: io.tima.domain.chat.EntityKind.Group
                // У сообщества своего состава нет: число — сумма по его группам и каналам, которые я вижу (ADR-0054).
                pageCount = if (kind == "community") network.communities.page(id)?.people else network.invites.counts(k, listOf(id))[id]
            }
            // Описание сущности (2026-11-24) — с сервера при входе: страницу открывают и не вступившие, у
            // кого её нет в списке «Социума»; до ответа — то, что прочитано для списка.
            var pageAbout by remember(kind, id) { mutableStateOf(sociumDesk.entityAbouts["$kind:$id"]) }
            LaunchedEffect(kind, id) {
                val k = io.tima.domain.chat.EntityKind.fromWire(kind) ?: io.tima.domain.chat.EntityKind.Group
                network.invites.facts(k, id)?.let { facts ->
                    facts.about?.let { pageAbout = it }
                    sociumDesk.personalElsewhere["$kind:$id"] = facts.personal
                }
            }
            val muted = "$kind:$id" in sociumDesk.mutedAll
            // «Поделиться» без связи — строка под панелью (2026-12-09).
            var shareTrouble by remember(kind, id) { mutableStateOf<String?>(null) }
            val shareOfflineText = Tima.words.socium.shareOffline
            // «Рассказать на Стене» (ПЛАН-(ОЛ) ОЛ15) — под кнопкой «Вступить»; у секретной группы событий нет.
            val asked = kind == "group" && id in sociumDesk.socialState.asked
            // Просьба живёт на сервере: после перезапуска приложение о ней не помнило и снова предлагало «Вступить».
            LaunchedEffect(kind, id, inside) {
                if (kind == "group" && !inside) {
                    val before = id in sociumDesk.socialState.asked
                    sociumDesk.social.requestKnown(id, network.groups.myRequestWaits(id), before)
                }
            }
            val tellable = kind == "group" && !inside && !sociumDesk.typeOf(kind, id).secret
            var tell by remember(kind, id) { mutableStateOf(true) }
            // Переписка с сущностью (СЦ16): заблокирована мной — пузырь говорит об этом.
            var threadBlocked by remember(kind, id) { mutableStateOf(false) }
            LaunchedEffect(kind, id) {
                val k = io.tima.domain.chat.EntityKind.fromWire(kind) ?: io.tima.domain.chat.EntityKind.Group
                threadBlocked = network.threads.mineWith(k, id)?.state == io.tima.domain.chat.ThreadState.Blocked
            }
            io.tima.feature.group.EntityAboutTop(
                threadBlocked = threadBlocked,
                title = shownTitle,
                type = sociumDesk.typeOf(kind, id),
                role = role,
                inside = inside,
                group = kind == "group",
                notify = if (muted) io.tima.feature.group.NotifyState.Off else io.tima.feature.group.NotifyState.On,
                // Сообщество — папка (ADR-0054): ни вступить, ни выйти, ни уведомлений — они у его групп и каналов; здесь — «Открыть».
                onOpen = if (kind == "community") ({ where = Where.Community(id) }) else null,
                onJoin = if (inside || asked || kind == "community") null else {
                    {
                        when (kind) {
                            "group" -> scope.launch { shareTrouble = sociumDesk.askGroup(id, tell && tellable) }
                            "channel" -> subscribeChannel(id, true)
                        }
                    }
                },
                // Подокно «Уведомления» (СЦ16): новое в сущности и сообщения от неё мне.
                onNotify = if (kind == "community") null else ({ where = Where.NotifySettings(kind, id, shownTitle) }),
                // «Найти» — после «Настройки» (2026-11-23).
                onFind = { where = Where.EntitySearch(kind, id, shownTitle) },
                // Владелец не уходит, пока не передал (409 owner_locked). Из канала отписывается подписчик;
                // команде канала отписка не показывается — её роль подпиской не снимается.
                onLeave = if (!inside || kind == "community" || role == io.tima.domain.chat.GroupRole.Owner ||
                    (kind == "channel" && role != io.tima.domain.chat.GroupRole.Member)
                ) null else {
                    {
                        scope.launch {
                            Journal.note(LogCode.NAV, "выйти из сущности", "вид" to kind)
                            when (kind) {
                                "group" -> network.groups.removeMember(id, session.userId)
                                "channel" -> network.channels.subscribe(id, false)
                            }
                            sociumDesk.social.refresh()
                            // Из канала — в «Социум» с начала (3а#): лента канала без подписки — не то, куда хотели.
                            if (kind == "channel") navDesk.goToWindow(Window.Social, Via.Switcher) else where = Where.Nothing
                        }
                    }
                },
                // «Написать» — любой, кто видит страницу (§1.9, 3); у элемента сообщества — лента сообщества.
                onWrite = { where = Where.Thread(kind, id, shownTitle) },
                // «Поделиться» — у публичных несекретных (§1.6, 2; §1.8, 3): ссылка на сущность
                // https://tim-a.ru/e/<имя или код> (ПЛАН-(СЦ) §1.21). Прежних tima://entity/… нет (заказчик
                // 2026-12-09: «они не нужны»): нет связи — так и сказано под панелью.
                // Закрытым и секретным — тем, кто внутри или в команде (заказчик 2026-12-09: «Поделиться
                // показывать, если подписан / владелец закрытым и секретным»).
                onShare = sociumDesk.typeOf(kind, id).takeIf {
                    (it.reach == io.tima.domain.chat.EntityReach.Public && !it.secret) || inside || role != null
                }?.let { t ->
                    {
                        scope.launch {
                            val key = network.invites.linkKey(t.kind, id)
                            Journal.note(LogCode.NAV, "поделиться сущностью", "вид" to kind, "ссылка" to if (key != null) "есть" else "нет связи")
                            shareTrouble = if (key == null) shareOfflineText else null
                            key?.let { bookDesk.invite.share(shownTitle + "\n" + io.tima.domain.chat.EntityInvites.webLink(it)) }
                        }
                    }
                },
                count = pageCount?.let { n -> if (kind == "group") Tima.words.socium.membersCount(n) else Tima.words.socium.subscribersCount(n) },
                about = pageAbout,
                note = shareTrouble,
                // Звуковые чаты сообщества (2026-12-10) — закреплением папки и в «Управлении», не на «Описании».
                extra = when {
                    inside -> null
                    asked -> ({ io.tima.core.ui.Secondary(Tima.words.wall.askedAbout, Modifier.testTag(io.tima.feature.group.JoinTags.ASKED)) })
                    tellable -> ({
                        io.tima.feature.group.TellOnWallRow(tell, Tima.words.wall.tellAskAbout, { tell = it }, Modifier.testTag(io.tima.feature.group.JoinTags.TELL))
                    })
                    else -> null
                },
                avatarPicture = sociumDesk.entityAvatars["$kind:$id"]?.let { "tima-media://$it" },
                // «Показывать уровень сообщений» — в «Настройках» (§1.14, 2).
                showLevels = null,
                onShowLevels = { on ->
                    sociumDesk.levelsShown["$kind:$id"] = on
                    scope.launch { runCatching { environment.settings.put(PAGE_LEVELS + "$kind:$id", if (on) "1" else "0") } }
                },
            )
        },
    )
}
