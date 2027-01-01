package io.tima.shared

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import io.tima.core.diag.Journal
import io.tima.core.diag.LogCode
import io.tima.core.network.ChannelSubscribers
import io.tima.core.network.MembersResult
import io.tima.core.ui.Tima
import io.tima.core.ui.words
import io.tima.domain.chat.ChatPerson
import io.tima.domain.chat.CommunityItem
import io.tima.domain.chat.CommunityKinds
import io.tima.domain.chat.EntityInvites
import io.tima.domain.chat.EntityKind
import io.tima.domain.chat.InviteStep
import io.tima.feature.group.InviteCandidate
import io.tima.feature.group.PageTab
import io.tima.feature.group.SubscriberLine
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/*
 * Люди сообщества (ADR-0054, ПЛАН-(ДС) §7): своего состава у папки нет, список собирает устройство из групп и каналов, к
 * которым у смотрящего есть доступ. Исключают и банят и в каждой сущности по отдельности, и здесь — сразу во всех.
 */

/** Человек сообщества — одна строка, сколько бы сущностей у него ни было; [inside] — их названия в порядке папки. */
internal data class FolderPerson(val userId: String, val inside: List<String>)

/**
 * Собрать людей папки. [peopleOf] — люди одной сущности: пусто — состав мне не открыт (личная группа, где меня нет),
 * `null` — нет связи; тогда и списка нет: короткий список читался бы как полный.
 */
internal suspend fun folderPeople(items: List<CommunityItem>, peopleOf: suspend (CommunityItem) -> List<String>?): List<FolderPerson>? =
    coroutineScope {
        val parts = items.map { item -> item.title to async { peopleOf(item) } }.map { (title, got) -> title to got.await() }
        if (parts.any { it.second == null }) return@coroutineScope null
        val inside = LinkedHashMap<String, MutableList<String>>()
        for ((title, people) in parts) for (uid in people.orEmpty()) inside.getOrPut(uid) { mutableListOf() } += title
        inside.map { (uid, titles) -> FolderPerson(uid, titles) }
    }

private suspend fun AppCore.peopleOf(item: CommunityItem): List<String>? = when (item.kind) {
    CommunityKinds.GROUP -> when (val got = network.groups.members(item.id)) {
        is MembersResult.Members -> got.members.map { it.userId }
        is MembersResult.Refused -> emptyList()
        is MembersResult.NoConnection -> null
    }
    else -> network.invites.entitySubscribers(EntityKind.Channel, item.id)?.subscribers
}

/** «Подписчики» сообщества — у владельца и админов: «Пригласить», «Исключить», «Забанить» — сразу во всём внутри. */
@Composable
internal fun AppCore.CommunityPeopleRoute(current: Where.Subscribers, sociumDesk: SociumDesk, bookDesk: BookDesk, catalogDesk: CatalogDesk) {
    val id = current.channelId
    var folder by remember(current) { mutableStateOf<List<FolderPerson>?>(null) }
    var team by remember(current) { mutableStateOf<ChannelSubscribers?>(null) }
    var loaded by remember(current) { mutableStateOf(false) }
    var tick by remember(current) { mutableStateOf(0) }
    var inviting by remember(current) { mutableStateOf(false) }
    var inviteTrouble by remember(current) { mutableStateOf<String?>(null) }
    LaunchedEffect(current, tick) {
        // Владелец, админы и забаненные — у самого сообщества; люди — у его сущностей.
        team = network.invites.entitySubscribers(EntityKind.Community, id)
        folder = network.communities.page(id)?.let { folderPeople(it.items) { item -> peopleOf(item) } }
        loaded = true
        people.want(folder.orEmpty().map { it.userId } + team?.banned.orEmpty())
        Journal.note(LogCode.NAV, "люди сообщества", "строк" to (folder?.size ?: -1))
    }
    val me = session.userId
    val staff = team?.takeIf { it.team }
    val youWord = Tima.words.socium.you
    val nameless = Tima.words.chat.nameless
    val nameOf: (String) -> String = { uid ->
        if (uid == me) youWord else bookDesk.feedNameOf(uid)?.takeIf { it.isNotBlank() } ?: nameless
    }
    fun rank(uid: String): Int = when {
        uid == staff?.ownerId -> 2
        uid in staff?.admins.orEmpty() -> 1
        else -> 0
    }
    val act: (String, suspend () -> Boolean) -> Unit = { what, call ->
        scope.launch {
            Journal.note(LogCode.NAV, "подписчики: $what", "вид" to current.kind, "вышло" to call())
            tick++
        }
    }
    val ownerWord = Tima.words.social.owner
    val adminWord = Tima.words.socium.roleAdminShort
    Box(Modifier.fillMaxSize()) {
        io.tima.feature.group.SubscribersScreen(
            title = current.title,
            tabs = { sociumDesk.pageTabBar(current.kind, id, current.title, PageTab.Members) },
            people = if (!loaded) emptyList() else folder?.map { p ->
                SubscriberLine(
                    userId = p.userId, name = nameOf(p.userId),
                    role = when (rank(p.userId)) { 2 -> ownerWord; 1 -> adminWord; else -> "" },
                    excludable = staff != null && p.userId != me && rank(p.userId) < rank(me),
                    about = p.inside.joinToString(", "),
                )
            }?.sortedByDescending { rank(it.userId) },
            onExclude = { uid -> act("исключить") { network.invites.removeSubscriber(EntityKind.Community, id, uid) } },
            onBan = { uid -> act("забанить") { network.invites.banSubscriber(EntityKind.Community, id, uid, true) } },
            banned = staff?.banned.orEmpty().map { uid -> SubscriberLine(uid, nameOf(uid), "", excludable = false) },
            onUnban = { uid -> act("снять бан") { network.invites.banSubscriber(EntityKind.Community, id, uid, false) } },
            caption = Tima.words.socium.tabSubscribers,
            onBack = { where = Where.Nothing },
            onPerson = { uid -> where = Where.Person(uid) },
            me = me,
            about = Tima.words.communities.wholeAtOnce.takeIf { staff != null },
            onInvite = if (staff != null) ({ inviteTrouble = null; inviting = true }) else null,
        )
        if (inviting) {
            val contacts = bookDesk.bookStateForChats.all.filter { it.inTima }
            LaunchedEffect(contacts) { people.want(contacts.mapNotNull { it.userId }) }
            val everywhere = Tima.words.communities.alreadyEverywhere
            val offline = Tima.words.trouble.didNotReach
            io.tima.feature.group.ContactsSheet(
                contacts = contacts.map { e -> InviteCandidate(e.userId!!, (peopleCards[e.userId!!] ?: ChatPerson()).withBookName(e.name, e.phone)) },
                members = emptySet(),
                look = catalogDesk.communityView.look(),
                busy = false,
                trouble = inviteTrouble,
                onInvite = { uid ->
                    scope.launch {
                        inviteTrouble = when (inviteByCard(EntityKind.Community, id, current.title, uid, bookDesk, sociumDesk)) {
                            is InviteStep.Sent -> null
                            InviteStep.Already -> everywhere
                            else -> offline
                        }
                    }
                },
                onClose = { inviting = false },
            )
        }
    }
}

/** Папка и мои списки расходятся в том, где я есть: [CommunityItem.mine] сказал сервер только что, [insideOf] — списки телефона. */
internal fun folderDisagrees(items: List<CommunityItem>, insideOf: (kind: String, id: String) -> Boolean): Boolean =
    items.any { it.mine != insideOf(it.kind, it.id) }

/**
 * Позвать приглашением (СЦ2): приглашение на сервере и черновик-карточка в личной переписке с приглашённым — отправляет её
 * сам пригласивший; заблокировал его получатель — не дойдёт, как любое его сообщение. Вышло — переписка открыта.
 */
internal suspend fun AppCore.inviteByCard(
    kind: EntityKind, id: String, title: String?, userId: String, bookDesk: BookDesk, sociumDesk: SociumDesk,
): InviteStep {
    val step = network.invites.invite(kind, id, userId)
    Journal.note(LogCode.NAV, "приглашение", "вид" to kind.wire, "итог" to (step::class.simpleName ?: "?"))
    if (step is InviteStep.Sent) {
        val card = peopleCards[userId]
        val chatId = bookDesk.openPersonalChat(userId, card?.name, card?.phone, "invite")
        val text = sociumDesk.wordsNowSocium.inviteCard(title ?: step.invite.title) + "\n" + EntityInvites.inviteLink(step.invite.inviteId)
        LoggedDrafts(environment.drafts).save(chatId, text)
        // Переписку смотрели только что — её store жив и черновик с диска второй раз не прочтёт.
        io.tima.feature.chat.ChatStores.registry.alive("${session.userId}/$chatId")?.draftChanged(text)
        where = Where.Chat(chatId, card?.name)
    }
    return step
}
