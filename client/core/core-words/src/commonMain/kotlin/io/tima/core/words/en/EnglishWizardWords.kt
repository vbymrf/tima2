package io.tima.core.words

/** Английские надписи группы [WizardWords] — `EnglishWords.wizard`. */
internal object EnglishWizardWords : WizardWords {
    override val create = "Create"
    override val creating = "Creating…"
    override val goToCreated = "Open the group"
    override val shelf = "Section"
    override val shelfAbout = "where to put it: move later via “•••”"
    override val shelfCommon = "General"
    override val newShelfHint = "new section"
    override val createShelf = "Create"
    override val next = "Next"
    override val gotIt = "Got it"

    override val whatCreate = "What are we creating?"
    override val whichGroup = "What kind of group?"
    override val howJoin = "How do people join?"
    override val howFound = "How is the channel found?"
    override val discussable = "Can entries be discussed?"
    override val naming = "Title and description"
    override val bringing = "What do we link?"

    override val sectionGroup = "Group"
    override val sectionGroupAbout = "A conversation between several people. Private or public"
    override val sectionChannel = "Channel"
    override val sectionChannelAbout = "Posts for subscribers"
    override val sectionCommunity = "Community"
    override val sectionCommunityAbout =
        "A container: groups and channels. It links what exists, it does not create new"
    override val sectionVoice = "Voice room"
    override val sectionVoiceAbout = "A voice room. Awaiting implementation"
    override val waitsImplementation = "awaiting implementation"

    override val personal = "Private"
    override val personalAbout =
        "Messages are encrypted. Not found by search — people are invited by acquaintance"
    override val personalExplain =
        "A private group: end-to-end encryption, the server does not see the messages. " +
            "It is not found by search — people learn about it from those who are in it."
    override val public = "Public"
    override val publicAbout = "Found by search. Open and closed access for members"
    override val publicExplain =
        "A public group: open conversation, found by search and in the catalogue. " +
            "The messages are not encrypted."
    override val kindIsFinal = "The kind does not change after creation: encryption depends on it"

    override val openJoining = "Open"
    override val openJoiningAbout = "Found it and joined"
    override val closedJoining = "Closed"
    override val closedJoiningAbout = "Asked to join, an admin allowed it"
    override val noneForPersonal = "not for private"
    override val openExplain = "Open: a person finds the group and joins by themselves."
    override val closedExplain = "Closed: a person asks to join, an admin allows it."
    override val personalAlwaysClosed =
        "A private group is always closed: it is not found by search, so there is nowhere " +
            "to join by yourself"

    override val inCatalogue = "Open"
    override val inCatalogueAbout = "Visible in the catalogue, anyone can subscribe"
    override val inCatalogueExplain =
        "An open channel. Visible in the catalogue, anyone can subscribe"
    override val byLink = "By link"
    override val byLinkAbout = "Not shown in the catalogue — found by link"
    override val byLinkExplain = "By link. The channel is not in the catalogue, it is found by link"
    override val commentsAllowed = "Yes"
    override val commentsAllowedAbout =
        "A conversation opens under the entry. Whoever sees the entry can comment"
    override val commentsAllowedExplain =
        "Whoever sees the entry can comment: there is no separate right for it"
    override val commentsForbidden = "No"
    override val commentsForbiddenAbout = "A channel without discussions. This can be changed later"
    override val commentsForbiddenExplain =
        "Off means «we take no new ones»: what was written before stays"

    override val groupName = "Group title"
    override val descriptionAbout = "The description is seen by everyone who can open the card"
    override val whomInvite = "Who to invite"
    override val add = "Add"
    override val remove = "remove"
    override val numberAlreadyListed = "That number is already on the list"
    override val groupCreatedNotInvited =
        "The group is created. These numbers are not in TIMA — invite the people:"
    override val communityCreatedNotLinked =
        "The community is created. These could not be linked — they are already in another:"
    override val nothingFreeToBring =
        "You have no groups or channels free to link. A community can be created empty"
}
