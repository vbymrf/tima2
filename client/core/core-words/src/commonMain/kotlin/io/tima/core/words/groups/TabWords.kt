package io.tima.core.words

/**
 * Названия вкладок, фильтров и режимов окон.
 *
 * Ключ — перечень вкладок в оболочке, слово — здесь. До Я2 вкладка была строкой и служила и тем, и другим:
 * перевести её было нельзя, потому что перевод сменил бы ключ.
 */
interface TabWords {
    // Окно «Телефон».
    val chats: String
    val contacts: String
    val calls: String
    val view: String

    // Фильтры журнала звонков.
    val all: String
    val fromBook: String
    val unknown: String
    val missed: String

    // Окна 2 и 3.
    val common: String
    val friends: String
    val catalogue: String

    // Окно 3: два способа смотреть одно и то же.
    val feed: String
    val slides: String

    // Окно 4.
    val answers: String
    val reactions: String
    val collections: String
    /** Вкладка «Указатели» окна «Общение» — вместо «Коллекций» (ПЛАН-(УК)). */
    val pointers: String

    // Фильтры «Реакций».
    val comments: String
    val marks: String

    // Окно 5.
    val subscribed: String
    val groups: String

    // Подвкладки и контур «Коллекций».
    val media: String
    val messages: String
    val open: String
    val personal: String

    // Окно «Страница» и его «Подписки» (ПЛАН-(ОЛ)-ЛЕНТ).
    val wall: String
    val subscriptions: String
    val channels: String
    val communities: String
    val people: String
}
