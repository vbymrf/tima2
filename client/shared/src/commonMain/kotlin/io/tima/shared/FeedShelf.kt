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
 * **Старое — страницами**: при открытии поднимаются последние [PAGE] записей, раньше них — прокруткой вверх ([older]),
 * и только когда здесь кончилось — с сервера.
 *
 * Уборка — по «Память и трафик» → «Ленты»: держать срок, но не больше объёма, лишнее — с самых старых (Р19:
 * по умолчанию 3 месяца и 300 МБ).
 */
internal class FeedShelf(private val cache: SqlSocialCache) {

    /** Разбор сотни записей — не на потоке окна: зовут его экраны, а на слабом телефоне это треть секунды. */
    suspend fun load(key: String): List<PageEntry> = withContext(Dispatchers.Default) {
        storedPageEntries(cache.posts(PREFIX + key, PAGE).map { it.third })
    }

    /** Сохранённое раньше [before], новые первыми. */
    suspend fun older(key: String, before: Long): List<PageEntry> = withContext(Dispatchers.Default) {
        storedPageEntries(cache.postsBefore(PREFIX + key, before, PAGE).map { it.third })
    }

    /**
     * Поиск по всему сохранённому (Р27), новые первыми. [namesOf] — имена людей записи, как на экране. Страницами:
     * тысяча записей разом — это секунды разбора и вся лента в памяти.
     */
    suspend fun search(key: String, query: String, namesOf: (PageEntry) -> List<String>): List<PageEntry> = withContext(Dispatchers.Default) {
        val words = io.tima.domain.chat.FeedSearch.words(query)
        val found = mutableListOf<PageEntry>()
        var page = if (words.isEmpty()) emptyList() else load(key)
        while (page.isNotEmpty() && found.size < FOUND_MAX) {
            found += page.filter { io.tima.domain.chat.FeedSearch.matches(it, words, namesOf(it)) }
            page = older(key, page.minOf { it.postId })
        }
        found
    }

    /** Запись Стены [owner] по номеру — строкой для «Указателей»; `null` — на устройстве её нет. */
    suspend fun found(owner: String, chatId: String, number: Long): io.tima.domain.chat.FoundMessage.Found? {
        for (key in listOf(wall(owner), FRIENDS)) {
            val raw = cache.postsBefore(PREFIX + key, number + 1, 1).firstOrNull { it.first == number }?.third ?: continue
            val e = withContext(Dispatchers.Default) { storedPageEntries(listOf(raw)) }.firstOrNull() ?: continue
            return io.tima.domain.chat.FoundMessage.Found(
                io.tima.domain.chat.ChatLine(
                    dedupKey = "remote:$chatId:$number", chatId = chatId, display = io.tima.domain.chat.MessageDisplay.RECEIVED,
                    text = e.text, rich = e.rich, outgoing = false, atMs = e.atMs, localId = 0, serverId = number, senderId = e.authorId,
                ),
            )
        }
        return null
    }

    /** Чужая Стена и «Друзья»: пришедшее — к прежнему. */
    suspend fun keep(key: String, entries: List<PageEntry>) = cache.keepFeed(PREFIX + key, rows(entries))

    /** Своя Стена: отрезок [from, to] — как на сервере; чего в нём не пришло, того на Стене больше нет. */
    suspend fun replace(key: String, entries: List<PageEntry>, from: Long, to: Long) =
        cache.putPosts(PREFIX + key, from, to, rows(entries))

    private fun rows(entries: List<PageEntry>) = entries.filter { it.raw.isNotEmpty() }.map { Triple(it.postId, it.atMs, it.raw) }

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

        const val PAGE = 50
        private const val FOUND_MAX = 200
        private const val DAY_MS = 86_400_000L
        private const val MB = 1024L * 1024L
    }
}
