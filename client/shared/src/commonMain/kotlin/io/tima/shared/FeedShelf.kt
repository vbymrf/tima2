package io.tima.shared

import io.tima.core.database.SqlSocialCache
import io.tima.core.encryption.TextBodyCodec
import io.tima.domain.chat.PageEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Ленты Стены и «Друзей» в базе устройства (ПЛАН-(ОЛ) ОЛ20): при открытии показываются сразу и заново не качаются —
 * с сервера добирается новое. **Что забрали — лежит у них** (заказчик 2026-12-31): удалённое у источника из чужой
 * Стены и из «Друзей» не вычищается; своя Стена — заменяется, что я убрал, того нет и у меня.
 *
 * Уборка — по «Память и трафик» → «Ленты»: держать срок, но не больше объёма, лишнее — с самых старых (Р19:
 * по умолчанию 3 месяца и 300 МБ).
 */
internal class FeedShelf(private val cache: SqlSocialCache) {

    /** Разбор сотни записей — не на потоке окна: зовут его экраны, а на слабом телефоне это треть секунды. */
    suspend fun load(key: String): List<PageEntry> = withContext(Dispatchers.Default) {
        storedPageEntries(cache.posts(PREFIX + key, LOAD_LIMIT).map { it.third })
    }

    suspend fun keep(key: String, entries: List<PageEntry>, replace: Boolean) {
        cache.keepFeed(PREFIX + key, entries.filter { it.raw.isNotEmpty() }.map { Triple(it.postId, it.atMs, it.raw) }, replace)
    }

    suspend fun drop(key: String, postId: Long) = cache.dropFeedPost(PREFIX + key, postId)

    suspend fun bytes(): Long = cache.feedBytes()

    suspend fun prune(nowMs: Long, keepDays: Int, maxMegabytes: Int): Int = cache.pruneFeeds(
        olderThanMs = if (keepDays > 0) nowMs - keepDays * DAY_MS else 0L,
        maxBytes = maxMegabytes.toLong() * MB,
    )

    suspend fun clear() = cache.clearFeeds()

    private fun storedPageEntries(raws: List<String>) = io.tima.core.network.storedPageEntries(raws, TextBodyCodec)

    companion object {
        const val PREFIX = "feed:"
        const val FRIENDS = "friends"
        fun wall(userId: String) = "wall:$userId"

        /** Ключи настройки «Ленты» в базе аккаунта — как у разделов медиа. */
        const val DAYS_KEY = "feeds.days"
        const val MB_KEY = "feeds.mb"

        /** Р19: 3 месяца, но не больше 300 МБ. */
        const val DEFAULT_DAYS = 90
        const val DEFAULT_MB = 300

        private const val LOAD_LIMIT = 500
        private const val DAY_MS = 86_400_000L
        private const val MB = 1024L * 1024L
    }
}
