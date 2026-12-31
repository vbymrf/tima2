package io.tima.core.words

/** Английские надписи группы [CommunityWords] — `EnglishWords.communities`. */
internal object EnglishCommunityWords : CommunityWords {
    override val community = "Community"
    override val communities = "Communities"
    override val subscribe = "Subscribe"
    override val unsubscribe = "Unsubscribe"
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
    override val yourCommunity = "your community"
    override val youSubscribed = "you are subscribed"
    override val youOwner = "you are the owner"
    override val youAdmin = "you are an admin"
    override val youNotSubscribed = "you are not subscribed"
    override fun inside(howMany: Int, role: String) = "$howMany inside · $role"
}
