package io.tima.domain.chat

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Поиск по лентам (ПЛАН-(ОЛ) Р27): каждое слово запроса — в записи, в источнике, в группе события или в имени. */
class FeedSearchTest {
    private val saved = PageEntry(postId = 1, level = 1, atMs = 1, authorId = "u", text = "Ёлка на площади", carriedBy = "u", sourceTitle = "Городские прогулки")
    private val event = PageEntry(postId = 2, level = 1, atMs = 1, authorId = "u", text = null, eventKind = "joined", eventGroupTitle = "Садоводы")

    private fun finds(query: String, entry: PageEntry, vararg names: String) = FeedSearch.matches(entry, FeedSearch.words(query), names.toList())

    @Test
    fun слова_ищутся_все_и_в_любом_порядке() {
        assertTrue(finds("площад ёлк", saved))
        assertFalse(finds("ёлка базар", saved), "нашлась запись, где есть только одно слово")
    }

    @Test
    fun регистр_и_ё_не_важны() {
        assertTrue(finds("ЕЛКА", saved))
        assertTrue(finds("ёлка", saved.copy(text = "Елка")))
    }

    @Test
    fun источник_группа_события_и_имя_тоже_находятся() {
        assertTrue(finds("прогулки", saved))
        assertTrue(finds("садов", event))
        assertTrue(finds("анна елка", saved, "Анна Ковалёва"), "слово из имени и слово из текста вместе")
        assertFalse(finds("анна", saved))
    }

    @Test
    fun одна_буква_и_пустота_не_ищутся() {
        assertEquals(emptyList(), FeedSearch.words(" а "))
        assertFalse(finds("", saved), "пустой запрос нашёл всё")
    }
}
