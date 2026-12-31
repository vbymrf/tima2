package io.tima.shared

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.tima.core.call.CallStage
import io.tima.core.contacts.ContactsAccessWay
import io.tima.core.contacts.askContactsAccess
import io.tima.core.contacts.contactsAccessWay
import io.tima.core.diag.Journal
import io.tima.core.diag.LogCode
import io.tima.core.notify.wire
import io.tima.core.ui.LayoutLocal
import io.tima.core.ui.Tima
import io.tima.core.ui.words
import io.tima.domain.chat.ChatKind
import io.tima.domain.chat.ChatLine
import io.tima.domain.chat.Contact
import io.tima.domain.chat.GroupKind
import io.tima.domain.chat.PersonField
import io.tima.domain.chat.PersonLook
import io.tima.domain.chat.common
import io.tima.domain.chat.field
import io.tima.domain.chat.line
import io.tima.feature.call.BenchLine
import io.tima.feature.call.BenchScreen
import io.tima.feature.call.CallScreen
import io.tima.feature.chat.ALL_SECTION
import io.tima.feature.chat.COMMON_SECTION
import io.tima.feature.chat.PERSON_FIRST_LINE
import io.tima.feature.chat.SectionTab
import io.tima.feature.chat.SectionsRow
import io.tima.feature.chat.sectionTabs
import io.tima.feature.group.CatalogTab
import io.tima.feature.shell.ActivityWindow
import io.tima.feature.shell.InSide
import io.tima.feature.shell.MediaWindow
import io.tima.feature.shell.Origin
import io.tima.feature.shell.PageWindow
import io.tima.feature.shell.SettingsItem
import io.tima.feature.shell.SocialWindow
import io.tima.feature.shell.Window
import io.tima.feature.shell.WindowTab
import io.tima.feature.shell.label
import io.tima.feature.shell.windowSwipe
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/*
 * Окна главного экрана: звонок, «Телефон», «Социум», «Медиа», «Общение», стенд звонков, «Страница».
 *
 * Маршруты окон (ПЛАН-(РК) §3, §5): получатель — ядро, параметры — держатели тем и то немногое, что каркас
 * считает сам (свайп между окнами, сцена группового звонка).
 */

/** Окно `Window.Call` в колонке каркаса — перенесено из `App` дословно (ПЛАН-(РК) РК8). */
@Composable
internal fun AppCore.CallWindowRoute(
    bookDesk: BookDesk,
    callDesk: CallDesk,
    navDesk: NavDesk,
    settingsDesk: SettingsDesk,
    callLive: CallLive,
    groupStage: io.tima.feature.call.GroupStage?,
    switchWindow: (InSide) -> Unit,
) {
    // Собеседник окна 0: (незнакомый ли, как назвать). `null` — звонок групповой
    // или собеседник не известен: тогда название из CallHost.
    val callPeer: Pair<Boolean, String>? = callDesk.callHost.peerUserId.takeIf { window == Window.Call && it.isNotEmpty() && groupStage == null }?.let { id ->
        val who = bookDesk.personOfId(id)
        val look = bookDesk.bookStateForChats.view.look()
        // Словом «Незнакомый» — только в этом режиме «Вида»; в прочих — имя как у всех,
        // а цвет решает `callPeerTint` (заказчик 2026-10-08).
        if (bookDesk.strangerId(id) && look.stranger == io.tima.domain.chat.StrangerLook.Word) {
            true to look.order.filter { it == PersonField.UserName || it == PersonField.Nick }
                .firstNotNullOfOrNull { who.field(it) }.orEmpty()
        } else {
            false to (who.line(look, PERSON_FIRST_LINE) ?: callDesk.callHost.peer)
        }
    }
    // Телефон и лицо собеседника окна 0 (заказчик 2026-10-08): номер второй строкой,
    // лицо — настоящим аватаром в голосовом звонке.
    val callPeerId = callDesk.callHost.peerUserId.takeIf { window == Window.Call && it.isNotEmpty() && groupStage == null }
    val callPeerPhone = callPeerId?.let { bookDesk.personOfId(it).phone }
    val callPeerFace = callPeerId?.let { id -> people.picture(id) }
    CallScreen(
        state = callDesk.callHost.state,
        // Окно, поднятое строкой звонка, открывается раньше, чем приезжают
        // карточки людей, — имя подтягивается, как только карточка есть.
        // Имя собеседника — тем же правилом, что у «Контактов» и «Звонков»
        // (заказчик 2026-10-08): книга поверх карточки, по «Виду». Кого нет в
        // книге — «Незнакомый» и первое из имени или ника. Групповой звонок
        // зовётся своим названием.
        peer = callPeer?.second ?: callDesk.callHost.peer,
        stranger = callPeer?.first == true,
        // Цвет имени: заблокированный — красный, незнакомый «цветом» — светло-оранжевый.
        peerTint = callDesk.callHost.peerUserId.takeIf { callPeer != null }?.let { id ->
            when {
                bookDesk.blockedId(id) -> Tima.colors.alarm
                bookDesk.strangerId(id) && bookDesk.bookStateForChats.view.stranger == io.tima.domain.chat.StrangerLook.Tinted -> Tima.colors.activity
                else -> null
            }
        },
        peerPhone = callPeerPhone,
        peerFace = callPeerFace,
        incoming = callDesk.callHost.incoming,
        peerRinging = callDesk.callHost.delivered,
        seconds = callDesk.callHost.seconds,
        // Лента событий и обе картинки. Дорожки приходят потоками, а не
        // полем состояния: состояние сравнивается на равенство при каждой
        // перерисовке, а у живой дорожки равенства нет.
        events = callDesk.callHost.events,
        // Номер набора в забеге — им два телефона сверяются между собой.
        // Показываем только при включённом стенде: обычному звонку это
        // ничего не говорит.
        // Полоса появляется только при нажатой «Начать прогон»: не нажата —
        // звонок обычный, и номер прогона над лентой событий говорил бы о
        // замере, которого нет.
        bench = if (callDesk.benchState.armed && callDesk.benchState.total > 0) {
            BenchLine(
                at = callDesk.benchState.at,
                total = callDesk.benchState.total,
                preset = callDesk.benchState.preset.name,
                last = callDesk.benchState.samples.lastOrNull(),
                speakerOff = callDesk.benchState.speakerOff,
            )
        } else {
            null
        },
        remoteVideo = callDesk.callHost.remoteVideo.collectAsState().value,
        // Широкий формат: видео собеседника — в области 3, здесь кнопки и своё
        // окошко (заказчик 2026-09-26). На телефоне области 3 нет — всё здесь.
        remoteHere = LayoutLocal.current.phone,
        localVideo = callDesk.callHost.localVideo.collectAsState().value,
        // «Пожаловаться» (ПЛАН-(В)-ВИДЕО.md В7, В8): кадр собеседника — в момент
        // нажатия, отчёт — о звонках, текст пишет человек.
        onEventAction = { action ->
            if (action == io.tima.core.call.CallAction.Report) {
                scope.launch {
                    val frame = callDesk.callHost.remoteFrame()?.let { io.tima.core.media.reportJpeg(it) }
                    settingsDesk.problemPhotos = listOfNotNull(frame?.let { io.tima.feature.shell.ProblemPhoto("image/jpeg", it, fromCall = true) })
                    settingsDesk.problemKind = io.tima.feature.shell.ProblemKind.Calls
                    settingsDesk.problemDraft = ""
                    navDesk.cameFrom = Origin(Window.Call)
                    where = Where.Settings(SettingsItem.PROBLEM)
                }
            } else {
                callDesk.callHost.act(action)
            }
        },
        // Жест берётся тот же, что у остальных окон, и вешается ЗДЕСЬ:
        // у пяти настоящих окон он живёт в их оправе, а окно 0 рисуется
        // голым — оправы с шапкой и вкладками у звонка нет. Без этой
        // строки окно 0 было окном, из которого нельзя выйти пальцем
        // (живой прогон 2026-09-20, ЗВ2). С 2026-10-08 — только на области
        // картинки и аватара, как у окон на содержимом: кнопки и переключатели
        // внизу свайпом меняются сами.
        swipeArea = Modifier.windowSwipe(
            onLeft = { switchWindow(InSide.Next) },
            onRight = { switchWindow(InSide.Previous) },
            // В картинке свои горизонтальные жесты (ряд участников, рамка
            // своего видео) — окно решает после них, как и прежде.
            beforeContent = false,
        ),
        // «Принять» гасит строку звонка и мелодию сразу, не дожидаясь ленты.
        // Нет движка (ПК без `livekit_ffi.dll`) — нет и кнопки: принять нечем,
        // и обещать это нельзя (ПК0).
        onAccept = if (callDesk.callHost.possible) {
            {
                callDesk.callHost.state.callId.takeIf { it.isNotEmpty() }?.let { assembled.notices.callOver(it) }
                callDesk.callHost.accept()
            }
        } else {
            null
        },
        onDecline = callDesk.callHost::hangUp,
        onHangUp = callDesk.callHost::hangUp,
        onMicrophone = callDesk.callHost::microphone,
        onCamera = callDesk.callHost::camera,
        onSpeaker = callDesk.callHost::speaker,
        onSwitchCamera = callDesk.callHost::switchCamera,
        // Групповой — сетка участников, «👥» — журнал звонка (ГЗ4, ГЗ6).
        group = groupStage,
        onCallAgain = if (callDesk.callHost.possible) callDesk.callHost::again else null,
        redialVideo = callDesk.callHost.video,
        onRedialKind = callDesk.callHost::redialAs,
        onClose = {
            callDesk.callHost.close()
            navigator.leaveCall()
        },
        // Окно разговора (ПЛАН-(ЗН)): вид один — на двоих и в групповом (ЗН9).
        fresh = callDesk.callLook.let { look ->
            io.tima.feature.call.FreshCall(
                onMinimize = {
                    Journal.note(LogCode.CALL, "окно звонка свёрнуто")
                    navigator.enter(Window.Phone, Via.Minimize)
                    navDesk.windowTabs.choose(Window.Phone, WindowTab.Chats)
                },
                onSaveTraffic = callDesk.callHost::saveTraffic,
                onScreenShare = if (callDesk.callHost.screenShareable) callDesk.callHost::screenShare else null,
                crop = if (look?.adapt == true) callDesk.callHost.crop else null,
                onCrop = callDesk.callHost::cropCamera,
                filters = callDesk.callHost.filters.takeIf { callDesk.callHost.filterable },
                filterSection = callDesk.filterSection,
                onFilterSection = { section ->
                    scope.launch { runCatching { environment.settings.put(io.tima.core.call.CallFilterKeys.SECTION, section.key) } }
                },
                zoom = io.tima.feature.call.CallZoom(
                    phone = !callDesk.pcZoom,
                    step = callDesk.zoomSaved.first,
                    hand = callDesk.zoomSaved.second,
                    crop = callDesk.callHost.crop,
                    onStep = { z ->
                        Journal.note(LogCode.CALL, "увеличение изображения выбрано", "ступень" to z, "где" to "звонок")
                        scope.launch { environment.settings.put(io.tima.core.call.CallLookKeys.ZOOM, io.tima.core.call.CameraCrop.label(z)) }
                        callLive.zoomNow(io.tima.core.call.CallLookKeys.preset(z, callDesk.zoomSaved.second))
                    },
                    onHand = { h ->
                        Journal.note(LogCode.CALL, "рука для увеличения выбрана", "рука" to io.tima.core.call.CallLookKeys.code(h), "где" to "звонок")
                        scope.launch { environment.settings.put(io.tima.core.call.CallLookKeys.HAND, io.tima.core.call.CallLookKeys.code(h)) }
                        callLive.zoomNow(io.tima.core.call.CallLookKeys.preset(callDesk.zoomSaved.first, h))
                    },
                    onCrop = { c ->
                        scope.launch { environment.settings.put(io.tima.core.call.CallLookKeys.PC_CROP, io.tima.core.call.CallLookKeys.pcCropCode(c)) }
                        callLive.zoomNow(c)
                    },
                ),
                onFilters = { next, final ->
                    callDesk.callHost.applyFilters(next)
                    if (final) {
                        Journal.note(LogCode.CALL, "фильтры выбраны", "что" to next.describe())
                        scope.launch {
                            runCatching { io.tima.core.call.CallFilterKeys.write(next).forEach { (k, v) -> environment.settings.put(k, v) } }
                        }
                    }
                },
            )
        },
        ownCrop = callDesk.callHost.crop,
    )
}

/** Окно `Window.Phone` в колонке каркаса — перенесено из `App` дословно (ПЛАН-(РК) РК8). */
@Composable
internal fun AppCore.PhoneWindowRoute(
    accountsDesk: AccountsDesk,
    bookDesk: BookDesk,
    callDesk: CallDesk,
    chatsDesk: ChatsDesk,
    navDesk: NavDesk,
    sociumDesk: SociumDesk,
    chatSections: List<SectionTab>,
    switchWindow: (InSide) -> Unit,
) {
    val wordsNow = Tima.words
    PhoneWindow(
        tagOf = { chat ->
            callDesk.callGroupsTtl[chat.chatId]?.let { wordsNow.groupCall.ttl(((it - msNow()) / 3_600_000L).toInt().coerceAtLeast(0)) }
        },
        tab = navDesk.phoneTab,
        onTab = { navDesk.phoneTab = it },
        myUserId = session.userId,
        callsState = callDesk.callsState,
        // Имя и лицо в журнале — тем же механизмом, что везде (Д14): сервер
        // знает только `user_id`, а «Аня Борисова» живёт в книге.
        // У группового — создатель звонка: его имя и телефон в строке (2026-10-08).
        personOfCall = { record -> bookDesk.personOfId(if (record.group) record.initiatorId else record.other(session.userId)) },
        kindOfCall = { record -> bookDesk.kindOfId(if (record.group) record.initiatorId else record.other(session.userId)) },
        kindOfChat = { chat -> chat.peerId?.takeIf { chat.kind == ChatKind.Personal }?.let(bookDesk.kindOfId) ?: io.tima.feature.chat.PersonKind.Known },
        faceOfCall = { record -> people.picture(record.other(session.userId)) },
        // Повтор звонит ТЕМ ЖЕ видом, каким звонили тогда (Ж6). Кнопка,
        // молча звонящая голосом вместо видео, выглядит поломкой ровно один
        // раз — а потом ей перестают верить.
        // Строка группового звонка (заказчик 2026-10-08): аватар создателя с «ГЗ».
        groupCallOf = { record ->
            if (record.group) io.tima.feature.chat.GroupCallLine(face = bookDesk.creatorFaceOf(record.initiatorId)) else null
        },
        // Нажали на строку группового: чат звонка, а его нет — «Чат удалён».
        onOpenGroupCall = { record ->
            val chat = chatsDesk.listState.chats.firstOrNull { it.chatId == record.groupId }
            if (chat == null) callDesk.callsNote = wordsNow.groupCall.chatDeleted
            else where = Where.Chat(chat.chatId, chat.title)
        },
        callsNote = callDesk.callsNote,
        onCallAgain = if (callDesk.callHost.possible) {
            { record ->
                // Кнопка группового: автору — повторить звонок, участнику — войти в
                // идущий; чата нет — то же «Чат удалён», что у строки.
                if (record.group) {
                    val chat = chatsDesk.listState.chats.firstOrNull { it.chatId == record.groupId }
                    if (chat == null) {
                        callDesk.callsNote = wordsNow.groupCall.chatDeleted
                    } else {
                        callDesk.groupDesk.again(
                            record.groupId, chatsDesk.groupTitleOf(record.groupId), record.video,
                            mine = record.initiatorId == session.userId,
                        ) { callDesk.callsNote = it }
                    }
                } else {
                    val id = record.other(session.userId)
                    val name = bookDesk.personOfId(id).line(bookDesk.bookState.view.look(), PERSON_FIRST_LINE).orEmpty()
                    callDesk.callPerson(id, name, record.video)
                }
            }
        } else {
            null
        },
        // Открыли «Звонки» — число вкладки обнуляется (ЖУ6): сущностей для
        // просмотра там нет, всё и так увидели.
        onOpenedCalls = { callDesk.callsLog.opened() },
        // Снять уведомления «Звонков» — когда вкладку увидели, а не мельком (2026-10-20).
        onCallsSeen = { assembled.notices.callsViewed() },
        noticeCounts = chatsDesk.noticeCounts,
        // Имя пользователя и ник у контактов — со справочника, пачкой по разу.
        personOf = bookDesk.personOfBook,
        // Картинка аватара — по карточке справочника, приезжает потоком.
        faceOf = { entry -> entry.userId?.let { people.picture(it) } },
        // ТОЛЬКО личные. Группы ушли на свою вкладку окна 5 — решение
        // заказчика 2026-09-17; до него они стояли здесь вперемешку с
        // личными, и это было временным размещением, записанным в
        // `ИНТЕРФЕЙС/04-социум/ФУНКЦИОНАЛ.md`.
        // Только личные. Группы звонка ушли во вкладку «Звонки» строкой с «ГЗ»
        // (заказчик 2026-10-08: в «Чатах» они раздвоились).
        // Запомнено: новый объект на каждую перерисовку окна не давал пропустить
        // ни одного экрана «Телефона» (Redmi A3, 2026-10-08).
        list = remember(chatsDesk.listState) { chatsDesk.listState.copy(chats = chatsDesk.listState.personal) },
        // Ники — со справочника: в книге их нет, а искать по ним надо
        // (Л19). У человека без номера ник — единственное, чем его найти.
        book = remember(bookDesk.bookState, peopleCards) {
            bookDesk.bookState.copy(
                nicks = peopleCards.mapNotNull { (id, card) -> card.nick?.let { id to it } }.toMap(),
            )
        },
        onSearchInBook = bookDesk.book::changedSearch,
        personOfChat = bookDesk.personOfChat,
        faceOfChat = bookDesk.faceOfChat,
        callGroupOf = callDesk.callGroupOf,
        receiptOfChat = { chat -> chatsDesk.liveReceipts[chat.chatId] },
        typingOfChat = { chat -> (chatsDesk.liveTyping[chat.chatId] ?: 0) > chatsDesk.liveTick },
        mutedKeys = sociumDesk.mutedAll,
        onOpen = { where = Where.Chat(it.chatId, it.title) },
        // Открыть можно только того, кто в TIMa: у остальных переписки нет
        // и завести её не из чего — им «Пригласить».
        onOpenPerson = { person ->
            val id = person.userId
            if (id != null) {
                where = Where.Chat(bookDesk.openPersonalChat(id, person.name, person.phone, "контакты"), person.name)
            }
        },
        // «Написать» — поиск по нику или телефону, как «Новый контакт» (заказчик 2026-10-24, 5а#).
        onNew = {
            bookDesk.findPurpose = io.tima.feature.chat.FindPurpose.Write
            bookDesk.newContact = true
        },
        onSettings = navDesk.toSettings,
        onSwitchWindows = { accountsDesk.windowSwitcher = true },
        onNeighbourWindow = switchWindow,
        onView = { bookDesk.bookView = true },
        onToggleSection = bookDesk.book::openedSection,
        onChooseSection = bookDesk.book::choseSection,
        onSections = { bookDesk.sectionsScreen = true },
        sectionOfChat = bookDesk.sectionOfChat,
        newInSection = bookDesk.newInSection,
        chatSections = chatSections,
        chatSection = bookDesk.chatSection,
        onChooseChatSection = { bookDesk.chatSection = it },
        onAddContact = {
            bookDesk.findPurpose = io.tima.feature.chat.FindPurpose.Contact
            bookDesk.newContact = true
        },
        onNewCall = if (callDesk.callHost.possible) ({
            bookDesk.findPurpose = io.tima.feature.chat.FindPurpose.Call
            bookDesk.newContact = true
        }) else null,
        // Аватар в строке книги ведёт на личную страницу; остальная строка —
        // в переписку. Того, кого нет в TIMa, открывать нечем: страница
        // принадлежит аккаунту, а не номеру.
        onFacePerson = { entry -> entry.userId?.let { where = Where.Person(it) } },
        onFaceUser = { id -> where = Where.Person(id) },
        // Строка «Звонков» — переписка; имя — из книги, если человек в ней есть.
        onOpenUser = { id ->
            val entry = bookDesk.bookState.all.firstOrNull { it.userId == id }
            where = Where.Chat(bookDesk.openPersonalChat(id, entry?.name, entry?.phone, "звонки"), entry?.name)
        },
        // Звонок из строки книги. Только тому, у кого есть аккаунт: остальным
        // звонит системный набиратель из подокна «Пригласить», и это другой
        // звонок (ЗВ13).
        onCallPerson = if (callDesk.callHost.possible) {
            { entry ->
                entry.userId?.let { peerId ->
                    callDesk.callPerson(peerId, bookDesk.personOfBook(entry).line(bookDesk.bookState.view.look(), PERSON_FIRST_LINE).orEmpty(), false)
                }
            }
        } else {
            null
        },
        // Видеозвонок оттуда же и тем же путём — разница в одном доводе
        // `video` (Ж3, решение заказчика 2026-09-23). Своего пути у него
        // нет и быть не должно: два способа завести звонок разошлись бы
        // на первой же правке одного из них.
        onVideoCallPerson = if (callDesk.callHost.possible) {
            { entry ->
                entry.userId?.let { peerId ->
                    callDesk.callPerson(peerId, bookDesk.personOfBook(entry).line(bookDesk.bookState.view.look(), PERSON_FIRST_LINE).orEmpty(), true)
                }
            }
        } else {
            null
        },
        onInvite = { bookDesk.inviting = it },
        onOpenedContacts = bookDesk.book::refresh,
        // ── КНОПКА РАЗРЕШЕНИЯ НАЗЫВАЕТ СЕБЯ (Л1) ────────────────
        //
        // Путь спрашивается у платформы при составе, а не в момент
        // нажатия: надпись обязана быть верной ДО того, как нажали.
        // `None` — телефонной книги нет вовсе, и кнопки тогда нет.
        onAllowContacts = if (contactsAccessWay() == ContactsAccessWay.None) {
            null
        } else {
            { askContactsAccess { granted -> if (granted) bookDesk.book.refresh() } }
        },
        allowInSettings = contactsAccessWay() == ContactsAccessWay.Settings,
        // Сверка по требованию (Л2). На ПК сверять неоткуда — кнопки нет.
        onRefreshContacts = if (contactsAccessWay() == ContactsAccessWay.None) {
            null
        } else {
            // «Обновить» спрашивает снова, даже если от просьбы отказались.
            bookDesk.book::askAgain
        },
        onRefuseContacts = if (contactsAccessWay() == ContactsAccessWay.None) null else bookDesk.book::refusePermission,
    )
}

/** Окно `Window.Social` в колонке каркаса — перенесено из `App` дословно (ПЛАН-(РК) РК8). */
@Composable
internal fun AppCore.SocialWindowRoute(
    accountsDesk: AccountsDesk,
    catalogDesk: CatalogDesk,
    chatsDesk: ChatsDesk,
    navDesk: NavDesk,
    sociumDesk: SociumDesk,
    wallDesk: WallDesk,
    switchWindow: (InSide) -> Unit,
    timaLink: (String) -> Boolean,
) {
    // Вход в «Социум» каналы больше не дочитывает (заказчик 2026-11-30, «1а#»; ОУ решение 7 отменено): число
    // канала держится в строке и на окне, пока не увидели его ленту.
    // Списки обновляются при входе в окно: возвращаясь из группы, человек
    // должен видеть её на месте, а не прежний снимок.
    LaunchedEffect(Unit) { sociumDesk.social.refresh() }
    // Раздел группы — из местной базы (`chats.section_id`); сервер разделов
    // не знает. Группы без строки в базе — общий раздел.
    val sectionOfGroup: (String) -> String = { id ->
        chatsDesk.listState.groups.firstOrNull { it.chatId == id }?.sectionId.orEmpty()
    }
    // Тот же журнал уведомлений, что у строк (ЖУ2), — не `unread` базы.
    val freshInCatalog: (String) -> Int = { key ->
        val id = if (key == COMMON_SECTION) "" else key
        val everyone = key.isEmpty() || key == ALL_SECTION
        chatsDesk.listState.groups.count { chatsDesk.noticeCounts.chat(it.chatId, null) > 0 && (everyone || it.sectionId == id) }
    }
    val catalogTabs = sectionTabs(catalogDesk.communityShelves, catalogDesk.communityCommon, Tima.words.book)
    // Поиск сущностей (ПЛАН-(СЦ) §1.22; заказчик 2026-12-09: «П1 а, П2 а, П3 а, П4 а»): кнопка поиска шапки —
    // поле над «Каталогом» с видом; свои — с устройства, остальное — с сервера после паузы в наборе.
    // Вставили ссылку TIMA — открываем её сразу.
    var socialSearching by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var searchKind by remember { mutableStateOf(io.tima.domain.chat.SearchKind.All) }
    var searchFound by remember { mutableStateOf<List<io.tima.domain.chat.EntitySearchHit>?>(null) }
    var searchOffline by remember { mutableStateOf(false) }
    LaunchedEffect(searchQuery, searchKind, socialSearching) {
        searchFound = null
        searchOffline = false
        val q = searchQuery.trim()
        if (!socialSearching || q.length < 2) return@LaunchedEffect
        if (io.tima.domain.chat.EntityInvites.isOwn(q)) {
            Journal.note(LogCode.NAV, "поиск социума", "итог" to "ссылка")
            if (timaLink(q)) {
                searchQuery = ""
                return@LaunchedEffect
            }
        }
        kotlinx.coroutines.delay(SEARCH_PAUSE_MS)
        val hits = network.invites.searchEntities(q, searchKind)
        Journal.note(LogCode.NAV, "поиск социума", "найдено" to (hits?.size ?: -1))
        searchOffline = hits == null
        searchFound = hits
    }
    SocialWindow(
        onSwitchWindows = { accountsDesk.windowSwitcher = true },
        onSearch = {
            socialSearching = !socialSearching
            if (socialSearching) navDesk.socialTab = io.tima.feature.shell.WindowTab.Catalogue else searchQuery = ""
            Journal.note(LogCode.NAV, "поиск социума", "открыт" to socialSearching)
        },
        onSettings = navDesk.toSettings,
        onNeighbourWindow = switchWindow,
        onCatalogView = { catalogDesk.communityViewSheet = true },
        tab = navDesk.socialTab,
        onTab = { navDesk.socialTab = it },
        countOf = { t -> if (t == io.tima.feature.shell.WindowTab.Friends) wallDesk.friendsState.newCount else 0 },
        // Полоса разделов (В/Г) — только в виде «полоса» и когда есть что выбирать.
        catalogRow = if (!catalogDesk.communityView.folders && catalogDesk.communityShelves.isNotEmpty()) {
            {
                SectionsRow(
                    tabs = catalogTabs,
                    chosen = catalogDesk.catalogSection,
                    icons = catalogDesk.communityView.icons,
                    onPick = { catalogDesk.catalogSection = it },
                    newIn = freshInCatalog,
                )
            }
        } else {
            null
        },
        catalog = {
            if (socialSearching) {
                val mineHits = remember(sociumDesk.socialState) {
                    sociumDesk.socialState.mine.map { g ->
                        io.tima.domain.chat.EntitySearchHit(sociumDesk.typeOf("group", g.groupId), g.groupId, g.title)
                    } + sociumDesk.socialState.channels.map { c ->
                        io.tima.domain.chat.EntitySearchHit(sociumDesk.typeOf("channel", c.channelId), c.channelId, c.title)
                    } + sociumDesk.socialState.communities.map { m ->
                        io.tima.domain.chat.EntitySearchHit(sociumDesk.typeOf("community", m.communityId), m.communityId, m.title)
                    }
                }
                io.tima.feature.group.EntitySearchPanel(
                    query = searchQuery,
                    onQuery = { searchQuery = it },
                    kind = searchKind,
                    onKind = { searchKind = it },
                    mine = io.tima.domain.chat.mineMatching(mineHits, searchQuery, searchKind),
                    found = searchFound,
                    offline = searchOffline,
                    picture = { k, id -> sociumDesk.entityAvatars["$k:$id"]?.let { "tima-media://$it" } },
                    onOpen = { hit ->
                        Journal.note(LogCode.NAV, "поиск социума", "открыта" to hit.type.kind.wire)
                        where = Where.Showcase(hit.type.kind.wire, hit.id, hit.title)
                    },
                )
                return@SocialWindow
            }
            CatalogTab(
                state = sociumDesk.socialState,
                lookOf = sociumDesk.sociumLook,
                ownColor = catalogDesk.communityView.ownColor?.let { androidx.compose.ui.graphics.Color(it.toULong() shl 32) },
                list = catalogDesk.communityView.listLook(),
                // Канал — пока окном «Описание» с его записями уровня 0; лента канала — К5.
                onOpenChannel = { ch -> where = Where.ChannelFeed(ch.channelId, ch.title) },
                // Число строки — по сообщениям, из вершины сервера (ПЛАН-(СЦ) §1.19, 3).
                countOf = { groupId -> sociumDesk.sociumTops["group:$groupId"]?.unread ?: 0 },
                onOpen = { where = Where.Chat(it.groupId, it.title) },
                onNew = { where = Where.NewGroup },
                onOpenCommunity = { where = Where.Community(it) },
                onShowcase = { k, id, t -> where = Where.Showcase(k, id, t) },
                // Разделы каталога — набор сообществ по «Виду» каталога.
                layout = { groups, line ->
                    CatalogSectioned(
                        groups = groups,
                        line = line,
                        view = catalogDesk.communityView,
                        sections = catalogDesk.communityShelves,
                        // Группа — её раздел в базе (`chats.section_id`); канал и сообщество — в настройках
                        // устройства (ПЛАН-(ВС) 15): переписки у них нет.
                        sectionOf = { entry ->
                            when (entry) {
                                is io.tima.feature.group.CatalogEntry.Group -> sectionOfGroup(entry.group.groupId)
                                else -> sociumDesk.entitySections[entry.key].orEmpty()
                            }
                        },
                        chosen = catalogDesk.catalogSection,
                        onChoose = { catalogDesk.catalogSection = it },
                        collapsed = catalogDesk.catalogCollapsed,
                        onToggle = { id ->
                            catalogDesk.catalogCollapsed = if (id in catalogDesk.catalogCollapsed) catalogDesk.catalogCollapsed - id else catalogDesk.catalogCollapsed + id
                        },
                        freshIn = freshInCatalog,
                        onSections = { catalogDesk.communitySectionsScreen = true },
                        common = catalogDesk.communityCommon,
                    )
                },
            )
        },
        // Лента друзей вместо карточек групп (10а): карточка стала событием «создал / вступил» с
        // «Попроситься»; записи — стилем ленты канала, над записью — чья Стена и что сделал(а).
        friends = {
            LaunchedEffect(Unit) { wallDesk.friendsFeed.refresh() }
            LaunchedEffect(wallDesk.friendsState.entries) {
                people.want(wallDesk.friendsState.entries.flatMap { listOf(it.wallOwner, it.authorId) }.filter { it.isNotBlank() }.distinct())
                wallDesk.friendsFeed.seenAll()
            }
            val youWord = Tima.words.socium.you
            io.tima.feature.chat.WallScreen(
                entries = wallDesk.friendsState.entries.map { e -> wallDesk.wallReactions[e.postId]?.let { e.copy(reactions = it) } ?: e },
                loaded = wallDesk.friendsState.loaded,
                friends = true,
                nameOf = { uid ->
                    if (uid == session.userId) youWord
                    else peopleCards[uid]?.line(PersonLook.DEFAULT, PERSON_FIRST_LINE)?.takeIf { it.isNotBlank() } ?: uid.take(8)
                },
                trouble = wallDesk.friendsState.trouble,
                onCloseTrouble = wallDesk.friendsFeed::troubleDismissed,
                onEmotions = { e -> wallDesk.friendsRate = e },
                onComments = { e -> if (e.channelId.isNotBlank() && (!e.commentsClosed || e.comments > 0)) where = Where.Comments(e.channelId, e.postId) },
                onOpenOriginal = { e ->
                    where = if (e.refKind == "channel") Where.ChannelFeed(e.refContainerId, e.sourceTitle, jumpTo = e.refMessageId)
                    else Where.Chat(e.refContainerId, e.sourceTitle, jumpTo = e.refMessageId)
                },
                onOpenGroup = { e -> where = Where.Chat(e.eventGroupId, e.eventGroupTitle) },
                onAsk = { e -> wallDesk.friendsFeed.ask(e.eventGroupId); Journal.note(LogCode.NAV, "попроситься из ленты друзей") },
                asked = wallDesk.friendsState.asked,
                onOwner = { uid -> where = Where.Person(uid) },
            )
            wallDesk.friendsRate?.let { e ->
                val before = wallDesk.wallReactions[e.postId] ?: e.reactions
                io.tima.feature.chat.EmotionSheet(
                    reactions = before,
                    onPick = { em ->
                        wallDesk.wallReactions[e.postId] = before.with(em)
                        scope.launch {
                            val after = network.reactions.react("channel", e.channelId, e.postId, em)
                            wallDesk.wallReactions[e.postId] = after ?: before
                        }
                    },
                    onClose = { wallDesk.friendsRate = null },
                )
            }
        },
    )
}

/** Окно `Window.Media` в колонке каркаса — перенесено из `App` дословно (ПЛАН-(РК) РК8). */
@Composable
internal fun AppCore.MediaWindowRoute(
    accountsDesk: AccountsDesk,
    navDesk: NavDesk,
    switchWindow: (InSide) -> Unit,
) {
    MediaWindow(
        onSwitchWindows = { accountsDesk.windowSwitcher = true },
        onSearch = {},
        onSettings = navDesk.toSettings,
        onNeighbourWindow = switchWindow,
    )
}

/** Окно `Window.Activity` в колонке каркаса — перенесено из `App` дословно (ПЛАН-(РК) РК8). */
@Composable
internal fun AppCore.ActivityWindowRoute(
    accountsDesk: AccountsDesk,
    bookDesk: BookDesk,
    navDesk: NavDesk,
    pointersDesk: PointersDesk,
    sociumDesk: SociumDesk,
    lookUpPointers: (List<io.tima.domain.chat.Pointer>) -> Unit,
    openPointer: (io.tima.domain.chat.Pointer) -> Unit,
    pointerAuthorOf: (ChatLine) -> String?,
    pointerEntities: List<io.tima.feature.chat.PointerEntity>,
    pointerLineOf: (io.tima.domain.chat.Pointer) -> ChatLine,
    switchWindow: (InSide) -> Unit,
) {
    ActivityWindow(
        // «Ответы» — ленты с сущностями (ПЛАН-(СЦ) §1.9, СЦ15): забираются при входе в «Общение».
        answers = {
            var rows by remember { mutableStateOf<List<io.tima.domain.chat.ThreadRow>?>(null) }
            // Ответы на мои комментарии (ПЛАН-(КВ), решение 8) — первыми; перечитываются по событию.
            var replies by remember { mutableStateOf<List<io.tima.domain.chat.CommentReplyRow>>(emptyList()) }
            var names by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
            // «Ответы просмотрены до» (заказчик 2026-12-09, 1а#) — на устройстве, сервер не трогается: что
            // пришло позже, новое. На этот заход новое считается по прежней отметке; новая — время последнего
            // увиденного ответа (часы сервера, не телефона), пишется при уходе с вкладки.
            var seenMs by remember { mutableStateOf(Long.MAX_VALUE) }
            LaunchedEffect(Unit) {
                seenMs = runCatching { environment.settings.all().first()[ANSWERS_SEEN_KEY]?.toLongOrNull() }.getOrNull() ?: 0L
            }
            val latestReply by rememberUpdatedState(replies.maxOfOrNull { it.atMs } ?: 0L)
            DisposableEffect(Unit) {
                onDispose {
                    val mark = latestReply
                    if (mark > 0) scope.launch { runCatching { environment.settings.put(ANSWERS_SEEN_KEY, mark.toString()) } }
                }
            }
            LaunchedEffect(Unit) { rows = network.threads.mine() ?: emptyList() }
            LaunchedEffect(sociumDesk.commentPing) {
                val got = assembled.groupAnswers.list() ?: return@LaunchedEffect
                replies = got
                for ((k, list) in got.filter { it.entityId !in names }.groupBy { it.kind }) {
                    val kind = io.tima.domain.chat.EntityKind.entries.firstOrNull { it.wire == k } ?: continue
                    val ids = list.map { it.entityId }.distinct()
                    names = names + (runCatching { network.invites.titles(kind, ids) }.getOrNull() ?: emptyMap())
                }
            }
            io.tima.feature.group.AnswersList(
                rows,
                time = { ms -> if (ms > 0) sociumTime(ms) else "" },
                onOpen = { row ->
                    Journal.note(LogCode.NAV, "ответы: лента", "вид" to row.kind.wire)
                    where = Where.Thread(row.kind.wire, row.entityId, row.title)
                },
                replies = replies,
                seenMs = seenMs,
                replyTitle = { r -> names[r.entityId] ?: r.entityId.take(8) },
                replyAuthor = { r -> bookDesk.bookState.all.firstOrNull { it.userId == r.authorId }?.name.orEmpty() },
                // Аватар — страница сущности, как в «Социуме» (заказчик 2026-12-09).
                onPage = { k, id, t -> where = Where.Showcase(k, id, t) },
                picture = { k, id -> sociumDesk.entityAvatars["$k:$id"]?.let { "tima-media://$it" } },
                // Вид сущности — как в «Социуме»: замок у секретной (живьём 297: у всех стоял шар).
                type = sociumDesk.typeOf,
                // Строка — одна на сущность (2026-12-09); нажатие — все её ответы, последний сверху.
                onReply = { r ->
                    Journal.note(LogCode.NAV, "ответы: ответы в сущности", "вид" to r.kind)
                    where = Where.EntityReplies(r.kind, r.entityId, names[r.entityId].orEmpty())
                },
            )
        },
        onSwitchWindows = { accountsDesk.windowSwitcher = true },
        onSearch = {},
        onSettings = navDesk.toSettings,
        onNeighbourWindow = switchWindow,
        onPointersView = { pointersDesk.pointerViewSheet = true },
        pointersRow = {
            SectionsRow(
                tabs = sectionTabs(pointersDesk.pointerShelves, pointersDesk.pointerCommon, Tima.words.book),
                chosen = pointersDesk.pointerSection,
                icons = pointersDesk.pointerView.icons,
                onPick = { pointersDesk.pointerSection = it },
            )
        },
        pointers = {
            val opened = pointerEntities.firstOrNull { it.level == pointersDesk.pointerOpened }
            LaunchedEffect(opened?.level, opened?.pointers?.size) { opened?.let { lookUpPointers(it.pointers) } }
            io.tima.feature.chat.PointersTab(
                entities = pointerEntities,
                sections = pointersDesk.pointerShelves,
                common = pointersDesk.pointerCommon,
                section = pointersDesk.pointerSection,
                opened = pointersDesk.pointerOpened,
                onOpenEntity = { pointersDesk.pointerOpened = it },
                lineOf = pointerLineOf,
                authorOf = pointerAuthorOf,
                onJump = openPointer,
                onRemove = { list -> scope.launch { environment.picks.remove(list) } },
                onRemoveEntity = { level -> scope.launch { environment.picks.removeLevel(level) }; if (pointersDesk.pointerOpened == level) pointersDesk.pointerOpened = null },
                onMove = { list, to -> scope.launch { environment.picks.moveTo(list, to) } },
                onRepeat = pointersDesk.pointerLast?.let { last -> { openPointer(last) } },
            )
        },
    )

    // Окно стенда — временное, как и окно 0: его видно, только пока
    // включён испытательный режим. Экран чистый, всю работу держит
    // BenchStore.
}

/** Окно `Window.Bench` в колонке каркаса — перенесено из `App` дословно (ПЛАН-(РК) РК8). */
@Composable
internal fun AppCore.BenchWindowRoute(
    callDesk: CallDesk,
    switchWindow: (InSide) -> Unit,
) {
    // Наборы перечитываются при каждом открытии окна: файл могли
    // заменить с ПК, и список обязан стать тем, что задали там.
    LaunchedEffect(Unit) { callDesk.bench.reload() }
    BenchScreen(
    preset = callDesk.benchState.preset,
    presets = callDesk.benchState.presets,
    running = callDesk.benchState.running,
    samples = callDesk.benchState.samples,
    runs = callDesk.benchState.runs,
    // Изменённый набор становится текущим сразу, без «Запомнить»: прогон
    // начинают, покрутив ручки, а не сохранив их. Имя нужно только тем
    // наборам, к которым вернутся.
    inCall = callDesk.callHost.state.stage == CallStage.Connected,
    lastFile = callDesk.benchState.lastFile,
    skip = callDesk.benchState.skip,
    armed = callDesk.benchState.armed,
    onChange = callDesk.bench::choose,
    onSave = callDesk.bench::save,
    onForget = callDesk.bench::forget,
    // Порядок обязателен: прогон закрывается ДО перезахода в комнату.
    // Внутри одного прогона не бывает двух наборов, иначе в отчёт
    // попадёт одно число про минуту, где было два разных кодека.
    onApply = {
        callDesk.bench.stop()
        callDesk.callHost.applyPreset()
    },
    onArm = callDesk.bench::arm,
    onStep = callDesk.bench::step,
    onSkip = callDesk.bench::skipSeconds,
    onStop = callDesk.bench::stop,
    probing = callDesk.benchState.probing,
    probeStep = callDesk.benchState.probeStep,
    probeFile = callDesk.benchState.probeFile,
    onProbe = callDesk.bench::probe,
    speakerOff = callDesk.benchState.speakerOff,
    onSpeakerOff = callDesk.bench::speakerOff,
    // Жест тот же, что у окна 0, и по той же причине: у стенда нет оправы
    // с шапкой, а окно, из которого нельзя выйти пальцем, — не окно.
    modifier = Modifier.windowSwipe(
        onLeft = { switchWindow(InSide.Next) },
        onRight = { switchWindow(InSide.Previous) },
    ),
    )
}

/** Окно `Window.Page` в колонке каркаса — перенесено из `App` дословно (ПЛАН-(РК) РК8). */
@Composable
internal fun AppCore.PageWindowRoute(
    accountsDesk: AccountsDesk,
    navDesk: NavDesk,
    sociumDesk: SociumDesk,
    wallDesk: WallDesk,
    switchWindow: (InSide) -> Unit,
) {
    PageWindow(
        onSwitchWindows = { accountsDesk.windowSwitcher = true },
        onSearch = {},
        onSettings = navDesk.toSettings,
        onNeighbourWindow = switchWindow,
        // Стена (ПЛАН-(ОЛ) ОЛ13, заказчик 2026-12-31): вкладки «Стена · Подписки»; справа от «Стены» —
        // «⚙ Стена» с числом новых подписчиков, она открывает лист Стены.
        wallButton = {
            val state by wallDesk.page.state.collectAsState()
            io.tima.feature.shell.WallSettingsButton(state.wall?.followersNew ?: 0) { wallDesk.wallSheet = true }
        },
        // «Подписки» (ПЛАН-(ОЛ) §3.7): каналы, группы, сообщества — из списков «Социума»; друзья и подписки на
        // Стены — с сервера. Колокольчик — та же настройка уведомлений, что в описании сущности.
        subscriptions = {
            var circles by remember { mutableStateOf<WallCircles?>(null) }
            var circlesTick by remember { mutableStateOf(0) }
            var leaveAsk by remember { mutableStateOf<SubscriptionRow?>(null) }
            LaunchedEffect(circlesTick) {
                circles = loadWallCircles(network.walls)
                circles?.let { c -> people.want(c.friends.map { it.userId } + c.following) }
            }
            LaunchedEffect(Unit) { sociumDesk.social.refresh() }
            val w = Tima.words.wall
            val nameOfPerson: (String) -> String = { uid ->
                peopleCards[uid]?.line(PersonLook.DEFAULT, PERSON_FIRST_LINE)?.takeIf { it.isNotBlank() } ?: uid.take(8)
            }
            SubscriptionsTab(
                channels = sociumDesk.socialState.channels.map { c ->
                    SubscriptionRow("channel:" + c.channelId, "channel", c.channelId, c.title, Tima.words.socium.channel,
                        if (c.owner) w.ownerRole else w.subscribed, c.owner, bell = "channel:${c.channelId}" !in sociumDesk.mutedAll)
                },
                groups = sociumDesk.socialState.mine.map { g ->
                    val owner = g.myRole == io.tima.domain.chat.GroupRole.Owner
                    SubscriptionRow("group:" + g.groupId, "group", g.groupId, g.title,
                        if (g.kind == io.tima.domain.chat.GroupKind.Public) w.publicGroup else w.privateGroup,
                        if (owner) w.ownerRole else w.memberRole, owner, bell = "group:${g.groupId}" !in sociumDesk.mutedAll)
                },
                communities = sociumDesk.socialState.communities.filter { it.subscribed || it.owner }.map { m ->
                    SubscriptionRow("community:" + m.communityId, "community", m.communityId, m.title, Tima.words.socium.community,
                        if (m.owner) w.ownerRole else w.subscribed, m.owner, bell = "community:${m.communityId}" !in sociumDesk.mutedAll)
                },
                friends = circles?.friends?.map { f ->
                    SubscriptionRow("friend:" + f.userId, "friend", f.userId, nameOfPerson(f.userId),
                        w.inContacts + if (f.mutual) " · " + w.mutual else "", w.friend)
                }.orEmpty(),
                people = circles?.following?.map { uid ->
                    SubscriptionRow("person:$uid", "person", uid, nameOfPerson(uid), Tima.words.tabs.wall + " · " + w.subscription, w.subscription)
                }.orEmpty(),
                loaded = circles != null && sociumDesk.socialState.loaded,
                onAvatar = { r ->
                    where = if (r.kind == "friend" || r.kind == "person") Where.Person(r.id) else Where.Showcase(r.kind, r.id, r.title)
                },
                onOpen = { r ->
                    where = when (r.kind) {
                        "group" -> Where.Chat(r.id, r.title)
                        "channel" -> Where.ChannelFeed(r.id, r.title)
                        "community" -> Where.Showcase("community", r.id, r.title)
                        else -> Where.PersonWall(r.id, r.title)
                    }
                },
                onMute = { r, on ->
                    assembled.liveStates?.mute(r.kind, r.id, on)
                    Journal.note(LogCode.NAV, "уведомления из подписок", "вид" to r.kind, "выключены" to on)
                },
                onUnsubscribe = { r ->
                    scope.launch {
                        when (r.kind) {
                            "channel" -> network.channels.subscribe(r.id, false)
                            "community" -> network.communities.subscribe(r.id, false)
                            "person" -> network.walls?.follow(r.id, false)
                        }
                        Journal.note(LogCode.NAV, "отписаться из подписок", "вид" to r.kind)
                        sociumDesk.social.refresh()
                        circlesTick++
                    }
                },
                onLeaveGroup = { r -> leaveAsk = r },
                onRemoveFriend = { r ->
                    scope.launch {
                        // Без удаления из контактов (заказчик 2026-12-31): закрыть ему Стену, книгу не трогать.
                        network.friends.set(r.id, false)
                        Journal.note(LogCode.NAV, "убрать из друзей")
                        circlesTick++
                    }
                },
            )
            leaveAsk?.let { r -> io.tima.core.ui.ProvidePlace(io.tima.core.ui.TextPlace.MENU) {
                androidx.compose.foundation.layout.Box(
                    Modifier.fillMaxSize().background(Tima.colors.text.copy(alpha = 0.45f)).clickable { leaveAsk = null },
                    contentAlignment = androidx.compose.ui.Alignment.Center,
                ) {
                    androidx.compose.foundation.layout.Box(Modifier.padding(16.dp).clickable(enabled = false) {}) {
                        io.tima.core.ui.ConfirmPlate(
                            title = w.leaveGroup + "?", text = r.title, cancel = Tima.words.common.cancel, action = w.leaveGroup,
                            danger = true, onCancel = { leaveAsk = null },
                            onAction = {
                                leaveAsk = null
                                scope.launch {
                                    network.groups.removeMember(r.id, session.userId)
                                    Journal.note(LogCode.NAV, "выйти из группы из подписок")
                                    sociumDesk.social.refresh()
                                }
                            },
                        )
                    }
                }
            } }
        },
        // Записи — стилем ленты канала: черта со временем, плашка откликов, новые внизу; на месте
        // пальцев — корзина. Обновляется при открытии вкладки — список меняется от чужих действий.
        feed = {
            val state by wallDesk.page.state.collectAsState()
            LaunchedEffect(Unit) { wallDesk.page.refresh() }
            LaunchedEffect(state.channelId) { if (state.channelId.isNotBlank()) wallDesk.page.refreshWall() }
            val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
            val youWord = Tima.words.socium.you
            LaunchedEffect(state.entries) { people.want(state.entries.flatMap { listOf(it.authorId, it.carriedBy) }.filter { it.isNotBlank() }.distinct()) }
            val nameOf: (String) -> String = { uid ->
                if (uid == session.userId) youWord
                else peopleCards[uid]?.line(PersonLook.DEFAULT, PERSON_FIRST_LINE)?.takeIf { it.isNotBlank() } ?: uid.take(8)
            }
            val shown = state.entries.map { e -> wallDesk.wallReactions[e.postId]?.let { e.copy(reactions = it) } ?: e }
            val openOriginal: (io.tima.domain.chat.PageEntry) -> Unit = { e ->
                where = if (e.refKind == "channel") Where.ChannelFeed(e.refContainerId, e.sourceTitle, jumpTo = e.refMessageId)
                else Where.Chat(e.refContainerId, e.sourceTitle, jumpTo = e.refMessageId)
            }
            val openGroup: (io.tima.domain.chat.PageEntry) -> Unit = { e -> where = Where.Chat(e.eventGroupId, e.eventGroupTitle) }
            io.tima.feature.chat.WallScreen(
                entries = shown,
                loaded = state.loaded,
                mine = true,
                nameOf = nameOf,
                trouble = state.trouble,
                onCloseTrouble = wallDesk.page::troubleDismissed,
                pinnedPostId = state.pinnedPostId,
                // Своя запись — удаление, другой копии нет: спрашиваем (Р16); ссылка и событие — без вопроса.
                onRemove = { e -> if (e.isOwn) wallDesk.wallConfirm = e else wallDesk.page.remove(e.postId) },
                onMenu = { e -> wallDesk.wallMenu = e },
                onEmotions = { e -> wallDesk.wallRate = e },
                onComments = if (state.commentsEnabled) ({ e -> if (state.channelId.isNotBlank()) where = Where.Comments(state.channelId, e.postId) }) else null,
                onOpenOriginal = openOriginal,
                onOpenGroup = openGroup,
            )
            if (wallDesk.wallSheet) {
                io.tima.feature.chat.WallSheet(
                    settings = state.wall,
                    onClose = { wallDesk.wallSheet = false },
                    onAdd = if (wallDesk.page.canWrite && state.channelId.isNotBlank()) ({ wallDesk.wallSheet = false; wallDesk.page.openEditor() }) else null,
                    onFollowers = { wallDesk.wallSheet = false; wallDesk.page.loadFollowers(); where = Where.WallFollowers },
                    onShowTo = { wallDesk.wallSheet = false; wallDesk.wallShow = true },
                    onComments = wallDesk.page::wallComments,
                )
            }
            if (wallDesk.wallShow) {
                io.tima.feature.chat.WallShowToSheet(
                    current = state.wall?.showTo ?: io.tima.domain.chat.WallSettings.SHOW_FRIENDS,
                    onPick = { c -> wallDesk.page.showTo(c); wallDesk.wallShow = false; Journal.note(LogCode.NAV, "показывать Стену", "кому" to c) },
                    onClose = { wallDesk.wallShow = false },
                )
            }
            wallDesk.wallMenu?.let { e ->
                io.tima.feature.chat.WallRecordMenu(
                    entry = e,
                    pinned = state.pinnedPostId == e.postId,
                    onClose = { wallDesk.wallMenu = null },
                    onPin = if (e.isOwn) ({ wallDesk.page.pin(if (state.pinnedPostId == e.postId) null else e.postId); wallDesk.wallMenu = null }) else null,
                    onCopy = e.text?.takeIf { it.isNotBlank() }?.let { t -> { clipboard.setText(androidx.compose.ui.text.AnnotatedString(t)); wallDesk.wallMenu = null } },
                    onRemove = { wallDesk.wallMenu = null; if (e.isOwn) wallDesk.wallConfirm = e else wallDesk.page.remove(e.postId) },
                    onOpenOriginal = { wallDesk.wallMenu = null; openOriginal(e) },
                    onOpenGroup = { wallDesk.wallMenu = null; openGroup(e) },
                )
            }
            wallDesk.wallConfirm?.let { e ->
                io.tima.feature.chat.WallConfirmDelete(
                    onCancel = { wallDesk.wallConfirm = null },
                    onDelete = { wallDesk.page.remove(e.postId); wallDesk.wallConfirm = null; Journal.note(LogCode.NAV, "удалить свою запись Стены") },
                )
            }
            wallDesk.wallRate?.let { e ->
                val before = wallDesk.wallReactions[e.postId] ?: e.reactions
                io.tima.feature.chat.EmotionSheet(
                    reactions = before,
                    onPick = { em ->
                        wallDesk.wallReactions[e.postId] = before.with(em)
                        scope.launch {
                            val after = network.reactions.react("channel", state.channelId, e.postId, em)
                            wallDesk.wallReactions[e.postId] = after ?: before
                        }
                    },
                    onClose = { wallDesk.wallRate = null },
                )
            }
            if (state.editorOpen) {
                val settingsNow by environment.settings.all().collectAsState(initial = emptyMap())
                PageEditor(
                    wallDesk.page, state, scope,
                    cardsOn = settingsNow[LINK_CARDS_KEY] != "0",
                    linkColor = settingsNow[LINK_COLOR_KEY].orEmpty(),
                    onLinkColor = { c -> scope.launch { environment.settings.put(LINK_COLOR_KEY, c) } },
                )
            }
        },
    )
}
