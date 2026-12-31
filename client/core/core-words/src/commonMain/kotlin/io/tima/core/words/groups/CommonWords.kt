package io.tima.core.words

/** Слова, встречающиеся всюду: кнопки, состояния, беды. */
interface CommonWords {
    val back: String
    val cancel: String
    val ready: String
    val send: String
    val hide: String
    val noConnection: String
    val nothingChosen: String
    /** Первое слово ответа на действие (`Answer`, заказчик 2026-10-06). */
    val answerDone: String
    val answerTrouble: String
    val answerWaiting: String
}
