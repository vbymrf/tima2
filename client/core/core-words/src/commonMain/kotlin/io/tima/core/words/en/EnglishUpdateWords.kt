package io.tima.core.words

/** Английские надписи группы [UpdateWords] — `EnglishWords.update`. */
internal object EnglishUpdateWords : UpdateWords {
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
