package io.tima.core.words

/**
 * Обновление: событие о версии, вкладка настроек и заслон «нужно обновиться».
 *
 * Здесь три текста красным (`Alarm`) — решение заказчика 2026-09-06. Красным то, что
 * человек обязан сделать сам; серым то, что просто происходит. При переводе это различие
 * важнее слов: серая просьба подтвердить установку не выполняется.
 */
interface UpdateWords {
    // Событие о версии.
    val installed: String
    fun runningVersion(version: String): String
    fun whatChanged(notes: String): String
    val broken: String
    fun brokenText(wanted: String, current: String): String
    val version: String
    val chatsUntouched: String
    val importantOut: String
    fun availableVersion(version: String): String
    val oldMayMisbehave: String

    // Вкладка настроек.
    fun installedVersion(version: String): String
    val streamNotDeclared: String
    val askingServer: String
    val notConfigured: String
    fun download(megabytes: String): String
    val install: String
    val notSelfUpdating: String
    fun alienStream(version: String): String
    val latestInstalled: String
    val checkAgain: String

    // Заслон.
    val mustUpdate: String
    val mustUpdateAbout: String
    val notSelfUpdatingLong: String

    // Скачивание, вопрос, исход.
    fun downloading(percent: Int): String
    val dontCloseApp: String
    fun installVersion(version: String): String
    val installNow: String
    /** Кнопка в окне предупреждений: она и качает, и ставит (заказчик 2026-10-29, 1#). */
    val downloadAndInstall: String
    /** Окно системы об установке закрыли — нажатием мимо или «Отмена» (2а#). */
    val installCancelled: String
    val installCancelledAbout: String
    val appWillClose: String
    val confirmSystemAsk: String
    val comeBackAfter: String
    val dataStays: String
    val notNow: String
    val installerStarted: String
    /** Пока окно системы не пришло: на слабом телефоне оно идёт долго (заказчик 2026-10-29, 3#). */
    val waitSystemWindow: String
    val confirmInSystem: String
    val pressAgain: String
    val notDownloaded: String
    val notDownloadedAbout: String
    val badPackage: String
    val badPackageAbout: String
    val noHash: String
    val noHashAbout: String
    val installNotStarted: String
    val tryAgain: String
    val installerDidNotStart: String
    val cannotAskServer: String
}
