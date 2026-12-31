package io.tima.core.words

/** Русские надписи группы [TabWords] — `RussianWords.tabs`. */
internal object RussianTabWords : TabWords {
    override val chats = "Чаты"
    override val contacts = "Контакты"
    override val calls = "Звонки"
    override val view = "Вид"

    override val all = "Все"
    override val fromBook = "Контактов"
    override val unknown = "Незнакомые"
    override val missed = "Пропущенные"

    // «Общая» → «Мир» (ПЛАН-(ОЛ), решение 1а 2026-12-31).
    override val common = "Мир"
    override val friends = "Друзья"
    override val catalogue = "Каталог"

    override val feed = "Лента"
    override val slides = "Слайды"

    override val answers = "Ответы"
    override val reactions = "Реакции"
    override val collections = "Коллекции"
    override val pointers = "Указатели"

    override val comments = "Комментарии"
    override val marks = "Оценки"

    override val subscribed = "Подписан"
    override val groups = "Группы"

    override val media = "Медиа"
    override val messages = "Сообщения"
    override val open = "Открытое"
    override val personal = "Личное"

    override val wall = "Стена"
    override val subscriptions = "Подписки"
    override val channels = "Каналы"
    override val communities = "Сообщества"
    override val people = "Люди"
}
