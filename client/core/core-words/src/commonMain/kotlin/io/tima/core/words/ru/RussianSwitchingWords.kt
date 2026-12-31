package io.tima.core.words

/** Русские надписи группы [SwitchingWords] — `RussianWords.switching`. */
internal object RussianSwitchingWords : SwitchingWords {
    override val accounts = "Аккаунты"
    override val notSent = "не отправлено"
    override val virtualAccount = "Виртуальный аккаунт"
    override val addAccount = "Добавить"
    override val settingsHelpBugs = "Настройки, помощь, баги"
    override val notSentSection = "Не отправлено"
    override fun waiting(howMany: Int) = if (howMany == 1) {
        "Одно сообщение ещё не ушло."
    } else {
        "$howMany сообщений ещё не ушли."
    }
    override val waitingAbout =
        "Пока вы в этом аккаунте, они дойдут. Уйдёте — будут ждать вашего " +
            "возвращения: отправить их от имени другого аккаунта нельзя."
    override val waitForSending = "Подождать отправки"
    override val leaveNow = "Уйти сейчас"
}
