package io.tima.domain.chat

/**
 * Страница человека: своё и принесённое (ADR-0019 §7, ПЛАН-(Г)-СОЦИУМА Г8).
 *
 * **Перенос — ссылка, а не копия.** Запись остаётся записью того, кто её написал: у себя
 * человек ставит указание на неё. Отсюда три свойства, ради которых так и сделано — автор
 * остаётся автором, удаление оригинала убирает принесённое, сужение круга действует
 * везде. Копия не умеет ничего из этого, и подменить одно другим означало бы отобрать у
 * автора власть над сказанным.
 *
 * **Круг назначает принёсший.** Он решает, кому показать у себя: «своим» у него значит
 * его своих, а не чужих. Круг оригинала при этом остаётся границей — унести можно только
 * то, что показали.
 */
class CarryToPage(private val pages: UserPages) {

    /**
     * Унести запись к себе.
     *
     * @param kind вид контейнера оригинала: [CONTAINER_GROUP] или [CONTAINER_CHANNEL].
     *   Обязателен и не угадывается: «контейнер» и есть то, о чём говорит правило
     *   комментариев — принесена из канала, значит и разговор в том канале (ADR-0024 §3).
     * @param was круг оригинала. Проверяется здесь, а не только на сервере: предлагать
     *   действие, которое заведомо отвергнут, значит обещать несбыточное.
     * @param level круг, под которым запись ляжет на страницу.
     */
    suspend fun carry(
        kind: String,
        containerId: String,
        messageId: Long,
        was: Int,
        level: Int = LEVEL_EVERYONE,
    ): CarryStep {
        if (kind != CONTAINER_GROUP && kind != CONTAINER_CHANNEL) return CarryStep.Refused("bad_kind")
        if (containerId.isBlank() || messageId <= 0) return CarryStep.Refused("bad_request")
        if (!canCarry(was)) return CarryStep.CannotCarry
        if (level < 0 || level > 3) return CarryStep.Refused("bad_level")
        return pages.carry(kind, containerId, messageId, level)
    }

    companion object {
        /** Круг «всем»: умолчание страницы. */
        const val LEVEL_EVERYONE: Int = 1

        /** Виды контейнера оригинала. Третьего пока нет, и потому их два, а не enum. */
        const val CONTAINER_GROUP: String = "group"
        const val CONTAINER_CHANNEL: String = "channel"

        /**
         * Выносится ли запись этого круга.
         *
         * Уровни 0, 1 и 2 — да; «по разрешению» отдано поимённо, шифр читают по ключу, и
         * ссылкой не передаётся ни то, ни другое.
         */
        fun canCarry(level: Int): Boolean = level in 0..2
    }
}

/** Что вышло из попытки унести к себе. */
sealed interface CarryStep {
    data class Carried(val postId: Long) : CarryStep

    /** Круг не выносится: «по разрешению» или шифр. */
    data object CannotCarry : CarryStep

    /** Записи нет — удалена либо нам её не показывали. */
    data object NotFound : CarryStep

    data class Offline(val retryAfterMs: Long) : CarryStep
    data class Refused(val reason: String) : CarryStep
}

/**
 * Строка страницы: своя запись или принесённая.
 *
 * Автор и принёсший — **разные люди**, и оба нужны на экране: принесённая запись
 * показывается от лица источника, а не от лица хозяина страницы. Иначе получилось бы
 * присвоение чужого текста самим показом.
 */
data class PageEntry(
    val postId: Long,
    /** Круг, под которым запись лежит на этой странице. */
    val level: Int,
    val atMs: Long,
    /** Кто написал. У принесённой — автор оригинала. */
    val authorId: String,
    val text: String?,
    /** Оформление записи (редактор страницы, разметка канала); `null` — текстом. */
    val rich: RichContent? = null,
    /** Кто принёс. Пусто у своей записи. */
    val carriedBy: String = "",
    /** Откуда принесено: название группы. Пусто у своей записи. */
    val sourceTitle: String = "",
    /** Вид контейнера оригинала: `group` или `channel`. Пусто у своей записи. */
    val refKind: String = "",
    val refContainerId: String = "",
    val refMessageId: Long = 0,
    /**
     * Сколько комментариев под записью (ADR-0024, следствие 4).
     *
     * Приходит вместе со страницей, а не отдельным запросом на строку: страница из
     * двадцати записей иначе становится двадцатью одним запросом.
     *
     * У принесённой ссылки он всегда ноль: разговор один на запись и лежит у оригинала,
     * а не у ссылки на него.
     */
    val comments: Int = 0,
    /** Обсуждение этой записи выключено владельцем (ADR-0024 §6). Старые ответы видны. */
    val commentsClosed: Boolean = false,
    /** Эмоции записи — как у записи канала (ПЛАН-(ОЛ): «всё — от ленты канала»). */
    val reactions: Reactions = Reactions(),
    /**
     * Событие «вступил / создал группу» (ПЛАН-(ОЛ) ОЛ11): `joined`, `created`; пусто у обычной записи.
     * Карточка группы — на момент выдачи: название, вид (`private` / `public`), число участников и
     * состоит ли в ней смотрящий (от этого его кнопка — «Открыть» или «Попроситься»).
     */
    val eventKind: String = "",
    val eventGroupId: String = "",
    val eventGroupTitle: String = "",
    val eventGroupKind: String = "",
    val eventGroupMembers: Int = 0,
    val eventViewerMember: Boolean = false,
    /** Чья Стена — в ленте друзей (ОЛ12), где записи идут с разных Стен. Пусто на одной Стене. */
    val wallOwner: String = "",
    /** Почему эта Стена в ленте друзей: `friend` — он добавил меня, `follow` — я подписан. */
    val via: String = "",
    /** Канал Стены записи — в ленте друзей: адрес её разговора и эмоций. Пусто на одной Стене. */
    val channelId: String = "",
    /**
     * Запись строкой JSON сервера — для ленты на устройстве (ПЛАН-(ОЛ) ОЛ20): сохраняется как пришла и разбирается
     * тем же кодом, что разбирает ответ сервера. Пусто — запись собрана не из ответа (проверки).
     */
    val raw: String = "",
) {
    /** Запись-событие о группе. */
    val isEvent: Boolean get() = eventKind.isNotEmpty()

    /** Своя запись (написанная или копия), а не ссылка и не событие: «Убрать» у неё — удаление. */
    val isOwn: Boolean get() = carriedBy.isEmpty() && !isEvent
}

/** Чтение страницы. Своя — [PAGE_MINE], чужая — идентификатор человека. */
class ReadPage(private val pages: UserPages) {

    suspend fun page(userId: String = PAGE_MINE): PageStep = pages.page(userId)

    companion object {
        const val PAGE_MINE: String = "me"
    }
}

/** Что вышло из запроса страницы. */
sealed interface PageStep {
    /**
     * @param channelId канал, которым эта страница является. Нужен, чтобы открыть
     *   разговор под записью: адрес комментария — канал и запись в нём, и страница
     *   человека здесь ничем не отличается от канала (решение заказчика 2026-09-04).
     */
    data class Page(
        val entries: List<PageEntry>,
        val channelId: String = "",
        /** Принимает ли страница обсуждения вообще. Второй выключатель — у записи. */
        val commentsEnabled: Boolean = true,
        /**
         * **Дружит ли хозяин страницы со мной** — то есть добавил ли он меня к себе.
         *
         * Сервер отдаёт это только у чужой страницы; у своей поля нет, и `null` здесь
         * значит «не сказано», а не «не дружит». Дружба односторонняя (ПЛАН-(Д)-КОНТАКТОВ
         * Д1б): это ответ про ЕГО список, а не про мой, и путать их нельзя.
         */
        val friend: Boolean? = null,
        /**
         * Доступ к чужой Стене (ПЛАН-(ОЛ) ОЛ10): `open`, `friends_only` (подписку он не разрешил, я не
         * друг), `hidden` («Показывать: никому»). `null` — своя Стена или прежний сервер.
         */
        val access: String? = null,
        /** Я подписан на эту Стену сам. `null` — не сказано. */
        val following: Boolean? = null,
        /** Можно подписаться: он разрешил подписку, я не друг и не запрещён. */
        val canFollow: Boolean = false,
        /** Число подписчиков его Стены — видно всем (Р14). `null` — не сказано. */
        val followers: Int? = null,
    ) : PageStep

    /** Ленты нет: человек ещё ничего себе не клал. Не поломка и не тайна. */
    data object NoPage : PageStep

    data class Offline(val retryAfterMs: Long) : PageStep
    data class Refused(val reason: String) : PageStep
}

/** Порт к серверу: страница человека и перенос к себе. */
interface UserPages {
    suspend fun carry(kind: String, containerId: String, messageId: Long, level: Int): CarryStep
    suspend fun page(userId: String): PageStep

    /**
     * Старое — записи раньше [before], не больше [limit] (ПЛАН-(ОЛ) ОЛ20: «при прокрутке вверх, и только то, чего в базе
     * нет»). Пришло меньше [limit] — раньше ничего нет.
     */
    suspend fun older(userId: String, before: Long, limit: Int): PageStep = PageStep.Page(emptyList())

    /** Убрать запись со своей страницы. Оригинала это не касается. */
    suspend fun remove(postId: Long): CarryStep
}
