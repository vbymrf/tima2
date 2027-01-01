package io.tima.core.words

/** Испанские надписи группы [CommunityWords] — `SpanishWords.communities`. */
internal object SpanishCommunityWords : CommunityWords {
    override val community = "Comunidad"
    override val communities = "Comunidades"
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
    override fun inside(howMany: Int, people: Int) = "$howMany dentro · suscriptores: $people"
    override val personalNameShown =
        "Todos los que abran la comunidad verán el nombre y el avatar del grupo privado. Se entra por solicitud"
    override val joinAnyInside = "Únase a cualquier grupo o canal y la comunidad aparecerá en el Catálogo"
    override val wholeAtOnce = "Invitar, excluir y vetar aquí afecta a todos los grupos y canales de la comunidad"
    override val inviteEnters = "Entrará a la vez en todos sus grupos y canales"
    override val alreadyEverywhere = "Esta persona ya está en todos los grupos y canales de la comunidad"
}
