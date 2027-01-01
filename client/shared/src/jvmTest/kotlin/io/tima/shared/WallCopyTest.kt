package io.tima.shared

import io.tima.domain.chat.OpenBody
import io.tima.domain.chat.PageEntry
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Запись человека с его Стены: что уходит копией (ПЛАН-(ОЛ) §7, заказчик «1б») и куда ведёт указатель (§3.4). */
class WallCopyTest {
    private val own = PageEntry(postId = 7, level = 1, atMs = 1, authorId = "u-1", text = "первая вторая")
    private val saved = own.copy(carriedBy = "u-1", refKind = "group", refContainerId = "g-1", refMessageId = 42)
    private val event = own.copy(text = null, eventKind = "joined", eventGroupId = "g-1")

    @Test
    fun копия_уносит_узлы_и_разметку_как_есть() {
        val raw = """{"post_id":7,"nodes":["первая","вторая"],"markup":{"v":1,"items":[{"media":"m-1"}]}}"""
        assertEquals(
            OpenBody("первая вторая", listOf("первая", "вторая"), """{"v":1,"items":[{"media":"m-1"}]}"""),
            wallCopyOf(own.copy(raw = raw)),
            "вложения и оформление едут в разметке — потеряется она, останется голый текст",
        )
        assertEquals(OpenBody("первая вторая", listOf("первая вторая"), ""), wallCopyOf(own), "без сохранённой строки — хотя бы текст")
    }

    @Test
    fun ссылка_событие_и_пустое_копией_не_уходят() {
        assertNull(wallCopyOf(saved), "сохранённое кладётся ссылкой на оригинал")
        assertNull(wallCopyOf(event))
        assertNull(wallCopyOf(own.copy(text = " ")))
    }

    @Test
    fun указатель_ведёт_к_оригиналу_или_на_стену_автора() {
        assertEquals(PointerPlace("wall:u-1", "channel:c-9", 7), pointerPlace(own, "c-9") { null })
        assertEquals(PointerPlace("group:g-1", "g-1", 42), pointerPlace(saved, "c-9") { null })
        assertEquals(PointerPlace("community:s-1", "g-1", 42), pointerPlace(saved, "c-9") { "s-1" })
        assertEquals(PointerPlace("channel:c-2", "channel:c-2", 42), pointerPlace(saved.copy(refKind = "channel", refContainerId = "c-2"), "c-9") { null })
        assertNull(pointerPlace(event, "c-9") { null }, "карточка группы — не запись")
        assertNull(pointerPlace(own, "") { null }, "канал Стены ещё не известен")
    }

    @Test
    fun переход_закрывает_поиск() {
        val pane = WallPane()
        pane.searching(true)
        pane.jumpTo(7)
        assertEquals(7, pane.jump)
        assertNull(pane.query, "в найденном записи может не быть — переходить некуда")
    }
}
