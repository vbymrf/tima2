package io.tima.shared

import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.thread
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/** Сборка состава: одна на устройство, и окно её не ждёт (беда 2026-12-31 «запуск на Redmi шесть секунд»). */
class BuiltOnceTest {

    @Test
    fun готовое_спрашивается_не_дожидаясь_чужой_сборки() {
        val once = BuiltOnce<String>()
        val started = CountDownLatch(1)
        val finish = CountDownLatch(1)
        val builder = thread {
            once.get("а") {
                started.countDown()
                finish.await()
                "состав"
            }
        }
        assertTrue(started.await(5, TimeUnit.SECONDS))

        // Окно спрашивает посреди сборки — и получает ответ сразу, а не через три секунды.
        val answer = arrayOfNulls<Any>(1)
        val window = thread { answer[0] = listOf(once["а"]) }
        window.join(2_000)
        assertEquals(listOf<String?>(null), answer[0], "вопрос «готово ли» ждал чужую сборку")

        finish.countDown()
        builder.join(5_000)
        assertEquals("состав", once["а"])
    }

    @Test
    fun собирает_один_остальные_получают_то_же() {
        val once = BuiltOnce<Any>()
        val builds = AtomicInteger()
        val got = java.util.concurrent.ConcurrentLinkedQueue<Any>()
        val all = List(8) {
            thread {
                got += once.get("а") {
                    builds.incrementAndGet()
                    Thread.sleep(50)
                    Any()
                }
            }
        }
        all.forEach { it.join(5_000) }
        assertEquals(1, builds.get(), "состав собрали не один раз — у базы два владельца")
        assertEquals(8, got.size)
        got.forEach { assertSame(got.first(), it) }
    }

    @Test
    fun сборка_не_удалась_следующий_собирает_заново() {
        val once = BuiltOnce<String>()
        runCatching { once.get("а") { error("база занята") } }
        assertNull(once["а"])
        assertEquals("состав", once.get("а") { "состав" })
    }
}
