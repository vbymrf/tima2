package io.tima.shared

import io.tima.core.encryption.DeviceIdentity
import io.tima.core.encryption.GroupMessageSealerOverKodium
import io.tima.core.network.AttestationDemand
import io.tima.core.network.GroupTransportOverHttp
import io.tima.core.network.HttpMessageTransport
import io.tima.core.outbox.OutboxEntry
import io.tima.core.outbox.OutboxState
import io.tima.core.outbox.SendOutcome
import io.tima.domain.account.Session
import io.tima.core.diag.Journal
import io.tima.core.diag.LogCode
import io.tima.domain.chat.Addressed
import io.tima.domain.chat.ChatKind
import io.tima.domain.chat.GroupSendStep
import io.tima.domain.chat.LEVEL_SECRET

/**
 * Отправка в группы: второй проход очереди, рядом с личным.
 *
 * ── ПОЧЕМУ ОТДЕЛЬНО, А НЕ ВНУТРИ [Sender] ───────────────────────────────────
 *
 * У личного сообщения и у группового разное всё, что делается **до** отправки: личному
 * нужны ключ эпохи escrow, устройства собеседника и конверт на каждое из них; групповому
 * — версия группового ключа и ничего больше. Общий у них ровно один шаг: взять запись из
 * очереди. Поэтому очередь одна — офлайн, повторы и дедупликация достаются группам
 * даром, — а проходы разные.
 *
 * ── ГЛАВНАЯ ОСЬ: НУЖЕН ЛИ КЛЮЧ ──────────────────────────────────────────────
 *
 * Делить работу по виду переписки неверно: **личная группа шлёт открытые сообщения** — её
 * описание это уровень 0, и шифра у него нет по назначению (ADR-0019 §2, §4). Поэтому
 * первое, что спрашивается о записи, — `level == -1`; вид контейнера отвечает лишь на
 * второй вопрос, чей ключ брать.
 *
 * ── ЧЕГО ТРЕБУЕТ ADR-0017 ───────────────────────────────────────────────────
 *
 * Escrow-блоб у группы **один на версию ключа** и заворачивается в момент ротации. Отсюда
 * инвариант §2: в группе, где в эпоху E была отправка, последняя версия GK обязана быть
 * привязана к E. Значит перед зашифрованной отправкой мало иметь ключ — нужна свежая
 * версия, иначе сообщение окажется невосстановимым по ордеру **в день отправки**, и никто
 * этого не заметит: участники читают его нормально.
 *
 * Проверку делает клиент сам (§3): событие сервера можно пропустить, будучи офлайн.
 */
class GroupSender(
    private val environment: Environment,
    network: Network,
    session: Session,
    identity: DeviceIdentity,
    /** Ротация ключа группы — та же, что по событию сервера ([GroupKeyRotation]). */
    private val rotate: suspend (String) -> Boolean,
    /**
     * Устарела ли версия ключа: эпоха её выпуска ≠ текущая.
     *
     * Отдельной функцией, а не полем: знание об эпохах живёт в сети и крипте, а этому
     * проходу нужен ответ «да или нет».
     */
    private val stale: suspend (String) -> Boolean,
    /** На что ответили и кого упомянули — серверу, чтобы он сказал им (ПЛАН-(УО)). */
    private val addressing: io.tima.domain.chat.GroupAddressing,
) {

    private val sealer = GroupMessageSealerOverKodium(session.userId, session.deviceId, identity)
    // Пометка «только продолжение» — из строки очереди по ключу идемпотентности (Решения §11.3).
    private val transport = GroupTransportOverHttp(network.groupMessages) { key -> environment.continuations.marked(key) }

    /** Что помешало проходу. Показывается человеку одной строкой, а не глотается. */
    var lastTrouble: String? = null
        private set

    /**
     * Один проход по групповым записям очереди.
     *
     * @return сколько сообщений получили окончательный исход. Отложенные (нет ключа, нет
     *   связи, медленный режим) в счёт не идут: они остались ждать, и это не результат.
     */
    suspend fun pass(): Int {
        // Как и у личного: причина прошлого отказа не должна пережить удачный проход.
        lastTrouble = null
        val groups = environment.queue.pending()
            .filter { it.state == OutboxState.QUEUED }
            .map { it.chatId }
            .distinct()
            .filter { environment.chatFacts.kindOf(it) == ChatKind.Group }
        if (groups.isEmpty()) return 0

        var done = 0
        for (groupId in groups) {
            while (true) {
                val entry = environment.queue.claimQueued(groupId) ?: break
                if (!sendOne(entry)) break
                done++
            }
        }
        return done
    }

    /** @return true, если исход окончательный (успех либо отказ навсегда). */
    private suspend fun sendOne(entry: OutboxEntry): Boolean {
        val secret = entry.level == LEVEL_SECRET

        // Ключ нужен только шифрованному. Открытое уходит без него — и это не обход
        // шифрования, а его отсутствие по назначению: такое сообщение читает тот, кому
        // ключа не дадут.
        var version = 0
        var key = ByteArray(0)
        if (secret) {
            // Инвариант ADR-0017 §2: устаревшая версия делает сообщение невосстановимым по
            // ордеру в день отправки. Ротируем до отправки, а не после.
            if (stale(entry.chatId) && !rotate(entry.chatId)) {
                return wait(entry, "не удалось обновить ключ группы — сообщение ждёт")
            }
            val latest = environment.groupKeyBook.latestVersion(entry.chatId)
            val material = latest?.let { environment.groupKeyBook.key(entry.chatId, it) }
            if (latest == null || material == null) {
                // Ключа нет вовсе: новое устройство, которому его ещё не дали. Сообщение
                // ОСТАЁТСЯ в очереди — ключ придёт с ближайшей ротацией, и оно уйдёт само.
                // Запустить ротацию может любой участник (ADR-0017 §5), поэтому ждать
                // здесь — не тупик.
                return wait(entry, "ключа группы ещё нет — сообщение ждёт")
            }
            version = latest
            key = material
        }

        // Правка и «Описание» никому не адресованы: у правки уже всё сказано исходным, у «Описания» свой `comment.reply`.
        val addressed = if (entry.editOf > 0 || entry.level == 0) Addressed.NOBODY
        else runCatching { addressing.of(entry.chatId, io.tima.core.encryption.TextBodyCodec.decodeLine(entry.body)) }.getOrDefault(Addressed.NOBODY)
        var outcome = send(entry, version, key, addressed) ?: return wait(entry, "не удалось собрать сообщение группы")
        // Сообщения, на которое ответили, у сервера нет — уходит без пометки: ответ в теле остаётся, а терять сообщение
        // из-за уведомления нельзя.
        if (addressed.replyTo > 0 && (outcome as? GroupSendStep.Refused)?.reason == "bad_reply_to") {
            Journal.note(LogCode.NOTICE, "ответ ушёл без пометки — сервер не знает сообщения", "группа" to entry.chatId.take(8))
            outcome = send(entry, version, key, addressed.copy(replyTo = 0)) ?: return wait(entry, "не удалось собрать сообщение группы")
        }
        if (addressed != Addressed.NOBODY) {
            Journal.note(LogCode.NOTICE, "адресовано в группе", "группа" to entry.chatId.take(8), "ответ" to (addressed.replyTo > 0), "упомянуто" to addressed.mentions.size)
        }

        return when (outcome) {
            // Повтор дошедшего — успех: сообщение у сервера есть, и слать его снова незачем.
            is GroupSendStep.Duplicate -> {
                environment.queue.onOutcome(entry.dedupKey, SendOutcome.Duplicate(outcome.messageId))
                true
            }

            is GroupSendStep.Sent -> {
                // Счётчик отправок под версией растёт только у шифрованного: открытое
                // ключом не пользовалось и ротацию не приближает.
                if (secret) environment.groupKeyBook.markSend(entry.chatId, version)
                environment.queue.onOutcome(entry.dedupKey, SendOutcome.Accepted(outcome.messageId, outcome.receivedAtMs))
                true
            }

            // Версия, которой сервер не знает: наш ключ новее серверного состояния.
            // Пересобирать бессмысленно, пока ключи не сойдутся.
            GroupSendStep.UnknownKeyVersion ->
                wait(entry, "сервер не знает нашей версии ключа — сообщение ждёт")

            GroupSendStep.Banned -> {
                lastTrouble = "вы заблокированы в этой группе"
                Journal.trouble(LogCode.QUEUE_REFUSED, "сервер отказал сообщению навсегда", "причина" to "banned", "переписка" to entry.chatId)
                environment.queue.onOutcome(entry.dedupKey, SendOutcome.Permanent("banned"))
                true
            }

            is GroupSendStep.SlowMode ->
                wait(entry, "медленный режим: подождите ${outcome.retryAfterSec} с", outcome.retryAfterSec * 1000L)

            is GroupSendStep.Offline ->
                wait(entry, "нет связи с сервером", outcome.retryAfterMs, network = true)

            // Сервер требует аттестацию у этого телефона (ЗБ1): отказ устройству, а не
            // сообщению — снимется, когда телефон пройдёт проверку. Сообщение ждёт.
            is GroupSendStep.Refused if outcome.reason == AttestationDemand.CODE ->
                wait(entry, "сервер ждёт аттестацию телефона — сообщение ждёт", HttpMessageTransport.ATTESTATION_WAIT_MS)

            is GroupSendStep.Refused -> {
                lastTrouble = "сервер отказал: ${outcome.reason}"
                // Причина — в журнал: крестик у сообщения сам ничего не объясняет, а
                // `NET-ERROR 400` рядом не говорит, что именно не так.
                Journal.trouble(LogCode.QUEUE_REFUSED, "сервер отказал сообщению навсегда", "причина" to outcome.reason, "переписка" to entry.chatId)
                if (outcome.reason.startsWith("edit_")) {
                    Journal.note(LogCode.MSG_EDIT, "правка не принята сервером", "причина" to outcome.reason, "переписка" to entry.chatId)
                }
                environment.queue.onOutcome(entry.dedupKey, SendOutcome.Permanent(outcome.reason))
                true
            }
        }
    }

    /** Собрать под подпись и отправить; `null` — не собралось. */
    private suspend fun send(entry: OutboxEntry, version: Int, key: ByteArray, addressed: Addressed): GroupSendStep? {
        val assembled = sealer.sealPrepared(
            groupId = entry.chatId,
            gkVersion = version,
            key = key,
            body = entry.body,
            createdAtUnixMs = entry.createdAtMs,
            editOf = entry.editOf,
            // Корень ветки — под подписью: сервер сверяет её с `thread_root` запроса (Н24).
            threadRoot = entry.threadRoot,
            // На что ответили — там же (ПЛАН-(УО)).
            replyTo = addressed.replyTo,
        ) ?: return null
        return transport.send(
            groupId = entry.chatId,
            clientMsgId = entry.dedupKey,
            kind = KIND_TEXT,
            gkVersion = version,
            payload = assembled.payload,
            signature = assembled.signature,
            createdAtUnixMs = entry.createdAtMs,
            // Ветка уходит тем же путём и тем же ключом: это не второй контур, а
            // сообщение, у которого назван корень (ADR-0024).
            threadRoot = entry.threadRoot,
            level = entry.level,
            keyCommitment = assembled.keyCommitment,
            // Правка (ADR-0045): номер исправляемого под подписью версии 3.
            editOf = entry.editOf,
            addressed = addressed,
        )
    }

    /**
     * Сообщение остаётся в очереди и ждёт.
     *
     * Записывается беда — и это важнее самого ожидания: отправка, которая молча не
     * происходит, худшее из состояний, потому что человек видит «ждёт» и не знает, чего.
     */
    private fun wait(entry: OutboxEntry, why: String, afterMs: Long = 0, network: Boolean = false): Boolean {
        lastTrouble = why
        // Причина уходит и в очередь: её показывает подокно ждущего сообщения.
        environment.queue.onOutcome(entry.dedupKey, SendOutcome.Retry(afterMs, why, network))
        return false
    }

    private companion object {
        /** `CK_TEXT` из `envelope.proto`. */
        const val KIND_TEXT = 1
    }

    /**
     * Комментарий «Описания» группы (ПЛАН-(КВ), решение 9): ответ ветки сообщения уровня 0, открытым текстом и под
     * подписью устройства, как любое сообщение группы; «на что ответили» — тоже под подписью. Уходит сразу, мимо
     * очереди: окно комментариев ждёт ответа сервера, а в переписку уровень 0 не попадает.
     */
    suspend fun sendShowcaseComment(
        groupId: String,
        rootId: Long,
        text: String,
        replyTo: Long,
        nowMs: Long,
        /** Тело с вложениями (фото, файл…) — собранное панелью скрепки; `null` — тело из текста. */
        prepared: ByteArray? = null,
    ): GroupSendStep {
        val body = prepared ?: io.tima.core.encryption.TextBodyCodec.encodeTyped(text)
        val sealed = sealer.sealPrepared(
            groupId = groupId,
            gkVersion = 0,
            key = ByteArray(0),
            body = body,
            createdAtUnixMs = nowMs,
            threadRoot = rootId,
            replyTo = replyTo,
        ) ?: return GroupSendStep.Refused("cannot_seal")
        val outcome = transport.sendReply(
            groupId = groupId,
            clientMsgId = io.tima.core.outbox.UuidDedupKeys.newKey(),
            payload = sealed.payload,
            signature = sealed.signature,
            createdAtUnixMs = nowMs,
            level = 0,
            threadRoot = rootId,
            replyTo = replyTo,
        )
        Journal.note(LogCode.COMMENT, "комментарий описания группы", "итог" to outcome::class.simpleName.orEmpty())
        return outcome
    }
}
