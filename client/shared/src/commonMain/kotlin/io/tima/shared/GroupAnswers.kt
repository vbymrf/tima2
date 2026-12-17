package io.tima.shared

import io.tima.core.diag.Journal
import io.tima.core.diag.LogCode
import io.tima.core.network.EventStreamProtocol
import io.tima.domain.chat.ChatLine
import io.tima.domain.chat.ChatPerson
import io.tima.domain.chat.CommentReplyRow
import io.tima.domain.chat.FoundMessage
import io.tima.domain.chat.InAppKind
import io.tima.domain.chat.InAppNotice
import io.tima.domain.chat.InAppNotices
import io.tima.domain.chat.InAppTarget
import io.tima.domain.chat.NickReply
import io.tima.feature.shell.Window

/**
 * «Вам ответили» и «вас упомянули» в группах (ПЛАН-(УО)): карточка внутри приложения, строка в шторке и строки
 * «Общение → Ответы».
 *
 * Тела сообщений группы телефон сам не получает («зашли, забрали»), поэтому событие несёт только номера, а текст берётся
 * одним сообщением по номеру ([find]) и открывается ключом группы. **В переписку оно не пишется:** группу по-прежнему
 * читают, открыв её.
 *
 * ── УПОМИНАНИЕ СВЕРЯЕТСЯ С ТЕКСТОМ ──────────────────────────────────────────
 *
 * Кого упомянули, называет отправитель, и подписью это не покрыто. Поэтому, пока сообщение не открыто и нашего ника в
 * нём нет, упоминания нет ни в шторке, ни в списке. Ответу сверка не нужна: «на что ответили» — под подписью.
 *
 * @param card карточка внутри приложения включена для групп. @param me моя карточка — ник и имя.
 * @param read сообщение уже прочитано — здесь или на другом устройстве; судит по вершине группы, какую телефон знает.
 * @param catchUp знает ли телефон вершину не ниже этого сообщения; нет — спросить сервер. Об отключённой группе сервер сам не
 *   напоминает, а сверка при запуске с устаревшей вершиной сочла бы группу прочитанной и сняла «Вам ответили».
 */
class GroupAnswers(
    private val notices: Notices,
    private val inside: InAppNotices,
    private val card: () -> Boolean,
    private val me: suspend () -> ChatPerson?,
    private val find: suspend (groupId: String, messageId: Long) -> FoundMessage,
    private val titleOf: suspend (groupId: String) -> String?,
    private val read: (groupId: String, messageId: Long) -> Boolean,
    private val catchUp: suspend (groupId: String, messageId: Long) -> Unit,
    private val rows: suspend () -> List<CommentReplyRow>?,
) {
    /** Сверенные упоминания: сообщение → настоящее ли. Не открывшееся сюда не попадает — спросим снова. */
    private val honest = mutableMapOf<Long, Boolean>()

    private var myCard: ChatPerson? = null

    suspend fun arrived(d: EventStreamProtocol.Decision.GroupAnswered) {
        if (!notices.mayTell(d.authorId)) return
        val card = card()
        val found = if (d.mention || card) find(d.groupId, d.messageId) else null
        val line = (found as? FoundMessage.Found)?.line
        if (line?.deleted == true) return
        if (d.mention && (line == null || !confirmed(line))) {
            Journal.note(
                LogCode.NOTICE, "упоминание не показано", "группа" to d.groupId.take(8),
                "почему" to if (line == null) "сообщение не открылось" else "ника в тексте нет",
            )
            return
        }
        if (read(d.groupId, d.messageId)) return
        notices.addressed(d.groupId, d.messageId, d.mention, d.atMs)
        catchUp(d.groupId, d.messageId)
        if (read(d.groupId, d.messageId)) return notices.entityRead("group", d.groupId, "прочитано на другом устройстве")
        if (!card || notices.messagesQuiet()) return
        val n = insideAddressed(d, notices.nameForInside(d.authorId), titleOf(d.groupId), line?.text?.ifBlank { null })
        noteInside(n, inside.arrive(n))
    }

    /**
     * Ответы человеку — для «Общение → Ответы»: на комментарии и в группах. Упоминания — только сверенные, из последних
     * [CHECKED]: открыть приходится каждое, и чужой список на двести имён не должен стоить двухсот запросов.
     */
    suspend fun list(): List<CommentReplyRow>? {
        val all = rows() ?: return null
        val checked = all.filter { it.mention }.sortedByDescending { it.atMs }.take(CHECKED)
            .filter { honest[it.commentId] ?: confirm(it) }.mapTo(HashSet()) { it.commentId }
        return all.filter { !it.mention || it.commentId in checked }
    }

    /** Текст ответа в группе — для строки списка; `null` — не открылся. */
    suspend fun textOf(row: CommentReplyRow): String? =
        (find(row.entityId, row.commentId) as? FoundMessage.Found)?.line?.takeUnless { it.deleted }?.text?.ifBlank { null }

    private suspend fun confirm(row: CommentReplyRow): Boolean {
        val line = (find(row.entityId, row.commentId) as? FoundMessage.Found)?.line ?: return false
        return (!line.deleted && confirmed(line)).also { honest[row.commentId] = it }
    }

    private suspend fun confirmed(line: ChatLine): Boolean {
        val before = myCard
        if (before != null && NickReply.names(line.text.orEmpty(), before)) return true
        // Ник мог смениться с прошлого раза — спросить ещё раз, прежде чем отказать.
        val now = me()?.also { myCard = it } ?: return false
        return now != before && NickReply.names(line.text.orEmpty(), now)
    }

    private companion object {
        const val CHECKED = 30
    }
}

/** Карточка ответа в группе: видна и без неё в самой группе и в окне «Общение»; нажатие — к сообщению. */
internal fun insideAddressed(d: EventStreamProtocol.Decision.GroupAnswered, name: String, title: String?, text: String?) = InAppNotice(
    key = InAppNotices.messageKey(d.groupId, d.messageId), kind = InAppKind.Group, chat = InAppNotices.chatKey(d.groupId),
    who = d.authorId, name = name, place = title, text = text, atMs = d.atMs,
    target = InAppTarget.Group(d.groupId, d.messageId, title),
    seenAt = setOf(InAppNotices.windowKey(Window.Activity.name.lowercase()), InAppNotices.chatKey(d.groupId), "replies:group:${d.groupId}"),
)

/**
 * Кого в группе можно упомянуть; `null` — состав не получен.
 *
 * `when` по закрытому набору, а не приведение типа: в 313 здесь стояло `as?` к одноимённому ответу другого слоя, оно
 * всегда давало `null`, и ни одно упоминание не ушло — тихо, без единой строки в журнале (живая проверка 2026-12-17).
 */
internal fun mentionable(answer: io.tima.core.network.MembersResult): List<String>? = when (answer) {
    is io.tima.core.network.MembersResult.Members -> answer.members.map { it.userId }
    is io.tima.core.network.MembersResult.NoConnection, is io.tima.core.network.MembersResult.Refused -> {
        io.tima.core.diag.Journal.trouble(io.tima.core.diag.LogCode.NOTICE, "состав для упоминаний не получен", "ответ" to (answer::class.simpleName ?: "?"))
        null
    }
}
