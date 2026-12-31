package io.tima.core.words

/** Английские надписи группы [ProblemWords] — `EnglishWords.problem`. */
internal object EnglishProblemWords : ProblemWords {
    override val whatHappened = "What happened"
    override val describeHint = "Describe it: what you did and what went wrong"
    override val onlyYouKnow =
        "The log shows what happened, but not what you expected — " +
            "only you can tell us that."
    override val whenBegan = "When it started"
    override val today = "Today"
    override val thisWeek = "This week"
    override val earlier = "Earlier"
    override val whatAbout = "What it is about"
    override val kindMessages = "Messages do not arrive / do not send"
    override val kindCalls = "Trouble with a call"
    override val kindLooks = "How the app looks"
    override val kindOther = "Something else"
    override val whatGoes = "What will be attached"
    override val whatGoesAbout =
        "Your chats and files are NOT sent. The log holds actions and errors — " +
            "what you tapped and how the server answered — not the content of messages."
    override val crashesSentThemselves =
        "Reports about a sudden shutdown are sent by the app itself, with the same content."
    override val watch = "Show"
    override val stateNow = "State right now"
    override val whatHappenedLog = "What was happening"
    override val emptyDiary = "The log is empty"
    override val reportSent = "Report sent"
    override val sending = "Sending…"
    override val send = "Send"
    override val writeAgainHow =
        "To write again, leave and open «Report a problem» once more."
    override val reportNumber = "Report received, number:"
    override val nameItToSupport = "Give this number if you talk to technical support."
    override val willSendWhenOnline = "We will send it when you are back online"
    override val willSendWhenOnlineAbout =
        "There is no network right now. The report is saved on the device and will go " +
            "on its own. You can close the app."
    override val couldNotSend = "Could not send — try again"
    override val writeWhatHappened = "Tell us what happened — the report will not go without it."
    override val photos = "Photos"
    override val photosAbout = "A screenshot or a photo of what you see: stripes, ripples, something drawn wrong. Up to three."
    override val addPhoto = "Attach a photo"
    override val removePhoto = "Remove"
    override val photoNotImage = "This is not an image and cannot be attached"
    override val callFrame = "A frame of the other person from the call — sent with the report"
    override fun photosGo(count: Int) = "Photos to send: $count."
}
