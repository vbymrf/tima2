package io.tima.core.words

/** Английские надписи группы [TroubleWords] — `EnglishWords.trouble`. */
internal object EnglishTroubleWords : TroubleWords {
    override val offline = "No connection to the server"
    override fun refused(reason: String) = if (ServerRefusals.isCode(reason)) reason(reason) else "The server refused: $reason"
    override fun reason(code: String) = ServerRefusals.en[code]
        ?: "The server refused — try again later. If it happens again, send a problem report (code $code)."
    override val didNotReach = "It did not reach the server. Try again"
    override fun retryIn(seconds: Int) =
        "No connection to the server — retrying in $seconds s"
    override val noConnection = "No connection"
}
