package io.tima.core.words

/** Испанские надписи группы [SocialWords] — `SpanishWords.social`. */
internal object SpanishSocialWords : SocialWords {
    override val identityClaims = "Confirme la identidad"
    override fun identityClaimLine(newName: String, oldName: String) = "$newName empezó de nuevo en lugar de $oldName: mismo número, clave nueva. Confirme si está seguro de que es él: la clave del grupo cambiará"
    override val identityClaimConfirm = "Confirmar"
    override val noGroupsYet = "Todavía no hay grupos"
    override val lookingForGroups = "Buscando sus grupos…"
    override val createFirst = "Cree el primero: el más de la esquina inferior derecha."
    override val ifListNeverComes =
        "Si la lista no aparece, es que no llegamos al servidor — y aquí se dirá."
    override val create = "＋ Crear"
    override val noCardsYet = "Todavía no hay tarjetas"
    override val lookingWhatFriendsOpened = "Mirando qué han abierto sus amigos…"
    override val cardsAbout =
        "Aquí aparecen los grupos que la gente de sus contactos ha puesto en su página."
    override val askSent = "solicitud enviada"
    override val asking = "solicitando…"
    override val askToJoin = "Solicitar entrar"
    override val personalGroup = "Grupo privado"
    override val publicGroup = "Grupo público"
    override val youOwner = "usted es el dueño"
    override val youAdmin = "usted es admin"
    override val youModerator = "usted es moderador"
    override val youMember = "usted es miembro"

    override val members = "Miembros"
    override val access = "Acceso"
    override val invite = "Invitar"
    override val readingMembers = "Leyendo los miembros"
    override val nobodyHereYet = "Aquí todavía no hay nadie"
    override val inviteByPhone = "Invite a gente por su número de teléfono"
    override val nickField = "Apodo"
    override val fromContacts = "De los contactos"
    override val noSuchNickname = "Nadie tiene ese apodo"
    override val alreadyMember = "ya está en el grupo"
    override val exclude = "Expulsar"
    override fun bannedUntil(until: String) = "bloqueado hasta $until"
    override val owner = "dueño"
    override val admin = "admin"
    override val moderator = "moderador"
    override val member = "miembro"
    override val roleUnknown = "rol desconocido"

    override val closedAccess = "Acceso a las entradas cerradas"
    override val nobodyAsksAccess = "El acceso no está abierto a nadie y nadie lo pide"
    override val loading = "Cargando…"
    override val accessOpen = "Acceso concedido"
    override val accessOpenAbout =
        "Puede ver las entradas cerradas de este grupo. El plazo lo indica el admin en " +
            "la descripción."
    override val askSentTitle = "Solicitud enviada"
    override val askSentAbout =
        "El admin responderá — la respuesta llegará aquí mismo. No hace falta pedirlo dos veces."
    override val declined = "Denegado"
    override val declinedAbout =
        "El admin no concedió el acceso. Puede pedirlo de nuevo — la decisión no es eterna."
    override val askAgain = "Pedirlo de nuevo"
    override val noAccess = "Sin acceso"
    override val noAccessAbout =
        "Algunas entradas no se le muestran. Su existencia no está oculta — lo está el contenido."
    override val ask = "Pedir acceso"
    override val asksAccess = "pide acceso"
    override val openForever = "acceso concedido · sin plazo"
    override fun openUntil(epoch: String) = "acceso concedido · hasta $epoch"
    override val declinedShort = "denegado"
    override val noAccessShort = "sin acceso"
    override val forever = "Sin plazo"
    override val decline = "Denegar"
    override val deciding = "decidiendo…"

    override val month = "Un mes"
    override val threeMonths = "Tres meses"

    override val badTerm = "El plazo se escribe como 2026-10 — año y mes"
    override val adminOpensAccess = "El acceso lo concede un admin del grupo"
    override val communityDidNotOpen = "La comunidad no se abrió"
    override val subscriptionNotChanged = "No se pudo cambiar la suscripción"
    override fun alreadyInAnother(title: String) = "«$title» ya está en otra comunidad"
    override val ownerLinks = "Puede vincular el dueño de la comunidad y el dueño del elemento"
    override val couldNotLink = "No se pudo vincular"
    override val ownerUnlinks = "Puede desvincular el dueño de la comunidad y el dueño del elemento"
    override val couldNotUnlink = "No se pudo desvincular"
    override fun couldNotAsk(reason: String) = "No se pudo solicitar la entrada: $reason"
    override val groupsMayBeIncomplete =
        "Sin conexión con el servidor — la lista de grupos puede estar incompleta"
    override val cardsMayBeIncomplete =
        "Sin conexión con el servidor — las tarjetas de sus amigos pueden estar incompletas"
    override val numberAlreadyListed = "Ese número ya está en la lista"
    override val membersMayBeStale =
        "Sin conexión con el servidor — la lista puede estar desactualizada"
    override val noSuchNumber = "Ese número no está en TIMA — invite a la persona al mensajero"
    override val ownerOrAdminChangesMembers = "Los miembros los cambia el dueño o un admin"
}
