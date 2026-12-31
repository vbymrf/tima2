package io.tima.core.words

object EnglishPinWords : PinWords {
    override val groupEntry = "Sign-in"
    override val groupThisDevice = "This device"
    override val groupDevices = "Devices"
    override val groupHistory = "History"
    override val groupAccount = "Account"

    override val title = "PIN code"
    override val about = "4 digits to enter this account on this device"
    override val on = "on"
    override val off = "off"
    override val offChoice = "Off"
    override val offChoiceAbout = "no PIN to enter"
    override val enable = "Turn on"
    override val enableAbout = "4 digits at launch, after 5 minutes in the background and when switching to this account"
    override val change = "Change PIN"
    override val changeAbout = "needs the current PIN or the secret phrase"
    override val remove = "Remove PIN"
    override val removeAbout = "needs the current PIN or the secret phrase"
    override val forgot = "Forgot your PIN?"
    override val forgotAbout = "change or remove it with the secret phrase; needs a connection"

    override val create = "Choose a PIN of 4 digits"
    override val createNote = "Kept only on this device"
    override val repeat = "Repeat the PIN"
    override val mismatch = "They don't match, choose again"
    override val enter = "Enter your PIN"
    override val enterCurrent = "Enter your current PIN"
    override fun ofAccount(name: String) = "PIN of the account \"$name\""
    override val temporary = "temporary account"
    override fun wrong(leftBeforePause: Int) =
        if (leftBeforePause <= 0) "Wrong PIN." else "Wrong PIN. $leftBeforePause more and there will be a pause."
    override fun paused(seconds: Long) = "Too many mistakes. Next try in ${clock(seconds)}."
    override val phraseOnlyTitle = "Secret phrase only"
    override val phraseOnlyAbout =
        "The PIN was entered wrong 10 times. You can only enter with this account's secret phrase, then set a new PIN or remove it. The phrase needs a connection to the server."
    override val phraseEnter = "Enter with the phrase"

    override val forgotTitle = "Forgot your PIN"
    override val forgotOwn = "Enter this account's secret phrase. Then you can set a new PIN or remove it."
    override val forgotTemporary =
        "Enter this account's secret phrase or the phrase of the owner who created it. Then you can set a new PIN or remove it."
    override val noSms = "An SMS code does not reset the PIN: it would arrive on this very phone."
    override val checkPhrase = "Check the phrase"
    override val phraseOk = "The phrase fits"
    override val phraseOkAbout = "Set a new PIN or remove it entirely."
    override val setNew = "Set a new PIN"
    override val offline = "No connection to the server"
    override val offlineAbout =
        "The phrase can't be checked: it needs a connection. The PIN stays as it was. If you know the PIN, you can change or remove it offline too."
    override val wrongPhrase = "Wrong phrase, check what you wrote down"
    override val turnedOn = "PIN turned on"
    override val turnedOff = "PIN removed"
    override val changed = "PIN changed"
    override val erase = "Erase"
    override val otherAccount = "Another account"
    override val cancel = "Cancel"

    override val signOutAsk = "Sign out of the account?"
    override val reregAsk = "Re-register the account?"
    override val reregAskText =
        "Certifications will be removed from all your devices, and your contacts will see the key change. Do this only if someone else has access to the account."
    override val banAsk = "Forbid it forever?"
    override val banAskText =
        "The ban can't be lifted. Without the secret phrase there will be no way into the account, even with this number's SIM card. Lose the phrase and the account is gone."
    override val phoneAsk = "File a request to change the number?"
    override val phoneAskText =
        "You need the secret phrase and a code sent to the old number. In 3 months confirm the request with the phrase and a code sent to the new number, otherwise it lapses."
    override val next = "Next"

    override val copyOn = "set up"
    override val copyOff = "not set up"

    override val signOutShort = "the account is put aside, chats and keys stay here"
    override val copyTitle = "Chat copy"
    override val copyShort = "a new phone with the phrase restores the history itself"
    override val phoneShort = "a new phone or SIM card"
    override val reregShort = "a new identity key, if someone else has access to the account"
    override val banShort = "forever: no way into the account without the secret phrase"

    override val helpDoes = "What it does"
    override val helpResult = "What you get"
    override val helpOk = "Got it"
    override fun help(topic: HelpTopic): HelpText = when (topic) {
        HelpTopic.SignOut -> HelpText(
            "Sign out",
            "Puts the account aside on this device.",
            "Chats and keys stay here. Come back from the sign-in screen.",
        )
        HelpTopic.Pin -> HelpText(
            "PIN code",
            "Locks this account on this device with four digits. The PIN is kept only here and never goes to the server.",
            "The app asks for it at launch, after 5 minutes in the background and when switching to this account. Forgot it: only the secret phrase can change or remove it, and that needs a connection.",
        )
        HelpTopic.ThisDevice -> HelpText(
            "This device",
            "Shows whether the device is certified with the identity key from your phrase.",
            "Contacts write to a certified device and accept its signatures. Not to an uncertified one.",
        )
        HelpTopic.ConfirmWithPhrase -> HelpText(
            "Confirm with the phrase",
            "Certifies this device with the secret phrase.",
            "Contacts will start writing to it too. A phone needs the phrase once: after that it certifies your new devices itself.",
        )
        HelpTopic.CertifyCode -> HelpText(
            "Show the certification code",
            "Shows a code that your certified phone scans.",
            "The device is certified without typing the phrase on it.",
        )
        HelpTopic.Devices -> HelpText(
            "Devices",
            "All devices of the account and whether each is certified.",
            "An uncertified one can be certified, a stranger's one disconnected.",
        )
        HelpTopic.Disconnect -> HelpText(
            "Disconnect",
            "The server stops recognising the device.",
            "It gets no more messages. If it could have taken the copy key, change it under History.",
        )
        HelpTopic.Scan -> HelpText(
            "Scan a code",
            "Connects a new device or certifies a computer by the code on its screen.",
            "The device enters the account and gets the history from this phone.",
        )
        HelpTopic.Copy -> HelpText(
            "Chat copy",
            "Keeps the keys of your chats encrypted on the server.",
            "A new phone with the secret phrase restores the history by itself. The server can't read the copy.",
        )
        HelpTopic.RotateCopy -> HelpText(
            "Change the copy key",
            "Moves the copy to a new key.",
            "A disconnected device can no longer open the copy.",
        )
        HelpTopic.KeyRequest -> HelpText(
            "Contacts copy key",
            "Asks your online devices for the contacts copy key.",
            "Contacts and names from the phone appear on this device.",
        )
        HelpTopic.PhoneChange -> HelpText(
            "Change of number",
            "A request for a new number: the phrase and a code sent to the old number.",
            "In 3 months confirm it with the phrase and a code sent to the new number, and the account's number changes.",
        )
        HelpTopic.Rereg -> HelpText(
            "Re-registration",
            "Creates a new identity key with a new secret phrase, in case someone else has access to the account. Needs the old phrase and an SMS code.",
            "Certifications are removed from all your devices. Contacts will see that the key changed. Then a confirmation window opens: don't confirm and the new key is deleted.",
        )
        HelpTopic.Ban -> HelpText(
            "Forbid “Start over without the phrase”",
            "Forbids entering the account without the secret phrase, even with this number's SIM card.",
            "Forever, it can't be lifted. Lose the phrase and the account is gone.",
        )
        HelpTopic.Disputes -> HelpText(
            "Dispute requests",
            "Show an ongoing re-registration or change of number and the window dates.",
            "Confirm or cancel inside the request; not confirmed within the window, it lapses.",
        )
    }
}
