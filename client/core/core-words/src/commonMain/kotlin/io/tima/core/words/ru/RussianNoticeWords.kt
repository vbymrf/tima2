package io.tima.core.words

/** Русские надписи группы [NoticeWords] — `RussianWords.notices`. */
internal object RussianNoticeWords : NoticeWords {
    override val newMessage = "Новое сообщение"
    override val wroteToYou = "Написал вам"
    override val incomingCall = "Входящий звонок"

    // После «от» и «в» — родительный и предложный падежи: одна форма у 1, 21, 31…
    // (кроме 11), другая у остальных. «от 2 пользователей», «от 21 пользователя».
    override fun messagesFrom(people: Int) =
        "Сообщения от $people " + if (singular(people)) "пользователя" else "пользователей"

    override fun messagesInGroups(groups: Int) =
        "Сообщения в $groups " + if (singular(groups)) "группе" else "группах"

    override val newInGroup = "Новое в группе"
    override val repliedToYou = "Вам ответили"
    override val mentionedYou = "Вас упомянули"
    override fun repliedInGroups(groups: Int) = "Вам ответили в $groups " + if (singular(groups)) "группе" else "группах"
    override val newInChannel = "Новое в канале"
    override fun postsInChannels(channels: Int) = "Новое в $channels " + if (channels % 10 == 1 && channels % 100 != 11) "канале" else "каналах"

    override fun missedFrom(people: Int) =
        "Пропущенные звонки от $people " + if (singular(people)) "человека" else "человек"

    private fun singular(n: Int) = n % 10 == 1 && n % 100 != 11
}
