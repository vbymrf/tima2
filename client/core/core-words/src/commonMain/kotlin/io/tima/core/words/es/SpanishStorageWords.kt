package io.tima.core.words

/** Испанские надписи группы [StorageWords] — `SpanishWords.storage`. */
internal object SpanishStorageWords : StorageWords {
    override val weeks = "Semanas"
    override val months = "Meses"

    override fun keepFor(count: Int, weeks: Boolean): String {
        val unit = if (weeks) "semana" else "mes"
        val plural = if (weeks) "semanas" else "meses"
        return if (count == 1) "$count $unit" else "$count $plural"
    }

    override val mediaAndFiles = "Multimedia y otros archivos"
    override val mediaAndFilesAbout = "Las fotos y archivos de chats personales se guardan cifrados en el dispositivo. Pasado el plazo del cartero, lo borrado solo vuelve si otro dispositivo aún lo tiene."
    override val mediaPhotos = "Fotos"
    override val mediaFiles = "Archivos"
    override val mediaVoices = "Mensajes de voz"
    override val mediaInline = "Imágenes en mensajes"
    override val mediaInlineAbout = "Caché del cargador: se vuelven a descargar mientras vive el mensaje"
    override val linkCards = "Tarjetas de enlaces"
    override val linkCardsAbout = "Su teléfono toma el título y la imagen de la tarjeta del propio sitio: el sitio ve su dirección. Desactivado: el enlace va como botón"
    override val linkCardsOn = "Activadas"
    override val linkCardsOff = "Desactivadas"
    override val mobileFiles = "Descargar archivos con datos móviles"
    override val mobileFilesAbout = "Las fotos y archivos de chats personales se descargan solos en cuanto llegan, sin abrir el chat. " +
        "Desactivado: con datos móviles esperan al Wi-Fi; si antes vence el plazo del cartero, se pierden"
    override val always = "Siempre"
    override val clearNow = "Vaciar ahora"
    override val messages = "Mensajes"
    override val messagesAbout =
        "No ponemos plazo a los chats mientras no esté decidido qué significa «borrar». " +
            "Borrar un mensaje del dispositivo no es lo mismo que liberar espacio: solo " +
            "se puede recuperar del otro lado, y solo si allí todavía existe."
    override val diary = "Registro"
    override val diaryAbout =
        "Lo que la aplicación anota sobre su propio funcionamiento — lo que va en un " +
            "informe de problema. No contiene mensajes."
    override val occupies = "Ocupa"
    override val keep = "Guardar"
    override val butNoMore = "Pero no más de"
    override fun olderThan(term: String) =
        "Las entradas de más de $term se borran solas, día a día."
    override val whicheverFirst = "Lo que ocurra antes. Lo que sobra se quita de los días más viejos."
    override val clearDiaryNow = "Vaciar el registro ahora"
    override val clearDiaryAbout =
        "El registro sirve cuando algo se rompe: vaciado, hay que acumularlo de nuevo, " +
            "y hasta entonces un informe de problema irá vacío."
    override fun megabytes(value: Int) = "$value MB"
    override fun kilobytesOccupied(value: String) = "$value KB"
    override fun megabytesOccupied(value: String) = "$value MB"
}
