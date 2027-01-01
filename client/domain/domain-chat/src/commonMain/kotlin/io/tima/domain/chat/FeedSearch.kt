package io.tima.domain.chat

/**
 * Поиск по лентам (ПЛАН-(ОЛ) Р27): по базе устройства — своя Стена, лента друзей. Чего на устройстве нет, поиск не
 * находит.
 *
 * Запись подходит, когда **каждое** слово запроса нашлось в ней — в тексте, в названии источника или группы события,
 * в имени (чья Стена, кто автор). Регистр не важен, «ё» и «е» — одно и то же.
 */
object FeedSearch {

    /** Короче — не ищем: одна буква находит всё. */
    const val MIN_QUERY = 2

    fun words(query: String): List<String> =
        if (query.trim().length < MIN_QUERY) emptyList() else plain(query).split(' ', '\n', '\t').filter { it.isNotEmpty() }

    /** @param names имена людей записи — как они показаны на экране. */
    fun matches(entry: PageEntry, words: List<String>, names: List<String> = emptyList()): Boolean {
        if (words.isEmpty()) return false
        val where = plain((listOfNotNull(entry.text, entry.sourceTitle, entry.eventGroupTitle) + names).joinToString("\n"))
        return words.all { it in where }
    }

    private fun plain(text: String): String = text.lowercase().replace('ё', 'е')
}
