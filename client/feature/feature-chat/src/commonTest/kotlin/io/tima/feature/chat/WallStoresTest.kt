package io.tima.feature.chat

import io.tima.domain.chat.CarryStep
import io.tima.domain.chat.PageEntry
import io.tima.domain.chat.PageStep
import io.tima.domain.chat.UserPages
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Стена на устройстве (ПЛАН-(ОЛ) ОЛ20): открытие без сети показывает сохранённое; у чужой Стены удалённое у
 * источника остаётся («что забрали — лежит у них»); своя — заменяется: убранное мной у меня не остаётся.
 */
class WallStoresTest {

    private fun entry(id: Long, text: String = "запись $id") =
        PageEntry(postId = id, level = 1, atMs = id * 1000, authorId = "u-a", text = text, raw = "{\"post_id\":$id}")

    private class Pages(var answer: PageStep) : UserPages {
        override suspend fun carry(kind: String, containerId: String, messageId: Long, level: Int): CarryStep = CarryStep.Carried(1)
        override suspend fun page(userId: String): PageStep = answer
        override suspend fun remove(postId: Long): CarryStep = CarryStep.Carried(postId)
    }

    @Test
    fun без_сети_видно_сохранённое() = runTest {
        val pages = Pages(PageStep.Offline(0))
        val store = PageStore(pages, backgroundScope, userId = "u-b", restore = { listOf(entry(2), entry(1)) }, mergeKept = true)
        runCurrent()
        store.refresh()
        runCurrent()
        assertEquals(listOf(2L, 1L), store.state.value.entries.map { it.postId }, "без сети Стена пустая")
        assertTrue(store.state.value.loaded)
    }

    @Test
    fun чужая_сливается_и_сохраняется() = runTest {
        val kept = mutableListOf<List<PageEntry>>()
        val pages = Pages(PageStep.Page(listOf(entry(3), entry(2, "правка"))))
        val store = PageStore(
            pages, backgroundScope, userId = "u-b",
            restore = { listOf(entry(2), entry(1)) }, keep = { kept += it }, mergeKept = true,
        )
        runCurrent()
        store.refresh()
        runCurrent()
        val shown = store.state.value.entries
        assertEquals(listOf(3L, 2L, 1L), shown.map { it.postId }, "удалённое у источника пропало с чужой Стены")
        assertEquals("правка", shown.first { it.postId == 2L }.text, "правка не дошла (Р21)")
        assertEquals(listOf(3L, 2L, 1L), kept.last().map { it.postId }, "на устройство легло не то")
    }

    @Test
    fun своя_заменяется() = runTest {
        val kept = mutableListOf<List<PageEntry>>()
        val pages = Pages(PageStep.Page(listOf(entry(3))))
        val store = PageStore(pages, backgroundScope, restore = { listOf(entry(2), entry(1)) }, keep = { kept += it })
        runCurrent()
        store.refresh()
        runCurrent()
        assertEquals(listOf(3L), store.state.value.entries.map { it.postId }, "убранное со своей Стены осталось")
        assertEquals(listOf(3L), kept.last().map { it.postId })
    }

    private class FriendsWalls(val page: List<PageEntry>) : io.tima.domain.chat.Walls {
        val calls = mutableListOf<String>()
        private fun <T> no(): io.tima.domain.chat.WallStep<T> = io.tima.domain.chat.WallStep.Refused("нет")
        override suspend fun settings() = no<io.tima.domain.chat.WallSettings>()
        override suspend fun update(showTo: Int?, comments: Boolean?) = no<io.tima.domain.chat.WallSettings>()
        override suspend fun followers() = no<List<io.tima.domain.chat.WallFollower>>()
        override suspend fun followersSeen() = false
        override suspend fun removeFollower(userId: String, ban: Boolean) = false
        override suspend fun friends() = no<List<io.tima.domain.chat.WallFriend>>()
        override suspend fun following() = no<List<String>>()
        override suspend fun follow(userId: String, on: Boolean) = no<Boolean>()
        override suspend fun friendsFeed(before: Long, after: Long, limit: Int): io.tima.domain.chat.WallStep<List<PageEntry>> {
            calls += "after=$after limit=$limit"
            return io.tima.domain.chat.WallStep.Ok(page.filter { it.postId > after })
        }
        override suspend fun friendsNewCount(after: Long): Int? = 0
        override suspend fun announce(groupId: String, kind: String) = false
    }

    @Test
    fun лента_друзей_перечитывает_последнюю_страницу_и_хранит_старое() = runTest {
        val walls = FriendsWalls(listOf(entry(3), entry(2, "правка")))
        val store = FriendsFeedStore(walls = walls, scope = backgroundScope, restore = { listOf(entry(2), entry(1)) })
        runCurrent()
        store.refresh()
        runCurrent()
        val shown = store.state.value.entries
        assertEquals(listOf(3L, 2L, 1L), shown.map { it.postId }, "сохранённое пропало или новое не пришло")
        assertEquals("правка", shown.first { it.postId == 2L }.text, "правка недавней записи не дошла (Р21)")
        assertEquals(listOf("after=0 limit=50"), walls.calls, "старое перекачивается или лишний запрос")
    }

    @Test
    fun лента_друзей_без_сети_из_сохранённого() = runTest {
        val store = FriendsFeedStore(walls = null, scope = backgroundScope, restore = { listOf(entry(5), entry(4)) })
        runCurrent()
        assertEquals(listOf(5L, 4L), store.state.value.entries.map { it.postId })
        assertTrue(store.state.value.loaded)
    }
}
