package io.tima.core.words

object SpanishSuggestWords : SuggestWords {
    override val whatToChange = "Qué cambiar"
    override val hint = "Qué hacer de otra manera o qué añadir"
    override val photosAbout = "Una captura de pantalla o un boceto de cómo debería ser. Hasta tres."
    override val whatGoes = "Qué se enviará"
    override val whatGoesAbout =
        "El texto, las fotos, la versión de la aplicación, el modelo, el sistema y el apodo. El registro y los chats no se envían."
    override val writeSomething = "Escriba qué cambiar: sin eso no se puede enviar."
    override val sent = "Propuesta enviada"
    override val number = "Propuesta recibida, número:"
    override val writeAgainHow = "Para escribir otra vez, salga y vuelva a abrir «Proponer cambios»."
    override val queuedAbout =
        "Ahora no hay red; la propuesta está guardada en el dispositivo y se enviará sola. Puede cerrar la aplicación."
    override fun refused(status: Int) = "El servidor no aceptó la propuesta ($status)"
}
