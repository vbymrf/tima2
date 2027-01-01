package io.tima.feature.chat

import io.tima.core.words.CurrentWords
import io.tima.core.words.Words
import io.tima.domain.chat.PageEntry
import io.tima.domain.chat.WallStep
import io.tima.domain.chat.Walls
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Лента друзей (ПЛАН-(ОЛ) ОЛ16): Стены тех, кто добавил меня в контакты, и тех, на кого я подписан.
 *
 * **Что забрали — лежит у них** (заказчик 2026-12-31): полученная запись из ленты не вычищается, даже если сервер её
 * больше не отдаёт (источник удалён, владелец убрал со Стены или сузил «Показывать»). Поэтому обновление
 * **сливает** новое с прежним, а не заменяет. Хранение — [keep] / [restore] (база устройства, §3.6); без них —
 * только на время запуска.
 *
 * **Число новых** (11а) — записи новее последней просмотренной ([seenLoad] / [seenSave]): на вкладке «Друзья», без
 * уведомлений на телефон и без числа на окне «Социум» (заказчик 2027-01-01).
 */
class FriendsFeedStore(
    private val walls: Walls?,
    private val scope: CoroutineScope,
    private val seenLoad: suspend () -> Long = { 0L },
    private val seenSave: suspend (Long) -> Unit = {},
    private val restore: (suspend () -> List<PageEntry>)? = null,
    private val keep: (suspend (List<PageEntry>) -> Unit)? = null,
    private val words: () -> Words = { CurrentWords.value },
    /** Сохранённое раньше номера, новые первыми — при прокрутке вверх, прежде сервера (§3.6). */
    private val keptBefore: (suspend (Long) -> List<PageEntry>)? = null,
) {
    private val _state = MutableStateFlow(FriendsFeedState())
    val state: StateFlow<FriendsFeedState> = _state.asStateFlow()

    private var seen: Long = -1

    /** На сервере раньше показанного ничего нет. */
    private var serverEnd = false

    private val restoring = scope.launch {
        seen = runCatching { seenLoad() }.getOrDefault(0L)
        val saved = runCatching { restore?.invoke() }.getOrNull().orEmpty()
        if (saved.isNotEmpty()) {
            _state.update { s -> s.copy(entries = merge(s.entries, saved), loaded = true) }
            recount()
        }
    }

    /** Новое с сервера — слито с прежним. Есть прежнее — спрашиваем только новее него. */
    fun refresh() {
        val w = walls ?: return
        if (_state.value.loading) return
        _state.update { it.copy(loading = true) }
        scope.launch {
            restoring.join()
            val newest = _state.value.entries.maxOfOrNull { it.postId } ?: 0L
            // Последняя страница — всегда: у недавних записей доходят правки (Р21), числа эмоций и выключатель
            // обсуждения. Новее сохранённого, если не уместилось в страницу, — отдельно «после»; старое не качается.
            val outcome = w.friendsFeed(limit = FEED_PAGE)
            when (outcome) {
                is WallStep.Ok -> {
                    var fresh = outcome.value
                    val oldestFresh = fresh.minOfOrNull { it.postId } ?: 0L
                    if (newest == 0L) serverEnd = fresh.size < FEED_PAGE
                    var from = newest
                    var turns = 0
                    while (from > 0 && outcome.value.size >= FEED_PAGE && oldestFresh > from && turns++ < GAP_PAGES) {
                        val more = (w.friendsFeed(after = from, limit = AFTER_PAGE) as? WallStep.Ok)?.value ?: break
                        fresh = fresh + more
                        if (more.size < AFTER_PAGE) break
                        from = more.maxOf { it.postId }
                    }
                    _state.update { s -> s.copy(entries = merge(s.entries, fresh), loaded = true, loading = false, olderEnd = false, trouble = null) }
                    // На устройство — только пришедшее: прежнее там уже лежит.
                    runCatching { keep?.invoke(fresh) }
                }
                is WallStep.Offline -> _state.update { it.copy(loaded = true, loading = false, trouble = words().trouble.offline) }
                is WallStep.Refused -> _state.update { it.copy(loaded = true, loading = false, trouble = words().trouble.refused(outcome.reason)) }
            }
            recount()
        }
    }

    /** Старое — при прокрутке вверх: сначала сохранённое на устройстве, кончилось — с сервера (ОЛ20). */
    fun older() {
        val w = walls ?: return
        val s = _state.value
        val before = s.entries.minOfOrNull { it.postId } ?: return
        if (s.olderLoading || s.olderEnd) return
        _state.update { it.copy(olderLoading = true) }
        scope.launch {
            val saved = runCatching { keptBefore?.invoke(before) }.getOrNull().orEmpty()
            if (saved.isNotEmpty()) {
                _state.update { it.copy(entries = merge(saved, it.entries), olderLoading = false) }
                return@launch
            }
            val page = if (serverEnd) WallStep.Ok(emptyList()) else w.friendsFeed(before = before, limit = FEED_PAGE)
            if (page is WallStep.Ok) {
                serverEnd = page.value.size < FEED_PAGE
                _state.update { it.copy(entries = merge(it.entries, page.value), olderLoading = false, olderEnd = serverEnd) }
                if (page.value.isNotEmpty()) runCatching { keep?.invoke(page.value) }
            } else {
                _state.update { it.copy(olderLoading = false) }
            }
        }
    }

    /**
     * Число новых — без самих записей: на вкладке «Друзья» (11а). Тем же ответом приходит число новых подписчиков своей
     * Стены — [onFollowers] (ПЛАН-(ДС) §6: один запрос вместо двух).
     */
    fun pollCount(onFollowers: (Int) -> Unit = {}) {
        val w = walls ?: return
        scope.launch {
            if (seen < 0) seen = runCatching { seenLoad() }.getOrDefault(0L)
            val newest = maxOf(seen, _state.value.entries.maxOfOrNull { it.postId } ?: 0L)
            val fresh = w.news(newest) ?: return@launch
            val local = _state.value.entries.count { it.postId > seen }
            _state.update { it.copy(newCount = local + fresh.friends) }
            fresh.followers?.let(onFollowers)
        }
    }

    /** Лента на экране — всё показанное просмотрено. */
    fun seenAll() {
        val newest = _state.value.entries.maxOfOrNull { it.postId } ?: return
        if (newest <= seen) {
            _state.update { it.copy(newCount = 0) }
            return
        }
        seen = newest
        _state.update { it.copy(newCount = 0) }
        scope.launch { runCatching { seenSave(newest) } }
    }

    fun troubleDismissed() = _state.update { it.copy(trouble = null) }

    private fun recount() {
        if (seen < 0) return
        _state.update { s -> s.copy(newCount = s.entries.count { it.postId > seen }) }
    }

    private fun merge(old: List<PageEntry>, fresh: List<PageEntry>): List<PageEntry> {
        // Правка доходит (Р21): пришедшая запись заменяет прежнюю с тем же номером; удалённая у источника остаётся.
        val byId = LinkedHashMap<Long, PageEntry>()
        for (e in old) byId[e.postId] = e
        for (e in fresh) byId[e.postId] = e
        return byId.values.sortedByDescending { it.postId }
    }
}

/** «После последнего» сервер отдаёт до ста за раз. */
private const val AFTER_PAGE = 100

/** Что видно в ленте друзей. */
data class FriendsFeedState(
    val entries: List<PageEntry> = emptyList(),
    val loaded: Boolean = false,
    val loading: Boolean = false,
    /** Старое подгружается; раньше показанного ничего нет (ОЛ20). */
    val olderLoading: Boolean = false,
    val olderEnd: Boolean = false,
    val newCount: Int = 0,
    val trouble: String? = null,
)
