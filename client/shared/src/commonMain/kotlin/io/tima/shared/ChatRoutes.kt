package io.tima.shared

import androidx.compose.runtime.Composable
import io.tima.core.call.CallEngine
import io.tima.core.diag.Journal
import io.tima.core.diag.LogCode
import io.tima.core.network.MemberResult
import io.tima.core.network.MembersResult
import io.tima.core.ui.Tima
import io.tima.core.ui.words
import io.tima.domain.chat.ChatKind
import io.tima.domain.chat.GroupKind
import io.tima.domain.chat.RotateStep
import io.tima.domain.chat.line
import io.tima.feature.chat.NewChatScreen
import io.tima.feature.chat.PERSON_FIRST_LINE
import io.tima.feature.shell.Origin
import io.tima.feature.shell.SettingsItem
import io.tima.feature.shell.Window
import io.tima.feature.shell.WindowTab
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/*
 * Переписка: сама переписка, новая переписка, новая группа.
 *
 * Маршруты подокон (ПЛАН-(РК) §3, §5): получатель — ядро, параметры — держатели тем, которые нужны подокну.
 */

/** Подокно `Where.New` — перенесено из `App` дословно (ПЛАН-(РК) РК7). */
@Composable
internal fun AppCore.NewRoute(bookDesk: BookDesk) {
    NewChatScreen(
        state = bookDesk.newState,
        onNumber = bookDesk.new::changedNumber,
        onCountryCode = bookDesk.new::changedCountryCode,
        onFind = bookDesk.new::find,
        onBack = {
            where = Where.Nothing
            bookDesk.new.reset()
        },
    )
}

/** Подокно `Where.Chat` — перенесено из `App` дословно (ПЛАН-(РК) РК7). */
@Composable
internal fun AppCore.ChatRoute(
    current: Where.Chat,
    accountsDesk: AccountsDesk,
    bookDesk: BookDesk,
    callDesk: CallDesk,
    catalogDesk: CatalogDesk,
    chatsDesk: ChatsDesk,
    navDesk: NavDesk,
    pointersDesk: PointersDesk,
    settingsDesk: SettingsDesk,
    sociumDesk: SociumDesk,
    trustDesk: TrustDesk,
    voiceDesk: VoiceDesk,
    wallDesk: WallDesk,
    callEngine: CallEngine?,
) {
    val wordsNow = Tima.words
    Chat(
        desktop = platform == Platform.DESKTOP,
        postman = assembled.receiver.postman,
        voiceHub = voiceDesk.voiceHub,
        // Микрофон голосовых на ПК — выбранный для звонков (ПЛАН-(ВМ) Р42); имя — для Java Sound.
        voiceMic = {
            (callEngine as? io.tima.core.call.CallDevices)?.let { d ->
                d.setup.microphone?.let { id -> runCatching { d.microphones() }.getOrNull()?.firstOrNull { it.id == id }?.name }
            }
        },
        liveStates = assembled.liveStates,
        circlesInitial = sociumDesk.levelsShown["group:${current.chatId}"] == true,
        onPullGroupNew = { id -> assembled.receiver.pullGroupNew(id) },
        myDeviceId = assembled.session.deviceId,
        reregWarn = trustDesk.reregOld,
        notices = assembled.notices,
        shelves = catalogDesk.communityShelves,
        currentShelf = chatsDesk.listState.chats.firstOrNull { it.chatId == current.chatId }?.sectionId ?: "",
        onMoveToShelf = { chatId, sectionId ->
            scope.launch { environment.communitySections.moveTo(chatId, sectionId) }
        },
        heal = assembled.keyOrchestrator.heal,
        environment = environment,
        network = network,
        people = people,
        authorLook = catalogDesk.communityView.look(),
        // Владелец — из списка групп; список свежий: он сверяется при входе
        // в Социум и при открытии группы ниже.
        ownerId = sociumDesk.socialState.mine.firstOrNull { it.groupId == current.chatId }?.ownerId?.ifBlank { null },
        hues = peopleHues[current.chatId].orEmpty(),
        kind = sociumDesk.socialState.mine.firstOrNull { it.groupId == current.chatId }?.kind,
        // Подборка — сообщества, если группа в нём (Решения §11.2).
        community = sociumDesk.socialState.mine.firstOrNull { it.groupId == current.chatId }?.communityId,
        // Вид группы — из строки переписки (сверка групп пишет его в базу): сначала вид, потом ключ.
        groupKind = chatsDesk.listState.chats.firstOrNull { it.chatId == current.chatId }?.groupKind,
        // Буфер переходов — сообщества, если группа в нём; иначе своей переписки (ПЛАН-(БП)).
        // Шапка ветки — к её корню в этой же переписке: звено заменяется, цепочка не растёт.
        onThreadRoot = { root ->
            Journal.note(LogCode.NAV, "комментарии: шапка", "к" to "переписке")
            where = Where.Chat(current.chatId, current.name, jumpTo = root)
        },
        jumpPlace = navDesk.jumpBuffers?.let { buffers ->
            val mineGroup = sociumDesk.socialState.mine.firstOrNull { it.groupId == current.chatId }
            val isGroup = mineGroup != null || chatsDesk.listState.chats.firstOrNull { it.chatId == current.chatId }?.kind == ChatKind.Group
            val home = mineGroup?.communityId?.ifBlank { null }
            io.tima.feature.chat.JumpPlace(
                buffers = buffers,
                chatId = current.chatId,
                key = io.tima.domain.chat.JumpBuffer.keyOf(current.chatId, isGroup, home),
                sameBuffer = { other -> home != null && sociumDesk.socialState.mine.any { it.groupId == other && it.communityId == home } },
                // Ссылка в другую переписку — новое звено цепочки: «назад» вернёт сюда (ПЛАН-(МП) М7).
                elsewhere = { other, number -> navigator.open(Where.Chat(other, null, jumpTo = number), Via.Link) },
                pointers = {
                    pointersDesk.pointerOpened = io.tima.domain.chat.JumpBuffer.keyOf(current.chatId, isGroup, home)
                    navDesk.windowTabs.choose(Window.Activity, WindowTab.Pointers)
                    navigator.enter(Window.Activity, Via.Pointer)
                },
                jumpTo = current.jumpTo,
            )
        },
        myUserId = session.userId,
        reopenUnreadable = { assembled.receiver.reopenUnreadable() },
        // «Открыть через фразу» (план КК, КК4): ввод фразы заводит копию, если её нет (КК7 а), и
        // открывает недоступное этой переписки из копии.
        openByPhrase = { chat, words, isGroup ->
            runCatching { assembled.keyCopy?.onPhrase(words) }
            assembled.receiver.openFromCopy(chat, words, isGroup)
        },
        // «Сохранить на Стену» (ПЛАН-(ОЛ) §4): публичная группа — ссылкой; личная группа и своё личное —
        // копией, своей записью (зашифрованы, а Стена — открытый канал); секретная — нельзя.
        wallSave = run {
            val g = sociumDesk.socialState.mine.firstOrNull { it.groupId == current.chatId }
            val isGroupChat = g != null || chatsDesk.listState.chats.firstOrNull { it.chatId == current.chatId }?.kind == ChatKind.Group
            val w = Tima.words.wall
            when {
                g?.secret == true -> null
                isGroupChat && g?.kind == io.tima.domain.chat.GroupKind.Public -> WallSave(
                    allowed = { l -> l.serverId > 0 && l.level in 0..2 },
                    copy = false, note = w.saveRefAbout,
                    save = { lines -> wallDesk.wallKit.saveRefs("group", current.chatId, lines) },
                )
                isGroupChat -> WallSave(
                    allowed = { l -> l.serverId > 0 && !l.text.isNullOrBlank() },
                    copy = true, note = w.saveCopyGroupAbout,
                    save = { lines -> wallDesk.wallKit.saveCopies(lines) },
                )
                else -> WallSave(
                    allowed = { l -> l.outgoing && l.serverId > 0 && !l.text.isNullOrBlank() },
                    copy = true, note = w.saveCopyAbout,
                    save = { lines -> wallDesk.wallKit.saveCopies(lines) },
                )
            }
        },
        fromPhoneMay = platform.server !in io.tima.domain.account.PHONES,
        // Вид группы — один на сообщества (2026-10-07); нажатие на аватар — страница.
        avatarLook = catalogDesk.communityView.avatarLook,
        onAuthor = { id -> where = Where.Person(id) },
        myName = accountsDesk.profileState.name.ifBlank { accountsDesk.profileState.nickname.ifBlank { session.userId.take(2) } },
        // Список групп (владелец) и участники (цвета) — при открытии группы,
        // чтобы полосы стояли верно с первого кадра, а не после чьего-то сообщения.
        onOpened = { chatId ->
            sociumDesk.social.refresh()
            scope.launch {
                (network.groups.members(chatId) as? MembersResult.Members)?.let { answer ->
                    people.setHues(chatId, answer.members.mapNotNull { m -> m.hue?.let { m.userId to it } }.toMap())
                }
            }
        },
        onMyColor = { chatId, hue, done ->
            // Слова — снаружи корутины: внутри неё @Composable недоступны.
            val taken = wordsNow.chat.myColorTaken
            val retry = wordsNow.trouble.retryIn(5)
            scope.launch {
                when (val outcome = network.groups.setMyHue(chatId, hue)) {
                    MemberResult.Done -> {
                        people.setHue(chatId, session.userId, hue)
                        done(null)
                    }
                    is MemberResult.Refused -> done(if (outcome.code == "hue_taken") taken else outcome.code)
                    is MemberResult.NoConnection -> done(retry)
                    else -> done(outcome.toString())
                }
            }
        },
        // Личная переписка: раздел — у собеседника в книге (Р4), меню «•••»
        // переносит его туда же (заказчик 2026-09-18).
        bookSections = bookDesk.bookStateForChats.sections,
        currentBookSection = chatsDesk.listState.chats.firstOrNull { it.chatId == current.chatId }?.let(bookDesk.sectionOfChat) ?: "",
        onMoveToBookSection = { chatId, sectionId ->
            val peer = chatsDesk.listState.chats.firstOrNull { it.chatId == chatId }?.peerId
            val entry = bookDesk.bookStateForChats.all.firstOrNull { it.userId != null && it.userId == peer }
            scope.launch {
                if (entry != null) {
                    environment.bookStorage.moveTo(entry.id, sectionId)
                } else {
                    // Собеседника в книге нет — раздел положить некуда. Номер
                    // собеседника сервер отдаёт: заводим его в книге вручную,
                    // сразу в выбранном разделе. Номера нет — перенос молчит.
                    val phone = peer?.let { people.person(it).phone }
                    if (phone != null) environment.bookStorage.addManually(phone, null, sectionId)
                }
            }
        },
        chatId = current.chatId,
        // Нажатие на аватар с именем в шапке — личная страница собеседника.
        // Только у личной переписки: за шапкой группы не один человек.
        onPerson = chatsDesk.listState.chats.firstOrNull { it.chatId == current.chatId }
            ?.takeIf { it.kind == ChatKind.Personal }
            ?.peerId
            ?.let { peerId -> { where = Where.Person(peerId) } },
        // Имя — тем же механизмом, что в списке (Д14): собеседник по «Виду»,
        // иначе название переписки, иначе то, с чем её открыли. Иначе один
        // человек звался бы в списке одним, а в шапке другим.
        name = chatsDesk.listState.chats.firstOrNull { it.chatId == current.chatId }
            ?.let { chat ->
                bookDesk.personOfChat(chat)?.line(bookDesk.bookStateForChats.view.look(), PERSON_FIRST_LINE)
                    ?: chat.title
            }
            ?: current.name,
        peerFace = chatsDesk.listState.chats.firstOrNull { it.chatId == current.chatId }
            ?.let(bookDesk.faceOfChat),
        // Позвонить можно только человеку и только там, где есть чем:
        // у группы собеседника нет, на ПК нет движка. Кнопки тогда нет.
        // Видеозвонок — «три точки», а не шапка (решение заказчика
        // 2026-09-20). Условие то же, что у голосового: личная переписка
        // и есть чем звонить.
        // Групповой звонок (ГЗ7): в личной — с этим человеком (решение 9), в
        // группе — в ней самой (решение 1); полоса «Идёт звонок» и приглашения.
        onGroupCall = if (!callDesk.callHost.possible) null else chatsDesk.listState.chats.firstOrNull { it.chatId == current.chatId }?.let { chat ->
            if (chat.kind == ChatKind.Personal) {
                chat.peerId?.let { peer -> { callDesk.groupDesk.fromPerson(peer) } }
            } else {
                { callDesk.groupDesk.fromGroup(current.chatId, chatsDesk.groupTitleOf(current.chatId)) }
            }
        },
        groupCall = callDesk.groupDesk.live[current.chatId]?.call,
        onWatchGroupCall = { callDesk.groupDesk.watchGroup(current.chatId) },
        onJoinGroupCall = { callId ->
            callDesk.groupDesk.join(callId, current.chatId, chatsDesk.groupTitleOf(current.chatId))
            showCall()
        },
        inCallHere = callDesk.callHost.active && callDesk.callHost.group?.groupId == current.chatId,
        // Автору чата звонка — «Повторить звонок», пока звонок не идёт
        // (заказчик 2026-10-08).
        onRepeatGroupCall = if (callDesk.callHost.possible && callDesk.callOwnerOf(current.chatId) == session.userId) {
            {
                callDesk.groupDesk.again(current.chatId, chatsDesk.groupTitleOf(current.chatId), video = true, mine = true) {}
            }
        } else {
            null
        },
        ttlUntilMs = callDesk.callGroupsTtl[current.chatId],
        callCreator = callDesk.callCreatorName(current.chatId),
        callCreatorFace = callDesk.callCreatorFace(current.chatId),
        inviteOf = { line ->
            io.tima.feature.chat.CallInviteLink.groupOf(line.text)?.let { g -> callDesk.groupDesk.inviteOf(g, chatsDesk.groupTitleOf(g)) }
        },
        onInvite = { line ->
            io.tima.feature.chat.CallInviteLink.groupOf(line.text)?.let { g ->
                callDesk.groupDesk.joinInvite(g, chatsDesk.groupTitleOf(g))
                showCall()
            }
        },
        onVideoCall = chatsDesk.listState.chats.firstOrNull { it.chatId == current.chatId }
            ?.takeIf { it.kind == ChatKind.Personal && callDesk.callHost.possible }
            ?.peerId
            ?.let { peerId ->
                {
                    val name = bookDesk.personOfChat(
                        chatsDesk.listState.chats.first { it.chatId == current.chatId },
                    )?.line(bookDesk.bookStateForChats.view.look(), PERSON_FIRST_LINE).orEmpty()
                    callDesk.callPerson(peerId, name, true)
                }
            },
        onCall = chatsDesk.listState.chats.firstOrNull { it.chatId == current.chatId }
            ?.takeIf { it.kind == ChatKind.Personal && callDesk.callHost.possible }
            ?.peerId
            ?.let { peerId ->
                {
                    val name = bookDesk.personOfChat(
                        chatsDesk.listState.chats.first { it.chatId == current.chatId },
                    )?.line(bookDesk.bookStateForChats.view.look(), PERSON_FIRST_LINE).orEmpty()
                    callDesk.callPerson(peerId, name, false)
                }
            },
        scope = scope,
        onBack = { where = Where.Nothing },
        onMembers = { where = Where.Members(current.chatId, current.name) },
        // Закреплённое (ПЛАН-(ЗО) ЗО3): личная — любой из двух, группа — модератор и выше.
        pins = assembled.receiver.pins,
        pinMay = sociumDesk.socialState.mine.firstOrNull { it.groupId == current.chatId }?.myRole?.let {
            it == io.tima.domain.chat.GroupRole.Owner || it == io.tima.domain.chat.GroupRole.Admin ||
                it == io.tima.domain.chat.GroupRole.Moderator
        } ?: (chatsDesk.listState.chats.firstOrNull { it.chatId == current.chatId }?.kind == ChatKind.Personal),
        // Текст шапки группы — «Описание» (ЗО4).
        onShowcase = if (chatsDesk.listState.chats.firstOrNull { it.chatId == current.chatId }?.kind == ChatKind.Group ||
            sociumDesk.socialState.mine.any { it.groupId == current.chatId }
        ) {
            { where = Where.Showcase("group", current.chatId, chatsDesk.groupTitleOf(current.chatId)) }
        } else {
            null
        },
        // Суперсообщение ставят владелец, админ, модератор (ПЛАН-(СЦ) §1.10, 7).
        setSuper = if (sociumDesk.socialState.mine.firstOrNull { it.groupId == current.chatId }?.myRole.let {
                it == io.tima.domain.chat.GroupRole.Owner || it == io.tima.domain.chat.GroupRole.Admin || it == io.tima.domain.chat.GroupRole.Moderator
            }
        ) {
            { n -> assembled.receiver.showcase.setSuper(io.tima.domain.chat.ShowcaseOf("group", current.chatId), n) }
        } else {
            null
        },
        // Правка уровня 0 из «Управления» (СЦ18): новое ушло — прежнее удаляется.
        dropShowcase = { n -> network.removal.delete(current.chatId, n, true) == io.tima.domain.chat.DeleteStep.Done },
        superDraft = sociumDesk.superDraft?.takeIf { it.first == current.chatId }?.second,
        onSuperTaken = { sociumDesk.superDraft = null },
        finder = assembled.receiver.finder,
        onOpenChat = { id -> where = Where.Chat(id, null) },
        forwardTargets = chatsDesk.listState.chats.filter { it.chatId != current.chatId }.map { it.chatId to (it.title ?: wordsNow.chat.nameless) },
        onForward = { id, title, items ->
            sociumDesk.forwardItems = id to items
            where = Where.Chat(id, title)
        },
        incoming = sociumDesk.forwardItems?.takeIf { it.first == current.chatId }?.second,
        onIncomingTaken = { sociumDesk.forwardItems = null },
        // «Сообщить о проблеме» из подокна неотправленного: отчёт с кодом
        // причины уже в тексте — человеку не надо ничего пересказывать.
        onReportFailed = { reason, waiting ->
            val what = if (waiting) "Сообщение висит в очереди" else "Сообщение не отправилось"
            settingsDesk.problemDraft = "$what. Причина: ${reason ?: "не сохранена"}. Переписка ${current.chatId.take(8)}."
            navDesk.cameFrom = Origin(window, (if (waiting) "ждёт: " else "не отправилось: ") + (reason ?: "без причины"))
            where = Where.Settings(SettingsItem.PROBLEM)
        },
    )
}

/** Подокно `Where.NewGroup` — перенесено из `App` дословно (ПЛАН-(РК) РК7). */
@Composable
internal fun AppCore.NewGroupRoute() {
    NewGroup(
        rotator = { groupId, reason ->
            if (assembled.keyOrchestrator.rotate(groupId, reason)) RotateStep.Rotated else RotateStep.Refused("ротация не удалась")
        },
        environment = environment,
        network = network,
        social = network,
        scope = scope,
        onBack = { where = Where.Nothing },
        onCreated = { groupId, title -> where = Where.Chat(groupId, title) },
    )
}
