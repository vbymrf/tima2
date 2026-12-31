package io.tima.core.words

object SpanishShowcaseWords : ShowcaseWords {
    override val menuPin = "Fijar"
    override val menuUnpin = "Desfijar"
    override val pinnedStub = "Mensaje fijado"
    override val pinnedCaption = "Fijado"
    override fun pinLine(who: String?, on: Boolean) = when {
        who == null && on -> "Usted fijó un mensaje"
        who == null -> "Usted desfijó un mensaje"
        on -> "$who fijó un mensaje"
        else -> "$who desfijó un mensaje"
    }
    override fun pinsUpdated(who: String?) = if (who == null) "Usted actualizó los fijados" else "$who actualizó los fijados"
    override fun pinRefused(code: String) = when (code) {
        "not_moderator" -> "Solo moderadores y superiores pueden fijar"
        "message_not_pinnable" -> "Este mensaje no se puede fijar: no existe o fue eliminado"
        "offline" -> "Sin conexión: el mensaje fijado no cambió"
        else -> "El mensaje fijado no cambió: $code"
    }
    override val title = "Descripción"
    override val loading = "Cargando la descripción…"
    override val failed = "La descripción no se cargó: revise la conexión"
    override val join = "Unirse"
    override val subscribe = "Suscribirse"
    override val makeSuper = "Crear un supermensaje"
    override val changeSuper = "Cambiar el supermensaje"
    override val superSet = "Supermensaje establecido"
    override val superFailed = "Supermensaje no establecido: revise la conexión"
    override val sentToShowcase = "Pasó a la descripción: no está en el chat, está en «Descripción»"
    override val single = "Mensaje de la descripción"
    override val peekTitle = "Mensaje"
    override val peekOffline = "Sin conexión: no se obtuvo el mensaje"
    override val peekOpenChat = "Abrir el chat"
    override fun peekUnavailable(reason: String, level: Int?) = when (reason) {
        "missing" -> "El mensaje no existe: fue eliminado"
        "level" -> "No disponible: es para el círculo ${level ?: "superior"}, que no tiene abierto; pida acceso a un administrador"
        else -> "No disponible: un chat cerrado o un grupo en el que no está"
    }
}
