package io.tima.core.encryption

import io.tima.crypto.GroupMessageMeta
import io.tima.crypto.MessageContent
import io.tima.domain.chat.GroupMessageSealer
import io.tima.domain.chat.SealedGroupBytes

/**
 * Сборка сообщения группы — переходник к порту `domain-chat`.
 *
 * Держит идентификаторы отправителя, потому что они входят в подпись: подменить их
 * серверу нельзя, но и собрать сообщение без них невозможно.
 */
class GroupMessageSealerOverKodium(
    private val senderId: String,
    private val senderDeviceId: String,
    private val identity: DeviceIdentity,
) : GroupMessageSealer {

    override fun seal(
        groupId: String,
        gkVersion: Int,
        key: ByteArray,
        text: String,
        createdAtUnixMs: Long,
    ): SealedGroupBytes? {
        val meta = GroupMessageMeta(
            groupId = groupId,
            senderId = senderId,
            senderDevice = senderDeviceId,
            kind = KIND_TEXT,
            createdAtUnixMs = createdAtUnixMs,
            gkVersion = gkVersion,
        )
        // Нулевая версия ключа значит «открытое сообщение» (ADR-0019): шифра нет,
        // подпись есть. Это не обход шифрования, а его отсутствие по назначению —
        // такое сообщение читает тот, кому ключа не дадут.
        val assembled = if (gkVersion == 0) {
            GroupMessages.sealPlain(MessageContent.text(text), meta, identity).getOrNull()
        } else {
            GroupMessages.seal(MessageContent.text(text), meta, identity, key).getOrNull()
        } ?: return null
        return SealedGroupBytes(payload = assembled.payload, signature = assembled.signature, keyCommitment = assembled.keyCommitment)
    }

    /**
     * Собрать сообщение из ГОТОВОГО тела — того, что уже лежит в очереди.
     *
     * В очереди хранится `zstd(protobuf(MessageBody))`, собранный при постановке. Достать
     * из него текст, чтобы упаковать заново, значило бы разобрать и собрать одно и то же
     * — и однажды собрать иначе, чем в первый раз.
     *
     * @param key пустой при [gkVersion] = 0: открытое сообщение шифра не имеет.
     */
    fun sealPrepared(
        groupId: String,
        gkVersion: Int,
        key: ByteArray,
        body: ByteArray,
        createdAtUnixMs: Long,
        /** Правка (ADR-0045): номер исправляемого; 0 — обычное сообщение. */
        editOf: Long = 0,
        /**
         * Корень ветки (ADR-0024): входит в подписываемые байты (`thread_root`), и сервер сверяет
         * подпись с тем корнем, что пришёл в запросе. До 2026-10-18 здесь его не было — ответ в
         * ветке уходил с подписью «без ветки» и получал 403 `bad_signature` (журнал работ, Н24).
         */
        threadRoot: Long = 0,
        /** «На что ответили» (`reply_to`) — тоже под подписью; у комментария «Описания» группы (ПЛАН-(КВ)). */
        replyTo: Long = 0,
    ): SealedGroupBytes? {
        val meta = GroupMessageMeta(
            groupId = groupId,
            senderId = senderId,
            senderDevice = senderDeviceId,
            kind = KIND_TEXT,
            createdAtUnixMs = createdAtUnixMs,
            threadRoot = threadRoot.toULong(),
            replyTo = replyTo.toULong(),
            gkVersion = gkVersion,
        )
        val assembled = if (gkVersion == 0) {
            GroupMessages.sealPreparedPlain(body, meta, identity, editOf).getOrNull()
        } else {
            GroupMessages.sealPrepared(body, meta, identity, key, editOf).getOrNull()
        } ?: return null
        return SealedGroupBytes(payload = assembled.payload, signature = assembled.signature, keyCommitment = assembled.keyCommitment)
    }

    private companion object {
        /** `CK_TEXT` из `envelope.proto`. */
        const val KIND_TEXT = 1
    }
}
