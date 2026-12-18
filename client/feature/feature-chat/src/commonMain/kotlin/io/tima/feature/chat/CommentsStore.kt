package io.tima.feature.chat

import io.tima.core.words.CurrentWords
import io.tima.core.words.Words
import io.tima.domain.chat.CommentEntry
import io.tima.domain.chat.CommentStep
import io.tima.domain.chat.CommentsStep
import io.tima.domain.chat.PostComments
import io.tima.domain.chat.ReadComments
import io.tima.domain.chat.WriteComment
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Окно «Комментарии» (ADR-0024; ПЛАН-(КВ)-КОММЕНТАРИЕВ-И-ВЕТОК, макет `пробы-комментарии/плашка.html`).
 *
 * **Своё окно, ветки раскрываются на месте** (решение 2). Верхний уровень — страницами по
 * [ReadComments.PAGE] и «Показать ещё» (решение 16); ответы под комментарием подгружаются в момент
 * нажатия «↳ N ответов» и показываются тут же, во вложении (решение 5 — вложение одно).
 *
 * **Ответ на комментарий** ложится в его вложение; ответ на ответ — туда же, с цитатой того, кому
 * ответили. Куда — решает сервер: клиент называет только, на что ответ.
 *
 * **Ветка** (решение 34): кто-то ответил на ответ — комментарий с ответами стоит на месте последнего сообщения, а не
 * первого ([CommentEntry.place]). Место ставит сервер; здесь оно меняется только вслед за своей отправкой и удалением —
 * раскрытая ветка сама под пальцем не уезжает.
 *
 * **Закрытое обсуждение и пустое различаются.** «Здесь пока никто не написал» и «обсуждение
 * закрыто» — разные вещи, и вторая обязана быть сказана словами.
 */
class CommentsStore(
    private val comments: PostComments,
    private val scope: CoroutineScope,
    /** Канал или лента, где лежит корень; у «Описания» — сущность. */
    private val channelId: String,
    /** Запись, под которой идёт разговор; у «Описания» — его сообщение. */
    private val rootId: Long,
    /**
     * Словарь надписей — **ссылкой, а не значением** (ПЛАН-(Я)-ЯЗЫКА, Я2-беды): лямбда зовётся в
     * момент беды, поэтому язык всегда текущий.
     */
    private val words: () -> Words = { CurrentWords.value },
    /**
     * Комментарий «Описания» группы — ответ ветки уровня 0, подписанный устройством (ПЛАН-(КВ),
     * решение 9): пишется сообщением группы, а не этой ручкой. `null` — пишем ручкой комментариев.
     */
    private val groupPost: (suspend (text: String, body: ByteArray?, replyTo: Long) -> CommentStep)? = null,
) {

    private val read = ReadComments(comments)
    private val write = WriteComment(comments)

    private val _state = MutableStateFlow(CommentsState())
    val state: StateFlow<CommentsState> = _state.asStateFlow()

    /** Сервер ставит ветки на место последнего сообщения; прежний — нет, и тогда веток нет и здесь. */
    private var branches = false

    /**
     * Место последнего, что отдал сервер, — от него идёт следующая страница. Не последний на экране: своя ветка после
     * отправки встаёт вниз, за ещё не загруженные страницы.
     */
    private var cursor = 0L

    /** Первая страница верхнего уровня; раскрытые вложения перечитываются тоже. */
    fun refresh() {
        scope.launch {
            val outcome = read.top(channelId, rootId)
            _state.value = applyTop(outcome, append = false)
            _state.value.open.forEach { loadReplies(it) }
        }
    }

    /** «Показать ещё»: следующая страница верхнего уровня. */
    fun more() {
        if (_state.value.entries.isEmpty() || _state.value.loadingMore) return
        _state.value = _state.value.copy(loadingMore = true)
        scope.launch {
            _state.value = applyTop(read.top(channelId, rootId, after = cursor), append = true)
        }
    }

    private fun applyTop(outcome: CommentsStep, append: Boolean): CommentsState {
        val now = _state.value
        return when (outcome) {
            is CommentsStep.Conversation -> {
                val page = outcome.entries.filter { it.threadCommentId == 0L }
                branches = outcome.branches
                page.maxOfOrNull { it.place }?.let { cursor = if (append) maxOf(cursor, it) else it }
                // Ветка, в которую успели написать, приходит второй раз — уже на новом месте: остаётся свежая.
                val fresh = page.mapTo(HashSet()) { it.postId }
                val entries = (if (append) now.entries.filterNot { it.postId in fresh } + page else page).sortedBy { it.place }
                now.copy(
                    entries = entries,
                    more = page.size >= ReadComments.PAGE,
                    loadingMore = false,
                    level = outcome.level,
                    loaded = true,
                    trouble = null,
                    canWrite = outcome.allowed ?: now.canWrite,
                    total = entries.size + entries.sumOf { it.replies },
                )
            }
            // Корня нет — и разговора нет. Не тайна и не поломка: запись убрали или её нам
            // не показывали, и различить эти случаи мы не должны.
            CommentsStep.NoRoot -> now.copy(entries = emptyList(), loaded = true, gone = true, loadingMore = false, trouble = null)
            is CommentsStep.Offline -> now.copy(loaded = true, loadingMore = false, trouble = words().trouble.offline)
            is CommentsStep.Refused -> now.copy(loaded = true, loadingMore = false, trouble = words().trouble.refused(outcome.reason))
        }
    }

    /** «↳ N ответов»: раскрыть вложение (ответы подгружаются в момент нажатия) или свернуть. */
    fun toggle(thread: Long) {
        val now = _state.value
        if (thread in now.open) {
            _state.value = now.copy(open = now.open - thread)
            return
        }
        _state.value = now.copy(open = now.open + thread)
        scope.launch { loadReplies(thread) }
    }

    /** [moved] — своё отправлено или убрано: ветка встаёт на место последнего сообщения. */
    private suspend fun loadReplies(thread: Long, moved: Boolean = false) {
        _state.value = _state.value.copy(loadingReplies = _state.value.loadingReplies + thread)
        val outcome = read.replies(channelId, rootId, thread)
        val now = _state.value
        _state.value = when (outcome) {
            is CommentsStep.Conversation -> {
                val replies = now.replies + (thread to outcome.entries)
                now.copy(
                    replies = replies,
                    loadingReplies = now.loadingReplies - thread,
                    // Число под комментарием — то, что пришло: ответы могли появиться с прошлого раза.
                    entries = now.entries
                        .map { if (it.postId == thread) it.copy(replies = outcome.entries.size, last = lastOfBranch(it, outcome.entries, moved)) else it }
                        .let { list -> if (moved) list.sortedBy { it.place } else list },
                    trouble = null,
                ).let { it.copy(total = it.entries.size + it.entries.sumOf { e -> e.replies }) }
            }
            is CommentsStep.Offline -> now.copy(loadingReplies = now.loadingReplies - thread, trouble = words().trouble.offline)
            is CommentsStep.Refused ->
                now.copy(loadingReplies = now.loadingReplies - thread, trouble = words().trouble.refused(outcome.reason))
            CommentsStep.NoRoot -> now.copy(loadingReplies = now.loadingReplies - thread, gone = true)
        }
    }

    /**
     * Последнее сообщение ветки по загруженным ответам. Веткой вложение становится только вместе с переездом ([moved]):
     * раскрыли «↳ N ответов», а там уже ответ на ответ, — до следующего чтения списка оно остаётся вложением на месте.
     */
    private fun lastOfBranch(top: CommentEntry, replies: List<CommentEntry>, moved: Boolean): CommentEntry? = when {
        !branches || (top.last == null && !moved) -> top.last
        replies.any { it.replyTo != 0L && it.replyTo != top.postId } -> replies.maxBy { it.postId }
        else -> null
    }

    /** Правка поля ввода. Черновик живёт в состоянии: разговор перечитывается, поле — нет. */
    fun draft(text: String) {
        _state.value = _state.value.copy(draft = text)
    }

    /** «Ответить» в меню комментария: над строкой ввода — «Ответ: имя». */
    fun reply(entry: CommentEntry) {
        _state.value = _state.value.copy(replyTo = entry)
    }

    fun cancelReply() {
        _state.value = _state.value.copy(replyTo = null)
    }

    fun send() {
        val text = _state.value.draft
        if (_state.value.sending) return
        val target = _state.value.replyTo
        _state.value = _state.value.copy(sending = true)
        scope.launch {
            val replyTo = target?.postId ?: 0
            val outcome = if (groupPost != null) {
                val body = text.trim()
                when {
                    body.isEmpty() -> CommentStep.Empty
                    body.length > WriteComment.MAX_CHARS -> CommentStep.TooLong
                    else -> groupPost.invoke(body, null, replyTo)
                }
            } else {
                write.write(channelId, rootId, text, replyTo)
            }
            _state.value = when (outcome) {
                is CommentStep.Written -> _state.value.copy(sending = false, draft = "", replyTo = null, trouble = null)
                CommentStep.Closed -> _state.value.copy(sending = false, closed = true, trouble = null)
                CommentStep.NoRoot -> _state.value.copy(sending = false, gone = true, trouble = null)
                // Пустое поле — не беда и не сообщение: человек ещё ничего не написал.
                CommentStep.Empty -> _state.value.copy(sending = false)
                CommentStep.TooLong ->
                    _state.value.copy(sending = false, trouble = words().chat.tooLong(WriteComment.MAX_CHARS))
                is CommentStep.Offline -> _state.value.copy(sending = false, trouble = words().trouble.offline)
                is CommentStep.Refused ->
                    _state.value.copy(sending = false, trouble = words().trouble.refused(outcome.reason))
            }
            if (outcome is CommentStep.Written) afterWritten(target, outcome.postId)
        }
    }

    /**
     * Комментарий телом — вложение из скрепки (ПЛАН-(КВ), решение 1): фото, файл, голосовое, контакт, место, ссылка.
     * Тело собирает панель скрепки; [preview] — строка для списков. `true` — ушло.
     */
    suspend fun sendBody(body: ByteArray, preview: String): Boolean {
        val target = _state.value.replyTo
        val replyTo = target?.postId ?: 0
        val outcome = groupPost?.invoke(preview, body, replyTo) ?: comments.writeBody(channelId, rootId, preview, body, replyTo)
        _state.value = when (outcome) {
            is CommentStep.Written -> _state.value.copy(replyTo = null, trouble = null)
            CommentStep.Closed -> _state.value.copy(closed = true)
            is CommentStep.Offline -> _state.value.copy(trouble = words().trouble.offline)
            is CommentStep.Refused -> _state.value.copy(trouble = words().trouble.refused(outcome.reason))
            else -> _state.value
        }
        if (outcome is CommentStep.Written) afterWritten(target, outcome.postId)
        return outcome is CommentStep.Written
    }

    /** Сказать одно предложение (отказ скрепки, предел) — строкой беды над списком. */
    fun say(text: String) {
        _state.value = _state.value.copy(trouble = text)
    }

    /** Записано: комментарий к записи — перечитать верхний уровень; ответ — раскрыть и перечитать его вложение. */
    /**
     * Своё записано — показать его (заказчик 2026-12-09: «если отправить комментарий — не прокручиваем до низа»): ответ —
     * во вложении, которое раскрывается; комментарий верхнего уровня — дочитать страницы после последней загруженной
     * (прежде перечитывалась первая, и при 30+ комментариях своего не было видно вовсе). Номер — ленте: она прокрутит
     * к нему ([CommentsState.sentId], [CommentsState.sentSeq]).
     */
    private suspend fun afterWritten(target: CommentEntry?, postId: Long) {
        if (target == null) {
            catchUp()
        } else {
            val thread = target.threadCommentId.takeIf { it != 0L } ?: target.postId
            _state.value = _state.value.copy(open = _state.value.open + thread)
            loadReplies(thread, moved = true)
        }
        _state.value = _state.value.copy(sentId = postId, sentSeq = _state.value.sentSeq + 1)
    }

    /** Новые страницы верхнего уровня после последней загруженной — до конца; ничего не загружено — первая. */
    private suspend fun catchUp() {
        if (_state.value.entries.isEmpty()) {
            _state.value = applyTop(read.top(channelId, rootId), append = false)
            return
        }
        repeat(CATCH_UP_PAGES) {
            val before = cursor
            _state.value = applyTop(read.top(channelId, rootId, after = cursor), append = true)
            if (cursor == before || !_state.value.more) return
        }
    }

    /** Убрать свой комментарий (владелец и модератор канала — любой у себя; решает сервер). */
    fun remove(entry: CommentEntry) {
        scope.launch {
            when (val outcome = comments.remove(channelId, entry.postId)) {
                is CommentStep.Written -> {
                    val thread = entry.threadCommentId
                    if (thread != 0L) loadReplies(thread, moved = true) else refresh()
                }
                is CommentStep.Offline -> _state.value = _state.value.copy(trouble = words().trouble.offline)
                is CommentStep.Refused -> _state.value = _state.value.copy(trouble = words().trouble.refused(outcome.reason))
                else -> refresh()
            }
        }
    }

    /** Обсуждение закрыто — известно тому, кто открыл окно (у записи канала): строки ввода нет сразу. */
    fun knownClosed() {
        _state.value = _state.value.copy(closed = true)
    }

    fun closeTrouble() {
        _state.value = _state.value.copy(trouble = null)
    }
}

/** Состояние окна комментариев. */
data class CommentsState(
    /** Верхний уровень, старые сверху; ветка — на месте последнего сообщения. */
    val entries: List<CommentEntry> = emptyList(),
    /** Подгруженные ответы: комментарий верхнего уровня → его вложение. */
    val replies: Map<Long, List<CommentEntry>> = emptyMap(),
    /** Раскрытые вложения. */
    val open: Set<Long> = emptySet(),
    /** Своё только что записанное (2026-12-09): номер и счёт отправок — лента прокручивает к нему. */
    val sentId: Long = 0,
    val sentSeq: Int = 0,
    val loadingReplies: Set<Long> = emptySet(),
    /** Есть ли следующая страница верхнего уровня. */
    val more: Boolean = false,
    val loadingMore: Boolean = false,
    /** Сколько всего — с ответами (решение 7): вторая строка шапки. */
    val total: Int = 0,
    /** На что отвечаем; `null` — комментарий к самой записи. */
    val replyTo: CommentEntry? = null,
    /** Круг корня; он же круг разговора. */
    val level: Int = 1,
    /** Загружали ли хоть раз. Пустой список до загрузки и после — разные вещи. */
    val loaded: Boolean = false,
    /** Обсуждение выключено: новых не принимают, старые видны. */
    val closed: Boolean = false,
    /** Корня нет: удалён или не показан нам. */
    val gone: Boolean = false,
    /** Может ли человек писать (у «Описания» — участник при включённой настройке). */
    val canWrite: Boolean = true,
    val draft: String = "",
    val sending: Boolean = false,
    val trouble: String? = null,
)

/** Сколько страниц верхнего уровня дочитывать после своей отправки — предел, а не обход всего обсуждения. */
private const val CATCH_UP_PAGES = 10
