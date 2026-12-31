package io.tima.core.words

/** Переключатель окон: аккаунты, настройки и неотправленное. */
interface SwitchingWords {
    val accounts: String
    val notSent: String
    val virtualAccount: String
    /** «Добавить» в сетке аккаунтов панели переходов — заводит виртуальный аккаунт (2026-10-07). */
    val addAccount: String
    val settingsHelpBugs: String
    val notSentSection: String
    fun waiting(howMany: Int): String
    val waitingAbout: String
    val waitForSending: String
    val leaveNow: String
}
