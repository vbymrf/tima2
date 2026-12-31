package io.tima.core.words

/**
 * Группы, каналы и сообщества: списки, состав и доступ к закрытым записям.
 *
 * Роль названа **от лица человека** — «вы владелец», а не «владелец»: строка стоит под
 * названием группы и отвечает на вопрос «кто я здесь», а не «кто такой владелец».
 */
interface SocialWords {
    /** Заявки новых личностей на место прежних (ДУ6, Р9). */
    val identityClaims: String
    fun identityClaimLine(newName: String, oldName: String): String
    val identityClaimConfirm: String
    // Списки.
    val noGroupsYet: String
    val lookingForGroups: String
    val createFirst: String
    val ifListNeverComes: String
    val create: String
    val noCardsYet: String
    val lookingWhatFriendsOpened: String
    val cardsAbout: String
    val askSent: String
    val asking: String
    val askToJoin: String
    val personalGroup: String
    val publicGroup: String
    val youOwner: String
    val youAdmin: String
    val youModerator: String
    val youMember: String

    // Состав.
    val members: String
    val access: String
    val invite: String
    val readingMembers: String
    val nobodyHereYet: String
    val inviteByPhone: String
    /** Позвать по нику: подпись поля и кнопка списка контактов (заказчик 2026-09-18). */
    val nickField: String
    val fromContacts: String
    val noSuchNickname: String
    val alreadyMember: String
    val exclude: String
    fun bannedUntil(until: String): String
    val owner: String
    val admin: String
    val moderator: String
    val member: String
    val roleUnknown: String

    // Доступ к закрытым записям.
    val closedAccess: String
    val nobodyAsksAccess: String
    val loading: String
    val accessOpen: String
    val accessOpenAbout: String
    val askSentTitle: String
    val askSentAbout: String
    val declined: String
    val declinedAbout: String
    val askAgain: String
    val noAccess: String
    val noAccessAbout: String
    val ask: String
    val asksAccess: String
    val openForever: String
    fun openUntil(epoch: String): String
    val declinedShort: String
    val noAccessShort: String
    val forever: String
    val decline: String
    val deciding: String

    // Сроки доступа: три кнопки и «бессрочно» рядом с ними.
    val month: String
    val threeMonths: String

    // Беды социума.
    val badTerm: String
    val adminOpensAccess: String
    val communityDidNotOpen: String
    val subscriptionNotChanged: String
    fun alreadyInAnother(title: String): String
    val ownerLinks: String
    val couldNotLink: String
    val ownerUnlinks: String
    val couldNotUnlink: String
    fun couldNotAsk(reason: String): String
    val groupsMayBeIncomplete: String
    val cardsMayBeIncomplete: String
    val numberAlreadyListed: String
    val membersMayBeStale: String
    val noSuchNumber: String
    val ownerOrAdminChangesMembers: String
}
