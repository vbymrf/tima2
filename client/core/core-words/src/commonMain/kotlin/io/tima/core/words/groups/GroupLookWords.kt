package io.tima.core.words

/**
 * Вид группы — где аватар автора (пробы `пробы-вид-группы.html`, названия приняты заказчиком
 * 2026-10-07). Переключатель в «Виде» «Социума», как «Экономичный режим» в «Уведомлениях».
 */
interface GroupLookWords {
    val title: String
    val about: String
    val free: String
    val freeAbout: String
    val freeShort: String
    val edge: String
    val edgeAbout: String
    val edgeShort: String
    val inside: String
    val insideAbout: String
    val insideShort: String
}
