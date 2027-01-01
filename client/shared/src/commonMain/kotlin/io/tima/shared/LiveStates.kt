package io.tima.shared

import io.tima.core.diag.Journal
import io.tima.core.diag.LogCode
import io.tima.core.network.EventStreamProtocol
import io.tima.core.network.StateRow
import io.tima.core.network.StatesOverHttp
import io.tima.domain.chat.Settings
import io.tima.feature.chat.ChatReceipt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * «Доставлено», «прочитано», «печатает», «в сети» — только личные переписки
 * (ПЛАН-(ОП)-ОТМЕТОК-И-ПРИСУТСТВИЯ).
 *
 * ── ЧТО ПРИХОДИТ ────────────────────────────────────────────────────────────
 *
 * Новое в канале — кадром `channel.poke`, в нём уже номер и число ([channelNews]). Об остальном
 * сервер даёт сигнал `state.poke {rev}`; здесь забирается лента после своего номера, и каждая
 * строка заменяет прежнюю правду: отметки переписки (хранятся — переживают перезапуск),
 * «печатает» и «в сети» (живут в памяти: через минуту они ложь).
 *
 * ── ЧТО УХОДИТ ──────────────────────────────────────────────────────────────
 *
 * Свои кадры живым каналом — [frames]: «печатаю», «на экране», «смотрю переписку».
 * Канала нет — кадры теряются, и при подъёме канала текущее «на экране» и «смотрю»
 * повторяются заново ([top] с −1). «Прочитано» — запросом, оно обязано дойти.
 */
class LiveStates(
    private val api: StatesOverHttp,
    private val settings: Settings,
    private val scope: CoroutineScope,
    private val now: () -> Long = { msNow() },
    /** Каналы со строкой в «Каталоге» — с сервера, без Стен людей; `null` — нет связи. */
    private val catalogue: suspend () -> Set<String>? = { null },
) {
    /** Свои кадры живому каналу. Старые вытесняются: устаревшее «печатает» хуже потерянного. */
    val frames: Channel<String> = Channel(capacity = 32, onBufferOverflow = BufferOverflow.DROP_OLDEST)

    private val _receipts = MutableStateFlow<Map<String, ChatReceipt>>(emptyMap())

    /** Отметки своих сообщений по переписке. */
    val receipts: StateFlow<Map<String, ChatReceipt>> = _receipts.asStateFlow()

    private val _typing = MutableStateFlow<Map<String, Long>>(emptyMap())

    /** Кто печатает: переписка → до какого момента (свои часы). */
    val typing: StateFlow<Map<String, Long>> = _typing.asStateFlow()

    private val _presence = MutableStateFlow<Map<String, Seen>>(emptyMap())

    /** «В сети» собеседников, чью переписку смотрю. */
    val presence: StateFlow<Map<String, Seen>> = _presence.asStateFlow()

    private val _tops = MutableStateFlow<Map<String, Top>>(emptyMap())

    /**
     * Вершины «зашли, забрали» (ПЛАН-(ОУ)): ключ `вид:сущность` — `group:…`, `channel:…`.
     * Хранятся — число непрочитанного переживает перезапуск.
     */
    val tops: StateFlow<Map<String, Top>> = _tops.asStateFlow()

    private val _muted = MutableStateFlow<Set<String>>(emptySet())

    /** Отключённые уведомления: `вид:сущность` — `chat:…`, `group:…`, `channel:…`, `community:…`. */
    val muted: StateFlow<Set<String>> = _muted.asStateFlow()

    /**
     * Вершина сущности: новое до [topId], непрочитанного [unread]; время [atMs] и текст [preview] последнего — для
     * строки Социума (ПЛАН-(СЦ) СЦ3).
     */
    data class Top(val topId: Long, val unread: Int, val atMs: Long = 0, val preview: String = "")

    /**
     * Вершина поднялась у сущности с включёнными уведомлениями: `(вид, сущность, номер)`. Зовёт
     * сборка — строка в шторке «Новое в …» (ПЛАН-(ОУ) 3.5). Ставится после постройки.
     */
    var onTopRaised: (suspend (String, String, Long) -> Unit)? = null

    /** Непрочитанное вершины стало 0: уведомление сущности снять (2026-11-30). Третье — почему, словами для журнала. */
    var onTopCleared: (suspend (String, String, String) -> Unit)? = null

    /** Каналы, у которых строка в «Каталоге» есть и у которых её точно нет, — на время запуска. */
    private var rows: Set<String> = emptySet()
    private val outside = mutableSetOf<String>()

    fun isMuted(kind: String, entityId: String): Boolean = "$kind:$entityId" in _muted.value

    /** «В сети» до [untilMs] (свои часы) или был(а) в [lastSeenMs]. */
    data class Seen(val online: Boolean, val untilMs: Long, val lastSeenMs: Long) {
        fun onlineAt(nowMs: Long): Boolean = online && untilMs > nowMs
    }

    private val protocol = EventStreamProtocol()
    private val lock = Mutex()
    private var rev: Long = -1
    private var declared = false
    private var visible = false
    private var visibleJob: Job? = null
    private var watched: String? = null
    private var watchJob: Job? = null
    private var typingTo: Pair<String, String>? = null
    private var typingSentAt = 0L
    private var typingStop: Job? = null

    /** Сохранённое прочитано — сверка при запуске ждёт его, иначе увидела бы пустоту и сняла всё (2026-11-30). */
    private val loadJob: Job = scope.launch {
            val saved = runCatching { settings.all().first() }.getOrDefault(emptyMap())
            // Один раз — ленту с начала (2027-01-01): прочитанное до 328 лежит здесь непрочитанным ([readEntity]), и
            // сервер сам его не повторит. Повтор безвреден: строка ленты — состояние, а не событие.
            rev = if (saved[TOPS_AGAIN] == "1") saved[REV]?.toLongOrNull() ?: 0 else 0
            _receipts.value = saved.filterKeys { it.startsWith(RECEIPT) }.mapNotNull { (k, v) ->
                val (d, r) = v.split(':').mapNotNull { it.toLongOrNull() }.takeIf { it.size == 2 } ?: return@mapNotNull null
                k.removePrefix(RECEIPT) to ChatReceipt(d, r)
            }.toMap()
            // «номер:непрочитано[:время:текст]» — прежняя запись из двух чисел тоже читается.
            _tops.value = saved.filterKeys { it.startsWith(TOP) }.mapNotNull { (k, v) ->
                val parts = v.split(':', limit = 4)
                val id = parts.getOrNull(0)?.toLongOrNull() ?: return@mapNotNull null
                val unread = parts.getOrNull(1)?.toLongOrNull() ?: return@mapNotNull null
                k.removePrefix(TOP) to Top(id, unread.toInt(), parts.getOrNull(2)?.toLongOrNull() ?: 0, parts.getOrNull(3).orEmpty())
            }.toMap()
            _muted.value = saved.filter { (k, v) -> k.startsWith(MUTED) && v == "1" }.keys.map { it.removePrefix(MUTED) }.toSet()
    }

    /**
     * Вершины с непрочитанным у неотключённых сущностей — «вид:номер» (ПЛАН-(СЦ) §1.19, 5): по ним сверяются
     * уведомления групп и каналов при запуске, а не по базе — тела «зашли, забрали» в базе нет до открытия.
     */
    suspend fun activeTops(): Set<String> {
        loadJob.join()
        val muted = _muted.value
        val active = _tops.value.filter { (key, top) -> top.unread > 0 && key !in muted }.keys
        return lock.withLock { active.filter { !it.startsWith(CHANNEL) || hasRow(it.removePrefix(CHANNEL)) } }.toSet()
    }

    /**
     * Список групп или каналов пришёл с сервера: у сущности без строки в «Каталоге» нет и уведомления — открыть её
     * негде, и число на «Социуме» осталось бы навсегда (заказчик 2027-01-01). Так выглядят Стены людей — внутри это
     * каналы — и то, откуда вышел с непрочитанным.
     */
    suspend fun listed(kind: String, ids: Set<String>) {
        loadJob.join()
        lock.withLock { keepListed(kind, ids) }
    }

    private suspend fun keepListed(kind: String, ids: Set<String>) {
        if (kind == "channel") {
            rows = ids
            outside -= ids
        }
        val gone = _tops.value.filter { (key, top) ->
            top.unread > 0 && key.startsWith("$kind:") && key.substringAfter(':') !in ids
        }
        for ((key, top) in gone) {
            store(key, top.copy(unread = 0))
            onTopCleared?.invoke(kind, key.substringAfter(':'), "строки в «Каталоге» нет")
        }
    }

    /** Есть ли у канала строка в «Каталоге». Незнакомый — один вопрос серверу; нет связи — считаем, что есть. */
    private suspend fun hasRow(channelId: String): Boolean {
        if (channelId in rows) return true
        if (channelId in outside) return false
        keepListed("channel", catalogue() ?: return true)
        if (channelId in rows) return true
        outside += channelId
        return false
    }

    private suspend fun store(key: String, top: Top) {
        _tops.value = _tops.value + (key to top)
        runCatching { settings.put(TOP + key, top.saved()) }
    }

    /** Группы с непрочитанным — отключённые тоже: ответ мне держится и в них (ПЛАН-(УО) УО-В1). */
    suspend fun unreadGroups(): Set<String> {
        loadJob.join()
        return _tops.value.filter { (key, top) -> top.unread > 0 && key.startsWith("group:") }.keys.map { it.substringAfter(':') }.toSet()
    }

    /**
     * Сигнал ленты или подъём канала (−1): забрать изменившееся после своего номера. На подъёме
     * — сперва повторить «на экране» и «смотрю»: прежнее соединение унесло их с собой.
     */
    suspend fun top(signal: Long) {
        if (signal < 0) {
            if (visible) frames.trySend(protocol.presenceFrame(true))
            watched?.let { frames.trySend(protocol.watchFrame(it, true)) }
            // Что умеет устройство — серверу один раз за процесс (ОУ4, ПЛАН-(ДС) §5); не дошло — повторим на
            // следующем подъёме канала.
            if (!declared) {
                val mode = api.declareDelivery()
                declared = mode != null
                if (mode != null) Journal.note(LogCode.STATES, "способ доставки", "принят" to mode)
            }
        }
        lock.withLock {
            if (signal in 0..rev) return
            val page = api.page(maxOf(rev, 0), connected = signal < 0) ?: return
            val shift = if (page.nowMs > 0) now() - page.nowMs else 0
            val again = rev <= 0
            for (row in page.rows) apply(row, shift)
            if (page.rev > rev) {
                rev = page.rev
                runCatching { settings.put(REV, rev.toString()) }
            }
            if (again) runCatching { settings.put(TOPS_AGAIN, "1") }
        }
    }

    /**
     * «В канале новое до №…» (ПЛАН-(ДС) §5): число прибавляется здесь, в ленту за ним не ходим. Записи, уже посчитанные
     * при подключении, второй раз не считаются — их номер не больше известного.
     */
    suspend fun channelNews(channelId: String, topId: Long, atMs: Long, count: Int) {
        loadJob.join()
        lock.withLock {
            val key = CHANNEL + channelId
            val was = _tops.value[key]
            if (topId <= (was?.topId ?: 0)) return
            store(key, Top(topId, minOf((was?.unread ?: 0) + maxOf(count, 1), UNREAD_MOST), atMs, was?.preview.orEmpty()))
            if (key !in _muted.value) onTopRaised?.invoke("channel", channelId, topId)
        }
    }

    /** Забрать изменившееся без сигнала: об отключённых сущностях сервер не сигналит. */
    suspend fun refresh() = top(Long.MAX_VALUE)

    private suspend fun apply(row: StateRow, shift: Long) {
        when (row) {
            is StateRow.Receipt -> {
                val was = _receipts.value[row.chatId]
                val fresh = ChatReceipt(
                    deliveredMs = maxOf(was?.deliveredMs ?: 0, row.deliveredMs),
                    readMs = maxOf(was?.readMs ?: 0, row.readMs),
                )
                if (fresh != was) {
                    _receipts.value = _receipts.value + (row.chatId to fresh)
                    runCatching { settings.put(RECEIPT + row.chatId, "${fresh.deliveredMs}:${fresh.readMs}") }
                    Journal.note(LogCode.STATES, "отметки переписки", "чат" to row.chatId.take(8), "доставлено" to fresh.deliveredMs, "прочитано" to fresh.readMs)
                }
            }
            is StateRow.Typing -> {
                val until = if (row.untilMs > 0) row.untilMs + shift else 0
                _typing.value = if (until > now()) _typing.value + (row.chatId to until) else _typing.value - row.chatId
            }
            is StateRow.Presence -> {
                _presence.value = _presence.value + (row.userId to Seen(row.online, row.untilMs + shift, row.lastSeenMs))
            }
            is StateRow.Top -> {
                val key = "${row.kind}:${row.entityId}"
                val was = _tops.value[key]
                // Запись на Стене человека приходит как «новое в канале», а строки у неё нет: новое там показывает
                // вкладка «Друзья», не уведомление.
                val unread = if (row.unread > 0 && row.kind == "channel" && !hasRow(row.entityId)) 0 else row.unread
                val fresh = Top(row.topId, unread, row.topAtMs, row.preview.ifEmpty { was?.preview.orEmpty() })
                if (fresh != was) store(key, fresh)
                // Новое, а не отметка прочтения с другого устройства: вершина выросла.
                if (row.topId > (was?.topId ?: 0) && unread > 0 && key !in _muted.value) {
                    onTopRaised?.invoke(row.kind, row.entityId, row.topId)
                }
                if ((was?.unread ?: 0) > 0 && row.unread == 0) {
                    onTopCleared?.invoke(row.kind, row.entityId, "прочитано на другом устройстве")
                }
            }
            is StateRow.Notify -> {
                val key = "${row.kind}:${row.entityId}"
                _muted.value = if (row.off) _muted.value + key else _muted.value - key
                runCatching { settings.put(MUTED + key, if (row.off) "1" else "0") }
            }
        }
    }

    /** Приложение на экране или свёрнуто. На экране — повтор раз в 30 с: иначе сервер решит, что ушёл. */
    fun visible(on: Boolean) {
        if (on == visible) return
        visible = on
        visibleJob?.cancel()
        frames.trySend(protocol.presenceFrame(on))
        if (on) {
            visibleJob = scope.launch {
                while (isActive) {
                    delay(PRESENCE_EVERY_MS)
                    frames.trySend(protocol.presenceFrame(true))
                }
            }
        }
    }

    /** Открыта личная переписка с [userId]; `null` — закрыта. Пока открыта — подтверждать раз в минуту. */
    fun watch(userId: String?) {
        if (userId == watched) return
        watched?.let { frames.trySend(protocol.watchFrame(it, false)) }
        watchJob?.cancel()
        watched = userId
        if (userId == null) return
        frames.trySend(protocol.watchFrame(userId, true))
        watchJob = scope.launch {
            while (isActive) {
                delay(WATCH_EVERY_MS)
                frames.trySend(protocol.watchFrame(userId, true))
            }
        }
    }

    /** Набирают текст в личной переписке [chatId] с [to]: «печатаю» не чаще раза в 5 с; 5 с тишины — «перестал». */
    fun typed(chatId: String, to: String) {
        val at = now()
        if (typingTo != (chatId to to) || at - typingSentAt >= TYPING_EVERY_MS) {
            typingTo?.takeIf { it != (chatId to to) }?.let { (c, t) -> frames.trySend(protocol.typingFrame(c, t, false)) }
            typingTo = chatId to to
            typingSentAt = at
            frames.trySend(protocol.typingFrame(chatId, to, true))
        }
        typingStop?.cancel()
        typingStop = scope.launch {
            delay(TYPING_EVERY_MS)
            stopTyping()
        }
    }

    /** Отправили, стёрли или ушли из переписки — «перестал». */
    fun stopTyping() {
        typingStop?.cancel()
        val (chatId, to) = typingTo ?: return
        typingTo = null
        typingSentAt = 0
        frames.trySend(protocol.typingFrame(chatId, to, false))
    }

    /** «Отключить уведомления» у сущности или включить обратно: сразу у себя, следом — серверу. */
    fun mute(kind: String, entityId: String, off: Boolean) {
        val key = "$kind:$entityId"
        _muted.value = if (off) _muted.value + key else _muted.value - key
        scope.launch {
            runCatching { settings.put(MUTED + key, if (off) "1" else "0") }
            if (!api.notify(kind, entityId, off)) {
                Journal.trouble(LogCode.STATES, "отключение уведомлений не дошло", "сущность" to key.take(16))
            }
        }
    }

    /**
     * Дочитал открытую группу или канал до [readId] (ПЛАН-(ОУ)): число гаснет у себя сразу — и на диске тоже. До 328
     * гасло только в памяти, а ответ сервера «непрочитанного 0» с нею совпадал и не записывался: после перезапуска
     * сверка видела «1» и заводила уведомление прочитанному заново.
     */
    fun readEntity(kind: String, entityId: String, readId: Long) {
        if (readId <= 0) return
        val key = "$kind:$entityId"
        val read = _tops.value[key]?.copy(unread = 0)
        if (read != null) _tops.value = _tops.value + (key to read)
        scope.launch {
            if (read != null) runCatching { settings.put(TOP + key, read.saved()) }
            api.readEntity(kind, entityId, readId)
        }
    }

    private val readSent = mutableMapOf<String, Long>()

    /** Прочитал сообщения собеседника в [chatId], написанные до [upToMs]. Повтор того же не шлётся. */
    fun read(chatId: String, upToMs: Long) {
        if (upToMs <= 0 || upToMs <= (readSent[chatId] ?: 0)) return
        readSent[chatId] = upToMs
        scope.launch {
            if (!api.read(chatId, upToMs)) {
                // Не дошло — пусть следующий показ переписки попробует снова.
                readSent.remove(chatId)
                Journal.trouble(LogCode.STATES, "отметка «прочитано» не дошла", "чат" to chatId.take(8))
            }
        }
    }

    private companion object {
        const val REV = "states.rev"
        const val RECEIPT = "states.receipt."
        const val TOP = "states.top."
        const val CHANNEL = "channel:"

        /** Непрочитанного сервер считает не больше — и сигналом не насчитаем больше. */
        const val UNREAD_MOST = 100

        /** Лента с начала уже перечитана — см. загрузку сохранённого. */
        const val TOPS_AGAIN = "states.tops.again"

        fun Top.saved(): String = "$topId:$unread:$atMs:$preview"
        const val MUTED = "states.muted."
        const val PRESENCE_EVERY_MS = 30_000L
        const val WATCH_EVERY_MS = 60_000L
        const val TYPING_EVERY_MS = 5_000L
    }
}
