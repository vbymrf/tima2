package io.tima.core.words

/** Разговор под записью и ветка в группе (ADR-0024). */
interface CommentWords {
    val comments: String
    val thread: String
    val hint: String
    val reply: String
    val closed: String
    val closedButOldStay: String
    val nobodyWroteYet: String
    val postGone: String
    val postGoneAbout: String
    val loading: String

    // ПЛАН-(КВ): окно комментариев с вложением.
    /** Вторая строка шапки: сколько всего, вместе с ответами. */
    fun count(n: Int): String
    /** Под комментарием: «↳ N ответов». */
    fun replies(n: Int): String
    /** Ветка комментариев (решение 34): «Ветка · N сообщений» — вместе с первым. */
    fun branch(n: Int): String
    /** Новое в ветке, где я писал: карточка и «Общение → Ответы». */
    val branchNews: String
    val hideReplies: String
    val showMore: String
    /** Над строкой ввода: «Ответ: имя». */
    fun answerTo(name: String): String
    val copyText: String
    val delete: String
    /** Плашка под шапкой окна: оценить запись или сменить свою эмоцию. */
    val rate: String
    val rateChange: String
    /** Нельзя написать: комментарии к описанию пишут участники. */
    val onlyMembers: String
    /** «Общение → Ответы»: строка ответа на мой комментарий. */
    val replyToYou: String

    /** Черта над первым новым комментарием (2026-12-09, 2а а). */
    val newComments: String
}
