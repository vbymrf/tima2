package io.tima.core.words

object EnglishShowcaseWords : ShowcaseWords {
    override val menuPin = "Pin"
    override val menuUnpin = "Unpin"
    override val pinnedStub = "Message pinned"
    override val pinnedCaption = "Pinned"
    override fun pinLine(who: String?, on: Boolean) = when {
        who == null && on -> "You pinned a message"
        who == null -> "You unpinned a message"
        on -> "$who pinned a message"
        else -> "$who unpinned a message"
    }
    override fun pinsUpdated(who: String?) = if (who == null) "You updated the pinned messages" else "$who updated the pinned messages"
    override fun pinRefused(code: String) = when (code) {
        "not_moderator" -> "Only moderators and above can pin"
        "message_not_pinnable" -> "This message can't be pinned: it's gone or deleted"
        "offline" -> "No connection — the pin didn't change"
        else -> "The pin didn't change: $code"
    }
    override val title = "About"
    override val loading = "Loading the description…"
    override val failed = "The description didn't load — check the connection"
    override val join = "Join"
    override val subscribe = "Subscribe"
    override val makeSuper = "Create a super message"
    override val changeSuper = "Change the super message"
    override val superSet = "Super message set"
    override val superFailed = "Super message not set — check the connection"
    override val sentToShowcase = "Went to the description: it's not in the chat, it's in “About”"
    override val single = "Description message"
    override val peekTitle = "Message"
    override val peekOffline = "No connection — the message wasn't fetched"
    override val peekOpenChat = "Open the chat"
    override fun peekUnavailable(reason: String, level: Int?) = when (reason) {
        "missing" -> "The message is gone: it was deleted"
        "level" -> "Unavailable: it's for circle ${level ?: "above"}, which isn't open to you — ask an admin for access"
        else -> "Unavailable: a closed chat or a group you're not in"
    }
}
