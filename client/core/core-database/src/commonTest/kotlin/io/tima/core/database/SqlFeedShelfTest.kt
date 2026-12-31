package io.tima.core.database

import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Ленты Стены и «Друзей» на устройстве (ПЛАН-(ОЛ) ОЛ20): лежат закрытыми, своя Стена заменяется, чужая — сливается,
 * уборка — по сроку, потом по объёму с самых старых; ленты каналов уборка лент не трогает.
 */
class SqlFeedShelfTest {
    private val db = testDatabase()
    private val cache = SqlSocialCache(db, testCipher(), io = kotlinx.coroutines.Dispatchers.Unconfined)

    @Test
    fun своя_заменяется_чужая_сливается() = runTest {
        cache.keepFeed("feed:wall:me", listOf(Triple(1L, 10L, "{\"a\":1}"), Triple(2L, 20L, "{\"a\":2}")), replace = true)
        cache.keepFeed("feed:wall:me", listOf(Triple(2L, 20L, "{\"a\":2}")), replace = true)
        assertEquals(listOf(2L), cache.posts("feed:wall:me", 10).map { it.first }, "убранное со своей Стены осталось")

        cache.keepFeed("feed:friends", listOf(Triple(5L, 50L, "{\"b\":5}")), replace = false)
        cache.keepFeed("feed:friends", listOf(Triple(6L, 60L, "{\"b\":6}")), replace = false)
        assertEquals(listOf(6L, 5L), cache.posts("feed:friends", 10).map { it.first }, "забранное из «Друзей» пропало")

        val raw = db.socialQueries.postsOf("feed:friends", 10).executeAsList().first().raw_enc
        assertFalse(raw.decodeToString().contains("\"b\""), "лента на диске открытым")
    }

    @Test
    fun уборка_по_сроку_и_объёму_лент_каналов_не_трогает() = runTest {
        cache.putPosts("ch-1", 1, 1, listOf(Triple(1L, 1L, "{\"старая запись канала\":1}")))
        val big = "x".repeat(1000)
        cache.keepFeed("feed:friends", (1L..10L).map { Triple(it, it * 100, "{\"t\":\"$big\"}") }, replace = false)

        // Срок: старше 500 — прочь (записи 1…4).
        cache.pruneFeeds(olderThanMs = 500, maxBytes = 0)
        assertEquals((5L..10L).toList().reversed(), cache.posts("feed:friends", 20).map { it.first })

        // Объём: не больше трёх записей — убираются самые старые.
        val one = cache.feedBytes() / 6
        val removed = cache.pruneFeeds(olderThanMs = 0, maxBytes = one * 3)
        assertEquals(3, removed)
        assertEquals(listOf(10L, 9L, 8L), cache.posts("feed:friends", 20).map { it.first })
        assertTrue(cache.posts("ch-1", 10).isNotEmpty(), "уборка лент задела ленту канала")

        cache.clearFeeds()
        assertEquals(0L, cache.feedBytes())
        assertTrue(cache.posts("ch-1", 10).isNotEmpty(), "«Очистить ленты» задело ленту канала")
    }
}
