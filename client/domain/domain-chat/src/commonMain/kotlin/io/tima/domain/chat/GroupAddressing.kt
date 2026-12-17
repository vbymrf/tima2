package io.tima.domain.chat

/** Кому лично адресовано сообщение группы: на что ответ (номер, 0 — не ответ) и кого упомянули. */
data class Addressed(val replyTo: Long = 0, val mentions: List<String> = emptyList()) {
    companion object {
        val NOBODY = Addressed()
    }
}

/**
 * Кому адресовано сообщение группы — для «вам ответили» и «вас упомянули» (ПЛАН-(УО) §4, §5).
 *
 * ── ПОЧЕМУ ЭТО ГОВОРИТ ТЕЛЕФОН ОТПРАВИТЕЛЯ ──────────────────────────────────
 *
 * Ответ лежит блоком в теле сообщения, ник — в тексте, и то и другое в закрытой группе зашифровано. Сервер текста не
 * читает и сам не узнает ни того, ни другого. Поэтому номер сообщения, на которое ответили, и список упомянутых едут
 * рядом с телом открыто: сервер узнаёт **кого**, но не **что** (заказчик 2026-12-17, УО-В2 «2а»).
 *
 * Собирается из готового тела перед самой отправкой, а не на экране: путей отправки много (строка ввода, редактор,
 * вложения, ветка), а тело у всех одно, и хранить в очереди ничего лишнего не нужно.
 *
 * @param members участники группы; `null` — не дозвонились. @param cards их карточки — ники.
 */
class GroupAddressing(
    private val me: String,
    private val now: () -> Long,
    private val members: suspend (groupId: String) -> List<String>?,
    private val cards: suspend (ids: List<String>) -> Map<String, ChatPerson>?,
) {
    private class Known(val atMs: Long, val people: Map<String, ChatPerson>)

    private val known = mutableMapOf<String, Known>()

    /**
     * @param line разобранное тело; `null` — не разобралось, тогда сообщение не адресовано никому.
     *
     * Состав не получен — сообщение уходит без упомянутых, а не ждёт: сообщение важнее уведомления о нём.
     */
    suspend fun of(groupId: String, line: DecodedLine?): Addressed {
        if (line == null) return Addressed.NOBODY
        // Ответ на сообщение другой переписки серверу не называется: номер там — не этой группы.
        val reply = line.rich?.blocks?.firstNotNullOfOrNull { it as? RichBlock.Reply }
            ?.takeIf { it.chatId.ifEmpty { groupId } == groupId && it.messageId > 0 }
        val nicks = NickReply.nicksIn(line.text)
        val mentioned = if (nicks.isEmpty()) emptyList() else mentioned(groupId, nicks).filter { it != me && it != reply?.userId }.take(MAX_MENTIONS)
        return Addressed(reply?.messageId ?: 0, mentioned)
    }

    private suspend fun mentioned(groupId: String, nicks: List<String>): List<String> {
        val was = known[groupId]?.takeIf { now() - it.atMs < KEEP_MS }
        // Ник не нашёлся в запомненном составе — человек мог вступить только что: спросить заново, но не на каждое сообщение.
        val stale = was == null || (nicks.any { NickReply.whoIs(it, was.people) == null } && now() - was.atMs > ASK_AGAIN_MS)
        val people = (if (stale) fresh(groupId) else null) ?: was?.people ?: return emptyList()
        return nicks.mapNotNull { NickReply.whoIs(it, people) }.distinct()
    }

    private suspend fun fresh(groupId: String): Map<String, ChatPerson>? {
        val ids = members(groupId)?.filter { it != me } ?: return null
        val people = ids.chunked(CARDS_AT_ONCE).fold(emptyMap<String, ChatPerson>()) { all, part -> all + (cards(part) ?: return null) }
        known[groupId] = Known(now(), people)
        return people
    }

    companion object {
        /** Столько принимает сервер; «@всем» — другое и не заказано. */
        const val MAX_MENTIONS = 10
        private const val KEEP_MS = 10 * 60_000L
        private const val ASK_AGAIN_MS = 60_000L
        private const val CARDS_AT_ONCE = 100
    }
}
