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
     * Лента на устройстве (ПЛАН-(ОЛ) ОЛ20): [restore] — сохранённое, показывается сразу; [keep] — пришедший отрезок
     * (записи, от какого номера и до какого). [mergeKept] — чужая Стена: пришедшее сливается с прежним, удалённое у
     * источника остаётся («что забрали — лежит у них»); своя — отрезок заменяется: чего в нём нет, того на Стене нет.
     */
    private val restore: (suspend () -> List<PageEntry>)? = null,
    private val keep: (suspend (entries: List<PageEntry>, from: Long, to: Long) -> Unit)? = null,
    private val mergeKept: Boolean = false,
    /** Сохранённое раньше номера, новые первыми — при прокрутке вверх, прежде сервера (§3.6). */
    private val keptBefore: (suspend (Long) -> List<PageEntry>)? = null,
) {

    private var restoring: kotlinx.coroutines.Job? = null

    /** С какого номера лежит последняя страница сервера; правка записи раньше него читает её отдельно. */
    private var pageFrom = 1L

    /** На сервере раньше показанного ничего нет. */
    private var serverEnd = false

    init {
        restore?.let { r ->
            restoring = scope.launch {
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
        _state.value = _state.value.copy(editorOpen = true, editing = 0, editingDoc = null, trouble = null)
    }

    /** «Изменить» свою запись (ПЛАН-(ОЛ) §3.4) — тем же редактором; черновик новой записи при этом не трогается. */
    fun editEntry(postId: Long, doc: io.tima.domain.chat.ComposedDoc) {
        if (!canWrite) return
        _state.value = _state.value.copy(editorOpen = true, editing = postId, editingDoc = doc, editorNotice = null, trouble = null)
    }

    /** «Назад» из редактора: документ остаётся до следующего открытия. */
    fun editorBack(doc: io.tima.domain.chat.ComposedDoc) {
        if (_state.value.editing > 0) {
            _state.value = _state.value.copy(editorOpen = false, editing = 0, editingDoc = null)
            return
        }
        _state.value = _state.value.copy(editorOpen = false, draft = doc.takeUnless { it.isEmpty })
        keepDraft(doc)
    }

    /** Редактор открыт, документ поменялся — черновик пишется сразу: уход из приложения его не теряет. */
    fun editorDraft(doc: io.tima.domain.chat.ComposedDoc) {
        if (!_state.value.editorOpen || _state.value.editing > 0) return
        _state.value = _state.value.copy(draft = doc.takeUnless { it.isEmpty })
        keepDraft(doc)
    }

    /** Опубликовать собранное: удалось — окно закрывается и страница перечитывается. */
    fun publish(doc: io.tima.domain.chat.ComposedDoc) {
        val w = writer ?: return
        val channel = _state.value.channelId
        if (channel.isBlank() || _state.value.publishing) return
        _state.value = _state.value.copy(publishing = true)
        val editing = _state.value.editing
        scope.launch {
            val result = if (editing > 0) w.edit(channel, editing, doc) else w.write(channel, doc, LEVEL_PAGE)
            val done = result is io.tima.domain.chat.PageWriteResult.Published
            val ew = words().editor
            _state.value = _state.value.copy(
                publishing = false,
                editorOpen = !done && _state.value.editorOpen,
                editing = if (done) 0 else editing,
                editingDoc = if (done || editing == 0L) null else doc,
                draft = if (editing > 0) _state.value.draft else if (done) null else doc,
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
            if (editing == 0L) keepDraft(if (done) null else doc)
            if (done) changed(editing)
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
        scope.launch { readAgain() }
    }

    private suspend fun readAgain() {
        run {
            val outcome = read.page(userId)
            // Сохранённое — раньше пришедшего: по нему видно, нет ли между ними пропуска.
            restoring?.join()
            val entries = if (outcome is PageStep.Page) lastPages(outcome.entries) else emptyList()
            _state.value = when (outcome) {
                is PageStep.Page -> _state.value.copy(
                    entries = entries,
                    olderEnd = false,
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

    /**
     * Последняя страница — к прежнему. Новых больше страницы — добираем следующие, пока не дойдём до известного: иначе
     * между ними остался бы пропуск, который прокрутка уже не найдёт.
     */
    private suspend fun lastPages(first: List<PageEntry>): List<PageEntry> {
        val known = _state.value.entries.maxOfOrNull { it.postId } ?: 0L
        var fresh = first
        var full = first.size >= FEED_PAGE
        var turns = 0
        while (full && known > 0 && fresh.minOf { it.postId } > known && turns++ < GAP_PAGES) {
            val more = (pages.older(userId, fresh.minOf { it.postId }, FEED_PAGE) as? PageStep.Page)?.entries ?: break
            fresh = fresh + more
            full = more.size >= FEED_PAGE
        }
        pageFrom = if (full) fresh.minOf { it.postId } else 1L
        serverEnd = !full
        return put(fresh, pageFrom, Long.MAX_VALUE)
    }

    /** Отрезок [from, to] с сервера — с прежним (чужая Стена) или вместо него (своя); и на устройство. */
    private fun put(fresh: List<PageEntry>, from: Long, to: Long): List<PageEntry> {
        val came = fresh.associateBy { it.postId }
        val rest = _state.value.entries.filter { it.postId !in came && (mergeKept || it.postId < from || it.postId > to) }
        keep?.let { k -> scope.launch { runCatching { k(fresh, from, to) } } }
        return (rest + came.values).sortedByDescending { it.postId }
    }

    /**
     * Старое — при прокрутке вверх (ПЛАН-(ОЛ) ОЛ20): сначала сохранённое на устройстве, и только когда там кончилось —
     * с сервера. Без сети остаётся как есть: прокрутят ещё раз — спросим ещё раз.
     */
    fun older() {
        val s = _state.value
        val before = s.entries.minOfOrNull { it.postId } ?: return
        if (s.olderLoading || s.olderEnd) return
        _state.value = s.copy(olderLoading = true)
        scope.launch {
            val saved = runCatching { keptBefore?.invoke(before) }.getOrNull().orEmpty()
            if (saved.isNotEmpty()) {
                val shown = _state.value.entries.map { it.postId }.toSet()
                _state.value = _state.value.copy(
                    entries = (_state.value.entries + saved.filter { it.postId !in shown }).sortedByDescending { it.postId }, olderLoading = false,
                )
                return@launch
            }
            val page = if (serverEnd) PageStep.Page(emptyList()) else pages.older(userId, before, FEED_PAGE)
            _state.value = if (page is PageStep.Page) {
                serverEnd = page.entries.size < FEED_PAGE
                val from = if (serverEnd) 1L else page.entries.minOf { it.postId }
                val entries = if (page.entries.isEmpty()) _state.value.entries else put(page.entries, from, before - 1)
                _state.value.copy(entries = entries, olderLoading = false, olderEnd = serverEnd)
            } else {
                _state.value.copy(olderLoading = false)
            }
        }
    }

    /** Запись изменилась: последняя страница перечитывается вся, старая запись — одна. */
    private suspend fun changed(postId: Long) {
        if (postId in 1..<pageFrom) {
            val page = pages.older(userId, postId + 1, 1) as? PageStep.Page ?: return
            _state.value = _state.value.copy(entries = put(page.entries.filter { it.postId == postId }, postId, postId))
        } else {
            readAgain()
        }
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
    fun remove(postId: Long) = remove(listOf(postId))

    /** Убрать выбранные. Записи на сервере уже нет — её нет и здесь: убрали с другого устройства. */
    fun remove(postIds: List<Long>) {
        scope.launch {
            for (id in postIds) {
                when (val outcome = pages.remove(id)) {
                    is CarryStep.Carried, CarryStep.NotFound -> _state.value = _state.value.copy(entries = put(emptyList(), id, id))
                    is CarryStep.Refused -> _state.value = _state.value.copy(trouble = words().trouble.refused(outcome.reason))
                    else -> _state.value = _state.value.copy(trouble = words().page.couldNotRemove)
                }
            }
            if (_state.value.trouble == null) readAgain()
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
                SwitchStep.Switched -> changed(postId)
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

    /** Новых подписчиков Стены — из ответа, который раз в минуту считает новое в «Друзьях». */
    fun followersNew(count: Int) {
        val wall = _state.value.wall ?: io.tima.domain.chat.WallSettings()
        if (wall.followersNew != count) _state.value = _state.value.copy(wall = wall.copy(followersNew = count))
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
    /** Правится записанное: номер записи и её документ; 0 — пишется новая. */
    val editing: Long = 0,
    val editingDoc: io.tima.domain.chat.ComposedDoc? = null,
    /** Старое подгружается; раньше показанного ничего нет (ПЛАН-(ОЛ) ОЛ20). */
    val olderLoading: Boolean = false,
    val olderEnd: Boolean = false,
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

/** Страница ленты — столько отдаёт сервер за раз; пришло меньше — дальше ничего нет. */
const val FEED_PAGE = 50

/** Сколько страниц добирать, когда новых больше одной: дальше — пропуск честнее, чем минута ожидания. */
internal const val GAP_PAGES = 10

/** Уровень записи страницы по умолчанию — «всем» (ADR-0019): страница для того и есть. */
const val LEVEL_PAGE = 1

/** Ключ черновика своей страницы в хранилище черновиков — рядом с ключами переписок. */
const val PAGE_DRAFT_KEY = "page:self"
