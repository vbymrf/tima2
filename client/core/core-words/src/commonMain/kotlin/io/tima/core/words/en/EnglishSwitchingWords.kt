package io.tima.core.words

/** Английские надписи группы [SwitchingWords] — `EnglishWords.switching`. */
internal object EnglishSwitchingWords : SwitchingWords {
    override val accounts = "Accounts"
    override val notSent = "not sent"
    override val virtualAccount = "Virtual account"
    override val addAccount = "Add"
    override val settingsHelpBugs = "Settings, help, bugs"
    override val notSentSection = "Not sent"

    override fun waiting(howMany: Int) = if (howMany == 1) {
        "One message has not been sent yet."
    } else {
        "$howMany messages have not been sent yet."
    }

    override val waitingAbout =
        "While you stay in this account they will go through. Leave, and they will wait " +
            "for you to come back: they cannot be sent from another account."
    override val waitForSending = "Wait for sending"
    override val leaveNow = "Leave now"
}
