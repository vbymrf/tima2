package io.tima.shared

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import io.tima.core.diag.Journal
import io.tima.core.diag.LogCode
import io.tima.core.encryption.PersonalChatIdsOverKodium
import io.tima.core.media.decodeImage
import io.tima.core.ui.Tima
import io.tima.core.ui.words
import io.tima.domain.chat.ChatPerson
import io.tima.domain.chat.PageStep
import io.tima.domain.chat.PersonLook
import io.tima.domain.chat.line
import io.tima.feature.chat.GuestPageScreen
import io.tima.feature.chat.PERSON_FIRST_LINE
import io.tima.feature.chat.PageStore
import io.tima.feature.chat.SelfPageScreen
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/*
 * Люди и Стена: страница человека, его Стена, подписчики своей Стены, своя страница.
 *
 * Маршруты подокон (ПЛАН-(РК) §3, §5): получатель — ядро, параметры — держатели тем, которые нужны подокну.
 */

/** Подокно `Where.SelfPage` — перенесено из `App` дословно (ПЛАН-(РК) РК7). */
@Composable
internal fun AppCore.SelfPageRoute(accountsDesk: AccountsDesk) {
    SelfPageScreen(
        state = accountsDesk.profileState,
        onBack = { where = Where.Nothing },
        onEdit = { where = Where.Profile },
        face = remember(accountsDesk.profileState.avatarBytes) { accountsDesk.profileState.avatarBytes?.let(::decodeImage) },
    )
}

/** Подокно `Where.Person` — перенесено из `App` дословно (ПЛАН-(РК) РК7). */
@Composable
internal fun AppCore.PersonRoute(current: Where.Person, bookDesk: BookDesk, callDesk: CallDesk) {
    // Карточку спрашиваем при открытии: человек мог прийти сюда из шапки
    // переписки, где мы знали только идентификатор.
    LaunchedEffect(current.userId) {
        people.want(listOf(current.userId))
    }
    // Дружит ли ОН со мной. Спрашивается чтением его ленты: сервер кладёт
    // ответ полем `friend` туда же (Д1б). Отдельной ручки «дружим ли» нет,
    // и заводить её ради заглушки рано — сначала решение по §1 плана.
    var friend by remember(current.userId) { mutableStateOf<Boolean?>(null) }
    // Стена человека (ПЛАН-(ОЛ) §8): доступ, подписка, число подписчиков — тем же чтением его Стены.
    var wallPage by remember(current.userId) { mutableStateOf<PageStep.Page?>(null) }
    var wallTick by remember(current.userId) { mutableStateOf(0) }
    LaunchedEffect(current.userId, wallTick) {
        val p = network.pages.page(current.userId) as? PageStep.Page
        wallPage = p
        friend = p?.friend
    }
    // Мой ли он друг — открыта ли ему моя Стена: для «Сделать другом» у контакта, убранного из друзей.
    var myFriend by remember(current.userId) { mutableStateOf<Boolean?>(null) }
    LaunchedEffect(current.userId, wallTick) {
        myFriend = (network.walls?.friends() as? io.tima.domain.chat.WallStep.Ok)?.value?.any { it.userId == current.userId }
    }
    val entry = bookDesk.bookStateForChats.all.firstOrNull {
        it.userId == current.userId ||
            (peopleCards[current.userId]?.phone != null &&
                it.phone == peopleCards[current.userId]?.phone)
    }
    val who = (peopleCards[current.userId] ?: ChatPerson())
        .withBookName(entry?.name, entry?.phone)
    GuestPageScreen(
        person = who,
        face = people.picture(current.userId),
        inContacts = entry != null,
        // Номера не знаем — заводить контакт не из чего: книга держит
        // человека по номеру, и пустая строка завела бы пустого.
        onAddToContacts = who.phone?.let { phone ->
            {
                bookDesk.contacts.changedPhone(phone)
                bookDesk.newContact = true
            }
        },
        look = bookDesk.bookStateForChats.view.look(),
        friend = friend,
        access = wallPage?.access,
        following = wallPage?.following,
        canFollow = wallPage?.canFollow ?: false,
        followers = wallPage?.followers,
        onFollow = { on ->
            scope.launch {
                val r = network.walls?.follow(current.userId, on)
                Journal.note(LogCode.NAV, if (on) "подписаться на Стену" else "отписаться от Стены", "итог" to (r is io.tima.domain.chat.WallStep.Ok).toString())
                wallTick++
            }
        },
        onWholeWall = if (wallPage?.access == "open") ({
            where = Where.PersonWall(current.userId, who.line(bookDesk.bookStateForChats.view.look(), PERSON_FIRST_LINE).orEmpty())
        }) else null,
        // В книге, но убран из друзей — «Сделать другом»: возвращает ему мою Стену, книгу не трогает.
        onMakeFriend = if (entry != null && myFriend == false) ({
            scope.launch {
                network.friends.set(current.userId, true)
                Journal.note(LogCode.NAV, "сделать другом")
                wallTick++
            }
        }) else null,
        onBack = { where = Where.Nothing },
        // Наше имя человека — ✎ напротив «Имя» (заказчик 2026-09-26). Только у
        // того, кто в книге: имя пишется в его строку, и синхронизируется
        // вместе с ней.
        ownName = entry?.nameOwn,
        onRename = entry?.let { e ->
            { name: String? -> scope.launch { environment.bookStorage.rename(e.id, name) } }
        },
        // Четыре действия (ЗВ7). Звонков нет на платформе без движка —
        // тогда и кнопок нет, а не «есть, но отвергаются».
        onCall = if (callDesk.callHost.possible) {
            {
                callDesk.callPerson(
                    current.userId,
                    who.line(bookDesk.bookStateForChats.view.look(), PERSON_FIRST_LINE).orEmpty(),
                    false,
                )
            }
        } else {
            null
        },
        onVideoCall = if (callDesk.callHost.possible) {
            {
                callDesk.callPerson(
                    current.userId,
                    who.line(bookDesk.bookStateForChats.view.look(), PERSON_FIRST_LINE).orEmpty(),
                    true,
                )
            }
        } else {
            null
        },
        // Групповой звонок с этим человеком — настройка, где он уже отмечен
        // (ПЛАН-(ГЗ)-ГРУППОВЫХ-ЗВОНКОВ ГЗ7).
        onGroupCall = if (callDesk.callHost.possible) ({ callDesk.groupDesk.fromPerson(current.userId) }) else null,
        // «Написать» — переход в переписку с этим человеком. Тот же
        // путь, что из книги: идентификатор переписки считается из пары.
        onWrite = {
            val chatId = PersonalChatIdsOverKodium.personalChatId(session.userId, current.userId)
            where = Where.Chat(
                chatId,
                who.line(bookDesk.bookStateForChats.view.look(), PERSON_FIRST_LINE).orEmpty(),
            )
        },
    )
}

/** Подокно `Where.WallFollowers` — перенесено из `App` дословно (ПЛАН-(РК) РК7). */
@Composable
internal fun AppCore.WallFollowersRoute(wallDesk: WallDesk) {
    // Подписчики своей Стены (ПЛАН-(ОЛ) §3.5): новые отмечены, «Убрать» и «Запретить».
    val state by wallDesk.page.state.collectAsState()
    LaunchedEffect(state.followers) { state.followers?.let { list -> people.want(list.map { it.userId }) } }
    io.tima.feature.chat.WallFollowersScreen(
        followers = state.followers,
        nameOf = { uid -> peopleCards[uid]?.line(PersonLook.DEFAULT, PERSON_FIRST_LINE)?.takeIf { it.isNotBlank() } ?: uid.take(8) },
        onBack = { where = Where.Nothing },
        onRemove = { uid, ban ->
            wallDesk.page.removeFollower(uid, ban)
            Journal.note(LogCode.NAV, if (ban) "запретить подписчика" else "убрать подписчика")
        },
        onPerson = { where = Where.Person(it) },
    )
}

/** Подокно `Where.PersonWall` — перенесено из `App` дословно (ПЛАН-(РК) РК7). */
@Composable
internal fun AppCore.PersonWallRoute(current: Where.PersonWall, wallDesk: WallDesk) {
    // «Вся Стена» человека (ПЛАН-(ОЛ) §8): подокно стилем ленты канала; кнопок «Убрать» нет — Стена чужая.
    val wall = remember(current.userId) {
        PageStore(
            network.pages, scope, userId = current.userId, walls = network.walls,
            restore = { wallDesk.feedShelf.load(FeedShelf.wall(current.userId)) },
            keep = { list -> wallDesk.feedShelf.keep(FeedShelf.wall(current.userId), list, replace = false) },
            mergeKept = true,
        )
    }
    val st by wall.state.collectAsState()
    LaunchedEffect(current.userId) { wall.refresh() }
    LaunchedEffect(st.entries) { people.want(st.entries.flatMap { listOf(it.authorId) }.filter { it.isNotBlank() }.distinct()) }
    Column(Modifier.fillMaxSize()) {
        io.tima.core.ui.SubwindowHeader(title = current.title, caption = Tima.words.tabs.wall, onBack = { where = Where.Nothing })
        io.tima.feature.chat.WallScreen(
            entries = st.entries,
            loaded = st.loaded,
            nameOf = { uid -> peopleCards[uid]?.line(PersonLook.DEFAULT, PERSON_FIRST_LINE)?.takeIf { it.isNotBlank() } ?: uid.take(8) },
            trouble = st.trouble,
            onCloseTrouble = wall::troubleDismissed,
            onComments = if (st.commentsEnabled) ({ e -> if (st.channelId.isNotBlank()) where = Where.Comments(st.channelId, e.postId) }) else null,
            onOpenOriginal = { e ->
                where = if (e.refKind == "channel") Where.ChannelFeed(e.refContainerId, e.sourceTitle, jumpTo = e.refMessageId)
                else Where.Chat(e.refContainerId, e.sourceTitle, jumpTo = e.refMessageId)
            },
            onOpenGroup = { e -> where = Where.Chat(e.eventGroupId, e.eventGroupTitle) },
            onAsk = { e -> scope.launch { network.groups.askToJoin(e.eventGroupId) } },
        )
    }
}
