package io.tima.core.network

import io.tima.domain.chat.GroupSendStep
import io.tima.domain.chat.GroupTransport

/**
 * Отправка в группу по HTTP — переходник к порту домена.
 *
 * Тонкий намеренно: собирает сообщение `core-encryption`, решает, что делать с исходом,
 * домен, а здесь только перевод ответов сервера в исходы, которые домен различает.
 */
class GroupTransportOverHttp(
    private val api: GroupMessagesApi,
    /** Своё исходящее помечено «только продолжение» (Решения §11.3) — по ключу идемпотентности. */
    private val continuation: (clientMsgId: String) -> Boolean = { false },
) : GroupTransport {

    override suspend fun send(
        groupId: String,
        clientMsgId: String,
        kind: Int,
        gkVersion: Int,
        payload: ByteArray,
        signature: ByteArray,
        createdAtUnixMs: Long,
        level: Int,
        threadRoot: Long,
        keyCommitment: ByteArray?,
        editOf: Long,
        addressed: io.tima.domain.chat.Addressed,
    ): GroupSendStep {
        val answer = api.send(
            groupId = groupId,
            clientMsgId = clientMsgId,
            kind = kind,
            gkVersion = gkVersion,
            payload = payload,
            signature = signature,
            createdAtUnixMs = createdAtUnixMs,
            threadRoot = threadRoot,
            replyTo = addressed.replyTo,
            level = level,
            keyCommitment = keyCommitment,
            editOf = editOf,
            onlyContinuation = continuation(clientMsgId),
            mentions = addressed.mentions,
        )
        return stepOf(answer)
    }

    override suspend fun sendReply(
        groupId: String,
        clientMsgId: String,
        payload: ByteArray,
        signature: ByteArray,
        createdAtUnixMs: Long,
        level: Int,
        threadRoot: Long,
        replyTo: Long,
    ): GroupSendStep = stepOf(
        api.send(
            groupId = groupId,
            clientMsgId = clientMsgId,
            kind = 1,
            gkVersion = 0,
            payload = payload,
            signature = signature,
            createdAtUnixMs = createdAtUnixMs,
            threadRoot = threadRoot,
            replyTo = replyTo,
            level = level,
            keyCommitment = null,
        ),
    )

    private fun stepOf(answer: SendGroupResult): GroupSendStep {
        return when (answer) {
            is SendGroupResult.Sent -> GroupSendStep.Sent(answer.messageId, answer.receivedAtMs)
            is SendGroupResult.Duplicate -> GroupSendStep.Duplicate(answer.messageId)
            SendGroupResult.UnknownKeyVersion -> GroupSendStep.UnknownKeyVersion
            SendGroupResult.Banned -> GroupSendStep.Banned
            is SendGroupResult.SlowMode -> GroupSendStep.SlowMode(answer.retryAfterSec)
            is SendGroupResult.NoConnection -> GroupSendStep.Offline(answer.link.retryDelayMs)
            is SendGroupResult.Refused -> GroupSendStep.Refused(answer.code)
        }
    }
}
