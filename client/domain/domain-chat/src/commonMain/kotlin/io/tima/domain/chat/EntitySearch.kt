package io.tima.domain.chat

/**
 * Найденная сущность (ПЛАН-(СЦ) §1.22; заказчик 2026-12-09: «П1 а, П2 а, П3 а, П4 а»): что показать в строке поиска
 * «Социума». Свои находятся на устройстве — у них [count] неизвестен (0) и [about] пусто; остальные — сервером.
 */
data class EntitySearchHit(
    val type: EntityType,
    val id: String,
    val title: String,
    val about: String = "",
    /** Имя для ссылки; пусто — нет. */
    val name: String = "",
    /** Участников или подписчиков; 0 — не знаем. */
    val count: Int = 0,
)

/** Фильтр поиска по виду (П3 а): все, группы, каналы, сообщества. */
enum class SearchKind(val wire: String, val tag: String) {
    All("", "social:search:all"),
    Group("group", "social:search:group"),
    Channel("channel", "social:search:channel"),
    Community("community", "social:search:community"),
}

/**
 * Свои сущности по запросу — без сети: название содержит запрос, без учёта регистра. Порядок — начало названия, потом
 * остальное, внутри — по алфавиту.
 */
fun mineMatching(mine: List<EntitySearchHit>, query: String, kind: SearchKind): List<EntitySearchHit> {
    val q = query.trim().lowercase()
    if (q.length < 2) return emptyList()
    return mine
        .filter { kind == SearchKind.All || it.type.kind.wire == kind.wire }
        .filter { q in it.title.lowercase() || (it.name.isNotEmpty() && q in it.name.lowercase()) }
        .sortedWith(compareBy({ !it.title.lowercase().startsWith(q) }, { it.title.lowercase() }))
}
