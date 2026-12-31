package io.tima.core.words

/** Испанские надписи группы [WizardWords] — `SpanishWords.wizard`. */
internal object SpanishWizardWords : WizardWords {
    override val create = "Crear"
    override val creating = "Creando…"
    override val goToCreated = "Abrir el grupo"
    override val shelf = "Sección"
    override val shelfAbout = "dónde ponerlo: se puede mover después con «•••»"
    override val shelfCommon = "General"
    override val newShelfHint = "nueva sección"
    override val createShelf = "Crear"
    override val next = "Siguiente"
    override val gotIt = "Entendido"

    override val whatCreate = "¿Qué creamos?"
    override val whichGroup = "¿Qué clase de grupo?"
    override val howJoin = "¿Cómo se entra?"
    override val howFound = "¿Cómo se encuentra el canal?"
    override val discussable = "¿Se pueden debatir las entradas?"
    override val naming = "Título y descripción"
    override val bringing = "¿Qué vinculamos?"

    override val sectionGroup = "Grupo"
    override val sectionGroupAbout = "Conversación de varias personas. Privado o público"
    override val sectionChannel = "Canal"
    override val sectionChannelAbout = "Publicaciones para suscriptores"
    override val sectionCommunity = "Comunidad"
    override val sectionCommunityAbout =
        "Un contenedor: grupos y canales. Vincula lo que existe, no crea nada nuevo"
    override val sectionVoice = "Sala de voz"
    override val sectionVoiceAbout = "Una sala de voz. Pendiente de implementación"
    override val waitsImplementation = "pendiente de implementación"

    override val personal = "Privado"
    override val personalAbout =
        "Los mensajes van cifrados. No se encuentra buscando — se entra por conocidos"
    override val personalExplain =
        "Grupo privado: cifrado de extremo a extremo, el servidor no ve los mensajes. " +
            "No se encuentra buscando — se sabe de él por quienes están dentro."
    override val public = "Público"
    override val publicAbout = "Se encuentra buscando. Acceso abierto o cerrado para los miembros"
    override val publicExplain =
        "Grupo público: conversación abierta, se encuentra buscando y en el catálogo. " +
            "Los mensajes no van cifrados."
    override val kindIsFinal = "La clase no cambia después de crearlo: de ella depende el cifrado"

    override val openJoining = "Abierto"
    override val openJoiningAbout = "Lo encontró y entró"
    override val closedJoining = "Cerrado"
    override val closedJoiningAbout = "Solicitó entrar, un admin lo permitió"
    override val noneForPersonal = "no en los privados"
    override val openExplain = "Abierto: la persona encuentra el grupo y entra sola."
    override val closedExplain = "Cerrado: la persona solicita entrar y un admin lo permite."
    override val personalAlwaysClosed =
        "Un grupo privado siempre es cerrado: no se encuentra buscando, así que no hay " +
            "dónde entrar por cuenta propia"

    override val inCatalogue = "Abierto"
    override val inCatalogueAbout = "Visible en el catálogo, cualquiera puede suscribirse"
    override val inCatalogueExplain =
        "Canal abierto. Visible en el catálogo, cualquiera puede suscribirse"
    override val byLink = "Por enlace"
    override val byLinkAbout = "No se muestra en el catálogo — se encuentra por enlace"
    override val byLinkExplain = "Por enlace. El canal no está en el catálogo, se encuentra por enlace"
    override val commentsAllowed = "Sí"
    override val commentsAllowedAbout =
        "Bajo la entrada se abre una conversación. Comenta quien ve la entrada"
    override val commentsAllowedExplain =
        "Comenta quien ve la entrada: no hay un permiso aparte para ello"
    override val commentsForbidden = "No"
    override val commentsForbiddenAbout = "Un canal sin debates. Esto se puede cambiar después"
    override val commentsForbiddenExplain =
        "Desactivado significa «no admitimos nuevos»: lo escrito antes se queda"

    override val groupName = "Título del grupo"
    override val descriptionAbout = "La descripción la ven todos los que pueden abrir la ficha"
    override val whomInvite = "A quién invitar"
    override val add = "Añadir"
    override val remove = "quitar"
    override val numberAlreadyListed = "Ese número ya está en la lista"
    override val groupCreatedNotInvited =
        "El grupo está creado. Estos números no están en TIMA — invite a esas personas:"
    override val communityCreatedNotLinked =
        "La comunidad está creada. Estos no se pudieron vincular — ya están en otra:"
    override val nothingFreeToBring =
        "No tiene grupos ni canales libres para vincular. La comunidad se puede crear vacía"
}
