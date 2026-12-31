package io.tima.core.words

/** Русские надписи группы [CommentWords] — `RussianWords.comments`. */
internal object RussianCommentWords : CommentWords {
    override val comments = "Комментарии"
    override val thread = "Ветка"
    override val hint = "Написать комментарий…"
    override val reply = "Ответить"
    override val closed = "Обсуждение закрыто"
    override val closedButOldStay = "Обсуждение закрыто. Написанное раньше осталось"
    override val nobodyWroteYet = "Здесь ещё никто не написал"
    override val postGone = "Записи больше нет"
    override val postGoneAbout = "Разговор ушёл вместе с ней"
    override val loading = "Загружаем разговор…"
    override fun count(n: Int) = "$n " + ruPlural(n, "комментарий", "комментария", "комментариев")
    override fun replies(n: Int) = "↳ $n " + ruPlural(n, "ответ", "ответа", "ответов")
    override fun branch(n: Int) = "Ветка · $n " + ruPlural(n, "сообщение", "сообщения", "сообщений")
    override val branchNews = "Новое в ветке"
    override val hideReplies = "скрыть ответы"
    override val showMore = "Показать ещё"
    override fun answerTo(name: String) = "Ответ: $name"
    override val copyText = "Скопировать текст"
    override val delete = "Удалить"
    override val rate = "Оценить"
    override val rateChange = "Изменить"
    override val onlyMembers = "Писать здесь могут участники"
    override val replyToYou = "Ответ на ваш комментарий"
    override val newComments = "Новые комментарии"
}
