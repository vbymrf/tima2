package io.tima.core.words

/** Русские надписи группы [TroubleWords] — `RussianWords.trouble`. */
internal object RussianTroubleWords : TroubleWords {
    override val offline = "Нет связи с сервером"
    override fun refused(reason: String) = if (ServerRefusals.isCode(reason)) reason(reason) else "Сервер отказал: $reason"
    override fun reason(code: String) = ServerRefusals.ru[code]
        ?: "Сервер отказал — попробуйте позже. Повторится — отправьте отчёт о проблеме (код $code)."
    override val didNotReach = "Не дошло до сервера. Попробуйте ещё раз"
    override fun retryIn(seconds: Int) = "Нет связи с сервером — повторим через $seconds с"
    override val noConnection = "Нет связи"
}
