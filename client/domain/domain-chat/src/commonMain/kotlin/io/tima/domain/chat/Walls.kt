package io.tima.domain.chat

/**
 * Стена (ПЛАН-(ОЛ)-ЛЕНТ ОЛ10–ОЛ12, ОЛ13–ОЛ17): лист своей Стены, подписчики, читательская подписка на чужую,
 * мои друзья, мои подписки и лента друзей.
 *
 * **Стена — прежняя страница человека** ([UserPages]): записи, удаление, обсуждение — там. Здесь — то, что
 * добавилось 2026-12-31: доступ у всей Стены («Показывать»), подписчик — вторая сущность доступа, запрет и
 * лента друзей.
 */
interface Walls {
    /** Лист своей Стены. */
    suspend fun settings(): WallStep<WallSettings>

    /** «Показывать» ([WallSettings.SHOW_NOBODY] … [WallSettings.SHOW_SUBSCRIBERS]) и обсуждение; `null` — не менять. */
    suspend fun update(showTo: Int? = null, comments: Boolean? = null): WallStep<WallSettings>

    /** Свои подписчики, новые сверху и отмечены. */
    suspend fun followers(): WallStep<List<WallFollower>>

    /** Владелец посмотрел список — новых больше нет. */
    suspend fun followersSeen(): Boolean

    /** «Убрать» (`ban = false`, сможет подписаться снова) или «Запретить» (`ban = true`). */
    suspend fun removeFollower(userId: String, ban: Boolean): Boolean

    /** Мои друзья — кому открыта моя Стена, и взаимно ли. */
    suspend fun friends(): WallStep<List<WallFriend>>

    /** На чьи Стены я подписан. */
    suspend fun following(): WallStep<List<String>>

    /** Подписаться (`on = true`) на Стену человека или отписаться. Отказ — [WallStep.Refused] с кодом сервера. */
    suspend fun follow(userId: String, on: Boolean): WallStep<Boolean>

    /**
     * Лента друзей: [after] > 0 — только новее (по возрастанию, для базы устройства), иначе старше [before]
     * (новые первыми).
     */
    suspend fun friendsFeed(before: Long = 0, after: Long = 0, limit: Int = 50): WallStep<List<PageEntry>>

    /** Сколько нового: записей в ленте друзей новее [after] и подписчиков своей Стены; `null` — не узнали. */
    suspend fun news(after: Long): WallNews?

    /** «Рассказать на Стене» о группе, которую сам создал (`created`) или куда вступил (`joined`) — ОЛ15. */
    suspend fun announce(groupId: String, kind: String): Boolean
}

/** Числа «Друзей» и «Страницы» одним ответом (ПЛАН-(ДС) §6). [followers] — `null`: сервер о них промолчал. */
data class WallNews(val friends: Int, val followers: Int? = null)

/** Лист Стены. */
data class WallSettings(
    val showTo: Int = SHOW_FRIENDS,
    val commentsEnabled: Boolean = false,
    val followers: Int = 0,
    val followersNew: Int = 0,
) {
    companion object {
        const val SHOW_NOBODY = 0
        const val SHOW_FRIENDS = 1
        const val SHOW_SUBSCRIBERS = 2
    }
}

/** Подписчик Стены. */
data class WallFollower(val userId: String, val sinceMs: Long, val isNew: Boolean)

/** Мой друг и взаимно ли. */
data class WallFriend(val userId: String, val mutual: Boolean)

/** Ответ порта Стены. */
sealed interface WallStep<out T> {
    data class Ok<T>(val value: T) : WallStep<T>
    data class Offline(val retryAfterMs: Long) : WallStep<Nothing>
    data class Refused(val reason: String) : WallStep<Nothing>
}
