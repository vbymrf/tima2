package io.tima.core.words

/** Сообщества (ПЛАН-(СО)-СООБЩЕСТВ). */
interface CommunityWords {
    val community: String
    val communities: String
    val bring: String
    val takeOut: String
    val bringOwn: String
    val bringingKeepsEverything: String
    val noDescription: String
    val emptyInside: String
    val opening: String
    val channel: String
    val group: String
    val personalGroup: String
    /** Под названием папки: сколько сущностей и сумма их людей. */
    fun inside(howMany: Int, people: Int): String
    /** Под «Внести»: внеся личную группу, её название открывают всем. */
    val personalNameShown: String
    /** Открыл папку и ни в чём в ней не состоит. */
    val joinAnyInside: String
    /** Над списком людей сообщества: действие касается всех его сущностей. */
    val wholeAtOnce: String
    /** Приглашение в сообщество: куда войдёт принявший. */
    val inviteEnters: String
    /** Звать некуда: человек уже во всех группах и каналах. */
    val alreadyEverywhere: String
}
