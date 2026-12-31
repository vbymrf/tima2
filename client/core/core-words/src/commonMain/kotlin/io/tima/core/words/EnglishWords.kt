package io.tima.core.words

/**
 * Английский словарь (ПЛАН-(Я)-ЯЗЫКА Я9).
 *
 * ── ЧТО ЗДЕСЬ ПЕРЕВЕДЕНО, А ЧТО НАПИСАНО ЗАНОВО ─────────────────────────────
 *
 * Дословный перевод русских фраз дал бы английский, на котором никто не говорит. Поэтому
 * длинные объяснения — а их тут половина — **написаны заново по смыслу**: та же мысль,
 * тот же порядок «что случилось → чем это грозит → что делать», но своими словами языка.
 *
 * Где смысл держится на слове, а не на фразе, слово выбрано и закреплено:
 *
 * | Русское | Английское | Почему не иначе |
 * |---|---|---|
 * | секретная фраза | recovery phrase | «secret phrase» звучит как пароль, а это ключ восстановления |
 * | круг (сообщения) | audience | «circle» занято соцсетями и значит другое |
 * | сузить круг | narrow the audience | действие, а не свойство |
 * | беда | trouble/problem по месту | у русского одно слово на оба случая |
 * | журнал | log | «diary» здесь неверно: это техническая запись |
 * | лента | feed | |
 * | сообщество | community | |
 * | внести/вынуть (в сообщество) | link/unlink | «add/remove» смешалось бы с участниками |
 *
 * ── ФОРМЫ ЧИСЛА ─────────────────────────────────────────────────────────────
 *
 * У английского их две против русских трёх, и это единственная причина, по которой
 * [keepFor], [thread] и [waiting] написаны здесь заново, а не унаследованы. Правило языка
 * живёт вместе со словами языка — так и задумано (ПЛАН-(Я)-ЯЗЫКА Я3).
 *
 * ── ЧЕГО ЗДЕСЬ НЕТ ──────────────────────────────────────────────────────────
 *
 * Тела отчёта о проблеме и журнала: они остаются русскими всегда — их читает тот, кто
 * чинит (ПЛАН-(Я)-ЯЗЫКА §4).
 */
object EnglishWords : Words {
    override val tag = "en"
    override val ownName = "English"

    override val common = object : CommonWords {
        override val back = "Back"
        override val cancel = "Cancel"
        override val ready = "Done"
        override val send = "Send"
        override val hide = "Hide"
        override val noConnection = "No connection to the server"
        override val nothingChosen = "Nothing selected"
        override val answerDone = "Done"
        override val answerTrouble = "Did not work"
        override val answerWaiting = "Please wait…"
    }

    override val settings = object : SettingsWords {
        override val settings = "Settings"
        override val language = "Language"
        override val languageAbout = "Language of the app. Messages are not translated"
        override val appLanguage = "App language"
        override val country = "Country"
        override val countryAbout =
            "The server uses it to pick what you see: your own, not the whole world. " +
                "Empty means show everything"
        override val countryHint = "GB"
        override val writingLanguage = "The language I write in"
        override val writingLanguageAbout =
            "Language feeds find you by it. This is not the app language — the two can " +
                "be different"
        override val writingLanguageHint = "ru, en, de — language code"
        override val readingLanguages = "Languages to read"
        override val readingLanguagesAbout = "Comma separated. Empty means your language only"
        override val readingLanguagesHint = "ru, en, es"
        override val whatToShow = "What to show"
        override val onlyMyCountry = "Only my country"
        override val onlyMyLanguages = "Only my languages"
        override val filterNotForChats = "This does not touch chats or friends' feeds"
        override val on = "on"
        override val off = "off"
        override val chosen = "selected"
        override val localeNotRead = "Could not read the language and country"
        override val localeNotSaved = "Could not save — try again later"
        override val soon = "soon"
    }

    override val appearance = object : AppearanceWords {
        override val themeLight = "Light"
        override val themeDark = "Dark"
        override val themeCustom = "Custom"
        override val themeOlive = "Olive"
        override val themeEmerald = "Emerald"

        override val slotNavigation = ColorSlotWords(
            name = "Navigation and action",
            about = "logo, current window, «back», «send»",
        )
        override val slotActivity = ColorSlotWords(
            name = "Activity",
            about = "unread counter",
        )
        override val slotConfirmed = ColorSlotWords(
            name = "Confirmed",
            about = "delivered, read, the E2E mark",
        )
        override val slotSurface = ColorSlotWords(
            name = "Content background",
            about = "feed and chat",
        )
        override val slotFunctional = ColorSlotWords(
            name = "Panel background",
            about = "header, tabs, input row",
        )
        override val slotText = ColorSlotWords(
            name = "Text",
            about = "primary",
        )
        override val slotText2 = ColorSlotWords(
            name = "Quieter text",
            about = "captions, time",
        )
        override val slotText3 = ColorSlotWords(
            name = "Quietest text",
            about = "third level",
        )
        override val slotMy = ColorSlotWords(
            name = "My messages",
            about = "",
        )
        override val slotAuthor = ColorSlotWords(
            name = "Other people's messages",
            about = "",
        )
        override val slotBorder = ColorSlotWords(
            name = "Message border",
            about = "",
        )
        override val slotLine = ColorSlotWords(
            name = "List divider",
            about = "between entries",
        )
        override val slotOnAccent = ColorSlotWords(
            name = "Text on green",
            about = "on buttons, tabs, the header plate",
        )
        override val slotOnAmber = ColorSlotWords(
            name = "Text on amber",
            about = "on the unread counter",
        )
        override val slotInPlate = ColorSlotWords(
            name = "Inside the header plate",
            about = "logo and buttons on light green",
        )
        override val slotSoftAccent = ColorSlotWords(
            name = "Soft backing",
            about = "unselected tab, input field",
        )
        override val slotQuiet = ColorSlotWords(
            name = "Neutral backing",
            about = "unselected sub-tab, switch capsule",
        )
        override val slotAlarm = ColorSlotWords(
            name = "Red",
            about = "“End”, “Close”, declined call, blocked people, errors",
        )
        override val slotLink = ColorSlotWords(
            name = "Links",
            about = "links in messages and the “Open” bubble, unless the message sets a colour",
        )

        override val colorEmpty = "Empty. Type a colour: six characters or eight"
        override fun colorNotHex(listed: String) =
            "Not hexadecimal: $listed. Allowed are 0–9 and A–F"
        override fun colorWrongLength(length: Int) =
            "$length characters, but 6 (colour) or 8 (with opacity) are needed"

        override val qrTooLong = "Cannot show the code"
        override val qrTooLongAbout = "It is too long for a QR code"
        override val theme = "Theme"
        override val themeKind = "Custom theme type"
        override val themeKindAbout = "sets the author stripe colours in groups"
        override val authorStrips = "Coloured author stripes"
        override val authorStripsAbout = "each member gets their own; off — outline colour for all"
        override val colors = "Colours"
        override val palette = "Palette"
        override val projectColors = "Project colours"
        override val customOnly =
            "Your own colours are shown when «Custom» is selected. " +
                "Edits to them are kept even if you switch back to light or dark."
        override val alphaHint =
            "The first two characters are opacity: FF is opaque, 00 is invisible"
        override val apply = "Apply"
        override val takeFromLight = "Take from light"
        override val backToLight = "Restore light"
        override val backToDark = "Restore dark"
        override val merged = "There is no way out of here"

        override val placePlate = "the window name in the header and the «back» arrow"
        override val placeContent = "window switching and the settings list"

        override val fontAndSize = "Fonts and sizes"
        override val fontChoice = "Font"
        override val fontRoboto = "Roboto"
        override val fontOpenSans = "Open Sans"
        override val fontSystem = "System"

        override val sizes = "Text size"
        override val sizeMessages = "Messages"
        override val sizeTabs = "Window tabs"
        override val sizeMenu = "Menu and settings"
        override val sizeHeaders = "Headers"
        override val sizeLists = "Lists: chats, contacts, catalogues"
        override val sizeSample = "How it will look"
        override val sizeSampleAbout = "The sample changes along with the settings"
        override fun points(value: Int) = value.toString()

        override val savedLooks = "Saved looks"
        override val savedNone = "Pick the colours and save — the look will appear here"
        override val saveName = "Name"
        override val saveLook = "Save"
        override val forgetLook = "Remove"
        override fun saveWillReplace(name: String) = "«" + name + "» will be overwritten"

        override fun mergedAbout(front: String, back: String, ratio: String, where: String) =
            "«$front» and «$back» have merged: $ratio : 1. They draw $where — " +
                "without them you could not get back to appearance, so «back» waits."
    }

    override val comments = object : CommentWords {
        override val comments = "Comments"
        override val thread = "Thread"
        override val hint = "Write a comment…"
        override val reply = "Reply"
        override val closed = "Discussion is closed"
        override val closedButOldStay = "Discussion is closed. What was written before stays"
        override val nobodyWroteYet = "Nobody has written here yet"
        override val postGone = "The entry is gone"
        override val postGoneAbout = "The conversation went with it"
        override val loading = "Loading the conversation…"
        override fun count(n: Int) = if (n == 1) "1 comment" else "$n comments"
        override fun replies(n: Int) = if (n == 1) "↳ 1 reply" else "↳ $n replies"
        override fun branch(n: Int) = if (n == 1) "Thread · 1 message" else "Thread · $n messages"
        override val branchNews = "New in the thread"
        override val hideReplies = "hide replies"
        override val showMore = "Show more"
        override fun answerTo(name: String) = "Reply to $name"
        override val copyText = "Copy text"
        override val delete = "Delete"
        override val rate = "Rate"
        override val rateChange = "Change"
        override val onlyMembers = "Only members can write here"
        override val replyToYou = "A reply to your comment"
        override val newComments = "New comments"
    }

    override val trouble = object : TroubleWords {
        override val offline = "No connection to the server"
        override fun refused(reason: String) = if (ServerRefusals.isCode(reason)) reason(reason) else "The server refused: $reason"
        override fun reason(code: String) = ServerRefusals.en[code]
            ?: "The server refused — try again later. If it happens again, send a problem report (code $code)."
        override val didNotReach = "It did not reach the server. Try again"
        override fun retryIn(seconds: Int) =
            "No connection to the server — retrying in $seconds s"
        override val noConnection = "No connection"
    }

    override val problem = object : ProblemWords {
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

    override val notices = object : NoticeWords {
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

    override val switching = object : SwitchingWords {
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

    override val bench = object : BenchWords {
        override val title = "Call bench"
        override val about = "publish settings and measured numbers"

        override val flag = "Call test mode"
        override val flagAbout =
            "Opens the bench window: codec and layer choice, traffic and load numbers. " +
                "Turning it off does NOT reset the chosen preset — it stays as the app's normal behaviour."
        override fun presetNow(name: String) = "Calls use the preset \"$name\""

        override val sectionHow = "How we call"
        override val sectionPresets = "Presets"
        override val sectionRun = "Run"
        override val sectionTraffic = "What goes over the wire"
        override val sectionLoad = "What the phone pays"
        override val sectionRuns = "Earlier runs"

        override val codec = "Video codec"
        override val backup = "Backup codec"
        override val noBackup = "none"
        override val layers = "Layers"
        override val single = "single layer"
        override val simulcast = "simulcast"
        override val svc = "SVC"
        override val scalability = "SVC mode"
        override val size = "Frame size"
        override val fps = "Frames per second"
        override val bitrate = "Max bitrate"
        override val degradation = "What to give up when bandwidth runs short"
        override val keepSize = "keep resolution"
        override val keepFrames = "keep framerate"
        override val asWebrtc = "let WebRTC decide"
        override val dynacast = "Dynacast"
        override val crop = "Crop to a multiple of 16"
        override val encoderChoice = "Encoder (sending)"
        override val decoderChoice = "Decoder (receiving)"
        override val asSettings = "as in settings"
        override val adaptiveStream = "Adaptive Stream"

        override val sound = "Audio"
        override val red = "RED — redundancy"
        override val dtx = "DTX — do not encode silence"
        override val stereo = "Stereo"
        override val audioBitrate = "Audio bitrate"

        override val presetName = "Preset name"
        override val remember = "Save"
        override val forget = "Forget"
        override val noPresets = "No presets yet. Set one up and save it under a name — otherwise runs cannot be compared"

        override val apply = "Apply now"
        override val applyAbout =
            "The preset will apply to the ongoing call: the room reopens and the connection drops for two or three seconds. " +
                "The run is closed too — one run never holds two presets"
        override val arm = "Start the series"
        override val disarm = "Stop the series"
        override val armAbout =
            "The series is on: every call takes the next preset, numbers are recorded, a file lands on the phone, " +
                "and the call window shows the run number"
        override val idleAbout =
            "Until this is pressed a call goes as usual: presets do not rotate, numbers are not recorded. " +
                "The chosen preset is still published — it is the app's normal behaviour"
        override val stop = "Stop recording"
        override val sectionProbe = "Codec probe"
        override val probeRun = "Probe codecs"
        override val probeAbout = "Every encoder and decoder of the phone compresses and restores a test picture at every size WebRTC uses. About a minute, no call needed"
        override fun probeGoing(step: String) = "Probing: $step"
        override fun probeSaved(path: String) = "Probe report: $path"
        override val runsBySelf =
            "Recording goes by itself while the call is on, and the file is written when it ends"
        override val speakerOff = "Turn off the speaker"
        override val speakerOffAbout =
            "During a run, sound from the server is received and counted but not played — phones on one desk don't hear each other"
        override val speakerOffNow = "Speaker off — sound from the server isn't played"
        override val skip = "Skip the first seconds"
        override fun runAt(at: Int, total: Int) = "Run $at of $total"
        override val ringAbout =
            "Every new call takes the next preset, in a ring. Both phones simply count calls — " +
                "equal lists keep them in step; if they drift apart, the number here and in the call window shows it"
        override fun savedTo(path: String) = "Report written: $path"
        override val notSaved = "Could not write the report — see the diary"
        override fun going(seconds: Int, samples: Int) = "Running: ${seconds}s, $samples samples"
        override val startWhenSettled =
            "Start a few seconds after connecting: the first seconds are bandwidth ramp-up and they spoil the average"
        override val appliesToNextCall =
            "The preset applies to the next call: codec and layers are negotiated, and changing them mid-call means renegotiation and sometimes a drop"

        override val up = "Up, by track"
        override val down = "Down, by track"
        override val rtt = "Round trip"
        override val lost = "Packets lost"
        override val codecUp = "Codec up"
        override val codecDown = "Codec down"
        override val hardwareShort = "H"
        override val softwareShort = "S"
        override val framesUp = "Frame up, per copy"
        override val frameDown = "Frame down"
        override val fpsUp = "FPS up"
        override val qpUp = "QP up"
        override val fpsDown = "FPS down"
        override val qpDown = "QP down"
        override val current = "Current"
        override val onCharger = "charging"
        override val mahSpent = "Spent, mAh"
        override val currentAverage = "Current, average"
        override val milliAmps = "mA"
        override val hardware = "hardware"
        override val software = "software"
        override val phoneSent = "Phone sent"
        override val phoneReceived = "Phone received"

        override val cpu = "CPU"
        override val memory = "Memory"
        override val heat = "Temperature"
        override val battery = "Battery"

        override val seconds = "Seconds"
        override val upAverage = "Up, average"
        override val upPeak = "Up, peak"
        override val cpuAverage = "CPU, average"
        override val cpuPeak = "CPU, peak"
        override val heatPeak = "Temperature, peak"
        override val batterySpent = "Battery spent"
        override val millis = "ms"
        override val megabytes = "MB"
        override val megabits = "Mbit/s"
        override val kilobits = "kbit/s"

        override val on = "on"
        override val off = "off"
    }

    override val windows = object : WindowWords {

        override val call = WindowName(
            full = "Call",
            short = "Call",
            about = "a call is in progress",
        )
        override val phone = WindowName(
            full = "Phone",
            short = "Phone",
            about = "chats, contacts, calls",
        )
        override val social = WindowName(
            full = "Social feed",
            short = "Social",
            about = "common, friends, catalogue",
        )
        override val media = WindowName(
            full = "Media feed",
            short = "Media",
            about = "feed and slides",
        )
        override val activity = WindowName(
            full = "Open conversation",
            short = "Talk",
            about = "stories, answers, reactions",
        )
        override val page = WindowName(
            full = "Personal page",
            short = "Page",
            about = "profile, collections, roles",
        )
        override val bench = WindowName(
            full = "Call bench",
            short = "Bench",
            about = "settings and measured numbers",
        )

        override fun youAreHere(about: String) = "$about · you are here"
        override val navTipTitle = "Navigation bar"
        override val navTipText = "The app's windows are at the bottom. The number on an icon is how many new notifications the window has."
        override val navTipHow = "You can hide or move the bar in settings."
        override val navTipOk = "Got it"
        override val navTipSettings = "Settings"
        override val mainSample = "Preview"
        override val mainLayout = "Layout"
        override val mainHeaderFixed = "Header — always on top"
        override val areaTabs = "Tabs"
        override val areaSections = "Sections"
        override val areaContent = "— list —"
        override val areaNav = "Navigation bar"
        override val navShown = "shown — no notifications in the header"
        override val navHidden = "hidden — Phone and Social notifications in the header"
        override val transitionsTitle = "Transitions — where entering a window leads"
        override val arrivePanel = "Navigation bar"
        override val arriveSwitcher = "Window switcher (header)"
        override val arriveSwipe = "Swipe"
        override val arriveRail = "Window rail"
        override val arrivePoint = "Where I was"
        override val arriveStart = "From the start"
        override val transitionsAbout = "Where I was — the tab and the open chat in that window. From the start — the first tab, nothing open."
        override fun cameFrom(window: String) = "You came from the «$window» window"
        override fun cameFromTab(window: String, tab: String) =
            "You came from the «$window» window, «$tab» tab"
    }

    override val settings2 = object : SettingsListWords {
        override val settings = "Settings"

        override val groupAccount = "Account"
        override val groupApplication = "Application"
        override val groupBlogger = "Blogger"
        override val groupHelp = "Help"

        override val itemProfile = "Profile"
        override val itemDevices = "Recovery phrase and devices"
        override val itemNotifications = "Notifications"
        override val itemPermissions = "Permissions"
        override val permMicrophone = "Microphone"
        override val permMicrophoneAbout = "Without the microphone there is no call: the other person will not hear you."
        override val permCamera = "Camera"
        override val permCameraAbout = "Needed for video calls."
        override val permContacts = "Contacts"
        override val permContactsAbout = "To find people you know in TIMa from the phone book."
        override val itemMedia = "Microphone & camera"
        override val mediaMicrophone = "Microphone"
        override val mediaMicrophoneAbout = "Say something — the bar should move. If the other side hears you quietly, turn the volume up."
        override val mediaSpeaker = "Speakers"
        override val mediaCamera = "Camera"
        override val mediaDefault = "System default"
        override val mediaVolume = "Microphone volume"
        override val mediaLevelHint = "Level"
        override val mediaTestSound = "Test sound"
        override val mediaNoCamera = "Camera shows nothing"
        override val mediaProcessing = "Sound processing"
        override val mediaEcho = "Echo cancellation"
        override val mediaNoise = "Noise suppression"
        override val mediaGain = "Auto gain"
        override val mediaProcessingAbout = "Turn off only if it gets in the way: a headset with its own noise filter, music. With headphones echo cancellation is not needed. It cannot be heard in this check: echo only exists in a call."
        override val mediaNextCall = "Changes apply from the next call."
        override val mediaListen = "Hear yourself — better with headphones, or it will howl"
        override val exitApp = "Close the app"
        override val leaveApp = "Leave"
        override val leaveAbout = "TIMA keeps working in the background: calls and messages will arrive"
        override val closeQuestion = "Do you want to close or to leave?"
        override val closeYes = "Close"
        override val exitAbout = "Calls and messages won't arrive until TIMA is opened again"
        override val permBackground = "Working in the background"
        override val permAutostart = "Start with Windows"
        override val permAutostartAbout = "Calls and messages arrive only while TIMA is running. With this on, it starts when you sign in to Windows — straight to the tray, no window."
        override val permAutostartOn = "Start when signing in to Windows"
        override val permAutostartNoProgram = "This copy is not running from an installed program, so there is nothing to start."
        override val warnTitle = "Calls may not arrive"
        override val warnWhere = "Fix it in Settings → Permissions."
        override val eventsTitle = "Events"
        override fun eventsCount(position: Int, total: Int) = "$position of $total"
        override val eventsNext = "Next"
        override val eventsSkipAll = "Skip all"
        override val eventsMore = "More"
        override val eventsNew = "new"
        override val eventsGoToUpdate = "Go to update"
        override val eventsGotIt = "Got it"
        override val eventsLineNotices = "Notifications are off"
        override val eventsLineCalls = "The Calls channel is off"
        override val eventsLineBattery = "Battery saver restricts TIMA"
        override val noticesShow = "Show notifications"
        override val noticesWhat = "A notification shows who wrote or is calling — and nothing else."
        override val noticesNoText =
            "The phone's notification shade has no message text: it is encrypted, and you will see it when you open the chat."
        override val noticesAllowed = "Allowed"
        override val noticesAllow = "Allow"
        override val noticesRefused =
            "The system will not ask again. Turn it on from the app page in settings."
        override val noticesOpenSettings = "Open settings"
        override val noticesAwake = "Do not put the app to sleep"
        override val noticesAwakeAbout =
            "For messages and calls to arrive while the app is closed, the system must not stop it."
        override val noticesAwakeAsk = "Allow background work"
        override val noticesAwakeDone = "Allowed"
        override val noticesVendors =
            "On realme, Xiaomi, Huawei and similar phones this is not enough: they keep their own " +
                "autostart lists in the battery settings, and the app can only be added there by hand."
        override val noticesCalls = "Calls"
        override val noticesCallsAbout = "The Calls channel can be turned off separately from other notifications — then an incoming call will not show."
        override val noticesCallsOn = "The Calls channel is on"
        override val noticesCallsOff = "The Calls channel is off"
        override val warnNotices = "Notifications are off — an incoming call will neither show nor ring."
        override val warnCalls = "The Calls channel is off — an incoming call will neither show nor ring."
        override val warnBattery = "Battery saving restricts the app — it may be stopped in the background, and the call will not arrive."
        override val warnFix = "Turn on"
        override val warnLater = "Later"
        override val noticesFullScreenOn = "Incoming call on the lock screen — full screen"
        override val noticesFullScreenOff = "An incoming call on the lock screen will show as a line: full screen is not allowed"
        override val soundsTitle = "Sounds"
        override val soundRing = "Ringtone"
        override val soundMessage = "Notification sound"
        override val soundDefault = "As in the system"
        override val soundSilent = "Silent"
        override val soundFromSystem = "From standard"
        override val soundFromFile = "Load a file"
        override val noticesSeen = "What a notification shows"
        override val quietTitle = "Do not disturb, during:"
        override val quietAbout = "Choose what to silence: calls, messages"
        override val quietOff = "Off"
        override val quietOffAbout = "Notifications at any time"
        override val quietOn = "On"
        override val quietOnAbout = "During these hours — no notification and no sound"
        override val quietFrom = "From"
        override val quietTo = "To"
        override val quietCalls = "Calls"
        override val quietCallsAbout = "Incoming — a silent notification, no ringtone or full screen; missed — none"
        override val quietMessages = "Messages"
        override val quietMessagesAbout = "Direct and group — no notification and no sound"
        override val modesTitle = "Modes"
        override val seenAfterTitle = "Read — after"
        override val seenAfterAbout = "How long a chat has to stay on screen for its messages to count as read"
        override fun seenAfterOf(seconds: Int) = "$seconds s"
        override val insideTitle = "Inside the app"
        override val insideAbout = "When TIMA is open and you are somewhere else in it"
        override val insideOn = "Show"
        override val insideOff = "Don't show"
        override val insideLook = "Look in chats and comments"
        override val insideLookAbout = "Everywhere else it is an avatar in the header"
        override val insideLookFace = "Avatar only"
        override val insideLookOne = "Block, 1 line"
        override val insideLookTwo = "Block, 2 lines"
        override val insideSampleChat = "Our yard"
        override val insideSampleName = "Anna"
        override val insideSampleText = "Meet at seven by the entrance"
        override val insideSeen = "What is shown inside"
        override val insideSeenAbout = "Name and text, or the name only"
        override val insideSeenText = "Name and text"
        override val insideSeenName = "Name only"
        override val insideReplies = "Replies to you"
        override val insideRepliesAbout = "To your comments, under your posts, from channels, groups and communities"
        override val insideGroups = "Groups"
        override val insideGroupsAbout = "A reply to your message or a mention, even when the group is muted"
        override val insideGroupsOn = "Only a reply to you or a mention"
        override val insideHold = "When to clear"
        override val insideHoldAbout = "Switching windows or a call does not clear it"
        override val insideHoldOpen = "On opening a chat"
        override val insideHoldOpenNow = "On opening"
        override val insideHoldCrossNow = "By cross"
        override val insideHoldOpenAbout = "Or a group, channel or community"
        override val insideHoldCross = "Only with the cross"
        override val insideHoldCrossAbout = "Or by swiping; until then the list keeps growing, even if everything is read"
        override val insideAfter = "After closing"
        override val insideAfterAbout = "When to show new ones once you close a notification"
        override val insideAfterTen = "In 10 seconds"
        override val insideAfterChat = "Not from this chat"
        override val insideAfterChatAbout = "Until you open it or reopen the app"
        override val insideAfterApp = "Nothing at all"
        override val insideAfterAppAbout = "Until the next time you open the app"
        override val insideClose = "Close the notification"
        override fun insideNew(count: Int) = "New: $count"
        override val mutedTitle = "Turned off"
        override val unmute = "Turn on"
        override val soundRingAbout = "Incoming call"
        override val soundMessageAbout = "New message and missed call"
        override val soundDefaultAbout = "The sound chosen in phone settings"
        override val soundFromSystemAbout = "One of the phone sounds"
        override val soundFromFileAbout = "Your own sound file"
        override val soundSilentAbout = "The notification arrives silently"
        override val soundTooBig = "The file is larger than 5 MB — not taken"
        override val soundBadType = "A sound is needed: mp3, ogg, m4a or wav"
        override val soundsNotSynced = "Each device keeps its own choice; it is not carried between devices."
        override val itemVirtuals = "Accounts"
        override val itemAppearance = "Colours"
        override val itemText = "Fonts and sizes"
        override val itemMainWindow = "Main window"
        override val itemLanguage = "Language"
        override val itemPrivacy = "Privacy and blocking"
        override val itemStorage = "Storage and traffic"
        override val itemCalls = "Calls"
        override val itemCallBench = "Call test mode"
        override val itemBlogger = "Blogger windows"
        override val itemQuestions = "Frequent questions"
        override val itemProblem = "Report a problem"
        override val itemSuggest = "Suggest changes"
        override val itemUpdate = "Update"
        override val itemAbout = "About the app"
    }

    override val update = object : UpdateWords {
        override val installed = "Update installed"
        override fun runningVersion(version: String) = "Version $version is running."
        override fun whatChanged(notes: String) = "What changed: $notes"
        override val broken = "The update did not finish"
        override fun brokenText(wanted: String, current: String) =
            "You started installing $wanted, but it did not go through — " +
                "the previous $current is running."
        override val version = "version"
        override val chatsUntouched =
            "Your chats and account are unharmed: the installer does not touch them."
        override val importantOut = "An important update is out"
        override fun availableVersion(version: String) = "$version is available."
        override val oldMayMisbehave = "The old version may work incorrectly."

        override fun installedVersion(version: String) = "$version is installed"
        override val streamNotDeclared = "stream not declared"
        override val askingServer = "Asking the server…"
        override val notConfigured = "The server does not serve updates"
        override fun download(megabytes: String) = "Download $megabytes MB"
        override val install = "Update"
        override val notSelfUpdating =
            "This build does not update itself: install the new version the usual way."
        override fun alienStream(version: String) =
            "The server offers $version — that is a different build, not for this version"
        override val latestInstalled = "The latest version is installed"
        override val checkAgain = "Check again"

        override val mustUpdate = "You need to update"
        override val mustUpdateAbout =
            "The server no longer works with this version of the app. Your chats and account " +
                "are in place — nothing touches them — but sending and receiving will not " +
                "work until you update."
        override val notSelfUpdatingLong =
            "This build does not update itself: install the new version the usual way — " +
                "the same way you installed this one."

        override fun downloading(percent: Int) = "Downloading $percent%"
        override val dontCloseApp = "Do not close the app while it is downloading"
        override fun installVersion(version: String) = "Install $version"
        override val installNow = "Install"
        override val downloadAndInstall = "Download and install"
        override val installCancelled = "Installation cancelled — the system window closed"
        override val installCancelledAbout = "The package is already downloaded: tap «Install» and the system window opens again."
        override val appWillClose = "The app will close and the installer will start. It takes a minute."
        override val confirmSystemAsk = "If the system asks permission to install — allow it."
        override val comeBackAfter =
            "When the installer starts, the app closes by itself — come back in afterwards."
        override val dataStays =
            "Your chats, account and settings stay: they live apart from the program, and " +
                "the installer does not touch them. Anything unsent goes after the new " +
                "version starts."
        override val notNow = "Not now"
        override val installerStarted = "The installer has started"
        override val waitSystemWindow = "Waiting for the system window — up to a minute on slow phones."
        override val confirmInSystem = "Confirm the installation in the system window."
        override val pressAgain = "If the window closed or you declined — tap again."
        override val notDownloaded = "The update did not download"
        override val notDownloadedAbout = "The connection dropped. Try again."
        override val badPackage = "What was downloaded does not match what the server declared"
        override val badPackageAbout =
            "This must not be installed: the file either did not finish downloading or was " +
                "replaced. Try again."
        override val noHash = "The server did not declare what it is serving"
        override val noHashAbout =
            "Without that there is nothing to check the download against, so we do not " +
                "install it. This is fixed on the server."
        override val installNotStarted = "The installation did not start"
        override val tryAgain = "Try again"
        override val installerDidNotStart = "the installer did not start"
        override val cannotAskServer = "Could not ask the server — check your connection"
    }

    override val callLog = object : CallLogWords {
        override val outgoing = "outgoing"
        override val incoming = "incoming"
        override val notAnswered = "no answer"
        override val missed = "missed"
        override val cancelled = "cancelled"
        override val declined = "declined"
        override val busy = "busy"
        override val lost = "dropped"
        override val ringing = "ringing"
        override val video = "video"
        override val voice = "voice"
        override val today = "today"
        override val yesterday = "yesterday"
        override val nothingYet = "No calls yet"
        override val nothingYetAbout =
            "Incoming, outgoing and missed calls will appear here \u2014 direction as an arrow, " +
                "kind as an icon. Calling back uses the same kind you used then."
        override val noConnection =
            "The call log lives on the server, and there is no connection right now. Anything " +
                "already received would still be here, so this phone has not seen the log yet."
        override val journal = "Call log"
        override val journalAbout =
            "The log is kept on the server and never deleted. This is a copy, so the tab opens " +
                "without a connection; anything removed here can always be fetched again."
        override fun rows(count: Int) = if (count == 1) "1 row" else "$count rows"
        override fun occupied(rows: String) = "Takes $rows"
    }

    override val storage = object : StorageWords {
        override val weeks = "Weeks"
        override val months = "Months"

        override fun keepFor(count: Int, weeks: Boolean): String {
            val unit = if (weeks) "week" else "month"
            return if (count == 1) "$count $unit" else "$count ${unit}s"
        }

        override val mediaAndFiles = "Media and other files"
        override val mediaAndFilesAbout = "Photos and files from personal chats are kept on the device encrypted. Once the postman period is over, deleted items can only come back from another device that still has them."
        override val mediaPhotos = "Photos"
        override val mediaFiles = "Files"
        override val mediaVoices = "Voice messages"
        override val mediaInline = "Pictures in messages"
        override val mediaInlineAbout = "Loader cache: re-downloaded while the message lives"
        override val linkCards = "Link cards"
        override val linkCardsAbout = "Your phone fetches the title and picture for a card from the site itself — the site sees your address. Off: the link goes as a button"
        override val linkCardsOn = "On"
        override val linkCardsOff = "Off"
        override val mobileFiles = "Download files over mobile data"
        override val mobileFilesAbout = "Photos and files from personal chats download by themselves as soon as they arrive — no need to open the chat. " +
            "Off: on mobile data they wait for Wi-Fi; if the postman period ends first, they are lost"
        override val always = "Always"
        override val clearNow = "Clear now"
        override val messages = "Messages"
        override val messagesAbout =
            "We are not setting a term for chats until it is decided what «delete» means. " +
                "Erasing a message on the device is not the same as freeing space: you can " +
                "only get it back from the other person, and only while they still have it."
        override val diary = "Log"
        override val diaryAbout =
            "What the app records about its own work — the part that goes into a problem " +
                "report. There are no messages in it."
        override val occupies = "Occupies"
        override val keep = "Keep for"
        override val butNoMore = "But no more than"
        override fun olderThan(term: String) =
            "Entries older than $term are removed automatically, day by day."
        override val whicheverFirst = "Whichever comes first. The excess goes from the oldest days."
        override val clearDiaryNow = "Clear the log now"
        override val clearDiaryAbout =
            "The log matters when something breaks: cleared, it has to build up again, and " +
                "until then a problem report will be empty."
        override fun megabytes(value: Int) = "$value MB"
        override fun kilobytesOccupied(value: String) = "$value KB"
        override fun megabytesOccupied(value: String) = "$value MB"
    }

    override val social = object : SocialWords {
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

    override val book = object : BookWords {
        override fun inCard(count: Int) = "in card: $count"
        override val everyone = "All"
        override val commonSection = "General"
        override val phoneSection = "Phone"
        override val search = "Name, nickname or number"
        override val searchChats = "Name or message text"
        override val allow = "Allow"
        override val refuse = "Decline"
        override val openSettings = "Open settings"
        override val notRead = "Contacts not read"
        override val notReadAbout =
            "The app will take names and numbers from your phone book to show which of them " +
                "are already in TIMa. The numbers go to the server closed: it matches them " +
                "without reading them."
        override val addByHand = "Here contacts are added by hand"
        override val noBookHere = "A desktop system has no phone book — add people by number."
        override val nobodyFound = "Nobody found"
        override fun nothingMatches(search: String) = "Nothing in contacts matches «$search»"
        override val bookEmpty = "No contacts yet"
        override val bookEmptyAbout = "We will read the phone book, or add a person by number."
        override val nameless = "No name"

        override val view = "View"
        override val sectionsLook = "Sections look"
        override val lookSample = "Preview"
        override val sampleSectionWork = "Work"
        override val sampleSectionHome = "Home"
        override val samplePerson = "Anna Petrova"
        override val samplePersonShort = "Anna"
        override val sampleGroup = "Dev Team"
        override val sampleGroupAbout = "Stand-ups, tasks, releases"
        override val sampleMessage = "Hi! We're meeting at seven"
        override val subsections = "How sections are shown"
        override val folders = "Folders"
        override val foldersAbout = "sections as bars, collapsible"
        override val menu = "Menu"
        override val menuAbout = "sections as a row under the tabs"

        override val labelsTitle = "Section labels"
        override val labelsIcons = "Icons"
        override val labelsIconsAbout = "sections as glyphs"
        override val labelsNames = "Names"
        override val labelsNamesAbout = "sections as words"

        override val tileSizeTitle = "Tile size"
        override val tileSmall = "Small"
        override val tileNormal = "Normal"
        override val tileLarge = "Large"

        override val sectionsListLook = "Sections and list look"
        override val listTitle = "List"
        override val listTwo = "Two lines"
        override val listThree = "Three lines"
        override val listTwoChats = "regular avatar; in Chats the message on one line"
        override val listThreeChats = "larger avatar; in Chats the message on two lines, in Contacts also the nickname"
        override val listTwoCatalog = "title, type and role"
        override val listThreeCatalog = "last message on the third line, larger avatar"
        override val padStartTitle = "Margin left of the avatar"
        override val padEndTitle = "Margin right of the date"
        override val listLook = "List look"
        override val pauseTitle = "Order pause after scrolling, s"
        override val pauseAbout = "while you scroll and this many seconds after, rows stay in place"
        override val pauseOff = "Off"
        override val callsTitle = "Calls"
        override val mergeCalls = "Group consecutive calls"
        override val mergeCallsAbout = "neighbouring calls with one person — one row with a number"
        override val sampleMessageLong = "Hi! We meet at seven at the park entrance, then go to the river. Please bring a blanket and a thermos — it will be cool in the evening"

        override val commonSectionAbout = "everyone without a section lands here; cannot be removed"
        override val sectionsItem = "Sections"
        override val sectionsItemAbout = "create, rename, reorder, remove"
        override val sectionsScreen = "Contact sections"
        override val addSection = "Add a section"
        override val newSectionName = "Name"
        override val sectionIcon = "Icon"
        override val noIcon = "no icon"
        override val removeSection = "Remove section"
        override val removeSectionAbout = "its people go back to “General”"
        override val sectionsEmpty = "No sections yet"
        override val sectionsEmptyAbout = "A section is a shelf for contacts: “Work”, “Home”, “Study”. Create the first one"
        override val sectionsScreenCommunity = "Community sections"
        override val sectionsEmptyAboutCommunity =
            "A section is a shelf for groups and channels: “Work”, “Neighbours”, “Study”. Create the first one"
        override val removeSectionAboutCommunity = "its groups go back to “General”"
        override val sectionsScreenPointers = "Pointer sections"
        override val sectionsEmptyAboutPointers = "A section is a shelf for pointers: “Important”, “Work”, “To read”. Add the first one"
        override val removeSectionAboutPointers = "its pointers go back to “General”"
        override fun pointersInSection(count: Int) = when (count) {
            0 -> "empty"
            1 -> "1 pointer"
            else -> "$count pointers"
        }
        override val removeSectionAsk = "Remove the section?"
        override val pointersLedgerTitle = "Pointer log"
        override val pointersLedgerAbout = "all pointers at once: to a section, remove, open"
        override val pointersEmpty = "No pointers yet"
        override val pointersEmptyAbout = "A pointer is set from the message menu: “To pointers”. Here they are gathered by groups, communities and chats"
        override val pointerKindChat = "chat"
        override val pointerKindGroupOpen = "open group"
        override val pointerKindGroupClosed = "closed group"
        override val pointerKindCommunity = "community"
        override val pointerKindChannel = "open channel"
        override val pointerToSection = "To section"
        override val pointerRemove = "Remove"
        override val pointerOpen = "Open"
        override fun pointerRemoveEntityAsk(title: String) = "Remove all pointers of “$title”?"
        override val pointerRemoveEntityAbout = "the messages stay where they are — only the pointers go"
        override val pointerWhereTo = "Where to put the selected"
        override val pointerUnavailable = "Message unavailable"
        override val pointerLoading = "Loading the message…"
        override val pointerSearch = "Message text"
        override val pointerAllKinds = "All"
        override val pointerKindsChats = "Chats"
        override val pointerKindsGroups = "Groups"
        override val pointerKindsCommunities = "Communities"
        override fun pointerChosen(count: Int) = "Selected: $count"
        override val pointerRepeat = "back — to where you went last time"
        override fun groupsInSection(count: Int) = when (count) {
            0 -> "empty"
            1 -> "1 group"
            else -> "$count groups"
        }
        override fun peopleInSection(count: Int) = when (count) {
            0 -> "empty"
            1 -> "1 person"
            else -> "$count people"
        }
        override val moveUp = "Up"
        override val moveDown = "Down"
        override val save = "Save"
        override val showPersonAs = "Show a person as"
        override val whichName = "Which name to show"
        override val strangerTitle = "Show strangers as"
        override val strangerAbout = "People who are not in your contacts"
        override val strangerWord = "The word “Stranger”"
        override val strangerWordAbout = "The word in light orange, then their own name or nick"
        override val strangerTinted = "Highlight the name"
        override val strangerTintedAbout = "Name, #name, @nick or “No name” in light orange"
        override val strangerPlain = "Like any other user"
        override val strangerPlainAbout = "Usual colour, like your contacts"
        override val name = "Name"
        override val nameAbout = "your own, otherwise from the phone book"
        override val userName = "#User name"
        override val userNameAbout = "what they called themselves"
        override val nickname = "Nickname"
        override val nicknameAbout = "if the person set one"
        override val phone = "Phone"
        override val phoneAbout = "the number from the book"
        override val whatToShow = "What to show"
        override val showOutsiders = "Show people who are not in TIMa"
        override val showOutsidersAbout = "the «Phone» section at the end of the list"

        override val listsTitle = "Lists"
        override val listBook = "Phone book"
        override val listBookAbout = "read from the phone's address book"
        override val listTima = "TIMa"
        override val listTimaAbout = "added by you — by number or by nickname"
        override val listRemoved = "Removed"
        override val listRemovedAbout = "not in contacts; chats and calls work as usual"
        override val listBlocked = "Blocked"
        override val listBlockedAbout = "not in contacts; chats hidden, calls stay silent"
        override val listEmpty = "Nothing here"
        override val ledgerTitle = "Contact register"
        override val ledgerAbout = "section, list and own ringtone — for several at once"
        override val ledgerAll = "All lists"
        override val ledgerHelpTitle = "What the buttons do"
        override val ledgerHelpToSection = "Moves the selected people to a section — they appear there in Contacts"
        override val ledgerHelpRemove = "Puts them in Removed: gone from contacts, chats and calls work as usual"
        override val ledgerHelpBlock = "Puts them in Blocked: gone from contacts, chats hidden, calls silent"
        override val ledgerHelpRestore = "Returns them from Removed or Blocked back to contacts"
        override val ledgerHelpSound = "A ringtone of their own for the selected: a standard one, your file, or as in settings"
        override val ledgerHelpSelectTitle = "Square on the right"
        override val ledgerHelpSelect = "Selects a person for the buttons below. Tapping the row opens their page"
        override val ledgerHelpFiltersTitle = "Strips at the top"
        override val ledgerHelpFilters = "Sections and lists are filters and combine: Work plus Blocked shows blocked people from Work"
        override val ledgerOwnSound = "With own ringtone"
        override val ledgerAllSections = "All sections"
        override val ledgerSelectAll = "Select all"
        override val ledgerSelectNone = "Clear selection"
        override val ledgerSearch = "Name or number"
        override val ledgerToSection = "To section"
        override val ledgerRemove = "Remove"
        override val ledgerBlock = "Block"
        override val ledgerRestore = "Restore"
        override val ledgerSound = "Sound"
        override val ledgerPickSection = "Where to put the selected"
        override val ledgerSoundTitle = "Ringtone for the selected"
        override val ledgerSoundAsSettings = "As in settings"
        override val ledgerSoundOnlyTima = "Ringtone only for people in TIMa: others do not call you through the app"
        override fun ledgerSelected(count: Int) = "Selected: $count"
        override val listPick = "A check mark means the person is in the list"
        override fun peopleInList(count: Int) = "$count " + if (count == 1) "person" else "people"
    }

    override val page = object : PageWords {
        override val call = "Call"
        override val videoCall = "Video call"
        override val groupCall = "Group call"
        override val write = "Message"
        override val commentsOn = "Entries can be discussed"
        override val commentsOff = "Discussions are off"
        override val turnCommentsOff = "Turn discussions off"
        override val turnCommentsOn = "Turn on"
        override val emptyHere = "Nothing here yet"
        override val emptyMine = "Entries you bring to yourself will appear here"
        override val emptyTheirs = "This person is not showing anything yet"
        override val loading = "Loading…"
        override val yourEntry = "Your entry"
        override val carriedByYou = "brought by you"
        override val entryUnavailable = "The entry is unavailable"
        override val openDiscussion = "Open the discussion"
        override val closeDiscussion = "Close the discussion"
        override val remove = "Remove"

        override val cannotCarry = "This entry cannot be brought to your page"
        override val entryGone = "The entry is gone"
        override val couldNotRemove = "Could not remove the entry"
        override val ownerSwitchesPage = "Discussions are switched off by the page owner"
        override val pageGone = "The page is gone"
        override val guestPage = "Page"
        override val whatWeKnow = "What we know about them"
        override val subscribe = "Subscribe"
        override val unsubscribe = "Unsubscribe"
        override val subscribeNotYet = "Not working yet: a person's feed has no reader-side subscription"
        override val alreadyInContacts = "Already in contacts"
        override val contactMeansFriend = "A contact is a friend: friends are subscribed automatically"
        override val nothingKnown = "We know nothing about them — no name, no nickname, no number"
        override val theyAddedYou = "They added you — their “friends” feed is open to you"
        override val theyDidNotAddYou = "They have not added you — only what is public is visible"
        override val friendshipUnknown = "Checking…"
        override val subscribeAsks = "Subscribing fetches their history and asks them to add you to contacts"
        override val ownerOrModeratorCloses = "A discussion is closed by the owner or a moderator"

        override val myPage = "My page"
        override val account = "Account"
        override val accountTemporary = "Temporary account: it will be deleted 3 months after it was created"
        override val editProfile = "Edit profile"
        override val nameSetByMe = "set by me"
        override val nameSelfChosen = "what they call themselves"
    }

    override val groupCall: GroupCallWords = EnglishGroupCall
    override val call = object : CallWords {
        override val incoming = "Incoming call"
        override val outgoing = "Calling"
        override val calling = "Ringing…"
        override val accept = "Accept"
        override val noEngineHere = "Calls don't work on this device yet — answer on your phone"
        override val decline = "Decline"
        override val cancel = "Cancel"
        override val hangUp = "Hang up"
        override val microphoneOn = "Microphone on"
        override val microphoneOff = "Microphone off"
        override val cameraOn = "Camera on"
        override val cameraOff = "Camera off"
        override val ended = "Call ended"
        override val callAgain = "Call again"
        override val close = "Close"
        override val connecting = "Connecting…"
        override val reconnecting = "Connection lost, coming back…"
        override val videoPaused = "Video is off: not enough bandwidth. Audio continues"
        override val noMicrophone = "No microphone access — a call cannot work without it. Turn the permission on in device settings"
        override val noCamera = "Camera not allowed — the call continues with audio. Turn the permission on in device settings"
        override val activeCall = "Active call"
        override val stripIncoming = "incoming call"
        override val stripCalling = "calling…"
        override val stripConnecting = "connecting…"
        override val stripTalking = "in call"
        override fun stripPeople(n: Int) = "participants: $n"
        override val codingTitle = "Video in calls"
        override val codingAbout = "Video is encoded and decoded by the phone's chip. If the picture shows stripes or ripples, " +
            "turn off the matching switch and the phone moves to software. Takes effect at once, even during a call."
        override val codingEncode = "Hardware encoding"
        override val codingEncodeAbout = "How the other person sees you. Off — your video is encoded in software; " +
            "H.264 is then unavailable and VP8 is sent."
        override val codingDecode = "Hardware decoding"
        override val codingDecodeAbout = "How you see the other person. Off — their video is decoded in software."
        override val codingOn = "On"
        override val codingOff = "Off"
        override val backgroundVideo = "Video when minimized"
        override val backgroundPause = "Pause"
        override val backgroundKeep = "Keep showing"
        override val backgroundVideoAbout = "Pause — when you minimize the app, your video pauses after 2 seconds: the other side sees you minimized it, and video resumes when you return. Keep showing — the camera keeps working while the app is minimized; the phone shows the camera indicator."
        override val peerShowsSelf = "The other side is showing video, your camera is off — tap the camera to show yourself"
        override val peerStoppedVideo = "The other side stopped showing video"
        override val peerPausedVideo = "The other side minimized the app — their video is paused"
        override val peerWeakVideo = "The other side has a weak connection — video is off, audio continues"
        override val ownWeakVideo = "Your video is off: weak connection"
        override val peerLeft = "The other side hung up"
        override val peerAway = "The other side is reconnecting…"
        override fun presetApplied(name: String) =
            "Preset \"$name\" applied — the two-second drop was not an accident"
        override val presetRefused =
            "Preset not applied: the server refused a re-entry. The call goes on with the previous preset"
        override val peerOffline = "The other phone is offline — the call will arrive when it comes back"
        override val stranger = "Stranger"
        override val panelSound = "Microphone"
        override val panelCamera = "Camera"
        override val sheetTitle = "Call settings"
        override val shareScreen = "Share device screen"
        override val shareScreenAbout = "The other person sees your screen instead of the camera"
        override val saveTraffic = "Save traffic"
        override val saveTrafficAbout = "The other person's video is not received and your camera turns off; turn it off and the camera comes back as it was"
        override val adaptTitle = "Picture adaptation mode"
        override fun adaptShift(x: String, y: String) = "shift $x $y"
        override val filtersTitle = "Filters"
        override val filtersOn = "On"
        override val filtersBeauty = "Beauty"
        override val filtersColor = "Colour"
        override val filtersFace = "Face"
        override val filtersWrinkles = "Wrinkles"
        override val filtersReset = "Reset"
        override val filtersRowAbout = "Smoothing, colour, face, wrinkles — the other person sees the same"
        override val filtersRearOnly = "Face and Wrinkles work with the front camera only"
        override val filtersSettingsAbout = "Set up without a call: your picture and the same sliders. Face and Wrinkles work with the front camera only; Beauty and Colour with both. The other person sees the same."
        override val filtersPreviewTrouble = "The camera did not open — you can set the filters but cannot see how they look"
        override val filtersNoGl = "Filters are unavailable: the graphics card gives no OpenGL. The call goes without them"
        override val lipColorTitle = "Lipstick colour"
        override val lipClassic = "Classic"
        override val lipPink = "Pink"
        override val lipCoral = "Coral"
        override val lipBerry = "Berry"
        override val lipCherry = "Cherry"
        override val blushSoft = "Soft"
        override val blushBright = "Bright"
        override val blushAnime = "Anime"
        override val blushStrokes = "Anime strokes"
        override val blushHeart = "Heart"
        override val blushPink = "Pink"
        override val blushCoral = "Coral"
        override val blushRed = "Red"
        override val blushPeach = "Peach"
        override val blushLilac = "Lilac"
        override val zoomOff = "off"
        override fun zoomNow(step: String, hand: String) = "$step, ${hand.lowercase()}"
        override fun zoomShiftNow(step: String, x: String, y: String) = "$step, shift $x / $y"
        override val zoomPairOnly = "One-to-one calls only"
        override val zoomFrontOnly = "Front camera only"
        override val zoomPcAbout = "From the start of a call your picture is zoomed and shifted with the buttons — what the small window shows is what the other person sees. Not past the frame edge, up to 2×. In a call it changes from Call settings and is remembered."
        override val filterSmooth = "Smoothing"
        override val filterWhiten = "Brightening"
        override val filterSharpen = "Sharpness"
        override val filterBrightness = "Brightness"
        override val filterContrast = "Contrast"
        override val filterSaturation = "Saturation"
        override val filterWarmth = "Warmth"
        override val filterLookStrength = "Preset strength"
        override val lookNone = "No preset"
        override val lookLight = "Light"
        override val lookCustom = "Custom"
        override val filterThin = "Slimmer face"
        override val filterEyes = "Bigger eyes"
        override val filterLipstick = "Lipstick"
        override val filterBlush = "Blush"
        override val filterForehead = "Forehead"
        override val filterBrows = "Between brows"
        override val filterUnderEyes = "Under eyes"
        override val filterEyeCorners = "Eye corners"
        override val filterNasolabial = "Smile lines"
        override val zoomTitle = "Picture zoom"
        override val zoomAbout = "From the start of a call your picture is zoomed and moved to your face: down and away from the hand holding the phone. The other person sees the same. Front camera and one-to-one calls only."
        override val handTitle = "Phone in hand"
        override val handRight = "Right"
        override val handLeft = "Left"
        override val handBoth = "Both"
        override fun adaptOver(x: String, y: String) = "beyond edge $x $y"
        override val adaptAbout = "Buttons over the picture: zoom your own picture up to 3× and move it in any direction. The other person sees the same as your preview. New look and one-to-one calls only; the next call starts with the full frame."
        override val noAnswer = "No answer"
        override val peerBusy = "The other side is on another call"
        override val ringing = "Ringing…"
        override val peerDeclined = "The other person declined the call"
        override val missedCall = "Missed call"
        override val remoteHidden = "Their video is hidden — it is not received and uses no traffic"
        override val remoteVideoNotArriving = "Their video is not arriving — they are showing it, but not a single frame reaches you"
        override fun remoteVideoNotDecoding(codec: String) = "Cannot show the video. Their video arrives as $codec, but this phone cannot show it."
        override fun ownCodecUnsupported(codec: String) = "They will not see you: the test preset requires $codec, which this phone cannot encode"
        override fun sentCodecDiffers(asked: String, sent: String) = "Video is sent as $sent, but $asked was requested: the phone did not provide the requested codec. The other person may not see you"
        override val hideRemote = "Hide video"
        override val showRemote = "Show video"
        override val expand = "Expand"
        override val collapse = "Collapse"
        override val openSettings = "Open settings"
        override val report = "Report"
        override val nextEvent = "Next"
        override val previousEvent = "Back"
        override fun ofTotal(one: Int, total: Int) = "$one of $total"
        override fun quality(level: String) = when (level) {
            "Excellent" -> "excellent connection"
            "Good" -> "good connection"
            "Poor" -> "poor connection"
            "Lost" -> "no connection"
            else -> "checking the connection"
        }
        override fun duration(seconds: Int): String {
            val s = seconds.coerceAtLeast(0)
            val m = s / 60
            val rest = s % 60
            return if (m < 60) {
                m.toString() + ":" + rest.toString().padStart(2, '0')
            } else {
                (m / 60).toString() + ":" + (m % 60).toString().padStart(2, '0') +
                    ":" + rest.toString().padStart(2, '0')
            }
        }
    }

    override val chat = object : ChatWords {
        override val videoCall = "Video call"
        override val yourNickname = "Your nickname"

        override val onlyNarrow = "The audience can only be narrowed, never widened"
        override val secretIsNarrow =
            "An encrypted message is read by members only — there is nothing to narrow"
        override val openAlreadyOut =
            "An open message is already out — it cannot be encrypted after the fact"
        override val strangerNarrowsAdmin = "Someone else's message is narrowed by a group admin"
        override val messageGone = "The message is no longer in the group"
        override val offlineRetryLater = "No connection to the server — try again later"
        override fun offlineRetryIn(seconds: Int) =
            "No connection to the server — try again in $seconds s"
        override val notMemberAnyMore = "You are no longer a member of this group"
        override fun tooLong(limit: Int) = "Too long: up to $limit characters"
        override val notAPhone = "That does not make a phone number"
        override val ownNumber = "That is your own number"
        override fun badPhone(reason: String) = "Wrong number: $reason"

        override val addToContacts = "Add to contacts"
        override val foundInTima = "Found in TIMa — you will be subscribed to their feed automatically"
        override fun alreadyInBook(name: String) = "Already in your contacts: $name"
        override val openPersonPage = "Open their page"
        override val notInTima = "Not in TIMa. The contact will be saved — you can call by phone"
        override val byNickname = "By nickname"
        override val nicknameHint = "part of a nickname, three characters or more"
        override val findByNickname = "Find"
        override val nobodyWithNickname = "Nobody has that nickname"
        override val searchFailed = "Could not ask the server"
        override val hitRemoved = "in your «Removed»"
        override val hitBlocked = "in your «Blocked»"
        override val blockedYou = "The user has blocked you"
        override val chatMenu = "Chat"
        override val groupSettings = "Group settings"
        override val chatSettings = "Chat settings"
        override val myColor = "My colour in the group"
        override val myColorAbout = "the stripe on my messages as others see it"
        override val myColorAuto = "automatic"
        override val myColorTaken = "taken"
        override val myColorReset = "Reset — automatic"
        override val notSent = "Not sent"
        override val waitingTitle = "Waiting to send"
        override val waitingNoReason = "Waiting in the queue — no attempts yet"
        override fun waitingAbout(attempts: Int, seconds: Int): String {
            val tries = if (attempts == 0) "no attempts yet" else "attempts: $attempts"
            val next = when {
                seconds <= 0 -> "next one on the nearest pass"
                seconds < 60 -> "next one in $seconds s"
                else -> "next one in ${seconds / 60} min"
            }
            return "$tries · $next"
        }
        override val notSentNoReason = "The reason was not saved — the message predates this build"
        override val sendAgain = "Send again"
        override val deleteMessage = "Delete"
        override val reportProblem = "Report a problem"
        override val menuReply = "Reply"
        override val menuChange = "Edit or delete"
        override val menuEdit = "Edit"
        override val menuDeleteForMe = "Delete for me"
        override val menuDeleteForAll = "Delete for everyone"
        override val menuShare = "Share"
        override val menuCopy = "Copy text"
        override val selectHint = "Select the part you need and copy it, or copy all with the button"
        override val menuPick = "To pointers"
        override val menuCarry = "Bring to my page"
        override val edited = "edited"
        override val editing = "Editing"
        override val replyingTo = "Reply"
        override val deleted = "Message deleted"
        override val copied = "Text copied"
        override val picked = "Added to pointers"
        override val pickedAlready = "Already in pointers"
        override val picksFull = "There are already 100 pointers here — remove some in the Pointers tab"
        override val editStructure = "An edit changes text only: lines, headings and lists stay"
        override val editInEditor = "This message is edited in the editor"
        override val editImpossible = "This message can't be edited"
        override val linkGo = "Open"
        override val feedToday = "Today"
        override val feedNew = "New messages"
        override val feedYesterday = "Yesterday"
        override fun feedDay(day: Int, month: Int, year: Int?) =
            "${EN_MONTHS[month - 1]} $day" + (year?.let { ", $it" } ?: "")
        override val linkWatch = "Watch"
        override val linkListen = "Listen"
        override fun linkPlayHint(listen: Boolean) = if (listen) "“Listen” — in the TIMA window, “Open” — in the browser" else "“Watch” — in the TIMA window, “Open” — in the browser"
        override val linkAskOpen = "Open the link? Check the site:"
        override val linkCopy = "Copy link"
        override val messageAsk = "Go to the message?"
        override val refOpen = "Open the message"
        override val refItem = "Message"
        override val gateBlocked = "Not available in the editor"
        override val fileOpen = "Open"
        override val fileOpenNone = "Nothing can open it — save the file"
        override fun savedFiles(count: Int) = if (count == 0) "Nothing saved" else "Files saved: $count"
        override val copyUnavailable = "[message unavailable]"
        override fun selected(count: Int) = "Selected: $count"
        override val selectPick = "To pointers"
        override val selectCopy = "Copy"
        override val selectForward = "Forward"
        override val selectDelete = "Delete"
        override fun deleteManyTitle(count: Int) = "Delete selected ($count)"
        override fun deleteManyAsk(count: Int) = "Delete for everyone: $count? This can't be undone"
        override fun pickedMany(count: Int) = "Added to pointers: $count"
        override fun forwarded(count: Int) = "Forwarded: $count"
        override val forwardNothing = "Nothing to forward: files go via “Save as”"
        override val editLimit = "The message has been edited three times already"
        override val deleteForAllAsk = "Delete for everyone? This cannot be undone"
        override val deleteOffline = "No connection — the message was not deleted"
        override fun deleteRefused(code: String) = when (code) {
            "not_allowed" -> "Only the author can delete for everyone"
            else -> "Not deleted: $code"
        }
        override val pictureMissing = "The picture did not load"
        override val cloudFileTitle = "File by link"
        override fun fileKindName(key: String) = when (key) {
            "program-android" -> "Android app"
            "program-windows" -> "Windows program"
            "program-mac" -> "macOS program"
            "program-linux" -> "Linux program"
            "program-script" -> "Script — a program"
            "document-macro" -> "Document with macros"
            "archive" -> "Archive"
            "pdf" -> "PDF document"
            "document" -> "Document"
            "table" -> "Spreadsheet"
            "slides" -> "Presentation"
            "image" -> "Picture"
            "audio" -> "Audio"
            "video" -> "Video"
            "page" -> "Web page"
            else -> "File"
        }
        override val cloudChecking = "Checking the file…"
        override val cloudNoAnswer = "The file server did not answer — the kind is known only by the name"
        override val cloudOpen = "Open in browser"
        override val cloudSaving = "Downloading…"
        override val cloudSaved = "Saved"
        override val cloudSaveFailed = "Not downloaded — open it in the browser"
        override val cloudSystemDownload = "Download started — progress in the notification shade, the file goes to Downloads"
        override fun cloudProgress(done: String, total: String?) = if (total != null) "Downloaded $done of $total" else "Downloaded $done"
        override val cloudCancel = "Cancel download"
        override val cloudCancelled = "Download cancelled"
        override fun cloudBigToSystem(mb: Int) = "The file is larger than $mb MB — Android's downloader saves it to Downloads, progress in the shade"
        override val linkIsFile = "The link leads to a file, not a page"
        override val linkChecking = "Checking what the link leads to…"
        override fun linkFileIs(kind: String) = "The link is a file: $kind"
        override val cardIsFile = "The link is a file, not a page — inserted as a button"
        override val fileProgram = "This is a program. Open it only if you trust the sender"
        override val fileRisky = "May be dangerous: a program can be inside"
        override fun fileDisguised(named: String, real: String) = "The file is named as «$named» but is really «$real». Do not open it"
        override val fileProgramOwn = "TIMA does not open programs: «Save as», then install from the Files app — Android will ask for permission"
        override fun cloudFileIs(kind: String) = "File kind: $kind"
        override fun cloudKind(kind: String) = when (kind) {
            "document" -> "Document"
            "audio" -> "Audio"
            "video" -> "Video"
            else -> "File"
        }
        override val place = "Place on the map"
        override val contact = "Contact"
        override val quotedElsewhere = "A message from another chat"
        override val continueReading = "Continue reading"
        override val underlayUnavailable = "Unavailable — join the group or ask an admin for access"
        override val emojiArea = "Emoji"
        override val attachArea = "Attach"
        override fun attachItem(tag: String) = when (tag) {
            "file" -> "File"
            "document" -> "Document"
            "picture" -> "Picture"
            "camera" -> "Camera"
            "audio" -> "Audio"
            "video" -> "Video"
            "contact" -> "Contacts"
            "place" -> "Map"
            "cloud.file" -> "File"
            "cloud.video" -> "Video"
            "cloud.audio" -> "Music"
            else -> "Link"
        }
        override val attachCloud = "From the cloud"
        override val cloudTitleHint = "Title — may be empty: the file name is used"
        override fun composedInEditor(rows: Int) = "Composed in the editor · $rows " + if (rows == 1) "row" else "rows"
        override val undo = "Undo"
        override fun mediaSummary(kind: String, count: Int, name: String) = when (kind) {
            "PHOTO" -> if (count > 1) "Photo · $count" else "Photo"
            "CONTACT" -> "Contact" + name.ifBlank { null }?.let { ": $it" }.orEmpty()
            "PLACE" -> "Location" + name.ifBlank { null }?.let { ": $it" }.orEmpty()
            "LINK" -> "Link" + name.ifBlank { null }?.let { ": $it" }.orEmpty()
            "VOICE" -> "Voice message" + name.ifBlank { null }?.let { " $it" }.orEmpty()
            else -> "File: " + name.ifBlank { "unnamed" }
        }
        override val fileDownload = "Download"
        override val sizeUnits = listOf("B", "KB", "MB")
        override val fileSaveAs = "Save as"
        override val photoForward = "Forward"
        override val photoForwardTitle = "Forward to chat"
        override val photoForwarded = "Photo forwarded"
        override val photoInfo = "Info"
        override val photoName = "Name"
        override val photoNoName = "not set"
        override val photoWaitsWifi = "Waiting for Wi-Fi: files do not download over mobile data — see «Storage and data»"
        override val voiceUnavailable = "Voice message is no longer available"
        override val voiceRecording = "recording · stop to listen before sending"
        override val voiceStopped = "listen, then send or delete"
        override val voiceDeleteAsk = "Delete the recording?"
        override val voiceDelete = "Delete"
        override val voiceKeep = "Keep"
        override val voiceLimitSoon = "30 seconds left: recordings are up to 10 minutes"
        override val voiceNoMic = "Microphone unavailable — allow it in the phone settings"
        override val voiceNotSent = "Voice message not sent — no connection"
        override val voiceArea = "Voice message"
        override val voiceFailed = "Cannot play: no speaker available"
        override val playerLoading = "Loading…"
        override val playerFailed = "Cannot play here — open in the browser"
        override val playerLive = "● Live"
        override val playerBrowser = "Open in browser"
        override val playerToWeb = "Browser player"
        override val playerToOwn = "Built-in player"
        override val playerRestart = "Restart video"
        override val playerFull = "Full screen"
        override val playerFullExit = "Exit full screen"
        override val playerAuto = "Auto"
        override val playerSettings = "Quality and speed"
        override val playerQuality = "Quality"
        override val playerSpeed = "Speed"
        override val playerMute = "Mute"
        override val playerUnmute = "Unmute"
        override val playerMarks = "Marks"
        override val mediaUnavailable = "unavailable"
        override val streamUnavailable = "stream unavailable"
        override val streamConnecting = "connecting…"
        override fun streamNow(title: String) = "Now: $title"
        override fun streamListening(time: String) = "listening $time"
        override val photoRotate = "Rotate"
        override val photoEdit = "Edit"
        override val photoCrop = "Crop"
        override val photoBrush = "Brush"
        override val photoArrow = "Arrow"
        override val photoUndo = "Undo"
        override val photoSave = "Save"
        override val photoCancel = "Cancel"
        override val photoThin = "Thin"
        override val photoThick = "Thick"
        override val photoEditOnClose = "The edited photo goes when you close the viewer: one edit for all changes"
        override val photoEditSent = "Edited photo sent — same place for the recipient, marked «edited»"
        override val photoEditRefused = "Edited photo not sent: no more edits are accepted (three edits or the key changed)"
        override val photoLoadFailed = "The photo did not load — nothing to edit"
        override val photoSend = "Send"
        override val photoText = "Text"
        override val photoTextInk = "Text"
        override val photoTextBack = "Fill"
        override val photoFaceNormal = "P"
        override val photoFaceBold = "B"
        override val photoFaceItalic = "I"
        override val photoTurnLocal = "Edited here — only for you. Edit in the editor and we send it to the other person (the «Edit» button)."
        override val photoTurnLocalOnly = "Edited here — only for you: «Save as» or «Forward»."
        override val photoEditNotMine = "Only your own photo can be edited and sent."
        override val photoEditNotSent = "The photo is not sent yet — edit it after it is sent."
        override val photoEditLimit = "This photo has already been edited three times — no more."
        override val photoEditKeyChanged = "The chat key changed with the new month — this photo can no longer be edited."
        override val photoEditGroup = "Photos in groups cannot be edited yet."
        override val photoEditAdvice = "Send the photo again or tap «Forward»."
        override val photoRedo = "Redo"
        override val photoApply = "Apply"
        override val photoCropAbout = "Drag a frame, then pull any corner. The tick crops"
        override val photoSize = "Size"
        override val photoPixels = "Pixels"
        override val photoFrom = "Sent by"
        override val photoShareNone = "Can't share from here — save the photo and send it as a file"
        override fun photoOf(index: Int, count: Int) = "$index of $count"
        override val fileGone = "The file is no longer on the server — ask to send it again"
        override val fileAsked = "The server no longer has the file — asked to send it again; it opens once re-uploaded"
        override val sending = "Sending…"
        override val sendFailed = "Not sent: no connection to the server"
        override val loadFailed = "Not downloaded: no connection to the server"
        override val notLoaded = "Not downloaded"
        override val again = "Retry"
        override val photoTooMany = "No more than 10 photos in one message"
        override fun fileRefused(reason: String) = when (reason) {
            "large" -> "The file is over 10 MB (50 MB to yourself)"
            "type" -> "Such files are not sent: executables, .html, .svg"
            "archive" -> "An archive or installer: the recipient will see a warning"
            else -> "The file was not sent"
        }
        override val linkAsk = "Link"
        override val linkPlace = "Link to a file in the cloud"
        override val placeYandex = "Yandex Maps"
        override val placeGoogle = "Google Maps"
        override val placeAsk = "Coordinates or a map link"
        override val placeNoAccess = "No access to location — enter the point by hand"
        override val ok = "Done"
        override val cancel = "Cancel"
        override fun failReason(code: String): String? = when (code) {
            "level_in_private" -> "a private group has no such circle — only “Encrypted” and “Everyone, always”"
            "secret_in_public" -> "a public group is not encrypted — pick an open circle"
            "banned" -> "you are banned in this group"
            "edit_limit" -> "the message already has three edits"
            "edit_closed" -> "the key has changed — it can no longer be edited"
            "edit_not_author" -> "only the author can edit"
            "edit_missing" -> "the edited message is gone"
            "edit_of_edit" -> "an edit is not edited — edit the original"
            "payload_too_large" -> "the message is too large"
            "bad_level" -> "circle out of range"
            "unknown_gk_version" -> "the server does not know our group key version"
            "no_gk_version" -> "an encrypted message has no key version"
            "not_member" -> "you are not a member of this group"
            else -> null
        }
        override val moveToSection = "Move to section"
        override val moveToSectionAbout = "where this group lives"
        override fun inSection(name: String) = "now — “$name”"
        override fun notInTimaChecked(phone: String) =
            "TIMa has no $phone. The contact will be saved — you can call by phone. " +
                "If the person is on TIMa, check the number"

        override val access = "Audience"
        override val members = "Members"
        override val someone = "Member"
        override val noGroups = "No groups yet"
        override val noGroupsAbout =
            "Groups you own, run or belong to will appear here. " +
                "To create a group, open the catalog in the Social window."

        override fun thread(count: Int): String {
            val word = if (count == 1) "reply" else "replies"
            return "thread · $count $word"
        }

        override val messageUnavailable = "message unavailable"

        override val messageUnavailableAsk = "Message unavailable, request"
        override val noCopyTitle = "No key backup"
        override val noCopyText = "Enter your phrase so the history is not lost if you lose the phone"
        override val noCopyEnter = "Enter the phrase"
        override val notDecrypted = "Not decrypted"
        override val notDecryptedLost = "Not decrypted: no key left"
        override val keyWaitTitle = "Waiting for the key from your devices and the other person"
        override val keyWaitTitleGroup = "Waiting for the key from your devices and the members"
        override val openByPhrase = "Open with the phrase"
        override val openAction = "Open"
        override val fromPhone = "Send from the phone"
        override val fromPhoneHint = "Open the app on your phone — it will send the keys"
        override fun phraseOpened(count: Int) = "Opened with the phrase: $count"
        override val phraseWrong = "The phrase did not match"
        override val copyMissing = "There is no key backup — nothing to open with the phrase"
        override val unverifiedMark = "Unverified: the author's signature was not checked"
        override val unverifiedWhy = "Nobody has the signing key of the author's device. The author and time come from the server and cannot be checked by signature. The mark disappears once the key is found."
        override val messageKeyLost = "Message unavailable: no key left"
        override val decrypting = "decrypting…"
        override val addToSelf = "Bring to my page"
        override val narrowTo = "narrow to"
        override val narrow = "Narrow"
        override val messageHint = "Message"
        override val nameless = "No name"

        override fun tooLarge(bytes: Int, limit: Int) =
            "Too large: $bytes bytes against a limit of $limit"
        override fun keysAsked(devices: Int) =
            "The key was requested from $devices devices — the history appears when someone answers"
        override val keysNoHelpers =
            "Nobody among the members has these keys — the history from before you joined is lost"
        override val keysNothingMissing =
            "You already have every key: the message is unreadable for another reason"
        override fun keysLost(messages: Int) =
            "Messages that cannot be restored: $messages — no device has their key anymore"
        override val keysNeedPhrase =
            "The recovery phrase is needed: it is what guards the account against a stolen " +
                "number. If you do not know it here — write to the group from another of " +
                "your devices: the key will change and new messages will open. The older " +
                "ones need the phrase"
        override fun narrowWarning(circle: String) =
            "Narrow to «$circle»? Those who already brought the message to their page keep it"
        override fun narrowed(circle: String) = "Audience narrowed: now «$circle»"
        override val noGroupKey = "This device has no key for the group — that is why it is empty"
        override val noGroupKeyAbout =
            "There are messages, but nothing to open them with. Ask the members for the key, " +
                "or write to the group from another of your devices: the key will change and " +
                "the group will open from there on."
        override val askKey = "Request the key"
        override val asking = "Asking…"
        override val phraseWords = "Twelve words separated by spaces"
        override val storyUnavailable = "Part of the history is unavailable: it is from before you joined"

        override val write = "Write"
        override val noChatsYet = "No chats yet"
        override val writeFirst = "Write to your first correspondent"
        override val messageUnreadable = "message unreadable"
        override val typing = "typing…"
        override val notifyOff = "Turn off notifications"
        override val notifyOffAbout = "No sound and no line in the shade — on all your devices"
        override val online = "online"
        override fun lastSeen(day: String, time: String) = "last seen $day at $time"
        override val newMessage = "new message"
        override val newChat = "New chat"
        override val whomToWrite = "Who to write to"
        override val whomToCall = "Who to call"
        override val callAudio = "Audio"
        override val callVideo = "Video"
        override val callGroup = "Group"
        override val toContacts = "To contacts"
        override val phoneInTima = "A phone number in TIMA"
        override val noSuchNumber = "That number is not in TIMA — invite the person"
        override val searching = "Searching…"
        override val find = "Find"

        override val newContact = "New contact"
        override val phoneNumber = "Phone number"
        override val nameYouCall = "Name — what you will call them"
        override val optional = "optional"
        override val section = "Section"
        override val commonSection = "General"
        override val newSection = "New section"
        override val title = "Title"
        override val sectionExample = "Neighbours"
        override val moveLater = "Move people into it later — from the contact's row."
        override val createSection = "Create the section"

        override fun notInTima(phone: String) = "$phone · not in TIMa"
        override val sendSms = "Send an SMS"
        override val sendSmsAbout = "the messaging app opens with the text ready"
        override val call = "Call"
        override val callAbout = "an ordinary phone call"
        override val share = "Share"
        override val shareAbout = "a link into any app on the phone"

        override val profile = "Profile"
        override val nameNotSetYet = "Until you set a name, people see your number."
        override val nameHowShown = "Name — how you are shown to others"
        override val nameExample = "Peter Smith"
        override val nicknameFound = "Nickname — people find you by it"
        override val saved = "Saved"
        override val save = "Save"
        override fun saveNeedsNick(rules: String) = "Cannot save — fill in the nickname: $rules"
        override val saveNickTaken = "Cannot save — the nickname is taken, think of another"
        override val nicknameNeverFreed =
            "A taken nickname is never released: changing it does not give the old one away."
        override val nicknameOnce =
            "The nickname is set once. It can only be changed together with a new secret phrase."
        override val nicknameLocked =
            "The nickname is set and tied to this phrase. Start over with another one — and you may change it or keep it."
        override val phone = "Phone"
        override val avatarChange = "Change photo"
        override val avatarRemove = "Remove photo"
        override val avatarCrop = "Crop"
        override val avatarCropHint = "Drag and stretch: what you see in the square is what stays"
        override val avatarRotate = "Rotate"
        override val pickSection = "Pick a section"
        override fun createSectionNamed(name: String) = "Create section “$name”"
        override fun noSuchSection(name: String) =
            "There is no “$name” section. Create it or pick one from the list — otherwise " +
                "the contact lands where nobody can see it"
        override val avatarNotImage = "This is not a picture, or the file is damaged"
    }

    override val pin: PinWords = EnglishPinWords
    override val wall: WallWords = EnglishWallWords
    override val editor: EditorWords = EnglishEditorWords
    override val showcase: ShowcaseWords = EnglishShowcaseWords
    override val groupLook: GroupLookWords = EnglishGroupLookWords
    override val socium: SociumWords = EnglishSociumWords
    override val suggest: SuggestWords = EnglishSuggestWords
    override val accountList: AccountListWords = EnglishAccountListWords

    override val auth = object : AuthWords {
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
            if (ServerRefusals.isCode(reason)) "The request was not sent. " + trouble.reason(reason) else "The request was not sent: $reason"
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
            if (ServerRefusals.isCode(reason)) trouble.reason(reason) else "Did not work: $reason"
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

    override val wizard = object : WizardWords {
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

    override val tabs = object : TabWords {
        override val chats = "Chats"
        override val contacts = "Contacts"
        override val calls = "Calls"
        override val view = "View"
        override val all = "All"
        override val fromBook = "In contacts"
        override val unknown = "Strangers"
        override val missed = "Missed"
        override val common = "World"
        override val friends = "Friends"
        override val catalogue = "Catalogue"
        override val feed = "Feed"
        override val slides = "Slides"
        override val answers = "Answers"
        override val reactions = "Reactions"
        override val collections = "Collections"
        override val pointers = "Pointers"
        override val comments = "Comments"
        override val marks = "Marks"
        override val subscribed = "Subscribed"
        override val groups = "Groups"
        override val media = "Media"
        override val messages = "Messages"
        override val open = "Open"
        override val personal = "Private"

        override val wall = "Wall"
        override val subscriptions = "Subscriptions"
        override val channels = "Channels"
        override val communities = "Communities"
        override val people = "People"
    }

    override val communities = object : CommunityWords {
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
}

private val EN_MONTHS = listOf(
    "January", "February", "March", "April", "May", "June",
    "July", "August", "September", "October", "November", "December",
)
