package io.tima.core.words

/** Испанские надписи группы [CommentWords] — `SpanishWords.comments`. */
internal object SpanishCommentWords : CommentWords {
    override fun count(n: Int) = if (n == 1) "1 comentario" else "$n comentarios"
    override fun replies(n: Int) = if (n == 1) "↳ 1 respuesta" else "↳ $n respuestas"
    override fun branch(n: Int) = if (n == 1) "Hilo · 1 mensaje" else "Hilo · $n mensajes"
    override val branchNews = "Nuevo en el hilo"
    override val hideReplies = "ocultar respuestas"
    override val showMore = "Mostrar más"
    override fun answerTo(name: String) = "Respuesta a $name"
    override val copyText = "Copiar texto"
    override val delete = "Eliminar"
    override val rate = "Valorar"
    override val rateChange = "Cambiar"
    override val onlyMembers = "Solo los miembros pueden escribir aquí"
    override val replyToYou = "Una respuesta a tu comentario"
    override val newComments = "Comentarios nuevos"
    override val comments = "Comentarios"
    override val thread = "Hilo"
    override val hint = "Escribir un comentario…"
    override val reply = "Responder"
    override val closed = "El debate está cerrado"
    override val closedButOldStay = "El debate está cerrado. Lo escrito antes permanece"
    override val nobodyWroteYet = "Aquí todavía no ha escrito nadie"
    override val postGone = "La entrada ya no existe"
    override val postGoneAbout = "La conversación se fue con ella"
    override val loading = "Cargando la conversación…"
}
