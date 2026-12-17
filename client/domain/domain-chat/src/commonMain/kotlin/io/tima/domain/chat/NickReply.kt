package io.tima.domain.chat

/**
 * `@Ник` набранным текстом — ответ на **последнее** сообщение этого человека в переписке
 * (Решения §7). Через «Ответить» — на указанное, и тогда ник ничего не меняет. Сообщений человека
 * нет — ответа нет: блок ответа ссылается на сообщение, и без него остаётся упоминание.
 */
object NickReply {

    private val MENTION = Regex("""(?:^|[\s(\[{"'«])@([\p{L}\p{N}_.]+)""")

    /** Первый `@Ник` в набранном; ника нет — `null`. */
    fun nickIn(text: String): String? = MENTION.find(text)?.groupValues?.get(1)?.trimEnd('.')?.takeIf { it.isNotEmpty() }

    /** Все `@Ник` в тексте, без повторов. */
    fun nicksIn(text: String): List<String> =
        MENTION.findAll(text).map { it.groupValues[1].trimEnd('.') }.filter { it.isNotEmpty() }.distinctBy { it.lowercase() }.toList()

    /** Назван ли [person] в тексте — своим ником или именем одним словом. */
    fun names(text: String, person: ChatPerson): Boolean =
        nicksIn(text).any { it.equals(person.nick, ignoreCase = true) || it.equals(person.userName, ignoreCase = true) }

    /**
     * Кто это из [people]: по нику, а нет такого — по имени, если оно одно на всех. Двое с одним именем — никто: ник
     * один на человека, имя — нет, и угадывать, кого из них имели в виду, нельзя.
     */
    fun whoIs(nick: String, people: Map<String, ChatPerson>): String? =
        people.entries.firstOrNull { it.value.nick.equals(nick, ignoreCase = true) }?.key
            ?: people.entries.filter { it.value.userName.equals(nick, ignoreCase = true) }.singleOrNull()?.key

    /**
     * Кому и на что ответ. [people] — участники по идентификатору; [lines] — переписка, новые
     * первыми (как отдаёт база).
     */
    fun target(text: String, people: Map<String, ChatPerson>, lines: List<ChatLine>): Pair<String, Long>? {
        val nick = nickIn(text) ?: return null
        val who = people.entries.firstOrNull { (_, p) ->
            p.nick.equals(nick, ignoreCase = true) || p.userName.equals(nick, ignoreCase = true)
        }?.key ?: return null
        val last = lines.firstOrNull { it.senderId == who && !it.outgoing && it.serverId > 0 && !it.deleted } ?: return null
        return who to last.serverId
    }
}
