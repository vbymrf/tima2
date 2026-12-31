package io.tima.core.words

/**
 * Пин-код и новый вид «Секретная фраза и устройства» (ПЛАН-(ПН)-ПИН-КОДА, пробы
 * `doc/Layout-UI-light/пробы/пробы-пин-код.html`, приняты заказчиком 2026-10-07).
 */
interface PinWords {
    // Группы экрана (§4 плана): «Вход» сверху, красный «Аккаунт» последним.
    val groupEntry: String
    val groupThisDevice: String
    val groupDevices: String
    val groupHistory: String
    val groupAccount: String

    val title: String
    val about: String
    val on: String
    val off: String
    val offChoice: String
    val offChoiceAbout: String
    val enable: String
    val enableAbout: String
    val change: String
    val changeAbout: String
    val remove: String
    val removeAbout: String
    val forgot: String
    val forgotAbout: String

    val create: String
    val createNote: String
    val repeat: String
    val mismatch: String
    val enter: String
    val enterCurrent: String
    fun ofAccount(name: String): String
    val temporary: String
    fun wrong(leftBeforePause: Int): String
    fun paused(seconds: Long): String
    val phraseOnlyTitle: String
    val phraseOnlyAbout: String
    val phraseEnter: String

    val forgotTitle: String
    val forgotOwn: String
    val forgotTemporary: String
    val noSms: String
    val checkPhrase: String
    val phraseOk: String
    val phraseOkAbout: String
    val setNew: String
    val offline: String
    val offlineAbout: String
    val wrongPhrase: String
    val turnedOn: String
    val turnedOff: String
    val changed: String
    val erase: String
    val otherAccount: String
    val cancel: String

    // Подтверждения: в «Аккаунте» — красные, у выхода — спокойное.
    val signOutAsk: String
    val reregAsk: String
    val reregAskText: String
    val banAsk: String
    val banAskText: String
    val phoneAsk: String
    val phoneAskText: String
    val next: String

    // Состояние копии переписки — пузырём под строкой.
    val copyOn: String
    val copyOff: String

    // Короткие описания строк (пробы «а»).
    val signOutShort: String
    val copyTitle: String
    val copyShort: String
    val phoneShort: String
    val reregShort: String
    val banShort: String

    // Подокно «?».
    val helpDoes: String
    val helpResult: String
    val helpOk: String
    fun help(topic: HelpTopic): HelpText
}

/** О чём подокно «?» на экране «Секретная фраза и устройства». */
enum class HelpTopic { SignOut, Pin, ThisDevice, ConfirmWithPhrase, CertifyCode, Devices, Disconnect, Scan, Copy, RotateCopy, KeyRequest, PhoneChange, Rereg, Ban, Disputes }

data class HelpText(val title: String, val does: String, val result: String)

/** «0:30», «2:00» — сколько ждать до следующей попытки. */
internal fun clock(seconds: Long): String {
    val s = seconds.coerceAtLeast(0)
    return "${s / 60}:${(s % 60).toString().padStart(2, '0')}"
}
