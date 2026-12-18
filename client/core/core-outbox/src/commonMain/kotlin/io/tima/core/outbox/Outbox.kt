package io.tima.core.outbox

import io.tima.domain.chat.EditQueue
import io.tima.domain.chat.KIND_TEXT
import io.tima.domain.chat.LEVEL_SECRET
import io.tima.domain.chat.OutgoingQueue

/**
 * Состояние исходящего сообщения — [Plan.md §3.4](../../../../../../../../doc_mig/Plan.md).
 *
 * ```
 * QUEUED → SEALED → SENDING → SENT
 *   ↑                  ↓
 *   └── отказ временный ┘        отказ по сути → DEAD
 * ```
 *
 * **Почему `SEALED` отдельно от `QUEUED`.** Запечатывание позднее: в очереди лежит
 * открытый текст (под шифрованием хранилища), а конверт собирается **перед
 * посылкой**. Так требует ADR-0016, и причина не в экономии: за время ожидания в
 * очереди — а после суток офлайна это сутки — успевает **смениться ключ эпохи
 * escrow**. Заранее запечатанный конверт унёс бы устаревший ключ, и сообщение стало
 * бы недоступно по ордеру, то есть нарушило бы ADR-0004 молча.
 *
 * **Чего здесь нет и почему.** В схеме плана есть ещё `DRAFT` и `ACKED`.
 *
 * `DRAFT` — это черновик в редакторе: он не в очереди, у него нет ни попыток, ни
 * ключа идемпотентности, и очередь про него ничего не знает. Заводить его состоянием
 * здесь значило бы отдать очереди работу редактора.
 *
 * `ACKED` — подтверждение доставки на устройство получателя. Такого признака на
 * сервере **нет**: сверка Д3 показала, что `POST /messages` отдаёт свой
 * идентификатор, а «доставлено на устройство» не отслеживается вовсе. Ввести
 * состояние, в которое нечем перейти, — значит нарисовать функцию, которой нет.
 * Появится признак на сервере — появится и состояние.
 */
enum class OutboxState {
    /** В очереди: тело есть, конверта ещё нет. */
    QUEUED,

    /**
     * Конверт собран под конкретную эпоху escrow и ждёт отправки.
     *
     * Живёт недолго и **не переживает перезапуск**: конверт держится в памяти, а не
     * на диске. Так задумано — устаревший конверт на диске хуже, чем повторное
     * запечатывание.
     */
    SEALED,

    /** Конверт отдан транспорту, ответа нет. */
    SENDING,

    /** Сервер принял. Терминальное. */
    SENT,

    /**
     * Отправка невозможна и повторять бессмысленно: конверт отвергнут по сути.
     * Терминальное — в отличие от временного отказа, который возвращает в [QUEUED].
     */
    DEAD,
}

/**
 * Запись очереди.
 *
 * @param dedupKey ключ идемпотентности, назначенный **клиентом до первой попытки** —
 *   иначе повтор после обрыва даёт дубль у собеседника. Он же уезжает в заголовке
 *   `X-Client-Msg-Id`, по нему же сервер опознаёт повтор, он же уникален в базе
 *   (инвентарь, пункт 8).
 * @param body `zstd(protobuf(MessageBody))` — те же байты, что уйдут в конверт, но
 *   пока под шифрованием хранилища. Один кодек на провод и на диск.
 * @param sealedForEpoch идентификатор ключа эпохи escrow, под который собран конверт.
 *   Смена эпохи делает конверт негодным, и по этому полю это видно.
 */
data class OutboxEntry(
    val dedupKey: String,
    val chatId: String,
    val body: ByteArray,
    /**
     * Круг сообщения (ADR-0019): −1 — шифр, 0…3 — открытое.
     *
     * Отправитель решает по нему **один** вопрос: нужен ли ключ. Всё остальное про
     * уровень знает сервер — здесь это данные, а не ось.
     */
    val level: Int = LEVEL_SECRET,
    /**
     * Корень ветки (ADR-0024): 0 — обычное сообщение. Номер СЕРВЕРНЫЙ: ветку называют
     * одним числом на всех устройствах.
     *
     * Лежит в очереди, а не подставляется при отправке, по той же причине, что и круг:
     * отправка может случиться после перезапуска, и к этому времени экрана уже нет.
     */
    val threadRoot: Long = 0,
    /**
     * Вид содержимого — `ContentKind` из `envelope.proto`: 1 текст, 6 системное (Л14).
     *
     * Лежит в очереди, а не подставляется при отправке, по той же причине, что круг и
     * ветка: отправка бывает после перезапуска, и решать тогда уже нечем.
     */
    val kind: Int = KIND_TEXT,
    /**
     * Правка (ADR-0045): серверный номер исправляемого сообщения; 0 — обычное сообщение.
     * Уходит в подписанные метаданные — версия 3 конверта, `tima.group_message.v3` в группе.
     */
    val editOf: Long = 0,
    val state: OutboxState = OutboxState.QUEUED,
    val attempts: Int = 0,
    val nextAttemptAtMs: Long = 0,
    val createdAtMs: Long = 0,
    /**
     * Когда сервер принял, по его часам (`received_at_unix_ms`, 2026-10-29); 0 — ещё не принят или сервер
     * старше. Ложится в `server_ts`: по нему своё стоит на месте и на этом устройстве.
     */
    val serverAtMs: Long = 0,
    /** Код отказа сервера, когда состояние DEAD; иначе `null`. Для подокна повтора и журнала. */
    val failReason: String? = null,
    val serverMessageId: Long? = null,
    /**
     * Тип — `Long`, как у сервера (`escrow.key.id`). В первой редакции здесь стоял `Int`, и
     * приложению пришлось бы сужать серверное число приведением — то есть однажды
     * записать не тот идентификатор эпохи и собрать конверт под чужой ключ. Столбец в базе
     * и так INTEGER, то есть 64-битный.
     */
    val sealedForEpoch: Long? = null,
) {
    override fun equals(other: Any?): Boolean = other is OutboxEntry &&
        dedupKey == other.dedupKey && chatId == other.chatId &&
        body.contentEquals(other.body) && state == other.state &&
        attempts == other.attempts && nextAttemptAtMs == other.nextAttemptAtMs &&
        createdAtMs == other.createdAtMs && serverMessageId == other.serverMessageId &&
        sealedForEpoch == other.sealedForEpoch

    override fun hashCode(): Int {
        var h = dedupKey.hashCode()
        h = 31 * h + chatId.hashCode()
        h = 31 * h + body.contentHashCode()
        h = 31 * h + state.hashCode()
        h = 31 * h + attempts
        h = 31 * h + nextAttemptAtMs.hashCode()
        h = 31 * h + createdAtMs.hashCode()
        h = 31 * h + (serverMessageId?.hashCode() ?: 0)
        h = 31 * h + (sealedForEpoch ?: 0L).hashCode()
        return h
    }
}

/** Запись вместе с собранным конвертом — то, что уходит транспорту. */
data class ReadyToSend(
    val entry: OutboxEntry,
    val envelope: ByteArray,
) {
    override fun equals(other: Any?): Boolean = other is ReadyToSend &&
        entry == other.entry && envelope.contentEquals(other.envelope)

    override fun hashCode(): Int = 31 * entry.hashCode() + envelope.contentHashCode()
}

/** Чем закончилась попытка отправки. */
sealed interface SendOutcome {
    /** Сервер принял конверт. */
    data class Accepted(val serverMessageId: Long, val receivedAtMs: Long = 0) : SendOutcome

    /**
     * Сервер уже видел этот `dedup_key` — то есть предыдущая попытка **дошла**, а
     * ответ до нас не добрался.
     *
     * Это подтверждение, а не ошибка. Без отдельного случая дедупликация на сервере
     * превратилась бы в вечный цикл повторов на клиенте.
     */
    data class Duplicate(val serverMessageId: Long, val receivedAtMs: Long = 0) : SendOutcome

    /**
     * Временный отказ: сеть, 5xx, таймаут. Вернётся в очередь.
     *
     * @param reason **причина словами** — только для диагностики, на решение очереди она
     *   не влияет. Без неё «не ушло» неотличимо от «не ушло»: 401 с просроченным токеном,
     *   500 на сервере и неизвестный ответ посредника выглядят одинаково, а искать их надо
     *   в разных местах. Первый же прогон по стенду после её появления показал, что
     *   выяснять причину нечем — потому она и появилась.
     */
    data class Retry(
        val afterMs: Long = 0,
        val reason: String = "",
        /** Не дошли до сервера — а не он отказал: такое ожидание обрывает [Outbox.networkBack]. */
        val network: Boolean = false,
    ) : SendOutcome

    /**
     * Отказ по сути: подпись не сходится, конверт не проходит проверку сервера.
     * Повтор ничего не изменит.
     */
    data class Permanent(val reason: String) : SendOutcome
}

/**
 * Хранилище очереди. Реализуется `core-database`; в тестах — в памяти.
 *
 * По плану (§3.4.2) это **колонки в таблице `messages`, а не отдельная таблица**:
 * иначе у одного сообщения снова два источника правды, как было в v1 с `chats.json`
 * против SQLite. Интерфейс от этого не меняется — меняется только реализация.
 */
interface OutboxStore {

    /**
     * Кладёт запись, если такого `dedupKey` ещё нет.
     *
     * @return `false`, если запись уже была. **Не ошибка:** повторная постановка
     *   случается штатно, когда догон истории пересёкся с живым каналом.
     */
    fun putIfAbsent(entry: OutboxEntry): Boolean

    fun byDedupKey(dedupKey: String): OutboxEntry?

    /**
     * Отказанное — обратно в очередь: время [nowMs], круг [level], попытки в ноль, причина
     * стёрта. `false` — записи нет или она не DEAD.
     */
    fun retryDead(dedupKey: String, nowMs: Long, level: Int): Boolean

    /**
     * Убрать неотправленное: отказанное (DEAD) или ждущее (QUEUED). Запечатанное и
     * улетающее не трогаем — конверт уже собран, а у SENDING ответ сервера в пути.
     */
    fun deleteUnsent(dedupKey: String): Boolean

    /**
     * Следующая запись, готовая к запечатыванию: [OutboxState.QUEUED] и срок пришёл.
     * Состояние **не меняет** — переводит [Outbox].
     */
    fun nextQueued(nowMs: Long): OutboxEntry?

    /**
     * То же, но **в пределах одной переписки**.
     *
     * Нужно потому, что ключ эпохи escrow — свойство ПЕРЕПИСКИ (`GET /escrow/key`
     * спрашивается по `chat_id`), а не приложения. Пока переписка была одна, разницы не
     * было; с двумя запечатывание «следующего любого» под ключ одной из них собирает
     * конверт не тем ключом.
     */
    fun nextQueued(chatId: String, nowMs: Long): OutboxEntry?

    /**
     * Забирает запечатанную запись и переводит её в [OutboxState.SENDING].
     *
     * Взятие и перевод — **одно действие**: между «выбрал» и «пометил» нельзя
     * оказаться, иначе два вызова возьмут одну запись и сообщение уйдёт дважды.
     */
    fun claimSealed(): OutboxEntry?

    fun update(entry: OutboxEntry)

    /**
     * Возвращает в [OutboxState.QUEUED] всё, что застряло в [OutboxState.SENDING] и
     * [OutboxState.SEALED].
     *
     * @return сколько записей вернулось.
     */
    fun requeueStuck(): Int

    /** Незавершённое — для показа очереди и для диагностики. */
    fun pending(): List<OutboxEntry>
}

/**
 * Очередь исходящих: единственное место, где живёт жизненный цикл отправки.
 *
 * **Что гарантирует** (выход этапа К3): не терять и не дублировать **ни в одном
 * состоянии**. Оба свойства держатся на устройстве, а не на аккуратности вызывающего:
 *
 * - **не теряет** — при старте всё зависшее в `SENDING` и `SEALED` возвращается в
 *   `QUEUED` ([recoverOnStart]). В v1 убитое посреди отправки сообщение оставалось в
 *   `SENDING` навсегда, то есть пропадало без следа для человека (инвентарь, пункт 7);
 * - **не дублирует** — ключ записи это `dedupKey`, и сервер по нему же опознаёт
 *   повтор. Ответ [SendOutcome.Duplicate] считается успехом.
 *
 * Машина **синхронная и без корутин** намеренно: её правильность зависит от порядка
 * переходов и от часов, а не от планировщика. Кто её крутит — дело вызывающего (К4).
 */
class Outbox(
    private val store: OutboxStore,
    private val nowMs: () -> Long,
    /**
     * Время написания своего сообщения — по часам сервера (беда 2026-10-29, «сообщения в прошлом»): оно уходит
     * в конверт и ставит неотправленное на место, а часы устройства бывают неверны. Сроки повторов — по
     * [nowMs]: с ними сравнивает цикл отправки.
     */
    private val stampMs: () -> Long = nowMs,
    /**
     * Задержки повторов по числу сделанных попыток. Значения — из живых испытаний v1
     * (`LinkState.retryDelayMs`): секунда, пять, две минуты. Последняя повторяется.
     */
    private val backoffMs: List<Long> = listOf(1_000, 5_000, 120_000),
) : OutgoingQueue, EditQueue {

    /**
     * Кэш конвертов, привязанный к эпохе. **В памяти, а не в базе** — конверт,
     * переживший перезапуск, унёс бы ключ эпохи, которой уже нет.
     *
     * Смысл кэша один: не шифровать заново на каждом повторе **внутри одной эпохи**.
     * Отсюда следствие, которое стоит держать в голове: запись в `QUEUED` с непустым
     * `sealedForEpoch` — законное состояние. Оно означает «ждёт повтора, конверт ещё
     * годен», и `sealNext` его узнаёт.
     */
    private val sealedEnvelopes = HashMap<String, ByteArray>()

    /**
     * Эпоха, под которую собран кэш, — **по переписке**.
     *
     * Одного значения на всю очередь не хватает: ключ эпохи escrow спрашивается у сервера
     * по `chat_id`, и у каждой переписки он свой. С одним значением переключение между
     * двумя переписками выбрасывало бы кэш на каждом шаге, а `sealedForEpoch` записывался
     * бы чужим числом.
     */
    private val cachedEpochs = HashMap<String, Long>()

    override fun enqueue(
        dedupKey: String,
        chatId: String,
        body: ByteArray,
        level: Int,
        threadRoot: Long,
        kind: Int,
    ): Boolean = enqueue(dedupKey, chatId, body, level, threadRoot, kind, now = nowMs())

    /** Правка — та же очередь: отправка, повтор и отказ у неё те же, что у сообщения. */
    override fun enqueueEdit(dedupKey: String, chatId: String, body: ByteArray, level: Int, editOf: Long): Boolean {
        require(editOf > 0) { "правка без номера исходного" }
        require(dedupKey.isNotBlank()) { "dedupKey пустой: по нему опознаётся повтор" }
        require(body.isNotEmpty()) { "тело пустое" }
        val now = nowMs()
        return store.putIfAbsent(
            OutboxEntry(
                dedupKey = dedupKey,
                chatId = chatId,
                body = body,
                level = level,
                editOf = editOf,
                state = OutboxState.QUEUED,
                nextAttemptAtMs = now,
                createdAtMs = stampMs(),
            ),
        ).also { if (it) poke() }
    }

    /** Тот же вызов с умолчанием: круг по умолчанию — шифр. */
    fun enqueue(dedupKey: String, chatId: String, body: ByteArray): Boolean =
        enqueue(dedupKey, chatId, body, LEVEL_SECRET, threadRoot = 0, kind = KIND_TEXT)

    private fun enqueue(
        dedupKey: String,
        chatId: String,
        body: ByteArray,
        level: Int,
        threadRoot: Long,
        kind: Int,
        now: Long,
    ): Boolean {
        require(dedupKey.isNotBlank()) { "dedupKey пустой: по нему опознаётся повтор" }
        require(body.isNotEmpty()) { "тело пустое" }
        return store.putIfAbsent(
            OutboxEntry(
                dedupKey = dedupKey,
                chatId = chatId,
                body = body,
                level = level,
                threadRoot = threadRoot,
                kind = kind,
                state = OutboxState.QUEUED,
                nextAttemptAtMs = now,
                createdAtMs = stampMs(),
            ),
        ).also { if (it) poke() }
    }

    /**
     * Вызывается **при каждом запуске**, до первой попытки отправки.
     *
     * Кэш конвертов при этом пуст по определению — он в памяти, — поэтому и `SEALED`
     * возвращается в очередь: конверта для него больше нет.
     *
     * **Зовёт это `shared/Assembly.kt`, при сборке аккаунта** — и названо здесь потому,
     * что полтора месяца не звал никто, кроме тестового стенда. Метод был написан,
     * покрыт проверками и мёртв: сообщение, застрявшее в `SENDING`, стояло в очереди
     * пять суток (realme 2026-09-23). Проверка на месте вызова невозможна — он в
     * Compose-сборке; значит остаётся эта строка.
     *
     * @return сколько записей вернулось. Ненулевое значит, что предыдущий запуск был
     *   прерван, и это стоит видеть в диагностике.
     */
    fun recoverOnStart(): Int {
        sealedEnvelopes.clear()
        cachedEpochs.clear()
        return store.requeueStuck()
    }

    /**
     * Запечатывает следующее готовое сообщение **этой переписки** под её текущую эпоху
     * escrow.
     *
     * **Переписка в подписи не для порядка.** Ключ эпохи escrow спрашивается у сервера по
     * `chat_id`, то есть у каждой переписки он свой. В первой редакции здесь была одна
     * эпоха на всю очередь, и с двумя переписками это означало конверт, собранный под
     * ключ чужой переписки, — причём кэш конвертов сбрасывался бы на каждом переключении
     * между ними. Пока переписка была одна, разницы не было видно.
     *
     * @param chatId переписка, чьё сообщение запечатываем.
     * @param epochKeyId идентификатор ключа эпохи ЭТОЙ переписки, полученный от сервера
     *   (`GET /api/v1/escrow/key`). Смена значения обнуляет кэш этой переписки и
     *   возвращает её запечатанное в очередь: конверт под прошлую эпоху негоден.
     * @param seal собирает конверт из тела. Здесь это `core-encryption`; очередь про
     *   криптографию ничего не знает и знать не должна.
     * @return `null`, если сейчас нечего: очередь этой переписки пуста либо срок не пришёл.
     */
    fun sealNext(chatId: String, epochKeyId: Long, seal: (OutboxEntry) -> ByteArray): OutboxEntry? {
        val previous = cachedEpochs[chatId]
        if (previous != null && previous != epochKeyId) discardSealed(chatId)
        cachedEpochs[chatId] = epochKeyId

        val entry = store.nextQueued(chatId, nowMs()) ?: return null
        // Повтор внутри одной эпохи берёт готовый конверт — ровно для этого кэш и
        // существует. Годность проверяется по записи, а не по cachedEpoch: cachedEpoch
        // к этой строке уже равен epochKeyId, а под какую эпоху собран конверт — свойство
        // записи. Те же байты на повторе — это и есть повтор: сервер опознаёт его по
        // dedup_key, поэтому пересобирать конверт незачем.
        val ready = if (entry.sealedForEpoch == epochKeyId) sealedEnvelopes[entry.dedupKey] else null
        val envelope = ready ?: seal(entry).also {
            require(it.isNotEmpty()) { "запечатывание вернуло пустой конверт" }
            sealedEnvelopes[entry.dedupKey] = it
        }
        val updated = entry.copy(state = OutboxState.SEALED, sealedForEpoch = epochKeyId)
        store.update(updated)
        return updated
    }

    /**
     * Забирает запечатанное и переводит в `SENDING`.
     *
     * @return запись вместе с конвертом, либо `null`, если запечатанного нет.
     */
    fun claimForSend(): ReadyToSend? {
        val entry = store.claimSealed() ?: return null
        val envelope = sealedEnvelopes[entry.dedupKey]
            // Конверта в кэше нет — значит эпоха сменилась или кэш очищен. Молча
            // отправлять нечего, и терять запись нельзя: возвращаем в очередь.
            ?: run {
                store.update(entry.copy(state = OutboxState.QUEUED, sealedForEpoch = null))
                return null
            }
        return ReadyToSend(entry, envelope)
    }

    /**
     * Учитывает результат попытки.
     *
     * Вызов обязателен для каждой записи, полученной из [claimForSend]: без него она
     * останется в `SENDING` до следующего [recoverOnStart]. Это страховка, а не
     * рабочий путь.
     */
    /**
     * Взять следующее ожидающее сообщение переписки и отдать его на отправку **без
     * конверта**.
     *
     * Для групповых сообщений: у них нет фазы `SEALED`, потому что нет и конверта —
     * шифрует групповой ключ (или не шифрует вовсе, если это уровень 0…3). Личный путь
     * этим методом не пользуется: там между очередью и отправкой обязательно стоит
     * запечатывание под ключ эпохи escrow.
     *
     * Перевод в `SENDING` идёт вместе с выбором, как и в [claimForSend]: между ними
     * нельзя оказаться, иначе два прохода возьмут одну запись и сообщение уйдёт дважды.
     */
    fun claimQueued(chatId: String): OutboxEntry? {
        val entry = store.nextQueued(chatId, nowMs()) ?: return null
        val claimed = entry.copy(state = OutboxState.SENDING)
        store.update(claimed)
        return claimed
    }

    /**
     * Повторить отказанное (решение заказчика 2026-09-19): та же запись, снова в очередь, с
     * текущим кругом — причиной отказа чаще всего и был круг. Конверта у DEAD нет.
     */
    fun retryDead(dedupKey: String, level: Int): Boolean =
        store.retryDead(dedupKey, stampMs(), level).also { if (it) poke() }

    /**
     * Очередь пополнилась (беда 2026-10-29): отправка запускается от этого, а не только от изменения списка
     * переписок — новое сообщение, датированное раньше последнего в переписке, список не меняет.
     */
    val changes: kotlinx.coroutines.flow.SharedFlow<Unit> get() = _changes
    private val _changes = kotlinx.coroutines.flow.MutableSharedFlow<Unit>(
        extraBufferCapacity = 1,
        onBufferOverflow = kotlinx.coroutines.channels.BufferOverflow.DROP_OLDEST,
    )

    private fun poke() {
        _changes.tryEmit(Unit)
    }

    /** Запись как есть — для журнала и подокна; `null` — нет такой. */
    fun entry(dedupKey: String): OutboxEntry? = store.byDedupKey(dedupKey)

    /** Убрать неотправленное — отказанное или ждущее (заказчик 2026-09-19). */
    fun deleteUnsent(dedupKey: String): Boolean = store.deleteUnsent(dedupKey)

    /**
     * @return `false` — результат **опоздал**: записи в `SENDING` уже нет, применять его
     *   не к чему.
     */
    fun onOutcome(dedupKey: String, outcome: SendOutcome): Boolean {
        val entry = store.byDedupKey(dedupKey)
            ?: error("нет записи $dedupKey: результат пришёл не на своё сообщение")
        // ── ОПОЗДАВШИЙ РЕЗУЛЬТАТ — НЕ ОШИБКА КОДА ───────────────────────────
        //
        // Здесь стоял `require`, и он ронял **всё приложение**. Стоило этого на realme
        // 2026-09-23: восстановление очереди вернуло запись из `SENDING` в `QUEUED`,
        // пока отправитель ходил за ключом группы, — и приложение закрылось само на
        // первом же запуске, в первый же день, когда восстановление доехало до телефона.
        //
        // Корень той беды починен в `Assembly`: восстановление зовётся раз на процесс.
        // Но `require` здесь неверен и сам по себе — состояние записи меняют и
        // восстановление, и человек («Удалить неотправленное», «Повторить»). Гонка с
        // ними возможна всегда, и она **не ошибка программиста**.
        //
        // Уронить приложение, защищая запись в очереди, — обмен худший из возможных:
        // теряется всё, что человек делал, ради одной строки, которую можно просто не
        // писать.
        if (entry.state != OutboxState.SENDING) {
            return false
        }
        if (outcome is SendOutcome.Retry && outcome.network) waitingForNetwork += dedupKey else waitingForNetwork -= dedupKey
        val updated = when (outcome) {
            is SendOutcome.Accepted -> {
                sealedEnvelopes.remove(dedupKey)
                entry.copy(state = OutboxState.SENT, serverMessageId = outcome.serverMessageId, serverAtMs = outcome.receivedAtMs)
            }
            // Повтор дошедшего — успех. Отличается только тем, откуда узнали.
            is SendOutcome.Duplicate -> {
                sealedEnvelopes.remove(dedupKey)
                entry.copy(state = OutboxState.SENT, serverMessageId = outcome.serverMessageId, serverAtMs = outcome.receivedAtMs)
            }
            is SendOutcome.Retry -> entry.copy(
                // Причина ожидания ложится рядом с сообщением — её показывает подокно
                // ждущего (заказчик 2026-09-19). Тот же столбец, что у окончательного
                // отказа: вопрос один — «почему не ушло», а состояние говорит, насовсем ли.
                failReason = outcome.reason.ifBlank { null },
                // В QUEUED, а не в SEALED: пока запись ждёт, эпоха может смениться, и
                // решать это должен sealNext, а не память о прошлом конверте.
                //
                // Но sealedForEpoch и конверт в кэше **сохраняются**. Иначе кэш не
                // выполняет того, для чего заведён: повтор внутри той же эпохи платил бы
                // упаковкой ключа на каждое устройство получателя заново. Смена эпохи
                // очистит и поле, и кэш — discardSealed.
                state = OutboxState.QUEUED,
                attempts = entry.attempts + 1,
                nextAttemptAtMs = nowMs() + delayFor(entry.attempts, outcome.afterMs),
            )
            is SendOutcome.Permanent -> {
                sealedEnvelopes.remove(dedupKey)
                entry.copy(state = OutboxState.DEAD, attempts = entry.attempts + 1, failReason = outcome.reason)
            }
        }
        store.update(updated)
        return true
    }

    /**
     * Эпоха escrow сменилась у **этой переписки**: её конверты негодны.
     *
     * Вызывать при получении нового `key_id` от сервера. Отдельный метод, а не побочный
     * эффект [sealNext], потому что смена может прийти событием, когда отправлять нечего.
     * Переписка в подписи по той же причине, что и там: ключ эпохи у каждой свой, и
     * выбрасывать чужие конверты не за что.
     */
    fun onEpochChanged(chatId: String, newEpochKeyId: Long) {
        if (cachedEpochs[chatId] == newEpochKeyId) return
        discardSealed(chatId)
        cachedEpochs[chatId] = newEpochKeyId
    }

    /**
     * Сервер снова слышит (ПЛАН-(СВ) §2): кто ждал после отказа **сети**, идёт сейчас, а не по сроку — срок бывает две минуты, и
     * отмерен он, когда связи не было. Отказ самого сервера ждёт, как ждал: он просил подождать не зря.
     *
     * @return сколько сообщений поднято.
     */
    fun networkBack(): Int {
        val waiting = waitingForNetwork
        if (waiting.isEmpty()) return 0
        waitingForNetwork = emptySet()
        val at = nowMs()
        val ready = store.pending().filter { it.dedupKey in waiting && it.state == OutboxState.QUEUED && it.nextAttemptAtMs > at }
        for (entry in ready) store.update(entry.copy(nextAttemptAtMs = at))
        if (ready.isNotEmpty()) _changes.tryEmit(Unit)
        return ready.size
    }

    /** Кто ждёт срока после отказа сети. В памяти: после перезапуска очередь проходит сама. */
    @kotlin.concurrent.Volatile
    private var waitingForNetwork: Set<String> = emptySet()

    /** Незавершённое: что человек видит как «в очереди» и «отправляется». */
    fun pending(): List<OutboxEntry> = store.pending()

    /** Сколько конвертов держится в памяти — для проверок и диагностики. */
    fun cachedEnvelopeCount(): Int = sealedEnvelopes.size

    /**
     * Выбросить запечатанное **одной переписки**: у остальных эпоха не менялась, и их
     * конверты годны. Выбрасывать всё значило бы пересобирать чужие конверты при каждой
     * смене эпохи в одной переписке.
     */
    private fun discardSealed(chatId: String) {
        for (entry in store.pending()) {
            if (entry.chatId != chatId) continue
            sealedEnvelopes.remove(entry.dedupKey)
            if (entry.state == OutboxState.SEALED) {
                store.update(entry.copy(state = OutboxState.QUEUED, sealedForEpoch = null))
            }
        }
    }

    /**
     * Задержка перед следующей попыткой.
     *
     * Подсказка сервера (`Retry-After`) сильнее нашей лестницы: он знает про свою
     * перегрузку больше нас. Ноль означает «подсказки нет».
     */
    private fun delayFor(attemptsDone: Int, hintMs: Long): Long =
        if (hintMs > 0) hintMs else backoffMs[minOf(attemptsDone, backoffMs.lastIndex)]
}
