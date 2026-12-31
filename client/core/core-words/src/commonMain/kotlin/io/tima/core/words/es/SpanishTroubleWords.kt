package io.tima.core.words

/** Испанские надписи группы [TroubleWords] — `SpanishWords.trouble`. */
internal object SpanishTroubleWords : TroubleWords {
    override val offline = "Sin conexión con el servidor"
    override fun refused(reason: String) = if (ServerRefusals.isCode(reason)) reason(reason) else "El servidor lo rechazó: $reason"
    override fun reason(code: String) = ServerRefusals.es[code]
        ?: "El servidor lo rechazó — inténtelo más tarde. Si se repite, envíe un informe del problema (código $code)."
    override val didNotReach = "No llegó al servidor. Inténtelo otra vez"
    override fun retryIn(seconds: Int) =
        "Sin conexión con el servidor — reintentamos en $seconds s"
    override val noConnection = "Sin conexión"
}
