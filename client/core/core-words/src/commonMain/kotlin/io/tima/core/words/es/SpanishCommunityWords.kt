package io.tima.core.words

/** Испанские надписи группы [CommunityWords] — `SpanishWords.communities`. */
internal object SpanishCommunityWords : CommunityWords {
    override val community = "Comunidad"
    override val communities = "Comunidades"
    override val subscribe = "Suscribirse"
    override val unsubscribe = "Cancelar la suscripción"
    override val bring = "Vincular"
    override val takeOut = "Desvincular"
    override val bringOwn = "Vincular lo suyo"
    override val bringingKeepsEverything =
        "Los chats, los miembros y las claves no cambian — solo cambia un vínculo"
    override val noDescription = "Todavía no hay descripción"
    override val emptyInside = "La comunidad está vacía por ahora"
    override val opening = "Abriendo la comunidad…"
    override val channel = "canal"
    override val group = "grupo"
    override val personalGroup = "grupo privado"
    override val yourCommunity = "su comunidad"
    override val youSubscribed = "está suscrito"
    override val youOwner = "usted es el dueño"
    override val youAdmin = "usted es admin"
    override val youNotSubscribed = "no está suscrito"
    override fun inside(howMany: Int, role: String) = "$howMany dentro · $role"
}
