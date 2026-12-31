package io.tima.core.words

/**
 * Память и журнал.
 *
 * `keepFor` — **склонение срока**: «1 месяц», «3 недели», «5 недель». Формы живут здесь
 * же, где слова: у английского их две, и хранить тройку в перечислении значило бы
 * записать русскую грамматику в код.
 */
interface StorageWords {
    val weeks: String
    val months: String
    fun keepFor(count: Int, weeks: Boolean): String
    val mediaAndFiles: String
    val mediaAndFilesAbout: String
    /** Разделы папки медиа (Решения §6): фото вне пузыря, файлы, картинки в сообщениях. */
    val mediaPhotos: String
    val mediaFiles: String
    /** Голосовые сообщения — свой раздел папки (ПЛАН-(ВМ) Р17). */
    val mediaVoices: String
    val mediaInline: String
    val mediaInlineAbout: String
    /** Карточки ссылок (Решения §4): запрос к сайту делает телефон отправителя — можно выключить. */
    val linkCards: String
    val linkCardsAbout: String
    val linkCardsOn: String
    val linkCardsOff: String
    /** Файлы по мобильной сети (заказчик 2026-10-22): фото и файлы забираются сами, без входа в переписку. */
    val mobileFiles: String
    val mobileFilesAbout: String
    val always: String
    val clearNow: String
    val messages: String
    val messagesAbout: String
    val diary: String
    val diaryAbout: String
    val occupies: String
    val keep: String
    val butNoMore: String
    fun olderThan(term: String): String
    val whicheverFirst: String
    val clearDiaryNow: String
    val clearDiaryAbout: String
    fun megabytes(value: Int): String
    fun kilobytesOccupied(value: String): String
    fun megabytesOccupied(value: String): String
}
