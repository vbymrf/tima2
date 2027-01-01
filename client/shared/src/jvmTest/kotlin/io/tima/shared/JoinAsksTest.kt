package io.tima.shared

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Просьбы вступить ([JoinAsks]): очередь перечитывается после ответа, отказ не теряется. */
class JoinAsksTest {
    private var queue: List<String>? = listOf("u1", "u2")
    private val sent = mutableListOf<Pair<String, Boolean>>()
    private var refusal: String? = null
    private val asks = JoinAsks(
        list = { queue },
        answer = { id, accept ->
            sent += id to accept
            if (refusal == null) queue = queue?.minus(id)
            refusal
        },
        nameOf = { "имя $it" },
    )

    @Test
    fun принятый_уходит_из_очереди_и_состав_перечитывается() = runTest {
        asks.refresh()
        assertEquals(listOf("имя u1", "имя u2"), asks.lines?.map { it.name })
        assertTrue(asks.answerTo("u1", accept = true))
        assertEquals(listOf("u2"), asks.lines?.map { it.userId })
        assertFalse(asks.answerTo("u2", accept = false), "отклонённый в состав не входит — перечитывать нечего")
        assertEquals(emptyList(), asks.lines)
        assertEquals(listOf("u1" to true, "u2" to false), sent)
    }

    @Test
    fun отказ_сервера_виден_и_заявка_остаётся() = runTest {
        asks.refresh()
        refusal = "banned"
        assertFalse(asks.answerTo("u1", accept = true))
        assertEquals("banned", asks.refusal)
        assertEquals(2, asks.lines?.size)
        refusal = null
        assertTrue(asks.answerTo("u1", accept = true))
        assertNull(asks.refusal, "прошлый отказ снимается следующим ответом")
    }

    @Test
    fun без_права_блока_нет() = runTest {
        queue = null
        asks.refresh()
        assertNull(asks.lines)
    }

    @Test
    fun второе_нажатие_пока_первое_в_пути_не_уходит() = runTest {
        val gate = CompletableDeferred<Unit>()
        var times = 0
        val slow = JoinAsks(list = { emptyList() }, answer = { _, _ -> times++; gate.await(); null }, nameOf = { it })
        val first = launch { slow.answerTo("u1", accept = true) }
        testScheduler.runCurrent()
        assertFalse(slow.answerTo("u1", accept = true))
        gate.complete(Unit)
        first.join()
        assertEquals(1, times)
    }
}
