package io.tima.feature.group

import io.tima.core.ui.TextPlace
import io.tima.core.ui.ProvidePlace
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.tima.core.ui.Avatar
import io.tima.core.ui.Button
import io.tima.core.ui.Caption
import io.tima.core.ui.CheckMark
import io.tima.core.ui.Counter
import io.tima.core.ui.Field
import io.tima.core.ui.ListLine
import io.tima.core.ui.Name
import io.tima.core.ui.Secondary
import io.tima.core.ui.SubwindowHeader
import io.tima.core.ui.Tertiary
import io.tima.core.ui.Tima
import io.tima.core.ui.TimaSpacing
import io.tima.core.ui.TimaType
import io.tima.core.ui.words
import io.tima.domain.chat.EntityKind
import io.tima.domain.chat.EntityReach
import io.tima.domain.chat.EntityType
import io.tima.domain.chat.ThreadMessage
import io.tima.domain.chat.ThreadRow
import io.tima.domain.chat.ThreadStep

/** Метки переписки с сущностью — для сценариев. */
object ThreadTags {
    const val ROW = "answers:row"
    /** Строка «Ответ на ваш комментарий» (ПЛАН-(КВ)). */
    const val REPLY = "answers:reply"
    /** Значки «к чему строка» (2026-12-09): комментарии и переписка. */
    const val BADGE_COMMENTS = "answers:badge.comments"
    const val BADGE_THREAD = "answers:badge.thread"
    const val INPUT = "thread:input"
    const val SEND = "thread:send"
    const val APPEAL = "appeals:row"
    const val ACCEPT = "appeals:accept"
    const val BLOCK = "thread:block"
    const val PHOTO = "thread:photo"
    const val FILE = "thread:file"
    const val EDITOR = "thread:editor"
}

/** Разделы «Ответов» (заказчик 2026-12-09, 1а): всё вместе, ответы на мои комментарии, переписки с сущностями. */
enum class AnswersSection(val tag: String) {
    All("answers:section:all"),
    Replies("answers:section:replies"),
    Threads("answers:section:threads"),
}

/** Ответы в одной сущности — одной строкой (2026-12-09): последний ответ, сколько всего, сколько новых. */
data class ReplyGroup(
    val last: io.tima.domain.chat.CommentReplyRow, val count: Int, val fresh: Int,
    /** Есть комментарии к записям моей Стены (ПЛАН-(ОЛ) Р23): тогда это «N комментариев», а не «Ответили N». */
    val wall: Boolean = false,
)

/**
 * Свести ответы по сущности (заказчик 2026-12-09: «нужно иметь одну запись на сущность в списке Общение Ответы для
 * комментариев, но при нажатии отобразить всё, что есть»; прежде — строка на сообщение): наверху — где ответили позже
 * всех. Новые — пришедшие позже [seenMs] («Ответы просмотрены до», хранится на устройстве); считает телефон.
 */
fun groupReplies(replies: List<io.tima.domain.chat.CommentReplyRow>, seenMs: Long): List<ReplyGroup> =
    replies.groupBy { it.kind to it.entityId }.values
        .map { list -> ReplyGroup(list.maxBy { it.atMs }, list.size, list.count { it.atMs > seenMs }, wall = list.any { it.wall }) }
        .sortedByDescending { it.last.atMs }

/** Что это за ответ, одной строкой: на комментарий, новое в его ветке, в переписке группы или упоминание там (ПЛАН-(УО)). */
internal fun replyAbout(r: io.tima.domain.chat.CommentReplyRow, words: io.tima.core.words.Words): String = when {
    r.mention -> words.notices.mentionedYou
    r.inChat -> words.notices.repliedToYou
    r.branch -> words.comments.branchNews
    r.wall -> words.wall.commentToYours
    else -> words.comments.replyToYou
}

/** Вторая строка в «Ответах»: один — что это за ответ, больше — сколько. */
internal fun answersAbout(g: ReplyGroup, words: io.tima.core.words.Words): String = when {
    g.count == 1 -> replyAbout(g.last, words)
    g.wall -> words.wall.commentsTimes(g.count)
    else -> words.socium.answeredTimes(g.count)
}

/** Строка «Ответов»: свёрнутые ответы под сообщением или переписка с сущностью. */
sealed interface AnswerItem {
    val atMs: Long

    data class Reply(val group: ReplyGroup) : AnswerItem {
        override val atMs: Long get() = group.last.atMs
    }

    data class Thread(val row: ThreadRow) : AnswerItem {
        override val atMs: Long get() = row.lastAtMs
    }
}

/** Строки раздела: «Все» — обе вперемешку по времени (прежде ответы стояли всегда сверху), остальные — свои. */
fun answerItems(section: AnswersSection, groups: List<ReplyGroup>, rows: List<ThreadRow>): List<AnswerItem> {
    val replies = groups.map { AnswerItem.Reply(it) }
    val threads = rows.sortedByDescending { it.lastAtMs }.map { AnswerItem.Thread(it) }
    return when (section) {
        AnswersSection.All -> (replies + threads).sortedByDescending { it.atMs }
        AnswersSection.Replies -> replies
        AnswersSection.Threads -> threads
    }
}

/**
 * «Общение → Ответы» (ПЛАН-(СЦ) §1.9, 5; разделы и объединение — заказчик 2026-12-09, 1а): сверху разделы «Все ·
 * Ответы · Переписки» с числом новых; строка ответа — одна на сообщение сущности, «ответили N» и число новых; строка
 * переписки — «Переписка · последнее сообщение» и число непрочитанного.
 */
@Composable
fun AnswersList(
    rows: List<ThreadRow>?,
    time: (Long) -> String,
    onOpen: (ThreadRow) -> Unit,
    /**
     * Ответы на мои комментарии (ПЛАН-(КВ), решение 8): строкой «Ответ на ваш комментарий · имя».
     * [replyTitle] — название сущности, [replyAuthor] — имя ответившего.
     */
    replies: List<io.tima.domain.chat.CommentReplyRow> = emptyList(),
    /** «Ответы просмотрены до» — что пришло позже, новое (1а); `Long.MAX_VALUE` — новых нет. */
    seenMs: Long = Long.MAX_VALUE,
    replyTitle: (io.tima.domain.chat.CommentReplyRow) -> String = { "" },
    replyAuthor: (io.tima.domain.chat.CommentReplyRow) -> String = { "" },
    onReply: (io.tima.domain.chat.CommentReplyRow) -> Unit = {},
    /**
     * Нажатие на аватар — страница сущности, как в «Социуме» (заказчик 2026-12-09: «нужна одна логика»); на строку —
     * лента или комментарии. `null` — аватар не нажимается.
     */
    onPage: ((kind: String, id: String, title: String) -> Unit)? = null,
    /** Картинка аватара сущности (`tima-media://…`) — та же, что в списке; `null` — буквы. */
    picture: (kind: String, id: String) -> String? = { _, _ -> null },
    /** Вид сущности для значка строки (шар у публичной, замок у секретной); по умолчанию — публичная того же рода. */
    type: (kind: String, id: String) -> EntityType? = { _, _ -> null },
) {
    val w = Tima.words.socium
    if (rows == null) return Box(Modifier.fillMaxSize().padding(TimaSpacing.about5)) { Secondary("…") }
    var section by remember { mutableStateOf(AnswersSection.All) }
    val groups = remember(replies, seenMs) { groupReplies(replies, seenMs) }
    val items = remember(section, groups, rows) { answerItems(section, groups, rows) }
    val freshReplies = groups.sumOf { it.fresh }
    val freshThreads = rows.sumOf { it.unread }
    Column(Modifier.fillMaxSize()) {
        AnswersSections(
            section,
            counts = mapOf(
                AnswersSection.All to freshReplies + freshThreads,
                AnswersSection.Replies to freshReplies,
                AnswersSection.Threads to freshThreads,
            ),
        ) { section = it }
        if (items.isEmpty()) return@Column Box(Modifier.fillMaxSize().padding(TimaSpacing.about5)) { Secondary(w.answersEmpty) }
        LazyColumn(Modifier.fillMaxSize()) {
            items(items, key = { item ->
                when (item) {
                    is AnswerItem.Reply -> item.group.last.let { "reply:" + it.kind + ":" + it.entityId }
                    is AnswerItem.Thread -> "thread:" + item.row.kind.wire + ":" + item.row.entityId
                }
            }) { item ->
                when (item) {
                    is AnswerItem.Reply -> {
                        val g = item.group
                        val r = g.last
                        val kind = EntityKind.entries.firstOrNull { it.wire == r.kind } ?: EntityKind.Channel
                        // Один ответ — «Ответ на ваш комментарий · имя»; больше — «Ответили N · имя последнего»: число
                        // в начале, чтобы его не срезал край строки.
                        val about = answersAbout(g, Tima.words) +
                            replyAuthor(r).let { if (it.isBlank()) "" else " · $it" }
                        EntityRow(
                            title = replyTitle(r),
                            type = if (g.wall) null else type(r.kind, r.entityId) ?: EntityType(kind, EntityReach.Public),
                            role = null,
                            look = RowLook(about = about, atMs = r.atMs, time = time(r.atMs), fresh = g.fresh),
                            onClick = { onReply(r) },
                            modifier = Modifier.testTag(ThreadTags.REPLY),
                            // К чему строка (2026-12-09): комментарии — значком на подложке, чтобы не слиться со значком вида.
                            lead = { SourceBadge(GLYPH_COMMENTS, ThreadTags.BADGE_COMMENTS) },
                            avatar = {
                                val title = replyTitle(r)
                                AnswerAvatar(title, picture(r.kind, r.entityId), onPage?.let { open -> { open(r.kind, r.entityId, title) } })
                            },
                        )
                    }
                    is AnswerItem.Thread -> {
                        val row = item.row
                        // Подпись переписки (2026-12-09): «Переписка: последнее сообщение»; последнее моё — не текст, а
                        // «наше сообщение».
                        val last = if (row.lastMine) w.answersOurs else row.preview.trim()
                        val about = w.answersThread + if (last.isEmpty()) "" else ": $last"
                        EntityRow(
                            title = row.title,
                            type = type(row.kind.wire, row.entityId) ?: EntityType(row.kind, EntityReach.Public),
                            role = null,
                            look = RowLook(about = about, preview = row.preview, atMs = row.lastAtMs, time = time(row.lastAtMs),
                                fresh = row.unread, muted = row.state != io.tima.domain.chat.ThreadState.On),
                            onClick = { onOpen(row) },
                            modifier = Modifier.testTag(ThreadTags.ROW),
                            // Переписка — человечком, как окно «Страница» в панели перехода.
                            lead = { SourceBadge(GLYPH_THREAD, ThreadTags.BADGE_THREAD) },
                            avatar = {
                                AnswerAvatar(row.title, picture(row.kind.wire, row.entityId), onPage?.let { open -> { open(row.kind.wire, row.entityId, row.title) } })
                            },
                        )
                    }
                }
            }
        }
    }
}

/** Полоса разделов «Ответов» — подвкладками, как второй ряд окна; у раздела — число новых янтарём. */
@Composable
private fun AnswersSections(current: AnswersSection, counts: Map<AnswersSection, Int>, onPick: (AnswersSection) -> Unit) {
    val w = Tima.words.socium
    ProvidePlace(TextPlace.TABS) {
        androidx.compose.foundation.layout.FlowRow(
            Modifier.fillMaxWidth().background(Tima.colors.functional).padding(horizontal = TimaSpacing.about4, vertical = TimaSpacing.about2),
            horizontalArrangement = Arrangement.spacedBy(TimaSpacing.about2),
            verticalArrangement = Arrangement.spacedBy(TimaSpacing.about2),
        ) {
            for (s in AnswersSection.entries) {
                val label = when (s) {
                    AnswersSection.All -> w.answersAll
                    AnswersSection.Replies -> w.answersReplies
                    AnswersSection.Threads -> w.answersThreads
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    io.tima.core.ui.Chip(
                        label = label,
                        kind = if (s == current) io.tima.core.ui.ChipKind.Selected else io.tima.core.ui.ChipKind.Neutral,
                        onClick = { onPick(s) },
                        modifier = Modifier.testTag(s.tag),
                    )
                    Counter(counts[s] ?: 0)
                }
            }
        }
    }
    Box(Modifier.fillMaxWidth().height(1.dp).background(Tima.colors.line))
}

private const val GLYPH_COMMENTS = "💬"
private const val GLYPH_THREAD = "👤"

/** Значок «к чему строка» в «Ответах»: на салатовой подложке — иначе сливался бы со значком вида сущности. */
@Composable
private fun SourceBadge(glyph: String, tag: String) {
    Box(
        Modifier.size(24.dp).background(Tima.colors.softAccent, RoundedCornerShape(7.dp)).testTag(tag),
        contentAlignment = Alignment.Center,
    ) { Caption(glyph, fontSize = TimaType.sz6) }
}

/** Аватар строки «Ответов» — как в «Социуме»: картинка сущности, нажатие — её страница (метка та же). */
@Composable
private fun AnswerAvatar(title: String, picture: String?, onPage: (() -> Unit)?) {
    io.tima.core.ui.Avatar(
        letters = title.take(2).uppercase(),
        picture = picture,
        size = io.tima.core.ui.LocalListLook.current.avatar,
        modifier = if (onPage == null) Modifier else Modifier.clickable(onClick = onPage).testTag(SHOWCASE_AVATAR_TAG),
    )
}

/**
 * Лента с сущностью (§1.9): у человека — сообщения сущности слева, свои справа; у команды — наоборот, и над
 * сообщением сущности — кто из команды писал. Ввод — строкой; содержимое уходит тем же телом, что у личной группы.
 */
@Composable
fun ThreadScreen(
    title: String,
    caption: String,
    messages: List<ThreadMessage>,
    /** Смотрит команда сущности: свои — сообщения стороны сущности. */
    asEntity: Boolean,
    text: (ThreadMessage) -> String,
    authorName: (String) -> String,
    time: (Long) -> String,
    input: String,
    onInput: (String) -> Unit,
    onSend: () -> Unit,
    outcome: ThreadStep?,
    onBack: () -> Unit,
    /** Команда: «Заблокировать человека». Состояние ленты у человека — в подокне «Уведомления» страницы (СЦ16). */
    extra: (@Composable () -> Unit)? = null,
    /** Тело сообщения оформленным (СЦ17: фото, файлы, редактор — как в переписке); `null` — текстом. */
    content: (@Composable (ThreadMessage) -> Unit)? = null,
    /** Вложения, как в переписке (СЦ17, §1.10, 4); `null` — кнопки нет. */
    onPhotos: (() -> Unit)? = null,
    onFile: (() -> Unit)? = null,
    onEditor: (() -> Unit)? = null,
    /** Идёт загрузка вложения. */
    busy: Boolean = false,
) {
    // «Списки» «Шрифтов и размеров» (заказчик 2026-11-23); шапка и вкладки ставят своё.
    ProvidePlace(TextPlace.LISTS) {
    val w = Tima.words.socium
    val colors = Tima.colors
    Column(Modifier.fillMaxSize().background(colors.surface)) {
        SubwindowHeader(title = title, onBack = onBack, caption = caption, avatar = title.take(2).uppercase())
        extra?.invoke()
        val list = rememberLazyListState()
        LaunchedEffect(messages.size) { if (messages.isNotEmpty()) list.scrollToItem(messages.size - 1) }
        LazyColumn(Modifier.weight(1f).fillMaxWidth().padding(horizontal = TimaSpacing.about3), state = list,
            verticalArrangement = Arrangement.spacedBy(TimaSpacing.about2)) {
            items(messages, key = { it.messageId }) { m ->
                val mine = m.fromEntity == asEntity
                Row(Modifier.fillMaxWidth(), horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start) {
                    Column(
                        Modifier.widthIn(max = 300.dp)
                            .background(if (mine) colors.my else colors.softAccent, RoundedCornerShape(12.dp))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                    ) {
                        if (asEntity && m.fromEntity) m.authorId?.let { Tertiary(authorName(it)) }
                        if (content != null) content(m) else Caption(text(m), fontSize = TimaType.sz4)
                        Tertiary(time(m.atMs))
                    }
                }
            }
        }
        val trouble = when (outcome) {
            ThreadStep.NotAccepting -> w.notAccepting
            ThreadStep.Blocked -> w.threadBlocked
            ThreadStep.PeopleLimit -> w.peopleLimit
            ThreadStep.Offline -> Tima.words.trouble.offline
            is ThreadStep.Refused -> outcome.reason
            else -> null
        }
        trouble?.let { Secondary(it, Modifier.padding(horizontal = TimaSpacing.about4)) }
        if (busy) Tertiary(w.threadSending, Modifier.padding(horizontal = TimaSpacing.about4))
        if (onPhotos != null || onFile != null || onEditor != null) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = TimaSpacing.about3),
                horizontalArrangement = Arrangement.spacedBy(TimaSpacing.about2),
            ) {
                onPhotos?.let { io.tima.core.ui.Chip(w.threadPhoto, onClick = it, modifier = Modifier.testTag(ThreadTags.PHOTO)) }
                onFile?.let { io.tima.core.ui.Chip(w.threadFile, onClick = it, modifier = Modifier.testTag(ThreadTags.FILE)) }
                onEditor?.let { io.tima.core.ui.Chip(w.threadEditor, onClick = it, modifier = Modifier.testTag(ThreadTags.EDITOR)) }
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(TimaSpacing.about3),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(TimaSpacing.about2),
        ) {
            Field(input, onInput, modifier = Modifier.weight(1f).testTag(ThreadTags.INPUT), hint = w.writeHint, sentences = true)
            Button(w.send, onClick = onSend, enabled = input.isNotBlank(), modifier = Modifier.testTag(ThreadTags.SEND))
        }
    }
    }
}

/**
 * «Управление → Обращения» (§1.9, 6): «Принимать сообщения», сколько людям написали за сутки из предела, ленты с
 * людьми. Прочитано — общее для всей команды.
 */
@Composable
fun AppealsScreen(
    title: String,
    appeals: io.tima.domain.chat.Appeals?,
    nameOf: (String) -> String,
    time: (Long) -> String,
    onAccept: (Boolean) -> Unit,
    onOpen: (ThreadRow) -> Unit,
    onBack: () -> Unit,
) {
    // «Списки» «Шрифтов и размеров» (заказчик 2026-11-23); шапка и вкладки ставят своё.
    ProvidePlace(TextPlace.LISTS) {
    val w = Tima.words.socium
    Column(Modifier.fillMaxSize().background(Tima.colors.surface)) {
        SubwindowHeader(title = w.manageAppeals, onBack = onBack, caption = title, avatar = title.take(2).uppercase())
        if (appeals == null) {
            Secondary(Tima.words.trouble.offline, Modifier.padding(TimaSpacing.about5))
            return@Column
        }
        Row(
            Modifier.fillMaxWidth().clickable { onAccept(!appeals.accepts) }.padding(TimaSpacing.about4).testTag(ThreadTags.ACCEPT),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(TimaSpacing.about3),
        ) {
            CheckMark(appeals.accepts)
            Secondary(w.acceptMessages)
        }
        Tertiary(w.peopleToday(appeals.peopleToday, appeals.peopleLimit), Modifier.padding(horizontal = TimaSpacing.about4))
        LazyColumn(Modifier.fillMaxSize()) {
            items(appeals.rows, key = { it.userId }) { row ->
                ListLine(
                    modifier = Modifier.testTag(ThreadTags.APPEAL),
                    onClick = { onOpen(row) },
                    left = { Avatar(letters = nameOf(row.userId).take(2).uppercase()) },
                    middle = {
                        Name(nameOf(row.userId))
                        Caption(row.preview, fontSize = TimaType.sz5, color = Tima.colors.text2, maxLines = 2)
                    },
                    right = {
                        Tertiary(time(row.lastAtMs))
                        Counter(row.unread)
                        if (row.blocked) Caption(w.blockedMark, fontSize = TimaType.sz6, weight = FontWeight.Bold, color = Tima.colors.alarm)
                    },
                )
            }
        }
    }
    }
}
