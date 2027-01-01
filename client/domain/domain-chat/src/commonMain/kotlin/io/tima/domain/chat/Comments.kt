package io.tima.domain.chat

/**
 * Комментарии под записью канала и страницы человека (ADR-0024, ПЛАН-(К)-КАНАЛОВ К5).
 *
 * **Комментарий — обычное сообщение, у которого контейнер не канал, а другая запись.**
 * Отсюда всё остальное выводится, и в первую очередь то, чего здесь НЕТ: своего круга,
 * своего права и своего способа удаления. Круг берётся у корня — тем же правилом на
 * сервере и здесь.
 *
 * **Комментирует тот, кто видит запись** (решение заказчика 2026-09-08). Отдельного права
 * не спрашивается ни у контейнера, ни у подписки: видна запись — открыт и разговор.
 * Поэтому в этом файле нет ни одного признака «можно ли писать»: сервер отвечает `404` на
 * то, чего человек не видит, и `403` на закрытое обсуждение, и оба ответа названы словами.
 *
 * **Вложение одно** (ПЛАН-(КВ), решение 5). Комментарии к записи — верхний уровень; ответ на
 * комментарий ложится под него, во вложение; ответ на ответ — туда же, с цитатой того, кому
 * ответили. Третьего уровня нет: на телефоне он не читается.
 *
 * **Ветка** (решение 34, заказчик 2026-12-18): кто-то ответил на ответ — это уже разговор. Такой комментарий несёт
 * последнее сообщение ветки ([last]) и стоит в списке на его месте ([place]), а не на своём.
 */
data class CommentEntry(
    val postId: Long,
    val authorId: String,
    val text: String,
    val atMs: Long,
    /** Корень разговора. Один и тот же у всех комментариев записи. */
    val parentPostId: Long,
    /** У ответа — комментарий верхнего уровня, под которым он лежит; 0 — сам верхний уровень. */
    val threadCommentId: Long = 0,
    /** На что ответили — для цитаты; 0 — ни на что. */
    val replyTo: Long = 0,
    /** Сколько ответов под комментарием верхнего уровня: считает сервер в выдаче верхнего уровня. */
    val replies: Int = 0,
    /**
     * Тело (MessageBody открытым), если пришло. У комментария «Описания» группы текста нет вовсе —
     * он сообщение группы, и содержимое только в теле.
     */
    val body: ByteArray? = null,
    /** Последнее сообщение ветки под комментарием верхнего уровня; `null` — ветки нет. */
    val last: CommentEntry? = null,
) {
    /** Место в списке: по нему стоит комментарий и от него идут страницы. */
    val place: Long get() = last?.postId ?: postId

    override fun equals(other: Any?): Boolean =
        other is CommentEntry && postId == other.postId && authorId == other.authorId && text == other.text &&
            atMs == other.atMs && parentPostId == other.parentPostId && threadCommentId == other.threadCommentId &&
            replyTo == other.replyTo && replies == other.replies && body.contentEqualsOrBothNull(other.body) && last == other.last

    override fun hashCode(): Int = (postId * 31 + atMs).hashCode() * 31 + text.hashCode()
}

private fun ByteArray?.contentEqualsOrBothNull(other: ByteArray?): Boolean =
    if (this == null || other == null) this === other else contentEquals(other)

/** Чтение разговора под записью. */
class ReadComments(private val comments: PostComments) {

    /**
     * @param after номер последнего показанного комментария; 0 — с начала.
     *
     * Постранично «после», а не «до»: разговор читают с начала, а ленту с конца (решение
     * заказчика 2026-09-08). Порядок задаёт сервер, здесь он не переворачивается — иначе
     * два места решали бы одно и то же по-разному.
     */
    suspend fun under(channelId: String, postId: Long, after: Long = 0): CommentsStep {
        if (channelId.isBlank() || postId <= 0) return CommentsStep.Refused("bad_request")
        return comments.under(channelId, postId, after)
    }

    /** Верхний уровень страницей (ПЛАН-(КВ), решение 16: первые [PAGE] и «Показать ещё»). */
    suspend fun top(channelId: String, postId: Long, after: Long = 0, limit: Int = PAGE): CommentsStep {
        if (channelId.isBlank() || postId <= 0) return CommentsStep.Refused("bad_request")
        return comments.top(channelId, postId, after, limit)
    }

    /** Ответы под комментарием верхнего уровня — подгружаются в момент нажатия (решение 2). */
    suspend fun replies(channelId: String, postId: Long, thread: Long): CommentsStep {
        if (channelId.isBlank() || postId <= 0 || thread == 0L) return CommentsStep.Refused("bad_request")
        return comments.replies(channelId, postId, thread)
    }

    companion object {
        /** Сколько комментариев верхнего уровня за раз (решение 16). */
        const val PAGE: Int = 30
    }
}

/** Написать комментарий. */
class WriteComment(private val comments: PostComments) {

    /** @param replyTo на какой комментарий ответ (ПЛАН-(КВ)); 0 — комментарий к самой записи. */
    suspend fun write(channelId: String, postId: Long, text: String, replyTo: Long = 0): CommentStep {
        val body = text.trim()
        if (channelId.isBlank() || postId <= 0) return CommentStep.Refused("bad_request")
        // Пустой комментарий до сервера не доходит: предлагать действие, которое заведомо
        // отвергнут, значит обещать несбыточное.
        if (body.isEmpty()) return CommentStep.Empty
        if (body.length > MAX_CHARS) return CommentStep.TooLong
        return if (replyTo != 0L) comments.write(channelId, postId, body, replyTo) else comments.write(channelId, postId, body)
    }

    companion object {
        /**
         * Предел содержимого — общий для всех сообщений (ADR-0019 §3): 4096 знаков.
         * Комментарий не исключение: он и есть сообщение.
         */
        const val MAX_CHARS: Int = 4096

        /**
         * «Ответить» подставляет «@имя» в поле ввода — вложения третьего уровня нет.
         *
         * Живёт в домене, а не в экране: то же правило понадобится ветке в группе, и два
         * места, склеивающие обращение по-своему, разъедутся на первом же пробеле.
         */
        fun mention(name: String, current: String): String {
            val tag = "@${name.trim()}"
            if (name.isBlank() || current.trimStart().startsWith(tag)) return current
            return if (current.isBlank()) "$tag " else "$tag $current"
        }
    }
}

/** Что вышло из запроса разговора. */
sealed interface CommentsStep {
    /**
     * @param level круг корня. Он же круг разговора: у комментария своего нет.
     */
    data class Conversation(
        val entries: List<CommentEntry>,
        val level: Int,
        /** Может ли просящий написать; `null` — сервер не сказал (у канала пишет каждый, кто видит). */
        val allowed: Boolean? = null,
        /**
         * Как писать: пусто — этой же ручкой; `group_message` — сообщением группы (комментарий «Описания» группы —
         * ответ ветки уровня 0, подписанный устройством).
         */
        val postVia: String = "",
        /** Сервер ставит ветки на место последнего сообщения (решение 34); `false` — прежний порядок, веток нет. */
        val branches: Boolean = false,
    ) : CommentsStep

    /**
     * Корня нет: удалён, не показан нам или сам комментарий. Три случая намеренно
     * неразличимы — сервер отвечает одинаково, чтобы отказ не сообщал о существовании
     * записи.
     */
    data object NoRoot : CommentsStep

    data class Offline(val retryAfterMs: Long) : CommentsStep
    data class Refused(val reason: String) : CommentsStep
}

/** Что вышло из попытки написать. */
sealed interface CommentStep {
    data class Written(val postId: Long) : CommentStep

    /** Обсуждение выключено: у канала целиком или у этой записи. Старые видны. */
    data object Closed : CommentStep

    /** Корня нет — см. [CommentsStep.NoRoot]. */
    data object NoRoot : CommentStep

    /** Пустой текст: до сервера не отправляется. */
    data object Empty : CommentStep

    data object TooLong : CommentStep
    data class Offline(val retryAfterMs: Long) : CommentStep
    data class Refused(val reason: String) : CommentStep
}

/**
 * Порт к серверу: разговор под записью.
 *
 * Адрес разговора — канал и запись в нём. Лента человека тоже канал (решение заказчика
 * 2026-09-04), поэтому второго порта для неё не нужно.
 */
interface PostComments {
    suspend fun under(channelId: String, postId: Long, after: Long): CommentsStep
    suspend fun write(channelId: String, postId: Long, text: String): CommentStep

    /** Верхний уровень с числом ответов. По умолчанию — всё подряд, как умеет [under]. */
    suspend fun top(channelId: String, postId: Long, after: Long, limit: Int): CommentsStep = under(channelId, postId, after)

    /** Ответы под комментарием [thread]. По умолчанию ответов нет. */
    suspend fun replies(channelId: String, postId: Long, thread: Long): CommentsStep =
        CommentsStep.Conversation(emptyList(), 1)

    /** Ответ на комментарий [replyTo]. По умолчанию — обычный комментарий. */
    suspend fun write(channelId: String, postId: Long, text: String, replyTo: Long): CommentStep =
        write(channelId, postId, text)

    /**
     * Комментарий телом (ПЛАН-(КВ), решение 1 — вложения): фото, файл, голосовое, контакт, место, ссылка — MessageBody
     * открытым, файлы закрыты своим ключом, ключ в теле. [text] — строка для списков и поиска. По умолчанию — не умеет.
     */
    suspend fun writeBody(channelId: String, postId: Long, text: String, body: ByteArray, replyTo: Long): CommentStep =
        CommentStep.Refused("not_supported")

    /** Убрать свой комментарий. Владелец и модератор канала убирают любой у себя. */
    suspend fun remove(channelId: String, postId: Long): CommentStep
}


/**
 * Выключатели обсуждения (ADR-0024 §6, ПЛАН-(К)-КАНАЛОВ К7).
 *
 * **Два, а не один.** «Канал без обсуждений» и «эту запись не обсуждаем» — разные
 * желания, и второе просят чаще. Один выключатель заставил бы владельца выбирать между
 * закрытым каналом и открытой записью, о которой он как раз и не хочет разговора.
 *
 * **Выключено значит «новых не принимаем».** Написанное раньше остаётся видно: иначе одно
 * нажатие молча стирает чужие слова, и человек, у которого разговор исчез, читает это как
 * поломку. Убрать разговор целиком — отдельное действие, и его здесь нет.
 */
class SwitchComments(private val switches: CommentSwitches) {

    /** Канал или страница целиком. */
    suspend fun channel(channelId: String, enabled: Boolean): SwitchStep {
        if (channelId.isBlank()) return SwitchStep.Refused("bad_request")
        return switches.channel(channelId, enabled)
    }

    /** Одна запись. */
    suspend fun post(channelId: String, postId: Long, closed: Boolean): SwitchStep {
        if (channelId.isBlank() || postId <= 0) return SwitchStep.Refused("bad_request")
        return switches.post(channelId, postId, closed)
    }
}

/** Что вышло из попытки переключить. */
sealed interface SwitchStep {
    data object Switched : SwitchStep

    /** Это может владелец канала или модератор — а мы не они. */
    data object NotAllowed : SwitchStep

    data object NotFound : SwitchStep
    data class Offline(val retryAfterMs: Long) : SwitchStep
    data class Refused(val reason: String) : SwitchStep
}

/** Порт к серверу: выключатели обсуждения. */
interface CommentSwitches {
    suspend fun channel(channelId: String, enabled: Boolean): SwitchStep
    suspend fun post(channelId: String, postId: Long, closed: Boolean): SwitchStep
}

/**
 * Ответ на мой комментарий — строка «Общение → Ответы» (ПЛАН-(КВ), решение 8). Где он (вид, сущность, корень), сам
 * ответ и кто ответил; текста нет — как у остальных строк шторки.
 *
 * Здесь же ответ или упоминание в переписке группы (ПЛАН-(УО) §4, 4): корня у него нет ([inChat]).
 */
data class CommentReplyRow(
    /** `channel`, `community` или `group`. */
    val kind: String,
    val entityId: String,
    /** Корень: запись канала или сообщение «Описания». */
    val messageId: Long,
    val commentId: Long,
    /** Вложение: комментарий верхнего уровня; 0 — сервер его не знает (у группы раскладывает окно). */
    val threadCommentId: Long,
    /** Мой комментарий, на который ответили. */
    val replyTo: Long,
    val authorId: String,
    val atMs: Long,
    /** Что вместилось из ответа (2026-12-09): у канала и сообщества — текст; у группы — пусто (шифр). */
    val text: String = "",
    /** Не ответ, а упоминание в группе. */
    val mention: Boolean = false,
    /** Не ответ, а новое в ветке комментариев, где я писал (ПЛАН-(КВ), решение 34). */
    val branch: Boolean = false,
    /** Не ответ, а комментарий к записи моей Стены (ПЛАН-(ОЛ) Р23): [entityId] — канал Стены. */
    val wall: Boolean = false,
) {
    /** Сообщение переписки группы, а не комментарий: [commentId] — его номер, корня нет. */
    val inChat: Boolean get() = kind == "group" && messageId == 0L
}
