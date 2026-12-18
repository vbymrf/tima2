package io.tima.feature.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import io.tima.core.ui.Bubble
import io.tima.core.ui.Caption
import io.tima.core.ui.Chip
import io.tima.core.ui.ChipKind
import io.tima.core.ui.EmptyArea
import io.tima.core.ui.IconButton
import io.tima.core.ui.SubwindowHeader
import io.tima.core.ui.Tertiary
import io.tima.core.ui.Tima
import io.tima.core.ui.TimaSpacing
import androidx.compose.ui.graphics.compositeOver
import io.tima.core.ui.TimaType
import io.tima.core.ui.Trouble
import io.tima.core.ui.authorStrip
import io.tima.core.ui.ProvidePlace
import io.tima.core.ui.TextPlace
import io.tima.core.ui.words
import io.tima.domain.chat.CommentEntry

/**
 * Окно «Комментарии» (ADR-0024; ПЛАН-(КВ)-КОММЕНТАРИЕВ-И-ВЕТОК; макет `пробы-комментарии/плашка.html`).
 *
 * Одно окно на всё: комментарии к записи канала, к сообщению «Описания» и ветка сообщения группы.
 *
 * **Шапка** (решение 3): «назад», аватар сущности, «Комментарии», второй строкой — сколько всего,
 * вместе с ответами (решение 7). **Под шапкой** — плашка с оценками основного сообщения ([top]):
 * здесь же его оценивают (решение 4). Самого сообщения в окне нет (решение 11).
 *
 * **Комментарии — пузыри группы** (решение 1): имя, аватар, полоса автора, время; свои — справа.
 * Комментарии не оцениваются. Нажатие — меню: «Ответить», «Скопировать текст», «Удалить» (своё).
 *
 * **Одно вложение** (решения 5, 6). Под комментарием с ответами — «↳ N ответов»; нажатие раскрывает
 * ответы на месте. Слева от них — полоса до конца вложения, отступ маленький: полоса и сразу ответ.
 * Внизу вложения — плашка «скрыть ответы»; пока последний ответ не на экране, она круглая и едет по
 * полосе внизу экрана, догнала последний ответ — снова плашка с текстом.
 *
 * **Ветка** (решение 34): ответили на ответ — комментарий с ответами стоит одним блоком на месте последнего сообщения:
 * «Ветка · N сообщений», строка из первого, последнее целиком. Нажатие раскрывает ветку здесь же.
 */
@Composable
fun CommentsScreen(
    state: CommentsState,
    nameOf: (String) -> String,
    onBack: () -> Unit,
    onDraft: (String) -> Unit,
    onSend: () -> Unit,
    /** «Ответить» в меню комментария. */
    onReply: (CommentEntry) -> Unit,
    modifier: Modifier = Modifier,
    title: String? = null,
    /** Сколько всего, если известно снаружи (у записи); больше из двух — с хранилищем. */
    count: Int? = null,
    /** Аватар сущности в шапке: буквы и картинка по номеру файла. */
    avatar: String? = null,
    avatarPicture: String? = null,
    /** Мой номер: свои пузыри — справа, «Удалить» — у своих. */
    myId: String = "",
    /** Текст пузыря; у комментария «Описания» группы текст — в теле. */
    textOf: (CommentEntry) -> String = { it.text },
    /** Тело оформленным — фото, файлы, голосовое (решение 1); `null` — текстом. */
    richOf: (CommentEntry) -> io.tima.domain.chat.RichContent? = { null },
    /** Скрепка строки ввода — вложения в комментарии; `null` — только текст. */
    onAttach: ((AttachItem) -> Unit)? = null,
    /** Кнопка редактора в строке ввода (заказчик 2026-11-30: «Добавь редактор для комментариев»); `null` — нет. */
    onEditor: (() -> Unit)? = null,
    /**
     * Нажатие на шапку (аватар, «Комментарии», число) — в сущность к сообщению, под которым комментарии (заказчик
     * 2026-12-09); `null` — шапка не нажимается.
     */
    onHeader: (() -> Unit)? = null,
    attachItems: List<AttachItem> = AttachItem.entries,
    onToggle: (Long) -> Unit = {},
    onMore: () -> Unit = {},
    onCancelReply: () -> Unit = {},
    onDelete: ((CommentEntry) -> Unit)? = null,
    onCloseTrouble: () -> Unit = {},
    /** Плашка с оценками основного сообщения — под шапкой. */
    top: (@Composable () -> Unit)? = null,
    /**
     * К этому комментарию (заказчик 2026-12-09: «переход точно такой же, как по указателю… если он вложен — раскрываем
     * ответы и так же подсвечивается»): [focusThread] — комментарий верхнего уровня, чьё вложение раскрыть; 0 — не нужно
     * или неизвестно. `null` — без перехода.
     */
    focus: Long? = null,
    focusThread: Long = 0,
    /**
     * До какого комментария дочитано на этом телефоне (2а а): 0 — первый раз, открыть сверху; иначе — с первого нового,
     * над ним черта «Новые комментарии»; нового нет — внизу. Отметок «прочитано» у комментариев нет — помнит телефон.
     * −1 — ещё не прочитано с телефона: место открытия ждёт.
     */
    seenUpTo: Long = 0,
) {
    val colors = Tima.colors
    val words = Tima.words
    val total = maxOf(count ?: 0, state.total)
    var menuFor by remember { mutableStateOf<CommentEntry?>(null) }
    val clipboard = LocalClipboardManager.current
    // Цвет полосы — по порядку появления автора, как в переписке группы.
    val order = remember(state.entries, state.replies) {
        val seen = LinkedHashMap<String, Int>()
        (state.entries + state.replies.values.flatten() + state.entries.mapNotNull { it.last }).forEach { seen.getOrPut(it.authorId) { seen.size } }
        seen
    }

    Box(modifier.fillMaxSize().background(colors.surface)) {
        Column(Modifier.fillMaxSize()) {
            SubwindowHeader(
                title = title ?: words.comments.comments,
                onBack = onBack,
                caption = if (state.loaded || total > 0) words.comments.count(total) else words.comments.loading,
                avatar = avatar,
                avatarPicture = avatarPicture,
                onPerson = onHeader,
            )
            top?.invoke()
            state.trouble?.let {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(TimaSpacing.about4),
                    horizontalArrangement = Arrangement.spacedBy(TimaSpacing.about2),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Trouble(it)
                    Chip(Tima.words.common.hide, kind = ChipKind.Quiet, onClick = onCloseTrouble)
                }
            }

            Box(Modifier.weight(1f).fillMaxWidth()) {
                when {
                    state.gone -> EmptyArea(title = words.comments.postGone, explanation = words.comments.postGoneAbout)
                    state.entries.isEmpty() && state.loaded && state.closed -> EmptyArea(title = words.comments.closed)
                    state.entries.isEmpty() && state.loaded -> EmptyArea(title = words.comments.nobodyWroteYet)
                    state.entries.isEmpty() -> EmptyArea(title = words.comments.loading)
                    else -> CommentsFeed(
                        state = state, nameOf = nameOf, myId = myId, order = order, textOf = textOf, richOf = richOf,
                        onMenu = { menuFor = it }, onToggle = onToggle, onMore = onMore,
                        seenUpTo = seenUpTo, focus = focus, focusThread = focusThread,
                    )
                }
            }

            when {
                state.gone -> Unit
                state.closed -> Tertiary(
                    words.comments.closed,
                    modifier = Modifier.fillMaxWidth().background(colors.functional).padding(TimaSpacing.about4),
                )
                !state.canWrite -> Tertiary(
                    words.comments.onlyMembers,
                    modifier = Modifier.fillMaxWidth().background(colors.functional).padding(TimaSpacing.about4),
                )
                else -> Column(Modifier.fillMaxWidth()) {
                    state.replyTo?.let { target ->
                        Row(
                            Modifier.fillMaxWidth().background(colors.functional).padding(start = TimaSpacing.about4, end = 4.dp)
                                .testTag("comments:reply-bar"),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Caption(
                                words.comments.answerTo(nameOf(target.authorId)),
                                modifier = Modifier.weight(1f), fontSize = TimaType.sz5, weight = FontWeight.Bold, lineOne = true,
                            )
                            IconButton(glyph = "✕", onClick = onCancelReply)
                        }
                    }
                    InputLine(
                        typed = state.draft, onSet = onDraft, onSend = onSend, onEditor = onEditor,
                        onAttach = onAttach, attachItems = attachItems,
                    )
                }
            }
        }

        menuFor?.let { entry ->
            val mine = entry.authorId == myId && myId.isNotEmpty()
            val actions = buildList {
                // Прежний комментарий «Описания» группы (номер со знаком минус) — не сообщение группы: ответить на него
                // ответом ветки нельзя, сервер такого «на что ответили» не примет.
                if (!state.closed && !state.gone && state.canWrite && entry.postId > 0) add(CommentAction.Reply)
                add(CommentAction.Copy)
                if (mine && onDelete != null) add(CommentAction.Delete)
            }
            ChoiceSheet(
                title = "«" + textOf(entry).replace('\n', ' ').take(90) + "»",
                items = actions.map {
                    Choice(
                        when (it) {
                            CommentAction.Reply -> words.comments.reply
                            CommentAction.Copy -> words.comments.copyText
                            CommentAction.Delete -> words.comments.delete
                        },
                    )
                },
                empty = "",
                onPick = { i ->
                    menuFor = null
                    when (actions[i]) {
                        CommentAction.Reply -> onReply(entry)
                        CommentAction.Copy -> clipboard.setText(AnnotatedString(textOf(entry)))
                        CommentAction.Delete -> onDelete?.invoke(entry)
                    }
                },
                onCancel = { menuFor = null },
            )
        }
    }
}

private enum class CommentAction { Reply, Copy, Delete }

/** Ширина колонки полосы: полоса посередине, кнопка — по ней. */
private val LINE_COLUMN = 30.dp
private val FOLD_SIZE = 30.dp
private val FOLD_MARGIN = 12.dp

/**
 * Полоса и шар сдвинуты влево парой (заказчик 2026-11-30: «смести линию и шар левее — уменьши отступ такой же, как между
 * сообщением и шаром»): шар стоял в поле ленты (16) вплотную к ответу; сдвиг на половину поля — от края экрана до шара
 * столько же, сколько от шара до ответа. Ответы на месте.
 */
private val PAIR_SHIFT = TimaSpacing.about4 / 2

/** Цвет полосы вложения. */
@Composable
private fun nestLine() = Tima.colors.text.copy(alpha = 0.35f)

/**
 * «↳ N ответов» и «скрыть ответы» — одним цветом (заказчик 2026-11-30): серая заливка, серые буквы. Заливка
 * непрозрачная — шар едет поверх пузырей, и полоса под плашкой не просвечивает.
 */
@Composable
private fun repliesFill() = Tima.colors.text.copy(alpha = 0.06f).compositeOver(Tima.colors.surface)

@Composable
private fun repliesInk() = Tima.colors.text.copy(alpha = 0.7f)

/**
 * Рамка пузыря «↳ N ответов», «скрыть ответы» и шара — цветом полосы (заказчик 2026-12-10: «сделать пузырь для
 * „N ответов“ и „скрыть ответы“ цветом полосы… имеется в виду рамку пузыря сделать, а не поменять цвет его»). Полоса
 * начинается у «N ответов» и кончается у «скрыть ответы» — рамка того же цвета; заливка прежняя.
 */
private val REPLIES_FRAME = 1.dp

/**
 * Строка ленты комментариев: комментарий верхнего уровня, «↳ N ответов», свёрнутая ветка, ответ во вложении, «загрузка», «скрыть
 * ответы», «Показать ещё», приписка «обсуждение закрыто». Вложение — строками той же ленты, а не колонкой внутри:
 * список общий ([FeedList]), и прокрутка, переход и «вниз» у комментариев те же, что у ленты.
 */
internal sealed interface CommentRow {
    val key: String

    data class Top(val entry: CommentEntry) : CommentRow { override val key = "c:${entry.postId}" }
    data class Toggle(val entry: CommentEntry, val count: Int, val open: Boolean) : CommentRow { override val key = "t:${entry.postId}" }
    /** Свёрнутая ветка одним блоком; [count] — сообщений вместе с первым, [quote] — на что ответили последним, если не на первое. */
    data class Branch(val entry: CommentEntry, val last: CommentEntry, val count: Int, val quote: CommentEntry?) : CommentRow {
        override val key = branchKey(entry.postId)
    }
    data class Reply(val entry: CommentEntry, val thread: Long, val quote: CommentEntry?) : CommentRow { override val key = "c:${entry.postId}" }
    data class Loading(val thread: Long) : CommentRow { override val key = "l:$thread" }
    data class Hide(val thread: Long) : CommentRow { override val key = "h:$thread" }
    data object More : CommentRow { override val key = "more" }
    data object ClosedNote : CommentRow { override val key = "closed" }
}

/** Ключ свёрнутой ветки. */
private fun branchKey(id: Long) = "b:$id"

/** Ключ строки, с которой начинается комментарий верхнего уровня: свёрнутая ветка — своя. */
internal fun topKey(entry: CommentEntry, state: CommentsState): String =
    if (entry.last != null && entry.postId !in state.open) branchKey(entry.postId) else "c:${entry.postId}"

/** Строки ленты из состояния — сверху вниз. */
internal fun commentRows(state: CommentsState): List<CommentRow> {
    val all = (state.entries + state.replies.values.flatten()).associateBy { it.postId }
    val out = mutableListOf<CommentRow>()
    for (entry in state.entries) {
        val loaded = state.replies[entry.postId]
        val open = entry.postId in state.open
        val count = loaded?.size ?: entry.replies
        val last = entry.last
        if (last != null && !open) {
            out += CommentRow.Branch(entry, last, count + 1, all[last.replyTo]?.takeIf { it.postId != entry.postId })
            continue
        }
        out += CommentRow.Top(entry)
        if (count > 0 || open) out += CommentRow.Toggle(entry, count, open)
        if (open) {
            if (loaded == null) out += CommentRow.Loading(entry.postId)
            else loaded.forEach { r ->
                // Ответ на ответ — с цитатой того, кому ответили; ответ на сам комментарий цитаты не несёт.
                out += CommentRow.Reply(r, entry.postId, all[r.replyTo]?.takeIf { it.postId != entry.postId })
            }
            out += CommentRow.Hide(entry.postId)
        }
    }
    if (state.more && !state.gone) out += CommentRow.More
    if (state.closed && state.entries.isNotEmpty()) out += CommentRow.ClosedNote
    return out
}

/**
 * Лента комментариев на общем списке ([FeedList], ПЛАН-(КВ) 30): с чего открыть (2а а — с первого нового, первый раз —
 * сверху, нового нет — внизу), к своему после отправки, к комментарию «как по указателю» (из «Ответов»), «вниз»; поверх —
 * шар «скрыть ответы», пока вложение уходит за нижний край.
 */
@Composable
private fun CommentsFeed(
    state: CommentsState,
    nameOf: (String) -> String,
    myId: String,
    order: Map<String, Int>,
    textOf: (CommentEntry) -> String,
    richOf: (CommentEntry) -> io.tima.domain.chat.RichContent?,
    onMenu: (CommentEntry) -> Unit,
    onToggle: (Long) -> Unit,
    onMore: () -> Unit,
    seenUpTo: Long,
    focus: Long?,
    focusThread: Long,
) {
    val words = Tima.words
    val colors = Tima.colors
    val rows = remember(state.entries, state.replies, state.open, state.more, state.closed, state.gone) { commentRows(state) }
    val keys = remember(rows) { rows.map { it.key } }
    // С первого нового: страницы верхнего уровня дочитываются до него (или до конца — тогда внизу).
    // Ветка с новым сообщением — новая: её место — последнее сообщение.
    val wantNew = seenUpTo > 0 && focus == null
    val firstNew = if (wantNew) state.entries.firstOrNull { it.place > seenUpTo } else null
    LaunchedEffect(state.entries.size, state.more, state.loadingMore, wantNew) {
        if (wantNew && firstNew == null && state.more && !state.loadingMore) onMore()
    }
    // К комментарию из «Ответов»: вложение или ветка раскрывается один раз. Ветка стоит на месте последнего сообщения и
    // может быть на следующей странице — страницы дочитываются до неё.
    var asked by remember(focus) { mutableStateOf(false) }
    LaunchedEffect(focus, state.loaded, state.entries.size, state.loadingMore) {
        if (focus == null || asked || !state.loaded) return@LaunchedEffect
        val top = state.entries.firstOrNull { it.postId == (focusThread.takeIf { t -> t > 0 } ?: focus) }
        if (top == null && state.more) {
            if (!state.loadingMore) onMore()
            return@LaunchedEffect
        }
        asked = true
        val nested = focusThread > 0 && focusThread != focus
        if ((nested || top?.last != null) && (top?.postId ?: focusThread) !in state.open) onToggle(top?.postId ?: focusThread)
    }
    // Моё — «Вы», как в блоке ответа переписки (заказчик 2026-12-18).
    val you = words.socium.you
    val quoted: (CommentEntry) -> String = { e ->
        "${if (e.authorId == myId && myId.isNotEmpty()) you else nameOf(e.authorId)}: ${textOf(e).replace('\n', ' ').take(60)}"
    }
    FeedList(
        keys = keys,
        modifier = Modifier.fillMaxSize().testTag("comments:list"),
        ready = seenUpTo >= 0 && state.loaded && (!wantNew || firstNew != null || !state.more),
        openAt = firstNew?.let { topKey(it, state) },
        openAtBottom = wantNew && firstNew == null,
        newBefore = firstNew?.let { topKey(it, state) },
        newLabel = words.comments.newComments,
        focus = focus?.let { "c:$it" },
        follow = state.sentId.takeIf { it != 0L }?.let { "c:$it" },
        followSeq = state.sentSeq,
        padding = PaddingValues(horizontal = TimaSpacing.about4, vertical = 14.dp),
        overlay = { list -> FoldOverlay(list, rows, onToggle) },
    ) { i, lit ->
        val litBg = Modifier.background(if (lit) colors.text.copy(alpha = 0.06f) else androidx.compose.ui.graphics.Color.Transparent, RoundedCornerShape(12.dp))
        when (val row = rows[i]) {
            is CommentRow.Top -> Box(litBg.padding(bottom = 10.dp)) {
                CommentBubble(
                    entry = row.entry, name = nameOf(row.entry.authorId),
                    mine = row.entry.authorId == myId && myId.isNotEmpty(), order = order[row.entry.authorId] ?: 0,
                    text = textOf(row.entry), rich = richOf(row.entry), quote = null, onClick = { onMenu(row.entry) },
                )
            }
            is CommentRow.Toggle -> Box(Modifier.padding(bottom = 10.dp)) {
                NestPill(
                    // Раскрытая ветка подписана так же, как свёрнутая: это та же ветка.
                    if (row.entry.last != null) words.comments.branch(row.count + 1) else words.comments.replies(row.count),
                    open = row.open, tag = "comments:replies.${row.entry.postId}", modifier = Modifier.offset(y = (-6).dp),
                ) { onToggle(row.entry.postId) }
            }
            is CommentRow.Branch -> androidx.compose.foundation.layout.Column(
                litBg.clickable { onToggle(row.entry.postId) }.padding(bottom = 10.dp).testTag("comments:branch.${row.entry.postId}"),
            ) {
                NestPill(words.comments.branch(row.count), open = false, tag = "comments:replies.${row.entry.postId}") { onToggle(row.entry.postId) }
                // Полоса связывает блок: от «Ветка · N» через строку первого сообщения до последнего.
                NestLine(row.entry.postId) {
                    // Аватар последнего выступает над его пузырём вверх — место под него, иначе он ложится на строку.
                    Box(Modifier.padding(top = 8.dp, bottom = 12.dp)) { QuoteLine(quoted(row.entry)) }
                }
                NestLine(row.entry.postId) {
                    Box(Modifier.padding(vertical = 6.dp)) {
                        CommentBubble(
                            entry = row.last, name = nameOf(row.last.authorId),
                            mine = row.last.authorId == myId && myId.isNotEmpty(), order = order[row.last.authorId] ?: 0,
                            text = textOf(row.last), rich = richOf(row.last), quote = row.quote?.let(quoted),
                            onClick = { onToggle(row.entry.postId) },
                        )
                    }
                }
            }
            is CommentRow.Reply -> NestLine(row.thread) {
                Box(litBg.padding(vertical = 6.dp)) {
                    CommentBubble(
                        entry = row.entry, name = nameOf(row.entry.authorId),
                        mine = row.entry.authorId == myId && myId.isNotEmpty(), order = order[row.entry.authorId] ?: 0,
                        text = textOf(row.entry), rich = richOf(row.entry),
                        quote = row.quote?.let(quoted),
                        onClick = { onMenu(row.entry) },
                    )
                }
            }
            is CommentRow.Loading -> NestLine(row.thread) {
                Box(Modifier.padding(vertical = 8.dp)) { Tertiary(words.comments.loading) }
            }
            is CommentRow.Hide -> Box(Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 14.dp).testTag("comments:nest.end.${row.thread}")) {
                // Полоса доходит до плашки «скрыть ответы».
                val line = nestLine()
                Box(
                    Modifier.matchParentSize().drawBehind {
                        val x = (LINE_COLUMN / 2 - PAIR_SHIFT).toPx()
                        drawLine(line, Offset(x, 0f), Offset(x, 10.dp.toPx()), strokeWidth = 2.dp.toPx())
                    },
                )
                Row(
                    Modifier.offset(x = -PAIR_SHIFT).height(FOLD_SIZE).clip(RoundedCornerShape(50)).background(repliesFill())
                        .border(REPLIES_FRAME, nestLine(), RoundedCornerShape(50))
                        .clickable { onToggle(row.thread) }.padding(start = 10.dp, end = 14.dp).testTag("comments:hide.${row.thread}"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Caption("▴", fontSize = TimaType.sz5, weight = FontWeight.Bold, color = repliesInk())
                    Caption(words.comments.hideReplies, fontSize = TimaType.sz5, weight = FontWeight.Bold, color = repliesInk())
                }
            }
            CommentRow.More -> Box(Modifier.fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                Chip(words.comments.showMore, kind = ChipKind.Quiet, onClick = onMore, modifier = Modifier.testTag("comments:more"))
            }
            // Закрытое обсуждение с уже написанным: старые видны, и это сказано словом.
            CommentRow.ClosedNote -> Box(Modifier.padding(vertical = 8.dp)) { Tertiary(words.comments.closedButOldStay) }
        }
    }
}

/** «↳ N ответов» и «Ветка · N сообщений» — пузырём с рамкой цвета полосы (решение 32). */
@Composable
private fun NestPill(text: String, open: Boolean, tag: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier.clip(RoundedCornerShape(50))
            .background(if (open) repliesFill() else Tima.colors.surface)
            .border(REPLIES_FRAME, nestLine(), RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 4.dp)
            .testTag(tag),
    ) {
        Caption(text + if (open) " ▴" else " ▾", fontSize = TimaType.sz6, weight = FontWeight.Bold, color = repliesInk())
    }
}

/** Чьё сообщение и что в нём — одной строкой: цитата в ответе на ответ и начало свёрнутой ветки. */
@Composable
private fun QuoteLine(text: String) {
    val colors = Tima.colors
    Row(Modifier.background(colors.functional, RoundedCornerShape(6.dp)).padding(end = 8.dp)) {
        Box(Modifier.width(3.dp).height(18.dp).background(colors.border))
        Caption(text, modifier = Modifier.padding(start = 6.dp), fontSize = TimaType.sz6, lineOne = true, color = colors.text.copy(alpha = 0.7f))
    }
}

/** Строка вложения: слева полоса через всю строку — строки вложения встают одной полосой, ответ — правее неё. */
@Composable
private fun NestLine(thread: Long, content: @Composable () -> Unit) {
    val line = nestLine()
    Box(
        Modifier.fillMaxWidth().drawBehind {
            val x = (LINE_COLUMN / 2 - PAIR_SHIFT).toPx()
            drawLine(line, Offset(x, 0f), Offset(x, size.height), strokeWidth = 2.dp.toPx())
        }.testTag("comments:nest.$thread"),
    ) {
        Box(Modifier.padding(start = LINE_COLUMN)) { content() }
    }
}

/**
 * Круглая «скрыть ответы» на полосе: видна, пока строки раскрытого вложения на экране, а его плашка «скрыть ответы» — ниже
 * края; стоит внизу экрана. По строкам общего списка, а не по координатам колонки.
 */
@Composable
private fun androidx.compose.foundation.layout.BoxScope.FoldOverlay(
    list: androidx.compose.foundation.lazy.LazyListState,
    rows: List<CommentRow>,
    onToggle: (Long) -> Unit,
) {
    val thread by remember(rows) {
        derivedStateOf {
            val visible = list.layoutInfo.visibleItemsInfo.map { it.index }.toSet()
            val lastVisible = visible.maxOrNull() ?: return@derivedStateOf null
            rows.withIndex().firstOrNull { (i, row) ->
                row is CommentRow.Reply && i in visible &&
                    rows.indexOfFirst { it is CommentRow.Hide && it.thread == row.thread }.let { h -> h > lastVisible }
            }?.let { (_, row) -> (row as CommentRow.Reply).thread }
        }
    }
    val colors = Tima.colors
    thread?.let { t ->
        Box(
            Modifier.align(Alignment.BottomStart)
                .padding(start = TimaSpacing.about4 + LINE_COLUMN / 2 - FOLD_SIZE / 2 - PAIR_SHIFT, bottom = FOLD_MARGIN)
                .size(FOLD_SIZE).clip(CircleShape).background(repliesFill())
                // Рамка — цветом полосы, как у «скрыть ответы»: светлый шар поверх светлого пузыря иначе теряется.
                .border(REPLIES_FRAME, nestLine(), CircleShape)
                .clickable { onToggle(t) }.testTag("comments:fold"),
            contentAlignment = Alignment.Center,
        ) {
            Caption("▴", fontSize = TimaType.sz4, weight = FontWeight.Bold, color = repliesInk())
        }
    }
}

/** Пузырь комментария — тот же, что у сообщения группы: имя, аватар, полоса автора, время. */
@Composable
private fun CommentBubble(
    entry: CommentEntry,
    name: String,
    mine: Boolean,
    order: Int,
    text: String,
    rich: io.tima.domain.chat.RichContent?,
    quote: String?,
    onClick: () -> Unit,
) {
    val colors = Tima.colors
    Row(
        Modifier.fillMaxWidth().testTag("comments:bubble.${entry.postId}"),
        horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start,
    ) {
        Bubble(
            my = mine,
            modifier = Modifier.widthIn(max = 290.dp),
            author = name,
            avatar = initials(name),
            strip = authorStrip(order, owner = false),
            bottom = { Caption(time(entry.atMs), fontSize = TimaType.sz6, color = colors.text.copy(alpha = 0.62f)) },
            surface = Modifier.clickable(onClick = onClick),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                quote?.let { QuoteLine(it) }
                // Оформленное тело — тем же рисованием, что сообщение группы: фото, файл, голосовое (решение 1).
                if (rich != null) ProvidePlace(TextPlace.MESSAGES) { RichBody(rich, Modifier.widthIn(max = 260.dp)) }
                // Простой текст — как в переписке: адрес уходит под текст кнопкой, ссылка на сущность — карточкой (302, 2б а).
                else PlainWithLinks(text)
            }
        }
    }
}

/** Одна-две буквы для аватара. */
private fun initials(name: String): String =
    name.trim().split(" ").filter { it.isNotBlank() }.take(2)
        .joinToString("") { it.take(1).uppercase() }.ifEmpty { "?" }
