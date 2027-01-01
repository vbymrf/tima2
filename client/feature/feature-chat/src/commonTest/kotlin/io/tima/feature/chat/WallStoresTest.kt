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

    private class Pages(var answer: PageStep, var olderAnswer: (Long) -> PageStep = { PageStep.Page(emptyList()) }) : UserPages {
        val asked = mutableListOf<Long>()
        override suspend fun carry(kind: String, containerId: String, messageId: Long, level: Int): CarryStep = CarryStep.Carried(1)
        override suspend fun page(userId: String): PageStep = answer
        override suspend fun older(userId: String, before: Long, limit: Int): PageStep {
            asked += before
            return olderAnswer(before)
        }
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
            restore = { listOf(entry(2), entry(1)) }, keep = { list, _, _ -> kept += list }, mergeKept = true,
        )
        runCurrent()
        store.refresh()
        runCurrent()
        val shown = store.state.value.entries
        assertEquals(listOf(3L, 2L, 1L), shown.map { it.postId }, "удалённое у источника пропало с чужой Стены")
        assertEquals("правка", shown.first { it.postId == 2L }.text, "правка не дошла (Р21)")
        assertEquals(listOf(3L, 2L), kept.last().map { it.postId }, "на устройство ложится только пришедшее: прежнее там уже есть")
    }

    @Test
    fun своя_заменяется() = runTest {
        val kept = mutableListOf<List<PageEntry>>()
        val pages = Pages(PageStep.Page(listOf(entry(3))))
        val store = PageStore(pages, backgroundScope, restore = { listOf(entry(2), entry(1)) }, keep = { list, from, _ -> kept += list; assertEquals(1, from) })
        runCurrent()
        store.refresh()
        runCurrent()
        assertEquals(listOf(3L), store.state.value.entries.map { it.postId }, "убранное со своей Стены осталось")
        assertEquals(listOf(3L), kept.last().map { it.postId })
    }

    private fun range(ids: LongProgression) = PageStep.Page(ids.map { entry(it) })

    @Test
    fun на_своей_полная_страница_заменяет_только_себя() = runTest {
        // Полсотни — страница целиком: раньше неё на Стене есть ещё, и сохранённое старое — не «убранное».
        val pages = Pages(range(60L downTo 11L))
        val kept = mutableListOf<Pair<Long, Long>>()
        val store = PageStore(
            pages, backgroundScope, restore = { listOf(entry(58), entry(12), entry(9), entry(8)) },
            keep = { _, from, to -> kept += from to to },
        )
        runCurrent()
        store.refresh()
        runCurrent()
        assertEquals((60L downTo 11L).toList() + listOf(9L, 8L), store.state.value.entries.map { it.postId })
        assertEquals(11L to Long.MAX_VALUE, kept.single(), "на устройстве заменился не тот отрезок")

        // Убрали 58-ю с другого устройства: в странице её нет — нет и здесь.
        pages.answer = PageStep.Page((60L downTo 10L).filter { it != 58L }.map { entry(it) })
        store.refresh()
        runCurrent()
        assertTrue(store.state.value.entries.none { it.postId == 58L }, "убранное осталось")
        assertEquals(listOf(10L, 9L, 8L), store.state.value.entries.takeLast(3).map { it.postId })
    }

    @Test
    fun старое_сначала_с_устройства_потом_с_сервера_до_конца() = runTest {
        val pages = Pages(range(200L downTo 151L)) { before -> if (before == 101L) range(100L downTo 90L) else range(150L downTo 101L) }
        val store = PageStore(
            pages, backgroundScope, userId = "u-b", mergeKept = true,
            keptBefore = { before -> if (before > 120) listOf(entry(before - 1)) else emptyList() },
        )
        store.refresh()
        runCurrent()
        store.older()
        assertTrue(store.state.value.olderLoading)
        runCurrent()
        assertEquals(150L, store.state.value.entries.last().postId)
        assertEquals(emptyList(), pages.asked, "спросили сервер, хотя старое лежит на устройстве")
        repeat(40) { store.older(); runCurrent() }
        assertEquals(90L, store.state.value.entries.last().postId, "до конца Стены не дошли")
        assertTrue(store.state.value.olderEnd)
        val turns = pages.asked.size
        store.older()
        runCurrent()
        assertEquals(turns, pages.asked.size, "раньше начала Стены спрашивать нечего")
    }

    @Test
    fun без_сети_старое_не_кончается_а_ждёт() = runTest {
        val pages = Pages(range(200L downTo 151L)) { PageStep.Offline(0) }
        val store = PageStore(pages, backgroundScope)
        store.refresh()
        runCurrent()
        store.older()
        runCurrent()
        assertEquals(false, store.state.value.olderEnd)
        assertEquals(false, store.state.value.olderLoading)
        assertEquals(null, store.state.value.trouble, "прокрутка без сети — не беда")
        pages.olderAnswer = { range(150L downTo 140L) }
        store.older()
        runCurrent()
        assertEquals(140L, store.state.value.entries.last().postId, "повторной прокрутки не хватило")
    }

    @Test
    fun новых_больше_страницы_пропуска_не_остаётся() = runTest {
        val pages = Pages(range(200L downTo 151L)) { before -> range((before - 1) downTo (before - 50)) }
        val store = PageStore(pages, backgroundScope, restore = { listOf(entry(90), entry(89)) })
        runCurrent()
        store.refresh()
        runCurrent()
        val shown = store.state.value.entries.map { it.postId }
        assertEquals((200L downTo shown.last()).toList(), shown, "между новым и сохранённым дыра")
        assertTrue(90L in shown)
    }

    @Test
    fun старая_запись_после_изменения_перечитывается_одна() = runTest {
        val pages = Pages(range(200L downTo 151L)) { before -> if (before == 101L) PageStep.Page(listOf(entry(100, "закрыто"))) else range((before - 1) downTo (before - 50)) }
        val store = PageStore(
            pages, backgroundScope, restore = { listOf(entry(160), entry(100), entry(99)) },
            switches = object : io.tima.domain.chat.CommentSwitches {
                override suspend fun channel(channelId: String, enabled: Boolean) = io.tima.domain.chat.SwitchStep.Switched
                override suspend fun post(channelId: String, postId: Long, closed: Boolean) = io.tima.domain.chat.SwitchStep.Switched
            },
        )
        pages.answer = PageStep.Page((200L downTo 151L).map { entry(it) }, channelId = "ch")
        runCurrent()
        store.refresh()
        runCurrent()
        pages.asked.clear()
        store.commentsOnPost(100, closed = true)
        runCurrent()
        assertEquals(listOf(101L), pages.asked)
        assertEquals("закрыто", store.state.value.entries.first { it.postId == 100L }.text)
        assertTrue(store.state.value.entries.any { it.postId == 99L }, "соседи пропали")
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
            calls += if (before > 0) "before=$before limit=$limit" else "after=$after limit=$limit"
            val fit = page.filter { it.postId > after && (before == 0L || it.postId < before) }
            return io.tima.domain.chat.WallStep.Ok(if (after > 0) fit.sortedBy { it.postId }.take(limit) else fit.sortedByDescending { it.postId }.take(limit))
        }
        override suspend fun news(after: Long) = io.tima.domain.chat.WallNews(friends = 0, followers = 0)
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
    fun лента_друзей_старое_и_пропуск() = runTest {
        val walls = FriendsWalls((1L..300L).map { entry(it) })
        val kept = mutableListOf<Int>()
        val store = FriendsFeedStore(
            walls = walls, scope = backgroundScope, restore = { listOf(entry(40), entry(39)) }, keep = { kept += it.size },
            keptBefore = { before -> if (before == 39L) listOf(entry(38)) else emptyList() },
        )
        runCurrent()
        store.refresh()
        runCurrent()
        assertEquals((300L downTo 39L).toList(), store.state.value.entries.map { it.postId }, "новых больше страницы — осталась дыра")
        walls.calls.clear()
        store.older()
        runCurrent()
        assertEquals(38L, store.state.value.entries.last().postId)
        assertEquals(emptyList(), walls.calls, "старое с устройства, а спросили сервер")
        store.older()
        runCurrent()
        assertEquals(listOf("before=38 limit=50"), walls.calls)
        assertEquals(1L, store.state.value.entries.last().postId)
        assertTrue(store.state.value.olderEnd)
        assertEquals(37, kept.last(), "старое с сервера на устройство не легло")
    }

    @Test
    fun лента_друзей_без_сети_из_сохранённого() = runTest {
        val store = FriendsFeedStore(walls = null, scope = backgroundScope, restore = { listOf(entry(5), entry(4)) })
        runCurrent()
        assertEquals(listOf(5L, 4L), store.state.value.entries.map { it.postId })
        assertTrue(store.state.value.loaded)
    }
}
