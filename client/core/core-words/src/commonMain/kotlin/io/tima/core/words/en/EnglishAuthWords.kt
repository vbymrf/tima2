package io.tima.core.words

/** Английские надписи группы [AuthWords] — `EnglishWords.auth`. */
internal object EnglishAuthWords : AuthWords {
    override fun build(version: String) = "build $version"

    override val welcome = "Welcome"
    override val enterPhone = "Enter your phone number — we will send a code"
    override val sending = "Sending…"
    override val getCode = "Get the code"
    override val alreadyHaveAccount =
        "Already have an account on your phone? This device can be connected to it — " +
            "confirm the code on the phone."
    override val connectToAccount = "Connect to an account"
    override val confirmation = "Confirmation"
    override fun codeSentTo(phone: String) = "The code was sent to $phone"
    override fun standSentCode(code: String) = "The test server returned the code: $code"
    override val checking = "Checking…"
    override val confirm = "Confirm"
    override val changeNumber = "Change the number"

    override val connectingDevice = "Connecting a device"
    override val connectingDeviceAbout =
        "Open the camera on the phone where you are already signed in and point it at " +
            "this code. The phone will ask for confirmation — the code lasts five minutes."
    override val askingCode = "Asking the server for a code…"
    override val oldChatsWontMove =
        "Your earlier chats will not move to this device: the keys of old messages were " +
            "wrapped for other devices. New messages will arrive on both."
    override val newCode = "New code"

    override val secretPhrase = "Recovery phrase"
    override val secretPhraseAbout =
        "Twelve words are the only way back into the account if the phone is lost. " +
            "Write them down in order and keep them away from the phone."
    override val wroteDown = "Written down"
    override val phraseHint = "word word word…"
    override val phraseEntry = "Sign in with the phrase"
    override fun accountExistsFor(phone: String) =
        "The number $phone already has an account. Enter its recovery phrase — " +
            "twelve words separated by spaces."
    override val enter = "Sign in"
    override val otherNumber = "Another number"
    override val noPhrase =
        "No phrase? You can start over: the earlier chats will not come back, and the " +
            "people you talk to will see a warning that the identity key changed."
    override val startAnew = "Start over"

    override val virtualAccount = "Virtual account"
    override val newNickname = "Nickname of the new account"
    override val newNicknameAbout =
        "This is a separate user: its own chats, its own keys, its own recovery phrase. " +
            "It has no phone number — people find it only by the nickname, so the " +
            "nickname is required."
    override val further = "Next"
    override val fiveAtMost =
        "No more than five virtual accounts per number. A taken nickname is never released."
    override val linkNotHiddenFromUs =
        "The people you talk to will not see the link to your main account. It is not " +
            "hidden from us: the link is stored on the server."
    override val yourSecretPhrase = "Your recovery phrase"
    override val yourSecretPhraseAbout =
        "The new account is created with your signature: it has no phone number and no " +
            "code will arrive for it. Enter the twelve words of your main account, " +
            "separated by spaces."
    override val creating = "Creating…"
    override fun createAccount(nickname: String) = "Create the account «$nickname»"
    override val wordsGoNowhere =
        "The words go nowhere: a signature is computed from them, and there they are forgotten."
    override fun phraseOf(nickname: String) = "Recovery phrase of «$nickname»"
    override val virtualPhraseSaved =
        "The account is created. These twelve words are the only way back into it. " +
            "Write them down in order: there is nothing to show them from a second time."
    override val virtualEntryFromYourNumber =
        "You can only sign back into this account from your own number: it has no phone " +
            "of its own, and the code comes to you."

    override val giveAccount = "Hand over the account"
    override val takeAccount = "Take an account"
    override val whatHappens = "What will happen"
    override val transferTakesAll =
        "The account goes whole: chats, groups, channels, roles and ownership. Your " +
            "devices in it will be disconnected and you will not be able to sign in " +
            "again — the sign-in code goes to the owner, and the owner will be someone else."
    override val transferCutsFuture =
        "Handing over cuts off the future, not the past: everything you have already read " +
            "stays on your phone, and the handover does not erase it."
    override val othersWontNotice =
        "The people you talk to will notice nothing: the account has no phone number, and " +
            "from the very start they talk to a nickname, not to a number."
    override val preparingCode = "Preparing the code…"
    override val issueTransferCode = "Issue a handover code"
    override val transferCode = "Handover code"
    override fun codeLives(minutes: Int) =
        "Show it to the person you are handing over to: they point their camera at it. " +
            "The code lives $minutes minutes and works once."
    override val phraseSeparately =
        "Send the account's phrase SEPARATELY and by another route — not in the same " +
            "message as the code. Together they are the account: whoever intercepts one " +
            "conversation gets both."
    override val wrongPhraseCosts =
        "A wrong phrase costs an attempt: after the third the code burns and a new one " +
            "has to be issued."
    override val transferCancelled = "The handover is cancelled — the code no longer works"
    override val cancelTransfer = "Cancel the handover"
    override val takeAccountAbout =
        "Two things are needed, and both come from the person handing over: the code and " +
            "the account's recovery phrase. The code alone is not enough — it opens " +
            "nothing without the phrase."
    override val accountPhrase = "Recovery phrase of the account"
    override val bringCodeHint = "point the camera or paste the code"
    override val entryFromYourNumber =
        "From now on you will sign into this account from your own number: it has no " +
            "phone of its own, and the code comes to you."
    override val accountYours = "The account is yours"
    override val accountYoursAbout =
        "The previous owner's devices are disconnected and signing in is yours now. " +
            "Change the phrase: the old one is known to whoever gave it to you."
    override val rotateGroupKeys =
        "The keys of this account's groups need changing: until then the previous owner " +
            "keeps reading what is new in them. Open the group's members and change the key."
    override val enterAccount = "Sign into the account"

    override val deviceConnected = "Device connected"
    override val deviceConnectedAbout =
        "New messages will arrive on it as well. Your earlier chats will not move there: " +
            "the keys of old messages were wrapped for other devices."
    override val notConnectionCode = "This is not a connection code"
    override val notConnectionCodeAbout =
        "A different code was scanned. Open «Connect to an account» on the computer and " +
            "point the camera at the code from there."
    override val confirmConnection = "Confirm the connection?"
    override fun deviceNamed(name: String) = "Device: $name"
    override val deviceUnnamed = "The device did not name itself"
    override val connectedDeviceCan =
        "A connected device will be able to read new messages of this account and write " +
            "on your behalf. You can disconnect it in the device list."
    override val connecting = "Connecting…"
    override val trust = "Trust it"
    override val reject = "Reject"

    override val watching = "Looking…"
    override val listNotCame = "The list did not arrive"
    override val noDevices = "No devices"
    override val reasonAbove = "The reason is above. It does not mean there are no devices"
    override val emptyListIsOurs =
        "The server never returns an empty list — so this is on our side"
    override val nameless = "No name"
    override val thisDevice = "this device"
    override val disconnect = "Disconnect"
    override val disconnectDevice = "Disconnect the device?"
    override val disconnectAbout =
        "It will stop receiving messages and lose access to the account. It cannot be " +
            "brought back — it will have to connect again from scratch."
    override val keep = "Keep it"
    override val signOut = "Sign out on this device"
    override val keyMissingTitle = "The contacts copy key has not arrived"
    override val keyMissingAbout =
        "Without it, contacts and sections from your other devices will not come here. Any of your " +
            "devices that is online will send the key — sign the request with your secret phrase."
    override val requestKey = "Request the key"
    override val requestKeySend = "Send the request"
    override val requestKeySending = "Sending…"
    override fun requestKeyAsked(devices: Int) =
        "Request sent; waiting for your online devices: $devices. Up to three minutes."
    override val requestKeyNoHelpers =
        "Nobody can answer: none of your other devices is online. Open the app on your phone and try again."
    override val requestKeyGot = "Key received — contacts are coming in."
    override val requestKeyNoAnswer = "The key did not arrive in three minutes. Open the app on your phone and try again."
    override fun requestKeyFailed(reason: String) =
        if (ServerRefusals.isCode(reason)) "The request was not sent. " + EnglishTroubleWords.reason(reason) else "The request was not sent: $reason"
    override val scanCode = "Scan code"
    override val scanCodeAbout = "Connect a computer or phone: the code is on its screen"
    override val scanTitle = "Connection code"
    override val scanHint = "Point the camera at the code on the new device's screen"
    override val scanNotOurs = "This is not a TIMA connection code"
    override val scanNoCamera = "No camera access — allow it in the phone settings"
    override val scanClose = "Close"
    override val signOutAbout = "The account will be set aside: chats and keys stay on the device. Return with “Return previous account” on the sign-in screen"
    override val signOutLast = "This is the account's last device. You can also sign in again with your phone number and secret phrase"
    override val signOutYes = "Sign out"
    override val revokedTitle = "This device was disconnected from the account"
    override val revokedAbout = "The server no longer recognises this device. Sign in again: with a QR code from a phone already signed in, or with your phone number"
    override val signInAgain = "Sign in again"
    override fun identityGone(date: String) =
        "This account's identity was deleted" + (if (date.isNotBlank()) " $date" else "") +
            ". It can't be restored; you can sign in again with your phone number as a new identity"
    override val signInByPhone = "Sign in again by phone"
    override val readChats = "Read chats"
    override val readOnlyNote = "Read only — sign-in lost"
    override val forgetHere = "Remove from this phone"
    override val forgetHereAsk = "Remove the account from this phone? Its chats and keys on this phone will be erased"
    override val lostShort = "sign-in lost"
    override val otherAccount = "Another account"
    override val returnTitle = "Return previous account"
    override fun returnTo(name: String) = "Return: $name"
    override val listTimedOut = "The list did not arrive in 20 seconds"
    override val retryList = "Retry"

    override fun badPhone(reason: String) = "Wrong number: $reason"
    override val wrongCode = "The code is wrong or expired"
    override val codeExpired = "The code has expired — request a new one"
    override val timeIsUp = "Time is up — request the code again"
    override val wrongPhrase = "Wrong phrase — check what you wrote down"
    override val identityRefused = "The server refused to change the identity key"
    override val identityClosed =
        "This is the phrase of your previous identity key: someone started over with this number. " +
            "You can get it back by cancelling the new identity key from your previous device, or by re-registering."
    override val codeTermOver = "The code's term is over — ask for a new one"
    override val notYourVirtual = "That is not your virtual account"
    override val cancelDidNotReach =
        "The cancellation did not reach the server. The code still works — try again"
    override val notTransferCode = "This is not a handover code — check that you pasted all of it"
    override val needAccountPhrase =
        "The phrase of the account being handed over is needed — it comes from the person handing it"
    override val phraseDoesNotFit =
        "The phrase does not fit. Fewer attempts remain — after the third the code has to " +
            "be issued anew"
    override val threeTriesBurned = "Three wrong attempts — the code burned. Ask for a new one"
    override val codeNotValid = "The code does not work: it was used, cancelled, or is over half an hour old"
    override val phraseNotMain =
        "The phrase does not fit. This is the phrase of your main account — twelve words " +
            "separated by spaces"
    override val nicknameTaken = "That nickname is taken — think of another"
    override val nicknameRules = "Nickname — 10 to 20 characters: Latin letters, digits, underscore"
    override val nicknameRulesShort = "10…20 characters: Latin letters, digits, underscore"
    override val fiveIsLimit = "No more than five virtual accounts per number"
    override val virtualHasNoVirtuals = "A virtual account does not create virtual accounts"
    override val nicknameFree = "Available"
    override val nicknameBusy = "Taken"
    override val onlyPhoneConfirms =
        "Only a phone can confirm the connection — it does not work on a computer"
    override val phoneUnproven =
        "First confirm this phone with your secret phrase: Settings → Devices → Confirm with phrase"
    override val deviceCertified = "verified"
    override val deviceUncertified = "not verified"
    override val confirmWithPhrase = "Confirm with phrase"
    override val confirmWithPhraseAbout = "This device is not verified yet. Enter your secret phrase so contacts know it is yours. On a phone the phrase is needed once: after that it verifies your new devices itself."
    override val confirmWithPhraseSend = "Confirm"
    override val certifyDevice = "Verify"
    override val trustDone = "Done: the device is verified"
    override val trustNoKey = "First confirm this phone with your phrase"
    override fun trustFailed(reason: String) =
        if (ServerRefusals.isCode(reason)) EnglishTroubleWords.reason(reason) else "Did not work: $reason"
    override val uncertifiedTitle = "This device is not certified"
    override val uncertifiedText =
        "Your contacts cannot read messages from it, and their messages do not reach it. " +
            "Enter the secret phrase — once: updates will not ask again. " +
            "A computer can also be certified from your phone: “Show verification code” and scan it with the phone."
    override val uncertifiedConfirm = "Confirm with phrase"
    override fun phraseCount(got: Int, need: Int) =
        "Words entered: $got, but the phrase has $need. Check that two words have not merged and none is missing."
    override fun phraseUnknown(list: String) =
        "These words are not in the phrase list: $list. Check the spelling: Latin letters only."
    override val phraseChecksum =
        "All words are from the list, but the phrase does not add up. Check the order and every word: one letter changes a word."
    override val phraseOtherIdentity =
        "The phrase is real, but not of this account. A typo may have turned one word into another word from the list — " +
            "compare it with your note letter by letter. If the number was started over, the previous phrase does not fit."
    override fun returnSince(date: String) = "since $date"
    override val returnChecking = "Checking the account…"
    override val returnGone = "This account is no longer on the server: the device was disconnected or the account deleted."
    override val forgetAccount = "Forget"
    override val replacedTitle = "Someone started over with your number"
    override val replacedAbout = "A new identity key of your account was created on another device — this happens when a phone and phrase are lost or the SIM card is reissued. Contacts now write to it, not to you. If it was not you, cancel it: you will need your secret phrase."
    override val replacedCancel = "Cancel the new identity key"
    override val replacedCancelSend = "Cancel"
    override val replacedItsMe = "It was me"
    override val replacedCancelled = "The new identity key is cancelled: its devices are disconnected, you are the main one again"
    override val banTitle = "Forbid “Start over without the phrase”"
    override val banAbout =
        "After this, nobody can sign in to the account without the secret phrase — not even with this number's SIM card. " +
            "The ban is permanent: it cannot be lifted."
    override val banSendCode = "Get code"
    override val banCodeHint = "Code from SMS"
    override val banConfirm = "Forbid for good"
    override val bannedTitle = "“Start over” is forbidden"
    override val copyRotateTitle = "Change the copy key"
    override val copyRotateAbout =
        "You disconnected a device — it may have taken the key to your message copy. Enter your secret phrase: " +
            "the copy will move to a new key, and the disconnected device will no longer open it."
    override val copyRotateSend = "Change key"
    override val copyRotated = "The copy has moved to a new key"
    override val copyStartTitle = "Start the message copy"
    override val copyStartAbout =
        "The key copy keeps your messages encrypted on the server: a new phone with the secret phrase restores them on its own. " +
            "Enter the phrase once, and after that the copy fills itself."
    override val copyStartSend = "Start copy"
    override val copyStarted = "The message copy is started"
    override val reregTitle = "Re-registration"
    override val reregAbout =
        "If someone else has access to the account: the old phrase and an SMS code create a new identity key with a new phrase. " +
            "Earlier certifications are withdrawn, then a confirmation window opens."
    override val reregStart = "Re-register"
    override val reregEntryTitle = "Account re-registration"
    override val reregEntryAbout = "Confirm the account number with the SMS code — a new identity key with a new secret phrase will be created."
    override val reregPhraseAbout =
        "The account is re-registered to a new identity key. Earlier certifications are withdrawn: only phones with the secret phrase work. " +
            "In the confirmation window — its dates are in “Secret phrase and devices” — confirm the re-registration: the old phrase, " +
            "the new phrase and an SMS code. Without confirmation the new identity key will be deleted."
    override val reregOpen = "The account is being re-registered: no new identity key until it is decided."
    override val reregStale = "The old phrase was not confirmed — start the re-registration again in “Secret phrase and devices”."
    override fun reregNewAbout(from: String, to: String) =
        "The account is re-registered to a new identity key. Earlier certifications are withdrawn: only phones with the secret phrase work. " +
            "Between $from and $to confirm the re-registration — the old phrase, the new phrase and an SMS code. " +
            "Without confirmation the new identity key will be deleted."
    override val reregOldAbout =
        "A re-registration to a new identity key was started on your account. If it was not you, file “Account stolen”: " +
            "you need the phrase and an SMS code. If it was you, nothing to do."
    override val reregClaim = "Account stolen"
    override val reregClaimed = "Claim accepted"
    override fun reregClaimedAbout(from: String, to: String) =
        "Claim accepted. The account is disputed until $to: nobody can certify devices or create a new identity key now. " +
            "Between $from and $to confirm the claim with the phrase and an SMS code."
    override fun reregDisputedNewAbout(from: String, to: String) =
        "The account is disputed until $to: “Account stolen” was filed. Devices cannot be certified now. " +
            "Between $from and $to confirm the re-registration — two phrases and an SMS code."
    override fun reregWindowNew(to: String) =
        "Time to confirm the re-registration: before $to enter the old and the new phrases and an SMS code. Without it the new identity key will be deleted."
    override fun reregWindowOld(to: String) = "Time to confirm “Account stolen”: before $to enter the phrase and an SMS code."
    override val reregConfirm = "Confirm"
    override val reregConfirmed = "Confirmation accepted"
    override val reregSenderWarn = "The account is being re-registered: contacts write to the new identity key — the reply to your message will not come here."
    override val tooManyCodes = "Several codes were already sent to this number — wait a little and try again."
    override fun reregConfirmedWait(to: String) = "Your confirmation is accepted. The outcome comes after $to, when the confirmation window closes."
    override val reregOldPhrase = "old phrase"
    override val reregNewPhrase = "new phrase"
    override val reregNotInWindow = "Confirmation is accepted only within the confirmation window."
    override val phoneChangeTitle = "Change number"
    override val phoneChangeAbout =
        "A new phone or SIM card. The request takes the phrase and a code sent to the old number. In 3 months confirm it with the phrase and a code sent to the new number — then the account number changes."
    override val phoneChangeNewHint = "new number, +79991234567"
    override val phoneChangeSendOld = "Send a code to the old number"
    override val phoneChangeSendNew = "Send a code to the new number"
    override val phoneChangeStart = "File the request"
    override fun phoneChangeFiled(from: String, to: String) =
        "The number change request is accepted. From $from to $to confirm it with the phrase and an SMS code sent to the new number."
    override fun phoneChangeOthers(phone: String) =
        "The account number is changing to $phone. If this is not you, someone else also has access to your account: to protect it, start re-registration in “Secret phrase and devices” — the code will come to the old number."
    override fun phoneChangeWindow(to: String) =
        "Time to confirm the number change: before $to enter the phrase and an SMS code sent to the new number. Without confirmation the number stays the same."
    override val phoneChangeConfirm = "Confirm the number change"
    override fun phoneChangeDone(phone: String) = "The account number is changed to $phone."
    override val phoneChangeExpired = "The number change was not confirmed — the account keeps its number."
    override val phoneChangeCancelled =
        "The number change request is cancelled: re-registration was started. You can file it again when the account dispute ends."
    override val phoneChangeTaken = "This number is already linked to another account."
    override val phoneChangeReregOpen = "The account is being re-registered: the number can be changed when the dispute ends."
    override val phoneChangeNotMine = "Only the identity key that filed the request can confirm the number change."
    override val phoneRequired = "A new account and a new identity key can be created only on an Android phone with the TIMA app."
    override val reregNewWon = "Re-registration confirmed. The old identity key is deleted, restrictions lifted — certify your devices as usual."
    override val reregOldLost =
        "Your identity key is deleted: the re-registration was confirmed. You can fight for the account — file again — or create a new account on another number."
    override fun reregNewLost(date: String) =
        "The re-registration was not confirmed. Your identity key will be deleted $date, the account stays with the old one. " +
            "You can repeat the procedure or create a new account on another number."
    override val reregOldWon = "Re-registration cancelled: the account is yours again, restrictions lifted."
    override fun reregExtended(from: String, to: String) =
        "Both sides confirmed. The dispute is extended: a new confirmation window from $from to $to."
    override val revokedReregistered = "This device is disconnected: the account was re-registered. Certify it again from a phone by QR."
    override val revokedDisputed = "This device is disconnected: “Account stolen” was filed. Devices cannot be certified until the dispute ends."
    override val reregFight = "Fight for the account"
    override val reregNewAccount = "New account"
    override val peerReregistered =
        "The contact re-registered the account: the identity key changed. Your earlier messages remain. If unsure it is them, check."
    override fun peerDisputed(to: String) = "The contact's account is disputed until $to: a theft claim was filed."
    override val peerDisputeOver = "The dispute over the contact's account is over."
    override val peerBackToOld = "The contact returned to the previous identity key — the chat is with it again."
    override val deviceAddedTitle = "A new device was added"
    override fun deviceAddedText(platform: String): String {
        val what = when (platform) {
            "android" -> "an Android phone"
            "ios" -> "an iPhone"
            "desktop" -> "a computer"
            else -> "a device"
        }
        return "Someone connected $what to your account. Usually that is just a new phone. If it was not you, disconnect it in “Recovery phrase and devices”."
    }
    override val deviceAddedOpen = "Open devices"
    override val bannedAbout = "You can sign in to the account only with the secret phrase. The ban cannot be lifted."
    override val banDone = "The ban is set"
    override val startAnewBanned = "The owner has forbidden “Start over” on this account. You can sign in only with the secret phrase."
    override val nothingToCancel = "Nothing to cancel"
    override val showCertifyCode = "Show verification code"
    override val identityChangedLine = "Your contact changed their identity key: started over with the same number. Earlier messages stay with you, not with them. If in doubt that it is them, ask."
    override val identityRestoredLine = "The contact\u2019s new identity key was cancelled by the owner — the conversation is with the previous one again."
    override val identityCancelledMark = "identity key cancelled by the owner"
    override val certifyCodeAbout = "On your phone open Secret phrase and devices → Scan code and point the camera at this code"
    override val certifyTitle = "Verify device"
    override val certifyAsk = "The device in front of the camera becomes trusted: contacts will start writing to it too. Verify only your own."
    override val certifyYes = "Verify"
    override val codeNoLongerValid = "The code no longer works — ask that device for a new one"
    override val codeReadWrong = "The code was read wrong — scan it again"
    override val deviceHasNoKey = "This device cannot confirm: it has no key of its own"
    override val tryAgain = "No connection — try again"
    override val listHasNothing = "No connection — there is nothing to show the list from"
    override val lastDevice = "This is the account's only device — it cannot be disconnected"
    override val deviceNotDisconnected = "No connection — the device was not disconnected"
    override val listDidNotCome = "The list did not arrive — no connection to the server"

    override val virtualAboutShort =
        "A virtual account is a separate user: its own chats, its own keys, its own " +
            "recovery phrase. It has no phone number and is found by nickname."
    override val yourAccounts = "Your accounts"
    override val noPhoneFoundByNickname = "no phone · found by nickname"
    override val give = "Hand over"
    override val noVirtualsYet = "No virtual accounts yet."
    override val actions = "Actions"
    override val createVirtual = "Create a virtual account"
    override val fiveAtMostShort = "no more than five per number"
    override val takeNeedsCodeAndPhrase = "the code and the phrase from the person handing over"
    override val linkNotHiddenLong =
        "The link to your main account is not visible to the people you talk to. It is " +
            "not hidden from us: the link is stored on the server — otherwise there " +
            "would be nothing to verify it against."
}
