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
    private val askToJoin: (suspend (String) -> Boolean)? = null,
    private val words: () -> Words = { CurrentWords.value },
) {
    private val _state = MutableStateFlow(FriendsFeedState())
    val state: StateFlow<FriendsFeedState> = _state.asStateFlow()

    private var seen: Long = -1

    init {
        scope.launch {
            seen = runCatching { seenLoad() }.getOrDefault(0L)
            val saved = runCatching { restore?.invoke() }.getOrNull().orEmpty()
            if (saved.isNotEmpty()) {
                _state.update { s -> s.copy(entries = merge(s.entries, saved), loaded = true) }
                recount()
            }
        }
    }

    /** Новое с сервера — слито с прежним. Есть прежнее — спрашиваем только новее него. */
    fun refresh() {
        val w = walls ?: return
        if (_state.value.loading) return
        _state.update { it.copy(loading = true) }
        scope.launch {
            val newest = _state.value.entries.maxOfOrNull { it.postId } ?: 0L
            // Последняя страница — всегда: у недавних записей доходят правки (Р21), числа эмоций и выключатель
            // обсуждения. Новее сохранённого, если не уместилось в страницу, — отдельно «после»; старое не качается.
            val outcome = w.friendsFeed(limit = 50)
            when (outcome) {
                is WallStep.Ok -> {
                    var fresh = outcome.value
                    val oldestFresh = fresh.minOfOrNull { it.postId } ?: 0L
                    if (newest > 0 && fresh.size >= 50 && oldestFresh > newest) {
                        (w.friendsFeed(after = newest, limit = 100) as? WallStep.Ok)?.let { fresh = fresh + it.value }
                    }
                    _state.update { s -> s.copy(entries = merge(s.entries, fresh), loaded = true, loading = false, trouble = null) }
                    runCatching { keep?.invoke(_state.value.entries) }
                }
                is WallStep.Offline -> _state.update { it.copy(loaded = true, loading = false, trouble = words().trouble.offline) }
                is WallStep.Refused -> _state.update { it.copy(loaded = true, loading = false, trouble = words().trouble.refused(outcome.reason)) }
            }
            recount()
        }
    }

    /** Число новых — без самих записей: на вкладке «Друзья» (11а). */
    fun pollCount() {
        val w = walls ?: return
        scope.launch {
            if (seen < 0) seen = runCatching { seenLoad() }.getOrDefault(0L)
            val newest = maxOf(seen, _state.value.entries.maxOfOrNull { it.postId } ?: 0L)
            val fresh = w.friendsNewCount(newest) ?: return@launch
            val local = _state.value.entries.count { it.postId > seen }
            _state.update { it.copy(newCount = local + fresh) }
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

    /** «Попроситься» в группу из события; просьба помнится до конца запуска. */
    fun ask(groupId: String) {
        val a = askToJoin ?: return
        if (groupId in _state.value.asked) return
        _state.update { it.copy(asked = it.asked + groupId) }
        scope.launch {
            if (!runCatching { a(groupId) }.getOrDefault(false)) {
                _state.update { it.copy(asked = it.asked - groupId, trouble = words().trouble.offline) }
            }
        }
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

/** Что видно в ленте друзей. */
data class FriendsFeedState(
    val entries: List<PageEntry> = emptyList(),
    val loaded: Boolean = false,
    val loading: Boolean = false,
    val newCount: Int = 0,
    val asked: Set<String> = emptySet(),
    val trouble: String? = null,
)
