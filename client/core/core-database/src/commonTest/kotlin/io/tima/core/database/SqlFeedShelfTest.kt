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
        cache.putPosts("feed:wall:me", 1, Long.MAX_VALUE, listOf(Triple(1L, 10L, "{\"a\":1}"), Triple(2L, 20L, "{\"a\":2}")))
        cache.putPosts("feed:wall:me", 1, Long.MAX_VALUE, listOf(Triple(2L, 20L, "{\"a\":2}")))
        assertEquals(listOf(2L), cache.posts("feed:wall:me", 10).map { it.first }, "убранное со своей Стены осталось")

        cache.keepFeed("feed:friends", listOf(Triple(5L, 50L, "{\"b\":5}")))
        cache.keepFeed("feed:friends", listOf(Triple(6L, 60L, "{\"b\":6}")))
        assertEquals(listOf(6L, 5L), cache.posts("feed:friends", 10).map { it.first }, "забранное из «Друзей» пропало")

        val raw = db.socialQueries.postsOf("feed:friends", 10).executeAsList().first().raw_enc
        assertFalse(raw.decodeToString().contains("\"b\""), "лента на диске открытым")
    }

    @Test
    fun старое_страницами_а_замена_отрезка_остальное_не_трогает() = runTest {
        cache.keepFeed("feed:friends", (1L..7L).map { Triple(it, it * 10, "{\"n\":$it}") })
        cache.keepFeed("feed:wall:b", listOf(Triple(2L, 20L, "{}")))
        assertEquals(listOf(4L, 3L), cache.postsBefore("feed:friends", before = 5, limit = 2).map { it.first }, "не те, что раньше пятой")
        assertEquals(emptyList(), cache.postsBefore("feed:friends", before = 1, limit = 2))

        // Своя Стена: последняя страница пришла с 5-й — чего в ней нет, того нет; старое страницы не касается.
        cache.putPosts("feed:friends", 5, Long.MAX_VALUE, listOf(Triple(7L, 70L, "{}")))
        assertEquals(listOf(7L, 4L, 3L, 2L, 1L), cache.posts("feed:friends", 20).map { it.first })
    }

    @Test
    fun уборка_по_сроку_и_объёму_лент_каналов_не_трогает() = runTest {
        cache.putPosts("ch-1", 1, 1, listOf(Triple(1L, 1L, "{\"старая запись канала\":1}")))
        val big = "x".repeat(1000)
        cache.keepFeed("feed:friends", (1L..10L).map { Triple(it, it * 100, "{\"t\":\"$big\"}") })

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
