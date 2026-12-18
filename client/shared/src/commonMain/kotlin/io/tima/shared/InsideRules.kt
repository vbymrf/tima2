package io.tima.shared

import io.tima.core.diag.Journal
import io.tima.core.diag.LogCode
import io.tima.core.network.EventStreamProtocol
import io.tima.domain.chat.EntityKind
import io.tima.domain.chat.InAppAfter
import io.tima.domain.chat.InAppKind
import io.tima.domain.chat.InAppLook
import io.tima.domain.chat.InAppNotice
import io.tima.domain.chat.InAppNotices
import io.tima.domain.chat.InAppSettings
import io.tima.domain.chat.InAppTarget
import io.tima.feature.shell.Window

/**
 * Настройки уведомлений внутри приложения и «прочитано — через» (ПЛАН-(ВУ) §5, заказчик 2026-12-17). Лежат в настройках
 * устройства и между устройствами не ходят: у каждого свои уведомления (решение 17).
 */
internal object InsideKeys {
    const val ON = "notice.inside.on"

    /** Вид в чатах ([InAppLook]); имя ключа — от прежней настройки «Строк»: выбранное в ней сохраняется. */
    const val LOOK = "notice.inside.lines"
    const val TEXT = "notice.inside.text"
    const val REPLIES = "notice.inside.replies"
    const val GROUPS = "notice.inside.groups"
    const val HOLD = "notice.inside.hold"
    const val AFTER = "notice.inside.after"

    /** Сколько секунд смотреть, чтобы считалось «прочитано»; нет записи — [SEEN_DEFAULT]. */
    const val SEEN = "read.after.seconds"

    /** По умолчанию — секунда (заказчик 2026-12-17; с 2026-10-20 было 3 без выбора). */
    const val SEEN_DEFAULT = 1
    val SEEN_CHOICES = listOf(1, 2, 3, 5)

    fun settings(all: Map<String, String>) = InAppSettings(
        on = all[ON] != "0",
        look = InAppLook.of(all[LOOK]),
        showText = all[TEXT] != "0",
        replies = all[REPLIES] == "1",
        groups = all[GROUPS] == "1",
        hold = all[HOLD] == "1",
        after = InAppAfter.of(all[AFTER]),
    )

    fun seenSeconds(all: Map<String, String>): Int = all[SEEN]?.toIntOrNull()?.takeIf { it in SEEN_CHOICES } ?: SEEN_DEFAULT
}

/**
 * Ключи места, где сейчас человек, — для [InAppNotices.moved]: по ним видно, перешли ли вообще и не видно ли сообщение
 * и без карточки. Прокрутка к сообщению в том же чате — не переход.
 *
 * `null` — окно звонка: оно встаёт само, человек никуда не уходил, и показанное гаснуть от чужого звонка не должно
 * (живая проверка 2026-12-17). Кончился звонок — вернулись туда же, список на месте.
 */
internal fun insidePlace(window: Window, where: Where): Set<String>? = if (window == Window.Call) null else setOf(
    when (where) {
        Where.Nothing -> windowPlace(window)
        is Where.Chat -> InAppNotices.chatKey(where.chatId)
        is Where.ChannelFeed -> "channel:${where.channelId}"
        is Where.Comments -> commentsPlace(where.kind, where.channelId, where.postId)
        is Where.EntityReplies -> "replies:${where.kind}:${where.id}"
        is Where.Thread -> if (where.userId.isEmpty()) threadPlace(where.kind, where.id) else "appeal:${where.kind}:${where.id}:${where.userId}"
        is Where.Showcase -> "showcase:${where.kind}:${where.id}"
        is Where.Settings -> "settings"
        else -> where.toString()
    },
)

/**
 * Разговор — переписка, лента канала, комментарии, обращение, голосовая комната. Вход сюда снимает показанное, и здесь же, под
 * шапкой, показывается блок (заказчик 2026-12-18). Окна, настройки приложения, страница группы, канала и сообщества, человек,
 * «Участники», «Управление» и прочие подокна не снимают, а уведомление в них — аватаром в шапке.
 */
internal fun insideTalk(where: Where): Boolean = when (where) {
    is Where.Chat, is Where.ChannelFeed, is Where.Comments, is Where.Thread, is Where.EntityReplies, is Where.Voice -> true
    else -> false
}

private fun windowPlace(window: Window) = InAppNotices.windowKey(window.name.lowercase())
private fun commentsPlace(kind: String, entityId: String, postId: Long) = "comments:$kind:$entityId:$postId"
private fun threadPlace(kind: String, entityId: String) = "thread:$kind:$entityId"

/** Личное открыто только в самом чате; пропущенный — нигде: его снимает просмотр «Звонков» ([InAppNotices.missedSeen]). */
internal fun insideMessage(chatId: String, messageId: Long, who: String, name: String, text: String?, atMs: Long) = InAppNotice(
    key = InAppNotices.messageKey(chatId, messageId), kind = InAppKind.Message, chat = InAppNotices.chatKey(chatId), who = who, name = name, atMs = atMs,
    target = InAppTarget.Chat(chatId, messageId), seenAt = setOf(InAppNotices.chatKey(chatId)), text = text,
)

internal fun insideMissed(callId: String, who: String, name: String, atMs: Long) = InAppNotice(
    key = missedKey(callId), kind = InAppKind.Missed, chat = "call:$who", who = who, name = name, atMs = atMs,
    target = InAppTarget.Calls, seenAt = emptySet(),
)

internal fun missedKey(callId: String) = "call/$callId"

/**
 * Ответы человеку (ПЛАН-(ВУ) ВУ6): на его комментарий, под его записью, от сущности. В самом событии текста ответа нет —
 * кроме `channel.comment`, — поэтому он берётся отдельным запросом, тем же, что у «Общение → Ответы».
 *
 * Выключено в настройках — запросов нет вовсе.
 */
internal class InsideReplies(
    private val network: Network,
    private val inside: InAppNotices,
    private val enabled: () -> Boolean,
    /** Можно ли сказать; [toMe] — обратились лично: ответ мне показывается и при отключённом канале (заказчик 2026-12-18, 2б). */
    private val mayShow: suspend (kind: String, entityId: String, authorId: String, toMe: Boolean) -> Boolean,
    private val nameOf: suspend (String) -> String,
) {
    private val titles = mutableMapOf<String, String>()

    suspend fun comment(d: EventStreamProtocol.Decision.CommentArrived) {
        if (!enabled() || !mayShow(d.kind, d.channelId, d.authorId, d.reply)) return
        // Ответ на комментарий — за текстом и номером вложения; комментарий под своей записью уже с текстом.
        val row = if (d.reply || d.branch) network.threads.commentReplies(limit = RECENT)?.firstOrNull { it.kind == d.kind && it.commentId == d.commentId } else null
        show(
            InAppNotice(
                key = "comment/${d.kind}/${d.channelId}/${d.commentId}", kind = InAppKind.Reply, chat = "reply:${d.kind}:${d.channelId}",
                who = d.authorId, name = nameOf(d.authorId), place = titleOf(d.kind, d.channelId),
                text = (row?.text ?: d.text).ifBlank { null }, atMs = row?.atMs ?: d.atMs, branch = d.branch,
                target = InAppTarget.Comment(d.kind, d.channelId, d.postId, d.commentId, row?.threadCommentId ?: 0),
                seenAt = setOf(commentsPlace(d.kind, d.channelId, d.postId), "replies:${d.kind}:${d.channelId}"),
            ),
        )
    }

    /** Ответила сущность — канал, группа, сообщество: имя её, автора из команды сервер не называет. */
    suspend fun thread(d: EventStreamProtocol.Decision.ThreadAnswered) {
        if (!enabled() || !mayShow(d.kind, d.entityId, "", false)) return
        val row = network.threads.mine()?.firstOrNull { it.kind.wire == d.kind && it.entityId == d.entityId }
        val title = row?.title?.ifBlank { null } ?: titleOf(d.kind, d.entityId).orEmpty()
        show(
            InAppNotice(
                key = "thread/${d.kind}/${d.entityId}/${d.messageId}", kind = InAppKind.Reply, chat = threadPlace(d.kind, d.entityId),
                who = "${d.kind}:${d.entityId}", name = title, text = row?.preview?.ifBlank { null }, atMs = row?.lastAtMs ?: 0,
                target = InAppTarget.Thread(d.kind, d.entityId, title),
                seenAt = setOf(threadPlace(d.kind, d.entityId)),
            ),
        )
    }

    private fun show(n: InAppNotice) = noteInside(n, inside.arrive(n))

    private suspend fun titleOf(kind: String, id: String): String? {
        titles["$kind:$id"]?.let { return it }
        val entity = EntityKind.fromWire(kind) ?: return null
        return runCatching { network.invites.titles(entity, listOf(id)) }.getOrNull()?.get(id)?.also { titles["$kind:$id"] = it }
    }

    private companion object {
        /** Ответ, о котором событие, — среди последних: просить двести ради одного незачем. */
        const val RECENT = 20
    }
}

/** Одна строка журнала на каждое пришедшее: что с ним сделали. Ни текста, ни имени (ПЛАН-(ВУ) §11). */
internal fun noteInside(n: InAppNotice, out: io.tima.domain.chat.InAppOutcome) =
    Journal.note(LogCode.NOTICE, "внутри приложения", "итог" to out.word, "вид" to n.kind.name, "чей" to n.chat.substringAfterLast(':').take(8))
