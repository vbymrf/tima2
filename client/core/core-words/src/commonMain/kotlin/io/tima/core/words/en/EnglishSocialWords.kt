package io.tima.core.words

/** Английские надписи группы [SocialWords] — `EnglishWords.social`. */
internal object EnglishSocialWords : SocialWords {
    override val identityClaims = "Confirm identity"
    override fun identityClaimLine(newName: String, oldName: String) = "$newName started over instead of $oldName — same number, new key. Confirm if you are sure it is them: the group key will change"
    override val identityClaimConfirm = "Confirm"
    override val noGroupsYet = "No groups yet"
    override val lookingForGroups = "Looking for your groups…"
    override val createFirst = "Create the first one: the plus in the bottom right corner."
    override val ifListNeverComes =
        "If the list never appears, we did not reach the server — and it will say so here."
    override val create = "＋ Create"
    override val noCardsYet = "No cards yet"
    override val lookingWhatFriendsOpened = "Looking at what your friends opened…"
    override val cardsAbout =
        "Here appear the groups that people from your contacts put on their page."
    override val askSent = "request sent"
    override val asking = "asking…"
    override val askToJoin = "Ask to join"
    override val personalGroup = "Private group"
    override val publicGroup = "Public group"
    override val youOwner = "you are the owner"
    override val youAdmin = "you are an admin"
    override val youModerator = "you are a moderator"
    override val youMember = "you are a member"

    override val members = "Members"
    override val access = "Access"
    override val invite = "Invite"
    override val readingMembers = "Reading the members"
    override val nobodyHereYet = "Nobody here yet"
    override val inviteByPhone = "Invite people by phone number"
    override val nickField = "Nickname"
    override val fromContacts = "From contacts"
    override val noSuchNickname = "Nobody has this nickname"
    override val alreadyMember = "already in the group"
    override val exclude = "Remove"
    override fun bannedUntil(until: String) = "blocked until $until"
    override val owner = "owner"
    override val admin = "admin"
    override val moderator = "moderator"
    override val member = "member"
    override val roleUnknown = "role unknown"

    override val closedAccess = "Access to closed entries"
    override val nobodyAsksAccess = "Access is open to nobody and nobody is asking for it"
    override val loading = "Loading…"
    override val accessOpen = "Access granted"
    override val accessOpenAbout =
        "You can see the closed entries of this group. The admin states the term in the " +
            "description."
    override val askSentTitle = "Request sent"
    override val askSentAbout =
        "The admin will answer — the answer arrives right here. No need to ask twice."
    override val declined = "Declined"
    override val declinedAbout =
        "The admin did not grant access. You may ask again — the decision is not forever."
    override val askAgain = "Ask again"
    override val noAccess = "No access"
    override val noAccessAbout =
        "Some entries are not shown to you. Their existence is not hidden — the content is."
    override val ask = "Ask"
    override val asksAccess = "asks for access"
    override val openForever = "access granted · no time limit"
    override fun openUntil(epoch: String) = "access granted · until $epoch"
    override val declinedShort = "declined"
    override val noAccessShort = "no access"
    override val forever = "No limit"
    override val decline = "Decline"
    override val deciding = "deciding…"

    override val month = "A month"
    override val threeMonths = "Three months"

    override val badTerm = "The term is written as 2026-10 — year and month"
    override val adminOpensAccess = "Access is granted by a group admin"
    override val communityDidNotOpen = "The community did not open"
    override val subscriptionNotChanged = "Could not change the subscription"
    override fun alreadyInAnother(title: String) = "«$title» is already in another community"
    override val ownerLinks = "Linking is for the community owner and the item's owner"
    override val couldNotLink = "Could not link it"
    override val ownerUnlinks = "Unlinking is for the community owner and the item's owner"
    override val couldNotUnlink = "Could not unlink it"
    override fun couldNotAsk(reason: String) = "Could not ask to join: $reason"
    override val groupsMayBeIncomplete =
        "No connection to the server — the list of groups may be incomplete"
    override val cardsMayBeIncomplete =
        "No connection to the server — your friends' cards may be incomplete"
    override val numberAlreadyListed = "That number is already on the list"
    override val membersMayBeStale = "No connection to the server — the list may be out of date"
    override val noSuchNumber = "That number is not in TIMA — invite the person to the messenger"
    override val ownerOrAdminChangesMembers = "Members are changed by the owner or an admin"
}
