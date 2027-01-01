package io.tima.domain.chat

/**
 * Открытое тело записи (ADR-0011 §4): публичный контур — узлы и разметка открытым текстом, плоский
 * [text] — для старого читателя и поиска. Так сервер принимает запись канала и страницы.
 */
data class OpenBody(val text: String, val nodes: List<String>, val markup: String)

/** Порт: опубликовать запись на своей странице (её канал) и исправить её. */
fun interface PagePosts {
    suspend fun publish(channelId: String, body: OpenBody, level: Int): PublishStep

    /** Исправить свою запись (ПЛАН-(ОЛ) §3.4): время и отклики остаются, правка доходит до тех, у кого запись лежит (Р21). */
    suspend fun edit(channelId: String, postId: Long, body: OpenBody): PublishStep = PublishStep.Refused("не реализовано")
}

sealed interface PublishStep {
    data class Published(val postId: Long) : PublishStep
    data class Offline(val retryAfterMs: Long) : PublishStep
    data class Refused(val reason: String) : PublishStep
}

/** Чем кончилась запись на страницу из редактора. */
sealed interface PageWriteResult {
    data class Published(val postId: Long) : PageWriteResult
    data object Empty : PageWriteResult
    data class Invalid(val problems: List<String>) : PageWriteResult
    data class TableTooWide(val maxColumns: Int) : PageWriteResult
    /** Картинки и карточки с картинкой на страницу не идут: у записи канала нет файлов. */
    data object HasFiles : PageWriteResult
    data object Offline : PageWriteResult
    data class Refused(val reason: String) : PageWriteResult
}

/**
 * Редактор на личной странице (Решения §10.2: «редактор есть и на личной странице»). Тот же
 * документ, те же правила; уходит не конвертом, а открытой записью канала страницы.
 */
class WriteToPage(private val posts: PagePosts, private val bodies: ComposedBodies) {

    /** [level] — один на все записи Стены: своего круга у записи нет, и оставшийся в черновике не уходит (ПЛАН-(ОЛ) §3.3). */
    suspend fun write(channelId: String, doc: ComposedDoc, level: Int): PageWriteResult =
        send(doc) { body -> posts.publish(channelId, body, level) }

    /** «Изменить» — те же проверки, что у новой. */
    suspend fun edit(channelId: String, postId: Long, doc: ComposedDoc): PageWriteResult =
        send(doc) { body -> posts.edit(channelId, postId, body) }

    private suspend fun send(doc: ComposedDoc, step: suspend (OpenBody) -> PublishStep): PageWriteResult {
        if (doc.isEmpty) return PageWriteResult.Empty
        if (TableFit.tooWide(doc).isNotEmpty()) return PageWriteResult.TableTooWide(TableFit.maxColumns())
        val problems = bodies.problems(doc)
        if (problems.isNotEmpty()) return PageWriteResult.Invalid(problems)
        val body = bodies.open(doc) ?: return PageWriteResult.HasFiles
        return when (val done = step(body)) {
            is PublishStep.Published -> PageWriteResult.Published(done.postId)
            is PublishStep.Offline -> PageWriteResult.Offline
            is PublishStep.Refused -> PageWriteResult.Refused(done.reason)
        }
    }
}
