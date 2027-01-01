package io.tima.core.words

/** Английские надписи группы [CommunityWords] — `EnglishWords.communities`. */
internal object EnglishCommunityWords : CommunityWords {
    override val community = "Community"
    override val communities = "Communities"
    override val bring = "Link"
    override val takeOut = "Unlink"
    override val bringOwn = "Link your own"
    override val bringingKeepsEverything =
        "Chats, members and keys stay as they are — only one link changes"
    override val noDescription = "No description yet"
    override val emptyInside = "The community is empty so far"
    override val opening = "Opening the community…"
    override val channel = "channel"
    override val group = "group"
    override val personalGroup = "private group"
    override fun inside(howMany: Int, people: Int) = "$howMany inside · subscribers: $people"
    override val personalNameShown =
        "Everyone who opens the community will see the private group's name and avatar. Joining is by request"
    override val joinAnyInside = "Join any group or channel and the community will appear in the Catalogue"
    override val wholeAtOnce = "Inviting, removing and banning here apply to every group and channel of the community"
    override val inviteEnters = "You will join all of its groups and channels at once"
    override val alreadyEverywhere = "This person is already in every group and channel of the community"
}
