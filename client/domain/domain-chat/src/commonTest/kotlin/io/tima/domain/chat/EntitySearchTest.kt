package io.tima.domain.chat

import kotlin.test.Test
import kotlin.test.assertEquals

/** Поиск «Социума» среди своих — без сети (ПЛАН-(СЦ) §1.22): кусок названия, без регистра, вид, начало — первым. */
class EntitySearchTest {
    private fun hit(kind: EntityKind, id: String, title: String) = EntitySearchHit(EntityType(kind, EntityReach.Public), id, title)

    @Test
    fun свои_по_куску_названия_начало_первым_и_по_виду() {
        val mine = listOf(
            hit(EntityKind.Group, "g1", "Наши прогулки"),
            hit(EntityKind.Channel, "c1", "Прогулки по городу"),
            hit(EntityKind.Community, "m1", "Дача"),
        )
        assertEquals(listOf("c1", "g1"), mineMatching(mine, "ПРОГУЛ", SearchKind.All).map { it.id })
        assertEquals(listOf("g1"), mineMatching(mine, "прогул", SearchKind.Group).map { it.id })
        assertEquals(emptyList(), mineMatching(mine, "п", SearchKind.All), "одна буква — не ищем")
    }
}
