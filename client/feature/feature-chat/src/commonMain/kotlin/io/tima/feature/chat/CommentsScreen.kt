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
) {
    val colors = Tima.colors
    val words = Tima.words
    val total = maxOf(count ?: 0, state.total)
    var menuFor by remember { mutableStateOf<CommentEntry?>(null) }
    val clipboard = LocalClipboardManager.current
    // Цвет полосы — по порядку появления автора, как в переписке группы.
    val order = remember(state.entries, state.replies) {
        val seen = LinkedHashMap<String, Int>()
        (state.entries + state.replies.values.flatten()).forEach { seen.getOrPut(it.authorId) { seen.size } }
        seen
    }
    val all = remember(state.entries, state.replies) {
        (state.entries + state.replies.values.flatten()).associateBy { it.postId }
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
                val scroll = rememberScrollState()
                // Координаты — вместе с высотой: тот же объект координат при выросшем вложении (ответы подгрузились)
                // состояния не меняет, и кнопка на полосе не перерисовалась бы, пока не прокрутят.
                var viewport by remember { mutableStateOf<Placed?>(null) }
                val nests = remember { mutableStateMapOf<Long, Placed>() }
                // К комментарию: где он на экране (по корню), раскрыто ли вложение, подсветка на миг — как у указателя.
                val spots = remember { mutableStateMapOf<Long, Float>() }
                var asked by remember(focus) { mutableStateOf(false) }
                var arrived by remember(focus) { mutableStateOf(false) }
                var lit by remember(focus) { mutableStateOf<Long?>(null) }
                LaunchedEffect(focus, state.loaded) {
                    if (focus == null || asked || !state.loaded) return@LaunchedEffect
                    asked = true
                    if (focusThread > 0 && focusThread != focus && focusThread !in state.open) onToggle(focusThread)
                }
                LaunchedEffect(focus, spots[focus], viewport) {
                    val target = focus ?: return@LaunchedEffect
                    val y = spots[target] ?: return@LaunchedEffect
                    val top = viewport?.y ?: return@LaunchedEffect
                    if (arrived) return@LaunchedEffect
                    arrived = true
                    scroll.animateScrollTo((scroll.value + y - top - FOCUS_MARGIN_PX).toInt().coerceAtLeast(0))
                    lit = target
                    kotlinx.coroutines.delay(FOCUS_LIT_MS)
                    lit = null
                }
                val spot: (Long) -> Modifier = { id ->
                    Modifier.onGloballyPositioned { if (it.isAttached) spots[id] = it.positionInRoot().y }
                        .background(if (lit == id) colors.text.copy(alpha = 0.06f) else androidx.compose.ui.graphics.Color.Transparent, RoundedCornerShape(12.dp))
                }
                Column(
                    Modifier.fillMaxSize().onGloballyPositioned { viewport = Placed.of(it) }.verticalScroll(scroll)
                        .padding(horizontal = TimaSpacing.about4, vertical = 14.dp).testTag("comments:list"),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    when {
                        state.gone -> EmptyArea(title = words.comments.postGone, explanation = words.comments.postGoneAbout)
                        state.entries.isEmpty() && state.loaded && state.closed -> EmptyArea(title = words.comments.closed)
                        state.entries.isEmpty() && state.loaded -> EmptyArea(title = words.comments.nobodyWroteYet)
                        state.entries.isEmpty() -> EmptyArea(title = words.comments.loading)
                        else -> state.entries.forEach { entry ->
                            Box(spot(entry.postId)) {
                                CommentBubble(
                                    entry = entry,
                                    name = nameOf(entry.authorId),
                                    mine = entry.authorId == myId && myId.isNotEmpty(),
                                    order = order[entry.authorId] ?: 0,
                                    text = textOf(entry),
                                    rich = richOf(entry),
                                    quote = null,
                                    onClick = { menuFor = entry },
                                )
                            }
                            val loaded = state.replies[entry.postId]
                            val replies = loaded?.size ?: entry.replies
                            val open = entry.postId in state.open
                            if (replies > 0 || open) {
                                Box(
                                    Modifier.offset(y = (-6).dp).clip(RoundedCornerShape(50))
                                        .background(if (open) repliesFill() else colors.surface)
                                        .clickable { onToggle(entry.postId) }
                                        .padding(horizontal = 11.dp, vertical = 4.dp)
                                        .testTag("comments:replies.${entry.postId}"),
                                ) {
                                    Caption(
                                        words.comments.replies(replies) + if (open) " ▴" else " ▾",
                                        fontSize = TimaType.sz6, weight = FontWeight.Bold, color = repliesInk(),
                                    )
                                }
                            }
                            if (open) {
                                Nest(
                                    thread = entry.postId,
                                    replies = loaded,
                                    onPlaced = { nests[entry.postId] = Placed.of(it) },
                                    onHide = { onToggle(entry.postId) },
                                ) { reply ->
                                    val target = all[reply.replyTo]
                                    Box(spot(reply.postId)) {
                                        CommentBubble(
                                            entry = reply,
                                            name = nameOf(reply.authorId),
                                            mine = reply.authorId == myId && myId.isNotEmpty(),
                                            order = order[reply.authorId] ?: 0,
                                            text = textOf(reply),
                                            rich = richOf(reply),
                                            // Ответ на ответ — с цитатой того, кому ответили; ответ на сам комментарий
                                            // цитаты не несёт: вложение и так говорит, к чему он.
                                            quote = target?.takeIf { it.postId != entry.postId }
                                                ?.let { "${nameOf(it.authorId)}: ${textOf(it).take(60)}" },
                                            onClick = { menuFor = reply },
                                        )
                                    }
                                }
                            } else {
                                nests.remove(entry.postId)
                            }
                        }
                    }
                    if (state.more && !state.gone) {
                        Chip(
                            words.comments.showMore,
                            kind = ChipKind.Quiet,
                            onClick = onMore,
                            modifier = Modifier.align(Alignment.CenterHorizontally).testTag("comments:more"),
                        )
                    }
                    // Закрытое обсуждение с уже написанным: старые видны, и это сказано словом.
                    if (state.closed && state.entries.isNotEmpty()) Tertiary(words.comments.closedButOldStay)
                }
                FoldButton({ scroll.value }, viewport, nests, state.open, onToggle)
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

/**
 * Координаты, высота и место на экране: новая высота (ответы подгрузились) или новое место (прокрутили) — новое
 * значение состояния, и кнопка на полосе пересчитывается по раскладке этого кадра, а не прошлого. Иначе после
 * остановки прокрутки она оставалась там, где её застал предпоследний кадр, — поверх плашки «скрыть ответы».
 */
private data class Placed(val coords: LayoutCoordinates, val height: Int, val y: Float) {
    companion object {
        fun of(c: LayoutCoordinates) = Placed(c, c.size.height, if (c.isAttached) c.positionInRoot().y else 0f)
    }
}

/** Подсветка комментария, к которому пришли, — как у указателя в переписке. */
private const val FOCUS_LIT_MS = 1600L

/** Отступ сверху до комментария, к которому прокрутили: видно и то, что над ним. */
private const val FOCUS_MARGIN_PX = 160f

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

/**
 * «↳ N ответов» и «скрыть ответы» — одним цветом (заказчик 2026-11-30): серая заливка, серые буквы. Заливка
 * непрозрачная — шар едет поверх пузырей, и полоса под плашкой не просвечивает.
 */
@Composable
private fun repliesFill() = Tima.colors.text.copy(alpha = 0.06f).compositeOver(Tima.colors.surface)

@Composable
private fun repliesInk() = Tima.colors.text.copy(alpha = 0.7f)

/**
 * Вложение: слева полоса до конца, отступ маленький — полоса и сразу ответ. Внизу — плашка «скрыть
 * ответы» на полосе; круглую, едущую внизу экрана, рисует [FoldButton].
 */
@Composable
private fun Nest(
    thread: Long,
    replies: List<CommentEntry>?,
    onPlaced: (LayoutCoordinates) -> Unit,
    onHide: () -> Unit,
    item: @Composable (CommentEntry) -> Unit,
) {
    val colors = Tima.colors
    val line = colors.text.copy(alpha = 0.35f)
    Column(
        Modifier.fillMaxWidth().offset(y = (-6).dp).onGloballyPositioned(onPlaced)
            .drawBehind {
                val x = (LINE_COLUMN / 2 - PAIR_SHIFT).toPx()
                drawLine(line, Offset(x, 0f), Offset(x, size.height - 20.dp.toPx()), strokeWidth = 2.dp.toPx())
            }
            .testTag("comments:nest.$thread"),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.padding(start = LINE_COLUMN, top = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (replies == null) {
                Tertiary(Tima.words.comments.loading)
            } else {
                replies.forEach { item(it) }
            }
        }
        Row(
            Modifier.offset(x = -PAIR_SHIFT).height(FOLD_SIZE).clip(RoundedCornerShape(50)).background(repliesFill())
                .clickable(onClick = onHide).padding(start = 10.dp, end = 14.dp).testTag("comments:hide.$thread"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Caption("▴", fontSize = TimaType.sz5, weight = FontWeight.Bold, color = repliesInk())
            Caption(Tima.words.comments.hideReplies, fontSize = TimaType.sz5, weight = FontWeight.Bold, color = repliesInk())
        }
    }
}

/**
 * Круглая «скрыть ответы» на полосе: видна, пока вложение уходит за нижний край экрана, и стоит
 * внизу экрана — едет за ответами. Когда конец вложения на экране, её нет: там своя плашка с текстом.
 */
@Composable
private fun FoldButton(
    scrolled: () -> Int,
    viewport: Placed?,
    nests: Map<Long, Placed>,
    open: Set<Long>,
    onToggle: (Long) -> Unit,
) {
    if (scrolled() < 0) return // прокрутку читаем здесь: перерисовывается только кнопка
    val view = viewport?.coords?.takeIf { it.isAttached } ?: return
    val density = LocalDensity.current
    val colors = Tima.colors
    val height = view.size.height.toFloat()
    val size = with(density) { FOLD_SIZE.toPx() }
    val margin = with(density) { FOLD_MARGIN.toPx() }
    val edge = height - margin - size
    val crossing = nests.entries.firstOrNull { (id, placed) ->
        val c = placed.coords
        if (id !in open || !c.isAttached) return@firstOrNull false
        val top = view.localPositionOf(c, Offset.Zero).y
        val rest = top + c.size.height - size
        top < edge && rest > edge
    } ?: return
    val left = with(density) { (TimaSpacing.about4 + LINE_COLUMN / 2 - FOLD_SIZE / 2 - PAIR_SHIFT).roundToPx() }
    Box(
        Modifier.offset { IntOffset(left, edge.toInt()) }.size(FOLD_SIZE).clip(CircleShape).background(repliesFill())
            // Рамка — как у пузыря: светлый шар поверх светлого пузыря иначе теряется.
            .border(1.dp, colors.border, CircleShape)
            .clickable { onToggle(crossing.key) }.testTag("comments:fold"),
        contentAlignment = Alignment.Center,
    ) {
        Caption("▴", fontSize = TimaType.sz4, weight = FontWeight.Bold, color = repliesInk())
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
                quote?.let { q ->
                    Row(Modifier.background(colors.functional, RoundedCornerShape(6.dp)).padding(end = 8.dp)) {
                        Box(Modifier.width(3.dp).height(18.dp).background(colors.border))
                        Caption(q, modifier = Modifier.padding(start = 6.dp), fontSize = TimaType.sz6, lineOne = true,
                            color = colors.text.copy(alpha = 0.7f))
                    }
                }
                // Оформленное тело — тем же рисованием, что сообщение группы: фото, файл, голосовое (решение 1).
                if (rich != null) ProvidePlace(TextPlace.MESSAGES) { RichBody(rich, Modifier.widthIn(max = 260.dp)) }
                else Caption(text)
            }
        }
    }
}

/** Одна-две буквы для аватара. */
private fun initials(name: String): String =
    name.trim().split(" ").filter { it.isNotBlank() }.take(2)
        .joinToString("") { it.take(1).uppercase() }.ifEmpty { "?" }
