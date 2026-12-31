package io.tima.feature.chat

import io.tima.core.words.CurrentWords
import io.tima.core.words.Words
import io.tima.core.words.RussianWords
import io.tima.core.words.ChatWords
import io.tima.domain.chat.CarryStep
import io.tima.domain.chat.CarryToPage
import io.tima.domain.chat.CommentSwitches
import io.tima.domain.chat.SwitchComments
import io.tima.domain.chat.SwitchStep
import io.tima.domain.chat.PageEntry
import io.tima.domain.chat.PageStep
import io.tima.domain.chat.ReadPage
import io.tima.domain.chat.UserPages
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Страница человека: своё и принесённое (ПЛАН-(Г)-СОЦИУМА Г8).
 *
 * **Пустая страница и неудачная загрузка различаются.** Молчащий экран неотличим от
 * поломки, поэтому «ленты ещё нет» говорится словами, а не показывается пустотой.
 *
 * **Принесённое живёт от лица источника.** Экран берёт это из состояния, а не решает сам:
 * запись не становится своей от того, что её принесли, и подписать её хозяином страницы
 * значило бы присвоить чужой текст самим показом.
 */
class PageStore(
    private val pages: UserPages,
    private val scope: CoroutineScope,
    /**
     * Выключатели обсуждения (ADR-0024 §6). `null` — страница чужая: выключать чужое
     * нельзя, и кнопки быть не должно.
     */
    private val switches: CommentSwitches? = null,
    /** Чья страница. `me` — своя. */
    private val userId: String = ReadPage.PAGE_MINE,
    /**
     * Словарь надписей — **ссылкой, а не значением** (ПЛАН-(Я)-ЯЗЫКА, Я2-беды).
     *
     * Store не `@Composable`, и `Tima.words` ему недоступен. Лямбда зовётся в момент
     * беды, поэтому язык всегда текущий: переданный значением, он запомнился бы на всю
     * жизнь store, и после смены языка беда пришла бы на прежнем.
     */
    private val words: () -> Words = { CurrentWords.value },
    /** Своя запись редактором (Решения §10.2). `null` — страница чужая или писать нечем. */
    private val writer: io.tima.domain.chat.WriteToPage? = null,
    /**
     * Черновик записи — зашифрованным, как у переписки (Решения §9): переживает перезапуск
     * приложения. `null` — живёт до закрытия приложения (журнал работ, строка 30).
     */
    private val drafts: io.tima.domain.chat.Drafts? = null,
    /** Документ редактора строкой и обратно — для [drafts]. */
    private val bodies: io.tima.domain.chat.ComposedBodies? = null,
    /** Стена (ПЛАН-(ОЛ)): лист, подписчики, подписка на чужую. `null` — без Стены (проверки). */
    private val walls: io.tima.domain.chat.Walls? = null,
    /** Закреплённая запись канала Стены — прочитать и поставить (Р24); `null` — без закрепления. */
    private val pinOf: (suspend (String) -> Long?)? = null,
    private val setPin: (suspend (String, Long?) -> Boolean)? = null,
    /**
     * Лента на устройстве (ПЛАН-(ОЛ) ОЛ20): [restore] — сохранённое, показывается сразу; [keep] — пришедшее.
     * [mergeKept] — чужая Стена: пришедшее сливается с прежним, удалённое у источника остаётся («что забрали —
     * лежит у них»); своя — заменяется.
     */
    private val restore: (suspend () -> List<PageEntry>)? = null,
    private val keep: (suspend (List<PageEntry>) -> Unit)? = null,
    private val mergeKept: Boolean = false,
) {

    init {
        restore?.let { r ->
            scope.launch {
                val saved = runCatching { r() }.getOrNull().orEmpty()
                if (saved.isNotEmpty() && !_state.value.loaded) _state.value = _state.value.copy(entries = saved, loaded = true)
            }
        }
        val d = drafts
        val b = bodies
        if (d != null && b != null && writer != null) {
            scope.launch {
                val saved = runCatching { d.load(PAGE_DRAFT_KEY) }.getOrNull()
                if (!saved.isNullOrEmpty() && _state.value.draft == null) {
                    _state.value = _state.value.copy(draft = runCatching { b.load(saved) }.getOrNull()?.takeUnless { it.isEmpty })
                }
            }
        }
    }

    private fun keepDraft(doc: io.tima.domain.chat.ComposedDoc?) {
        val d = drafts ?: return
        val b = bodies ?: return
        scope.launch { runCatching { d.save(PAGE_DRAFT_KEY, doc?.takeUnless { it.isEmpty }?.let(b::save).orEmpty()) } }
    }

    /** Можно ли писать на этой странице — кнопка «Написать». */
    val canWrite: Boolean get() = writer != null && userId == ReadPage.PAGE_MINE

    /** Открыть редактор; недописанное в этот заход — на месте. */
    fun openEditor() {
        if (!canWrite) return
        _state.value = _state.value.copy(editorOpen = true, trouble = null)
    }

    /** «Назад» из редактора: документ остаётся до следующего открытия. */
    fun editorBack(doc: io.tima.domain.chat.ComposedDoc) {
        _state.value = _state.value.copy(editorOpen = false, draft = doc.takeUnless { it.isEmpty })
        keepDraft(doc)
    }

    /** Редактор открыт, документ поменялся — черновик пишется сразу: уход из приложения его не теряет. */
    fun editorDraft(doc: io.tima.domain.chat.ComposedDoc) {
        if (!_state.value.editorOpen) return
        _state.value = _state.value.copy(draft = doc.takeUnless { it.isEmpty })
        keepDraft(doc)
    }

    /** Опубликовать собранное: удалось — окно закрывается и страница перечитывается. */
    fun publish(doc: io.tima.domain.chat.ComposedDoc) {
        val w = writer ?: return
        val channel = _state.value.channelId
        if (channel.isBlank() || _state.value.publishing) return
        _state.value = _state.value.copy(publishing = true)
        scope.launch {
            val result = w.write(channel, doc, LEVEL_PAGE)
            val ew = words().editor
            _state.value = _state.value.copy(
                publishing = false,
                editorOpen = result !is io.tima.domain.chat.PageWriteResult.Published && _state.value.editorOpen,
                draft = if (result is io.tima.domain.chat.PageWriteResult.Published) null else doc,
                editorNotice = when (result) {
                    is io.tima.domain.chat.PageWriteResult.Published -> null
                    io.tima.domain.chat.PageWriteResult.Empty -> null
                    is io.tima.domain.chat.PageWriteResult.Invalid -> ew.cannotSend + ": " + result.problems.firstOrNull().orEmpty()
                    is io.tima.domain.chat.PageWriteResult.TableTooWide -> ew.tableTooWide(result.maxColumns)
                    io.tima.domain.chat.PageWriteResult.HasFiles -> ew.pageHasFiles
                    io.tima.domain.chat.PageWriteResult.Offline -> words().trouble.offline
                    is io.tima.domain.chat.PageWriteResult.Refused -> words().trouble.refused(result.reason)
                },
            )
            keepDraft(if (result is io.tima.domain.chat.PageWriteResult.Published) null else doc)
            if (result is io.tima.domain.chat.PageWriteResult.Published) refresh()
        }
    }

    fun editorNoticeShown(text: String?) {
        _state.value = _state.value.copy(editorNotice = text)
    }

    private val read = ReadPage(pages)
    private val carry = CarryToPage(pages)

    private val _state = MutableStateFlow(PageState(mine = userId == ReadPage.PAGE_MINE))
    val state: StateFlow<PageState> = _state.asStateFlow()

    fun refresh() {
        scope.launch {
            _state.value = when (val outcome = read.page(userId)) {
                is PageStep.Page -> _state.value.copy(
                    entries = keptOf(outcome.entries),
                    channelId = outcome.channelId,
                    commentsEnabled = outcome.commentsEnabled,
                    loaded = true,
                    trouble = null,
                    friend = outcome.friend,
                    access = outcome.access,
                    following = outcome.following,
                    canFollow = outcome.canFollow,
                    followersCount = outcome.followers,
                )
                // Не ошибка и не тайна: страницу просто ещё не завели.
                PageStep.NoPage -> _state.value.copy(entries = emptyList(), loaded = true, trouble = null)
                is PageStep.Offline -> _state.value.copy(loaded = true, trouble = words().trouble.offline)
                is PageStep.Refused ->
                    _state.value.copy(loaded = true, trouble = words().trouble.refused(outcome.reason))
            }
        }
    }

    /** Пришедшее с сервера — с прежним (чужая Стена) или вместо него (своя); и на устройство. */
    private fun keptOf(fresh: List<PageEntry>): List<PageEntry> {
        val entries = if (mergeKept) {
            val byId = LinkedHashMap<Long, PageEntry>()
            for (e in _state.value.entries) byId[e.postId] = e
            for (e in fresh) byId[e.postId] = e
            byId.values.sortedByDescending { it.postId }
        } else fresh
        keep?.let { k -> scope.launch { runCatching { k(entries) } } }
        return entries
    }

    /**
     * Унести чужую запись к себе.
     *
     * Круг оригинала проверяется до запроса — тем же правилом, что и на сервере. Оно
     * живёт в домене, а не здесь: одно правило, два места применения.
     */
    fun carry(
        kind: String,
        containerId: String,
        messageId: Long,
        was: Int,
        level: Int = CarryToPage.LEVEL_EVERYONE,
    ) {
        if (messageId in _state.value.carrying) return
        _state.value = _state.value.copy(carrying = _state.value.carrying + messageId)
        scope.launch {
            val outcome = carry.carry(kind, containerId, messageId, was, level)
            _state.value = _state.value.copy(
                carrying = _state.value.carrying - messageId,
                carried = if (outcome is CarryStep.Carried) _state.value.carried + messageId else _state.value.carried,
                trouble = when (outcome) {
                    is CarryStep.Carried -> null
                    CarryStep.CannotCarry -> words().page.cannotCarry
                    CarryStep.NotFound -> words().page.entryGone
                    is CarryStep.Offline -> words().trouble.offline
                    is CarryStep.Refused -> words().trouble.refused(outcome.reason)
                },
            )
            if (outcome is CarryStep.Carried) refresh()
        }
    }

    /** Убрать запись со своей страницы. Оригинала это не касается. */
    fun remove(postId: Long) {
        scope.launch {
            when (val outcome = pages.remove(postId)) {
                is CarryStep.Carried -> refresh()
                is CarryStep.Refused ->
                    _state.value = _state.value.copy(trouble = words().trouble.refused(outcome.reason))
                else -> _state.value = _state.value.copy(trouble = words().page.couldNotRemove)
            }
        }
    }

    /**
     * Выключить или включить обсуждения на своей странице целиком.
     *
     * Страница перечитывается после ответа сервера, а не меняется на месте: состояние
     * выключателя приходит оттуда же, откуда записи, и второй источник правды разошёлся
     * бы с первым при первом же отказе.
     */
    fun commentsOnPage(enabled: Boolean) {
        val switch = switches ?: return
        val channelId = _state.value.channelId
        if (channelId.isBlank()) return
        scope.launch {
            when (val outcome = SwitchComments(switch).channel(channelId, enabled)) {
                SwitchStep.Switched -> refresh()
                SwitchStep.NotAllowed ->
                    _state.value = _state.value.copy(trouble = words().page.ownerSwitchesPage)

                SwitchStep.NotFound -> _state.value = _state.value.copy(trouble = words().page.pageGone)
                is SwitchStep.Offline -> _state.value = _state.value.copy(trouble = words().trouble.offline)
                is SwitchStep.Refused ->
                    _state.value = _state.value.copy(trouble = words().trouble.refused(outcome.reason))
            }
        }
    }

    /** Закрыть или открыть обсуждение одной записи. */
    fun commentsOnPost(postId: Long, closed: Boolean) {
        val switch = switches ?: return
        val channelId = _state.value.channelId
        if (channelId.isBlank()) return
        scope.launch {
            when (val outcome = SwitchComments(switch).post(channelId, postId, closed)) {
                SwitchStep.Switched -> refresh()
                SwitchStep.NotAllowed ->
                    _state.value = _state.value.copy(trouble = words().page.ownerOrModeratorCloses)

                SwitchStep.NotFound -> _state.value = _state.value.copy(trouble = words().page.entryGone)
                is SwitchStep.Offline -> _state.value = _state.value.copy(trouble = words().trouble.offline)
                is SwitchStep.Refused ->
                    _state.value = _state.value.copy(trouble = words().trouble.refused(outcome.reason))
            }
        }
    }

    fun troubleDismissed() {
        _state.value = _state.value.copy(trouble = null)
    }

    // ── Стена (ПЛАН-(ОЛ) ОЛ13, ОЛ17) ───────────────────────────────────────────────────

    /** Лист своей Стены и закреплённая запись — после записей: канал Стены приходит с ними. */
    fun refreshWall() {
        val w = walls ?: return
        scope.launch {
            if (userId == ReadPage.PAGE_MINE) {
                (w.settings() as? io.tima.domain.chat.WallStep.Ok)?.let { _state.value = _state.value.copy(wall = it.value) }
            }
            val channel = _state.value.channelId
            val pin = pinOf
            if (channel.isNotBlank() && pin != null) {
                runCatching { pin(channel) }.getOrNull()?.let { _state.value = _state.value.copy(pinnedPostId = it) }
            }
        }
    }

    /** «Показывать»: никому, друзьям, друзьям и подписчикам. */
    fun showTo(choice: Int) = updateWall(showTo = choice)

    /** «Обсуждение записей» — тот же выключатель канала Стены. */
    fun wallComments(enabled: Boolean) = updateWall(comments = enabled)

    private fun updateWall(showTo: Int? = null, comments: Boolean? = null) {
        val w = walls ?: return
        scope.launch {
            when (val outcome = w.update(showTo, comments)) {
                is io.tima.domain.chat.WallStep.Ok -> {
                    _state.value = _state.value.copy(wall = outcome.value, commentsEnabled = outcome.value.commentsEnabled)
                }
                is io.tima.domain.chat.WallStep.Offline -> _state.value = _state.value.copy(trouble = words().trouble.offline)
                is io.tima.domain.chat.WallStep.Refused -> _state.value = _state.value.copy(trouble = words().trouble.refused(outcome.reason))
            }
        }
    }

    /** Подписчики: список и «посмотрел» — новых больше нет (Р13). */
    fun loadFollowers() {
        val w = walls ?: return
        scope.launch {
            when (val outcome = w.followers()) {
                is io.tima.domain.chat.WallStep.Ok -> {
                    _state.value = _state.value.copy(followers = outcome.value)
                    if (outcome.value.any { it.isNew } && w.followersSeen()) {
                        _state.value = _state.value.copy(wall = _state.value.wall?.copy(followersNew = 0))
                    }
                }
                is io.tima.domain.chat.WallStep.Offline -> _state.value = _state.value.copy(trouble = words().trouble.offline)
                is io.tima.domain.chat.WallStep.Refused -> _state.value = _state.value.copy(trouble = words().trouble.refused(outcome.reason))
            }
        }
    }

    /** «Убрать» или «Запретить». */
    fun removeFollower(userId: String, ban: Boolean) {
        val w = walls ?: return
        scope.launch {
            if (w.removeFollower(userId, ban)) {
                _state.value = _state.value.copy(
                    followers = _state.value.followers?.filterNot { it.userId == userId },
                    wall = _state.value.wall?.let { it.copy(followers = (it.followers - 1).coerceAtLeast(0)) },
                )
            } else {
                _state.value = _state.value.copy(trouble = words().page.couldNotRemove)
            }
        }
    }

    /** Закрепить запись своей Стены или снять (`null`). */
    fun pin(postId: Long?) {
        val set = setPin ?: return
        val channel = _state.value.channelId
        if (channel.isBlank()) return
        scope.launch {
            if (set(channel, postId)) _state.value = _state.value.copy(pinnedPostId = postId ?: 0)
            else _state.value = _state.value.copy(trouble = words().page.couldNotRemove)
        }
    }

    /** Подписаться на чужую Стену или отписаться (ОЛ17). */
    fun follow(on: Boolean) {
        val w = walls ?: return
        if (userId == ReadPage.PAGE_MINE) return
        scope.launch {
            when (val outcome = w.follow(userId, on)) {
                is io.tima.domain.chat.WallStep.Ok -> refresh()
                is io.tima.domain.chat.WallStep.Offline -> _state.value = _state.value.copy(trouble = words().trouble.offline)
                is io.tima.domain.chat.WallStep.Refused -> _state.value = _state.value.copy(trouble = words().trouble.refused(outcome.reason))
            }
        }
    }
}

/** Что видно на странице. */
data class PageState(
    val entries: List<PageEntry> = emptyList(),
    /** Редактор записи открыт (своя страница). */
    val editorOpen: Boolean = false,
    /** Недописанная запись — до следующего открытия редактора. */
    val draft: io.tima.domain.chat.ComposedDoc? = null,
    /** Запись уходит: второе нажатие не шлёт вторую. */
    val publishing: Boolean = false,
    /** Одно предложение в разделителе редактора — почему не ушло. */
    val editorNotice: String? = null,
    /**
     * Канал, которым эта страница является. Пусто — страницы ещё не читали.
     *
     * Нужен для одного: открыть разговор под записью. Комментарий адресуется каналом и
     * записью, и страница человека — такой же канал.
     */
    val channelId: String = "",
    /** Принимает ли страница обсуждения вообще. Второй выключатель — у каждой записи. */
    val commentsEnabled: Boolean = true,
    /** Своя ли страница: у чужой нельзя убирать записи. */
    val mine: Boolean = true,
    /**
     * Был ли ответ. Пусто и «не знаем» — разные состояния, и до первого ответа экран не
     * вправе говорить «здесь ничего нет».
     */
    val loaded: Boolean = false,
    /** Записи, которые сейчас уносим: второе нажатие не шлёт второй запрос. */
    val carrying: Set<Long> = emptySet(),
    /** Унесённые в этот заход — по ним у реплики гаснет кнопка. */
    val carried: Set<Long> = emptySet(),
    val trouble: String? = null,
    /** Лист своей Стены (ПЛАН-(ОЛ) §3.5); `null` — ещё не читали. */
    val wall: io.tima.domain.chat.WallSettings? = null,
    /** Подписчики своей Стены; `null` — список не открывали. */
    val followers: List<io.tima.domain.chat.WallFollower>? = null,
    /** Закреплённая запись (Р24); 0 — нет. */
    val pinnedPostId: Long = 0,
    /** Чужая Стена: друг ли он мне, доступ, подписка, число подписчиков (ОЛ17). `null` — не сказано. */
    val friend: Boolean? = null,
    val access: String? = null,
    val following: Boolean? = null,
    val canFollow: Boolean = false,
    val followersCount: Int? = null,
)

/** Уровень записи страницы по умолчанию — «всем» (ADR-0019): страница для того и есть. */
const val LEVEL_PAGE = 1

/** Ключ черновика своей страницы в хранилище черновиков — рядом с ключами переписок. */
const val PAGE_DRAFT_KEY = "page:self"
