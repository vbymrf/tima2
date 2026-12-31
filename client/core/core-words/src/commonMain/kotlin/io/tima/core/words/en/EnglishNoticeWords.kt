package io.tima.core.words

/** Английские надписи группы [NoticeWords] — `EnglishWords.notices`. */
internal object EnglishNoticeWords : NoticeWords {
    override val newMessage = "New message"
    override val wroteToYou = "Wrote to you"
    override val incomingCall = "Incoming call"
    override fun messagesFrom(people: Int) = "Messages from $people " + if (people == 1) "person" else "people"
    override fun messagesInGroups(groups: Int) = "Messages in $groups " + if (groups == 1) "group" else "groups"
    override val newInGroup = "New in the group"
    override val repliedToYou = "Replied to you"
    override val mentionedYou = "Mentioned you"
    override fun repliedInGroups(groups: Int) = "Replied to you in $groups " + if (groups == 1) "group" else "groups"
    override val newInChannel = "New in the channel"
    override fun postsInChannels(channels: Int) = "New in $channels " + if (channels == 1) "channel" else "channels"
    override fun missedFrom(people: Int) = "Missed calls from $people " + if (people == 1) "person" else "people"
}
