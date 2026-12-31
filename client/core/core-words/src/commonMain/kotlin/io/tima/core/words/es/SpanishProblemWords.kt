package io.tima.core.words

/** Испанские надписи группы [ProblemWords] — `SpanishWords.problem`. */
internal object SpanishProblemWords : ProblemWords {
    override val whatHappened = "Qué ha pasado"
    override val describeHint = "Descríbalo: qué hacía y qué salió mal"
    override val onlyYouKnow =
        "El registro muestra lo que ocurrió, pero no lo que usted esperaba — " +
            "eso solo puede contarlo usted."
    override val whenBegan = "Cuándo empezó"
    override val today = "Hoy"
    override val thisWeek = "Esta semana"
    override val earlier = "Antes"
    override val whatAbout = "De qué se trata"
    override val kindMessages = "Los mensajes no llegan / no salen"
    override val kindCalls = "Problemas con una llamada"
    override val kindLooks = "Cómo se ve la aplicación"
    override val kindOther = "Otra cosa"
    override val whatGoes = "Qué se adjuntará"
    override val whatGoesAbout =
        "Sus chats y archivos NO se envían. En el registro entran acciones y errores — " +
            "qué pulsó y qué respondió el servidor —, no el contenido de los mensajes."
    override val crashesSentThemselves =
        "Los informes de cierre inesperado los envía la propia aplicación, con el mismo contenido."
    override val watch = "Ver"
    override val stateNow = "Estado actual"
    override val whatHappenedLog = "Qué estaba ocurriendo"
    override val emptyDiary = "El registro está vacío"
    override val reportSent = "Informe enviado"
    override val sending = "Enviando…"
    override val send = "Enviar"
    override val writeAgainHow =
        "Para escribir de nuevo, salga y vuelva a abrir «Informar de un problema»."
    override val reportNumber = "Informe recibido, número:"
    override val nameItToSupport = "Indique este número si habla con el soporte técnico."
    override val willSendWhenOnline = "Lo enviaremos cuando haya conexión"
    override val willSendWhenOnlineAbout =
        "Ahora no hay red. El informe está guardado en el dispositivo y saldrá solo. " +
            "Puede cerrar la aplicación."
    override val couldNotSend = "No se pudo enviar — inténtelo otra vez"
    override val writeWhatHappened = "Cuente qué ha pasado — sin eso el informe no sale."
    override val photos = "Fotos"
    override val photosAbout = "Una captura o una foto de lo que se ve: rayas, ondas, algo mal dibujado. Hasta tres."
    override val addPhoto = "Adjuntar foto"
    override val removePhoto = "Quitar"
    override val photoNotImage = "No es una imagen y no se puede adjuntar"
    override val callFrame = "Un fotograma de la otra persona de la llamada: se envía con el informe"
    override fun photosGo(count: Int) = "Fotos que se enviarán: $count."
}
