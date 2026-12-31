package io.tima.core.words

/** Испанские надписи группы [SwitchingWords] — `SpanishWords.switching`. */
internal object SpanishSwitchingWords : SwitchingWords {
    override val accounts = "Cuentas"
    override val notSent = "sin enviar"
    override val virtualAccount = "Cuenta virtual"
    override val addAccount = "Añadir"
    override val settingsHelpBugs = "Ajustes, ayuda, fallos"
    override val notSentSection = "Sin enviar"

    override fun waiting(howMany: Int) = if (howMany == 1) {
        "Un mensaje aún no ha salido."
    } else {
        "$howMany mensajes aún no han salido."
    }

    override val waitingAbout =
        "Mientras siga en esta cuenta, llegarán. Si se va, esperarán a que vuelva: " +
            "no se pueden enviar desde otra cuenta."
    override val waitForSending = "Esperar al envío"
    override val leaveNow = "Salir ahora"
}
