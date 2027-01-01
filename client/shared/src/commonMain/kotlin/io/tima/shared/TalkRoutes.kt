package io.tima.shared

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import io.tima.core.diag.Journal
import io.tima.core.diag.LogCode
import io.tima.core.ui.Tima
import io.tima.core.ui.words
import io.tima.feature.chat.CommentsScreen
import io.tima.feature.chat.CommentsStore
import io.tima.feature.shell.notice
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/*
 * Обсуждения: комментарии, ветка, обращения, ответы сущности.
 *
 * Маршруты подокон (ПЛАН-(РК) §3, §5): получатель — ядро, параметры — держатели тем, которые нужны подокну.
 */

/** Подокно `Where.Thread` — перенесено из `App` дословно (ПЛАН-(РК) РК7). */
@Composable
internal fun AppCore.ThreadRoute(current: Where.Thread, bookDesk: BookDesk) {
    val nameless = Tima.words.chat.nameless
    // «Написать» и «Обращения» (§1.9, СЦ15) — вид переписки и та же панель, что в ней (СЦ26, §1.13, 5).
    val kind = io.tima.domain.chat.EntityKind.fromWire(current.kind) ?: io.tima.domain.chat.EntityKind.Group
    val asEntity = current.userId.isNotEmpty()
    var page by remember(current) { mutableStateOf<io.tima.domain.chat.ThreadPage?>(null) }
    var tick by remember(current) { mutableStateOf(0) }
    var outcome by remember(current) { mutableStateOf<io.tima.domain.chat.ThreadStep?>(null) }
    var said by remember(current) { mutableStateOf<String?>(null) }
    var blockAsk by remember(current) { mutableStateOf(false) }
    LaunchedEffect(current, tick) {
        val got = if (asEntity) network.threads.withPerson(kind, current.id, current.userId) else network.threads.mineWith(kind, current.id)
        page = got
        val last = got?.messages?.lastOrNull()?.messageId ?: 0L
        if (last > 0) {
            if (asEntity) network.threads.readAs(kind, current.id, current.userId, last) else network.threads.read(got!!.kind, got.entityId, last)
        }
    }
    LaunchedEffect(current.userId) { if (asEntity) people.want(listOf(current.userId)) }
    val w = Tima.words.socium
    val offlineWord = Tima.words.trouble.offline
    val stepWord: (io.tima.domain.chat.ThreadStep?) -> String? = { st ->
        when (st) {
            io.tima.domain.chat.ThreadStep.NotAccepting -> w.notAccepting
            io.tima.domain.chat.ThreadStep.Blocked -> w.threadBlocked
            io.tima.domain.chat.ThreadStep.PeopleLimit -> w.peopleLimit
            io.tima.domain.chat.ThreadStep.Offline -> offlineWord
            is io.tima.domain.chat.ThreadStep.Refused -> st.reason
            else -> null
        }
    }
    val post: suspend (ByteArray, String) -> Boolean = { body, preview ->
        val p = page
        val step = if (asEntity) {
            network.threads.writeAs(kind, current.id, current.userId, body, preview)
        } else {
            network.threads.write(p?.kind ?: kind, p?.entityId ?: current.id, body, preview)
        }
        Journal.note(LogCode.NAV, "лента сущности: отправлено", "как" to if (asEntity) "entity" else "user", "итог" to (step::class.simpleName ?: "?"))
        outcome = step
        if (step == io.tima.domain.chat.ThreadStep.Sent) tick++
        step == io.tima.domain.chat.ThreadStep.Sent
    }
    val uploads = remember(current) { SealedUploads({ network.media }) }
    val sink = remember(current) {
        BodySink(scope, uploads, current.kind, current.id, w.threadPhoto, w.contentVoice, offlineWord, { said = it }, post)
    }
    val chatId = "thread:" + current.kind + ":" + current.id + ":" + current.userId
    val lines = remember(page) {
        // От новых к старым — как у переписки (лента снизу вверх).
        page?.messages.orEmpty().sortedByDescending { it.messageId }.map { m ->
            val d = io.tima.core.encryption.TextBodyCodec.decodeLine(m.body)
            entityLine(chatId, m.messageId, d?.text?.takeIf { it.isNotBlank() } ?: m.preview, d?.rich, m.fromEntity == asEntity, m.atMs, m.authorId)
        }
    }
    val personName = bookDesk.feedNameOf(current.userId)?.takeIf { it.isNotBlank() } ?: nameless
    Box(Modifier.fillMaxSize()) {
        EntityChat(
            title = if (asEntity) personName else current.title,
            caption = if (asEntity) current.title else w.threadAbout,
            lines = lines,
            environment = environment,
            uploads = uploads,
            scope = scope,
            sink = sink,
            sendText = { text -> post(io.tima.core.encryption.TextBodyCodec.encodeTyped(text), text.take(120)) },
            sendDoc = { doc ->
                val body = io.tima.core.encryption.ComposedBodiesOverKodium.encode(doc, null)
                body != null && post(body, io.tima.core.encryption.ComposedBodiesOverKodium.content(doc).displayText().take(120))
            },
            onBack = { where = Where.Nothing },
            onHeader = { where = if (asEntity) Where.Person(current.userId) else Where.Showcase(current.kind, current.id, current.title) },
            // Команда: «Заблокировать человека» — в «⋮» шапки (§1.13, макет).
            onMore = if (asEntity) ({ blockAsk = true }) else null,
            notice = said ?: stepWord(outcome),
        )
        val p = page
        if (blockAsk && p != null) {
            OneActionSheet(
                title = personName,
                action = if (p.blocked) w.unblockPerson else w.blockPerson,
                onAction = {
                    blockAsk = false
                    scope.launch { network.threads.block(kind, current.id, current.userId, !p.blocked); tick++ }
                },
                onClose = { blockAsk = false },
            )
        }
    }
}

/** Подокно `Where.Appeals` — перенесено из `App` дословно (ПЛАН-(РК) РК7). */
@Composable
internal fun AppCore.AppealsRoute(current: Where.Appeals, bookDesk: BookDesk) {
    val nameless = Tima.words.chat.nameless
    val kind = io.tima.domain.chat.EntityKind.fromWire(current.kind) ?: io.tima.domain.chat.EntityKind.Group
    var appeals by remember(current) { mutableStateOf<io.tima.domain.chat.Appeals?>(null) }
    var tick by remember(current) { mutableStateOf(0) }
    LaunchedEffect(current, tick) {
        appeals = network.threads.appeals(kind, current.id)
        appeals?.rows?.map { it.userId }?.let { people.want(it) }
    }
    io.tima.feature.group.AppealsScreen(
        title = current.title,
        appeals = appeals,
        nameOf = { id -> bookDesk.feedNameOf(id)?.takeIf { it.isNotBlank() } ?: nameless },
        time = { ms -> if (ms > 0) sociumTime(ms) else "" },
        onAccept = { on -> scope.launch { network.threads.setAccepts(kind, current.id, on); tick++ } },
        onOpen = { row -> where = Where.Thread(current.kind, current.id, current.title, row.userId) },
        onBack = { where = Where.Nothing },
    )
}

/** Подокно `Where.EntityReplies` — перенесено из `App` дословно (ПЛАН-(РК) РК7). */
@Composable
internal fun AppCore.EntityRepliesRoute(current: Where.EntityReplies, bookDesk: BookDesk, sociumDesk: SociumDesk) {
    val nameless = Tima.words.chat.nameless
    val wordsNow = Tima.words
    // Ответы на мои комментарии в одной сущности (2026-12-09): тот же запрос, что у «Ответов», — свои строки.
    var list by remember(current) { mutableStateOf<List<io.tima.domain.chat.CommentReplyRow>?>(null) }
    LaunchedEffect(current) {
        list = assembled.groupAnswers.list()
            ?.filter { it.kind == current.kind && it.entityId == current.id }
            ?.sortedByDescending { it.atMs }
            ?: emptyList()
        people.want(list.orEmpty().map { it.authorId }.filter { it.isNotBlank() }.distinct())
        // Текст закрытой группы сервер не отдаёт — строки дополняются по мере открытия, верхние первыми.
        for (r in list.orEmpty().filter { it.inChat && it.text.isBlank() }.take(ANSWER_TEXTS)) {
            val text = assembled.groupAnswers.textOf(r)?.let { insideText(it, wordsNow) } ?: continue
            list = list?.map { if (it.inChat && it.commentId == r.commentId) it.copy(text = text) else it }
        }
    }
    io.tima.feature.group.EntityRepliesScreen(
        title = current.title,
        replies = list,
        name = { uid -> bookDesk.feedNameOf(uid)?.takeIf { it.isNotBlank() } ?: nameless },
        time = { ms -> if (ms > 0) sociumTime(ms) else "" },
        // Как по указателю: к комментарию — вложение раскрывается, комментарий подсвечивается.
        onOpen = open@{ r ->
            if (r.inChat) {
                // Ответ в переписке группы — она сама, у этого сообщения (ПЛАН-(УО) §5).
                Journal.note(LogCode.NAV, "ответы: к сообщению группы", "упоминание" to r.mention)
                where = Where.Chat(r.entityId, current.title.ifBlank { null }, jumpTo = r.commentId)
                return@open
            }
            Journal.note(LogCode.NAV, "ответы: к комментарию", "вид" to r.kind, "вложен" to (r.threadCommentId > 0))
            sociumDesk.commentsTop = CommentsTop(
                kind = r.kind, entityId = r.entityId, postId = r.messageId,
                title = current.title, reactions = io.tima.domain.chat.Reactions(),
                vote = null, count = 0, closed = false, known = false,
            )
            where = Where.Comments(
                r.entityId, r.messageId, kind = r.kind, fromShowcase = r.kind != "channel",
                focus = r.commentId, focusThread = r.threadCommentId,
            )
        },
        onBack = { where = Where.Nothing },
    )
}

/** Подокно `Where.Comments` — перенесено из `App` дословно (ПЛАН-(РК) РК7). */
@Composable
internal fun AppCore.CommentsRoute(current: Where.Comments, bookDesk: BookDesk, sociumDesk: SociumDesk) {
    val nameless = Tima.words.chat.nameless
    // Окно комментариев (ПЛАН-(КВ)): у канала — комментарии записи; у группы и сообщества — комментарии к
    // сообщению «Описания». Комментарий «Описания» группы — ответ ветки уровня 0, подписанный устройством:
    // уходит сообщением группы, а не ручкой комментариев (решение 9).
    val opened = sociumDesk.commentsTop?.takeIf { it.entityId == current.channelId && it.postId == current.postId }
    // Открыли без оценок записи («Общение → Ответы») — спросить сервер: у канала — выдача ленты на одну
    // запись, у «Описания» — его страница. Плашка под шапкой — всегда (решение 11), а не ложный «0».
    var fetchedTop by remember(current) { mutableStateOf<CommentsTop?>(null) }
    LaunchedEffect(current) {
        if (opened?.known == true) return@LaunchedEffect
        val title = opened?.title.orEmpty()
        fetchedTop = if (current.kind == "channel") {
            val team = sociumDesk.roleOf("channel", current.channelId).let { r ->
                r == io.tima.domain.chat.GroupRole.Owner || r == io.tima.domain.chat.GroupRole.Admin ||
                    r == io.tima.domain.chat.GroupRole.Moderator
            }
            runCatching { network.invites.channelPosts(current.channelId, before = current.postId + 1, limit = 1) }
                .getOrNull()?.firstOrNull { it.postId == current.postId }?.let { p ->
                    CommentsTop(
                        kind = "channel", entityId = current.channelId, postId = current.postId, title = title,
                        reactions = io.tima.domain.chat.Reactions(p.reactions, p.myEmotion),
                        vote = if (team) null else p.myVote, count = p.comments, closed = p.commentsClosed,
                    )
                }
        } else {
            runCatching { network.showcase.page(io.tima.domain.chat.ShowcaseOf(current.kind, current.channelId)) }
                .getOrNull()?.extras?.get(current.postId)?.let { e ->
                    CommentsTop(
                        kind = current.kind, entityId = current.channelId, postId = current.postId, title = title,
                        reactions = e.reactions, vote = null, count = e.comments, closed = e.commentsClosed,
                    )
                }
        }
    }
    val top = opened?.takeIf { it.known } ?: fetchedTop
    val comments = remember(current) {
        CommentsStore(
            if (current.kind == "channel") network.comments else network.level0Comments(current.kind),
            scope, current.channelId, current.postId,
            groupPost = if (current.kind == "group") { text, body, replyTo ->
                val now = kotlinx.datetime.Clock.System.now().toEpochMilliseconds()
                when (val step = assembled.groupSender.sendShowcaseComment(current.channelId, current.postId, text, replyTo, now, prepared = body)) {
                    is io.tima.domain.chat.GroupSendStep.Sent -> io.tima.domain.chat.CommentStep.Written(step.messageId)
                    is io.tima.domain.chat.GroupSendStep.Duplicate -> io.tima.domain.chat.CommentStep.Written(step.messageId)
                    is io.tima.domain.chat.GroupSendStep.Offline -> io.tima.domain.chat.CommentStep.Offline(step.retryAfterMs)
                    is io.tima.domain.chat.GroupSendStep.Refused ->
                        if (step.reason == "comments_closed") io.tima.domain.chat.CommentStep.Closed
                        else io.tima.domain.chat.CommentStep.Refused(step.reason)
                    io.tima.domain.chat.GroupSendStep.Banned -> io.tima.domain.chat.CommentStep.Refused("banned")
                    is io.tima.domain.chat.GroupSendStep.SlowMode -> io.tima.domain.chat.CommentStep.Refused("slow_mode")
                    io.tima.domain.chat.GroupSendStep.UnknownKeyVersion -> io.tima.domain.chat.CommentStep.Refused("unknown_gk_version")
                }
            } else null,
        )
    }
    val commentsState by comments.state.collectAsState()
    val commentAuthors = (commentsState.entries + commentsState.replies.values.flatten()).map { it.authorId }.filter { it.isNotBlank() }.distinct()
    LaunchedEffect(commentAuthors) { if (commentAuthors.isNotEmpty()) people.want(commentAuthors) }
    LaunchedEffect(current) { comments.refresh() }
    LaunchedEffect(current, top) { if (top?.closed == true) comments.knownClosed() }
    var topReactions by remember(current) { mutableStateOf(top?.reactions ?: io.tima.domain.chat.Reactions()) }
    var topVote by remember(current) { mutableStateOf(top?.vote ?: 0) }
    // Оценки пришли с сервера позже открытия — в плашку.
    LaunchedEffect(fetchedTop) {
        fetchedTop?.let { topReactions = it.reactions; topVote = it.vote ?: 0 }
    }
    var rateOpen by remember(current) { mutableStateOf(false) }
    // Канал, а я не подписан — оценивать нельзя, вместо отказа — «Оценивают подписчики» (3а#).
    val channelOutside = current.kind == "channel" && sociumDesk.roleOf("channel", current.channelId) == null
    var askSubscribe by remember(current) { mutableStateOf(false) }
    // Редактор комментария (заказчик 2026-11-30): открыт — документ, с которого начат; `null` — закрыт.
    var commentEditor by remember(current) { mutableStateOf<io.tima.domain.chat.ComposedDoc?>(null) }
    // Системная «Назад» сначала закрывает редактор, «Оценку» и вопрос, потом окно (как в ленте канала, 6984c6fc).
    val commentsBack by androidx.compose.runtime.rememberUpdatedState<() -> Boolean>({
        when {
            commentEditor != null -> { commentEditor = null; true }
            rateOpen -> { rateOpen = false; true }
            askSubscribe -> { askSubscribe = false; true }
            else -> false
        }
    })
    DisposableEffect(Unit) {
        SystemBack.inner = { commentsBack() }
        onDispose { SystemBack.inner = null }
    }
    // Вложения (ПЛАН-(КВ), решение 1): та же скрепка, что у «мест, где пишется сообщение», — тело с фото,
    // файлом, голосовым, контактом, местом, ссылкой уходит комментарием. Файлы у группы — ссылкой на облако.
    val commentWords = Tima.words.socium
    val commentOffline = Tima.words.trouble.offline
    val commentUploads = remember(current) { SealedUploads({ network.media }) }
    val commentSink = remember(current) {
        BodySink(scope, commentUploads, current.kind, current.channelId, commentWords.threadPhoto,
            commentWords.contentVoice, commentOffline, { comments.say(it) }) { body, preview -> comments.sendBody(body, preview) }
    }
    val commentPanel = rememberPanelAttach(commentSink, filesByLink = current.kind == "group")
    val commentsCanAttach = !commentsState.closed && !commentsState.gone && commentsState.canWrite
    val commentClosedWord = Tima.words.comments.closed
    Box(Modifier.fillMaxSize()) {
    val editing = commentEditor
    if (editing != null) {
        // Тот же редактор, что у переписки, с той же «Вставкой»; документ уходит телом комментария, ответом —
        // если над строкой ввода стоит «Ответ: имя».
        CommentEditor(
            start = editing,
            environment = environment,
            scope = scope,
            uploads = commentUploads,
            filesByLink = current.kind == "group",
            desktop = platform == Platform.DESKTOP,
            sendFile = commentSink::sendFile,
            send = { body, preview ->
                if (comments.sendBody(body, preview)) {
                    comments.draft("")
                    null
                } else {
                    comments.state.value.let { s -> if (s.closed) commentClosedWord else s.trouble ?: commentOffline }
                }
            },
            onClose = { commentEditor = null },
        )
    } else {
    // До какого комментария дочитано — на телефоне (2026-12-09, 2а а): в следующий раз — с первого нового.
    // Отметок «прочитано» у комментариев нет, сервер не трогается.
    val seenKey = "comments.seen.${current.kind}:${current.channelId}:${current.postId}"
    var commentsSeen by remember(current) { mutableStateOf(-1L) }
    LaunchedEffect(current) {
        commentsSeen = runCatching { environment.settings.all().first()[seenKey]?.toLongOrNull() }.getOrNull() ?: 0L
    }
    val newestSeen by rememberUpdatedState(
        (commentsState.entries + commentsState.replies.values.flatten()).maxOfOrNull { it.place } ?: 0L,
    )
    DisposableEffect(current) {
        onDispose {
            val mark = newestSeen
            if (mark > 0) scope.launch { runCatching { environment.settings.put(seenKey, mark.toString()) } }
        }
    }
    CommentsScreen(
        seenUpTo = commentsSeen,
        state = commentsState,
        // Имя берётся из книги: экран её не читает сам, иначе у каждого
        // экрана завёлся бы свой способ звать человека.
        nameOf = { userId ->
            // Имени нет — «Без имени», а не пустота: строка без подписи читается как поломка списка. До 2027-01-01
            // здесь стоял обрывок номера — и у тех, кто себя назвал, но в книге не записан.
            bookDesk.feedNameOf(userId)?.takeIf { it.isNotBlank() } ?: nameless
        },
        onBack = { where = Where.Nothing },
        onDraft = comments::draft,
        onSend = comments::send,
        onReply = comments::reply,
        onCancelReply = comments::cancelReply,
        onToggle = comments::toggle,
        onMore = comments::more,
        // Свой комментарий канала убирается; у «Описания» убрать здесь нельзя.
        onDelete = if (current.kind == "channel") comments::remove else null,
        onCloseTrouble = comments::closeTrouble,
        count = top?.count,
        avatar = top?.title?.let { lettersOf(it) },
        // Шапка — в сущность к сообщению (заказчик 2026-12-09): запись канала — лента на ней; «Описание»
        // (сообщение уровня 0 группы, сообщества или канала) — окно «Описание». Под окном уже есть это
        // место — навигатор возвращает к нему, а не наращивает цепочку (Navigator.open).
        onHeader = {
            val name = top?.title?.takeIf { it.isNotBlank() }
                ?: sociumDesk.socialState.channels.firstOrNull { it.channelId == current.channelId }?.title
                ?: sociumDesk.socialState.mine.firstOrNull { it.groupId == current.channelId }?.title
                ?: sociumDesk.socialState.communities.firstOrNull { it.communityId == current.channelId }?.title
                ?: ""
            val toFeed = current.kind == "channel" && !current.fromShowcase
            Journal.note(LogCode.NAV, "комментарии: шапка", "к" to if (toFeed) "ленте" else "описанию")
            where = if (toFeed) Where.ChannelFeed(current.channelId, name, jumpTo = current.postId)
            else Where.Showcase(current.kind, current.channelId, name, jumpTo = current.postId)
        },
        avatarPicture = sociumDesk.entityAvatars["${current.kind}:${current.channelId}"]?.let { "tima-media://$it" },
        focus = current.focus,
        focusThread = current.focusThread,
        myId = session.userId,
        // У комментария «Описания» группы текста нет — он в теле сообщения.
        textOf = { e ->
            e.text.ifEmpty { e.body?.let { io.tima.core.encryption.TextBodyCodec.decodeLine(it)?.text }.orEmpty() }
        },
        // Тело с вложениями — оформленным, как сообщение группы; простой текст — строкой.
        richOf = { e -> e.body?.let { io.tima.core.encryption.TextBodyCodec.decodeLine(it)?.rich } },
        onAttach = if (commentsCanAttach) commentPanel.onAttach else null,
        attachItems = commentPanel.items,
        // Редактор — с тем, что набрано в строке ввода.
        onEditor = if (commentsCanAttach) ({
            commentEditor = io.tima.domain.chat.ComposedDoc(items = listOf(io.tima.domain.chat.ComposedItem.Text(commentsState.draft)))
        }) else null,
        // Под шапкой — плашка с оценками основного сообщения; здесь же его оценивают (решения 4, 11).
        top = if (top == null) null else ({
            io.tima.feature.chat.ReactionBand(
                reactions = topReactions,
                onEmotions = { if (channelOutside) askSubscribe = true else rateOpen = true },
                vote = if (top.vote != null) topVote else null,
                onVote = { v ->
                    if (channelOutside) {
                        askSubscribe = true
                    } else {
                        val was = topVote
                        topVote = v
                        scope.launch { if (!network.reactions.vote(current.channelId, current.postId, v)) topVote = was }
                    }
                },
                wrap = true,
            )
        }),
    )
    PanelAttachDialogs(commentPanel, commentSink, environment, commentUploads, scope)
    if (rateOpen) {
        io.tima.feature.chat.EmotionSheet(
            reactions = topReactions,
            onPick = { e ->
                val before = topReactions
                topReactions = before.with(e)
                scope.launch {
                    topReactions = network.reactions.react(current.kind, current.channelId, current.postId, e) ?: before
                }
            },
            onClose = { rateOpen = false },
        )
    }
    if (askSubscribe) {
        io.tima.feature.chat.SubscribeAsk(
            onSubscribe = {
                scope.launch {
                    val ok = network.channels.subscribe(current.channelId, true)
                    Journal.note(LogCode.NAV, "подписаться на канал", "откуда" to "комментарии", "итог" to ok.toString())
                    sociumDesk.social.refresh()
                }
            },
            onClose = { askSubscribe = false },
        )
    }
    }
    }
}
