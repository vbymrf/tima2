package io.tima.core.words

/** Английские надписи группы [CommentWords] — `EnglishWords.comments`. */
internal object EnglishCommentWords : CommentWords {
    override val comments = "Comments"
    override val thread = "Thread"
    override val hint = "Write a comment…"
    override val reply = "Reply"
    override val closed = "Discussion is closed"
    override val closedButOldStay = "Discussion is closed. What was written before stays"
    override val nobodyWroteYet = "Nobody has written here yet"
    override val postGone = "The entry is gone"
    override val postGoneAbout = "The conversation went with it"
    override val loading = "Loading the conversation…"
    override fun count(n: Int) = if (n == 1) "1 comment" else "$n comments"
    override fun replies(n: Int) = if (n == 1) "↳ 1 reply" else "↳ $n replies"
    override fun branch(n: Int) = if (n == 1) "Thread · 1 message" else "Thread · $n messages"
    override val branchNews = "New in the thread"
    override val hideReplies = "hide replies"
    override val showMore = "Show more"
    override fun answerTo(name: String) = "Reply to $name"
    override val copyText = "Copy text"
    override val delete = "Delete"
    override val rate = "Rate"
    override val rateChange = "Change"
    override val onlyMembers = "Only members can write here"
    override val replyToYou = "A reply to your comment"
    override val newComments = "New comments"
}
