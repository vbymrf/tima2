package io.tima.core.words

/** Испанские надписи группы [NoticeWords] — `SpanishWords.notices`. */
internal object SpanishNoticeWords : NoticeWords {
    override val newMessage = "Mensaje nuevo"
    override val wroteToYou = "Te ha escrito"
    override val incomingCall = "Llamada entrante"
    override fun messagesFrom(people: Int) = "Mensajes de $people " + if (people == 1) "persona" else "personas"
    override fun messagesInGroups(groups: Int) = "Mensajes en $groups " + if (groups == 1) "grupo" else "grupos"
    override val newInGroup = "Novedad en el grupo"
    override val repliedToYou = "Te han respondido"
    override val mentionedYou = "Te han mencionado"
    override fun repliedInGroups(groups: Int) = "Te han respondido en $groups " + if (groups == 1) "grupo" else "grupos"
    override val newInChannel = "Novedad en el canal"
    override fun postsInChannels(channels: Int) = "Novedades en $channels " + if (channels == 1) "canal" else "canales"
    override fun missedFrom(people: Int) = "Llamadas perdidas de $people " + if (people == 1) "persona" else "personas"
}
