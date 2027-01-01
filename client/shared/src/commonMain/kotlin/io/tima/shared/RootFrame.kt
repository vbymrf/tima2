package io.tima.shared

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.tima.core.call.CallEngine
import io.tima.core.call.CallStage
import io.tima.core.diag.Journal
import io.tima.core.diag.LogCode
import io.tima.core.notify.wire
import io.tima.core.secrets.Account
import io.tima.core.ui.Appearance
import io.tima.core.ui.Stage
import io.tima.core.ui.StageSizes
import io.tima.core.ui.Tima
import io.tima.core.ui.words
import io.tima.core.words.Language
import io.tima.domain.account.TransferAcceptStep
import io.tima.domain.account.VirtualStep
import io.tima.domain.chat.ChatLine
import io.tima.feature.call.CallVideo
import io.tima.feature.chat.SectionTab
import io.tima.feature.shell.InSide
import io.tima.feature.shell.LocalActiveCall
import io.tima.feature.shell.LoginStart
import io.tima.feature.shell.ProblemFacts
import io.tima.feature.shell.Rail
import io.tima.feature.shell.SettingsItem
import io.tima.feature.shell.Window
import io.tima.feature.shell.WindowTab
import io.tima.feature.shell.windowSwipe
import kotlin.math.roundToInt
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * **Каркас главного экрана** — всё, что `App` рисует, когда ни одно полноэкранное окно не открыто
 * (ПЛАН-(РК) РК8): ширины полос, полоса звонка, уведомление внутри приложения, ссылки TIMA и карточки
 * сущностей, раздача окружения, [Stage] с рейкой, колонкой окон и подокном, часы и замок пин-кода.
 *
 * Перенесено из `App` дословно. Вызов стоит в ней последним, ниже цепочки полноэкранных окон: пока такое
 * окно открыто, каркас не рисуется, и его состояние, как и раньше, создаётся заново после закрытия.
 * В `when` по окнам и подокнам — по строке на ветку: само содержимое лежит в маршрутах.
 */
@Composable
internal fun AppCore.Frame(
    accountsDesk: AccountsDesk,
    bookDesk: BookDesk,
    callDesk: CallDesk,
    catalogDesk: CatalogDesk,
    chatsDesk: ChatsDesk,
    eventsDesk: EventsDesk,
    navDesk: NavDesk,
    pointersDesk: PointersDesk,
    settingsDesk: SettingsDesk,
    sociumDesk: SociumDesk,
    trustDesk: TrustDesk,
    updateDesk: UpdateDesk,
    voiceDesk: VoiceDesk,
    wallDesk: WallDesk,
    accounts: List<Account>,
    appearance: Appearance,
    askSecrets: AskSecrets,
    build: Build,
    callEngine: CallEngine?,
    cardOf: (String) -> io.tima.core.secrets.AccountCard?,
    deviceSecret: ByteArray,
    diaryPolicy: AppearanceStore,
    facts: ProblemFacts,
    language: Language,
    lockOthers: List<LockAccount>,
    lockWho: io.tima.feature.auth.PinWho?,
    locked: Boolean,
    loginStart: LoginStart?,
    onAppearance: (Appearance) -> Unit,
    onExit: (() -> Unit)?,
    onLanguage: (Language) -> Unit,
    onLockCancel: (() -> Unit)?,
    onRereg: (io.tima.domain.account.PrepareRereg.Ready) -> Unit,
    onScanCode: (() -> Unit)?,
    onSignOut: () -> Unit,
    onSwitchAccount: (String) -> Unit,
    onTransferTaken: (TransferAcceptStep.Taken) -> Unit,
    onUnlocked: () -> Unit,
    onVirtualCreated: (VirtualStep.Created) -> Unit,
    pin: PinHost?,
    unsent: Map<String, Int>,
    accountCopy: BookCopySync,
    chatSections: List<SectionTab>,
    groupView: io.tima.feature.call.GroupView,
    innerPopups: InnerPopups,
    place: String,
    pointerLooks: PointerLooks,
    switchWindow: (InSide) -> Unit,
) {
    // Ширины полос, выставленные мышью (заказчик 2026-09-27), — в настройках устройства:
    // у другого ПК свой экран, синхронизировать тут нечего.
    var stageStored by remember { mutableStateOf(settingsAtStart) }
    LaunchedEffect(Unit) { environment.settings.all().collect { stageStored = it } }

    // Полоса звонка, увеличение и фильтры своего видео — ниже цепочки окон, как и раньше.
    val callLive = callDesk.rememberCallLive()
    // Смотрит ли человек на приложение (заказчик 2026-10-20): окно на экране, замка нет, окно звонка
    // не открыто. Отсюда «прочитано» и снятие уведомлений — [rememberSeen].
    val windowUp by assembled.notices.shown.collectAsState()
    val behindLock = locked && pin != null && lockWho != null && !callDesk.callHost.active
    val looking = windowUp && !behindLock && window != Window.Call
    val seenAfter by remember { environment.settings.all().map { InsideKeys.seenSeconds(it) * 1_000L }.distinctUntilChanged() }
        .collectAsState(InsideKeys.SEEN_DEFAULT * 1_000L)
    // Уведомления внутри приложения (ПЛАН-(ВУ)): эмблема в шапке окна, карточка под шапкой подокна. Корень их состояние
    // **не читает**: оно меняется на каждом переходе, и всё приложение строилось бы второй раз. Живут в [InsideLayer].
    val headerEdges = remember { io.tima.core.ui.HeaderEdges() }
    val insideNow = remember { InsideNow() }
    val insideEmblem = rememberInsideEmblem(insideNow)
    val insideSubEmblem = rememberInsideSubEmblem(insideNow) { navigator.where }
    val screenHold = io.tima.core.ui.LocalScreenHold.current
    val openInside: (io.tima.domain.chat.InAppNotice) -> Unit = { n ->
        Journal.note(LogCode.NAV, "внутри приложения: открыто", "вид" to n.kind.name)
        assembled.inside.taken(n.key)
        when (val t = n.target) {
            // Чат — поверх открытого: «назад» ведёт туда, откуда ушли, и список уведомлений там на месте.
            is io.tima.domain.chat.InAppTarget.Chat -> navigator.open(Where.Chat(t.chatId, null), Via.InApp)
            io.tima.domain.chat.InAppTarget.Calls -> {
                navigator.enter(Window.Phone, Via.InApp)
                navDesk.windowTabs.choose(Window.Phone, WindowTab.Calls)
            }
            is io.tima.domain.chat.InAppTarget.Comment -> {
                sociumDesk.commentsTop = CommentsTop(
                    kind = t.kind, entityId = t.entityId, postId = t.postId, title = n.place.orEmpty(),
                    reactions = io.tima.domain.chat.Reactions(), vote = null, count = 0, closed = false, known = false,
                )
                navigator.open(
                    Where.Comments(t.entityId, t.postId, kind = t.kind, fromShowcase = t.kind != "channel", focus = t.commentId, focusThread = t.thread),
                    Via.InApp,
                )
            }
            is io.tima.domain.chat.InAppTarget.Thread -> navigator.open(Where.Thread(t.kind, t.entityId, t.title), Via.InApp)
            is io.tima.domain.chat.InAppTarget.Group -> navigator.open(Where.Chat(t.groupId, t.title, jumpTo = t.messageId), Via.InApp)
        }
    }
    // Свои ссылки (ПЛАН-(СЦ) СЦ2): карточка приглашения — подокно «Принять / Отказаться», ссылка на сущность — её
    // страница: группа своя — переписка, чужая — «Описание»; сообщество — его страница.
    fun openEntity(kind: io.tima.domain.chat.EntityKind, id: String) {
        where = when (kind) {
            io.tima.domain.chat.EntityKind.Community -> Where.Community(id)
            io.tima.domain.chat.EntityKind.Group ->
                if (sociumDesk.socialState.mine.any { it.groupId == id }) Where.Chat(id, null) else Where.Showcase("group", id, "")
            else -> Where.Showcase(kind.wire, id, "")
        }
    }
    val timaLink: (String) -> Boolean = { url ->
        val invite = io.tima.domain.chat.EntityInvites.inviteIdOf(url)
        // Ссылка TIMA `…/e/<код или имя>` (ПЛАН-(СЦ) §1.21): своя — в браузер не уходит. Что за ключом — спрашиваем сервер;
        // нет такого (или ключ не код и не имя) — окно «Такой ссылки нет», нет связи — оно же со словами про связь.
        val key = io.tima.domain.chat.EntityInvites.linkKeyOf(url)
        when {
            invite != null -> { where = Where.Invite(invite); true }
            key != null && !io.tima.domain.chat.EntityInvites.validLinkKey(key) -> {
                Journal.note(LogCode.NAV, "ссылка на сущность", "итог" to "не код и не имя")
                where = Where.LinkMissing(url, offline = false)
                true
            }
            key != null -> {
                scope.launch {
                    when (val found = network.invites.entityByKey(key)) {
                        is io.tima.core.network.LinkLookup.Found -> {
                            Journal.note(LogCode.NAV, "ссылка на сущность", "итог" to found.kind.wire)
                            openEntity(found.kind, found.id)
                        }
                        io.tima.core.network.LinkLookup.Missing -> {
                            Journal.note(LogCode.NAV, "ссылка на сущность", "итог" to "не найдена")
                            where = Where.LinkMissing(url, offline = false)
                        }
                        io.tima.core.network.LinkLookup.Offline -> {
                            Journal.note(LogCode.NAV, "ссылка на сущность", "итог" to "нет связи")
                            where = Where.LinkMissing(url, offline = true)
                        }
                    }
                }
                true
            }
            else -> false
        }
    }
    val sociumWordsNow = Tima.words.socium
    // Сведения сущности по ссылке — с сервера один раз, пока жив корень (одна ссылка в ленте не спрашивается заново);
    // «внутри ли я» — каждый раз из списков «Социума»: подписался — кнопка сразу «Открыть».
    val cardFacts = remember { mutableMapOf<String, Triple<io.tima.core.network.LinkLookup.Found, String, Int?>>() }
    // Что уже спрашивается: в группе одна ссылка стоит в десятке сообщений, и каждая карточка спрашивала сама — восемнадцать
    // одинаковых запросов за секунду (2026-12-18). Живёт дольше карточки: прокрутка её убирает, а ответ пригодится.
    val cardLoads = remember { mutableMapOf<String, kotlinx.coroutines.Deferred<Triple<io.tima.core.network.LinkLookup.Found, String, Int?>?>>() }
    // Сбой запроса — пусто. Отмена (карточка ушла из композиции) — не сбой: она идёт дальше, и неполный ответ не
    // запоминается (живая проверка 303: отменённый запрос числа запомнился как «числа нет», карточка — без подписчиков).
    suspend fun <T> softly(block: suspend () -> T): T? = try {
        block()
    } catch (e: kotlin.coroutines.cancellation.CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }
    // Карточка сущности в пузыре переписки (заказчик 2026-12-09): вид, название, описание, число, кнопка по положению.
    // Аватар — «Описание»; карточка — сама сущность; кнопка — открыть или подписаться / вступить.
    val entityCard = remember(sociumDesk.socialState, sociumDesk.entityAvatars) {
        object : io.tima.feature.chat.EntityCardPort {
            override suspend fun info(url: String): io.tima.feature.chat.EntityCardInfo? {
                val key = io.tima.domain.chat.EntityInvites.linkKeyOf(url)
                    ?.takeIf { io.tima.domain.chat.EntityInvites.validLinkKey(it) } ?: return null
                val facts = cardFacts[key] ?: cardLoads.getOrPut(key) {
                    scope.async {
                        try {
                            (network.invites.entityByKey(key) as? io.tima.core.network.LinkLookup.Found)?.let { got ->
                                val about = if (got.secret) "" else softly { network.invites.abouts(got.kind, listOf(got.id))[got.id] }.orEmpty()
                                val count = softly { network.invites.counts(got.kind, listOf(got.id))[got.id] }
                                Triple(got, about, count).also { cardFacts[key] = it }
                            }
                        } finally {
                            cardLoads.remove(key)
                        }
                    }
                }.await() ?: return null
                val (found, about, n) = facts
                val kind = found.kind
                val type = io.tima.domain.chat.EntityType(
                    kind,
                    if (found.public) io.tima.domain.chat.EntityReach.Public else io.tima.domain.chat.EntityReach.Personal,
                    found.secret,
                )
                // Сообщество — папка: подписки на него нет, карточка его просто открывает (ADR-0054).
                val inside = kind == io.tima.domain.chat.EntityKind.Community ||
                    sociumDesk.insideOf(kind.wire, found.id) || sociumDesk.roleOf(kind.wire, found.id) != null
                return io.tima.feature.chat.EntityCardInfo(
                    kind = kind.wire, id = found.id,
                    typeLabel = io.tima.feature.group.entityLinkTitle(type, "", sociumWordsNow),
                    title = found.title,
                    about = about,
                    count = n?.let { if (kind == io.tima.domain.chat.EntityKind.Group) sociumWordsNow.membersCount(it) else sociumWordsNow.subscribersCount(it) }.orEmpty(),
                    inside = inside,
                    actionLabel = when {
                        inside -> sociumWordsNow.cardOpen
                        kind == io.tima.domain.chat.EntityKind.Group -> sociumWordsNow.cardJoin
                        else -> sociumWordsNow.cardSubscribe
                    },
                    picture = sociumDesk.entityAvatars["${kind.wire}:${found.id}"]?.let { "tima-media://$it" },
                )
            }

            override fun page(info: io.tima.feature.chat.EntityCardInfo) {
                Journal.note(LogCode.NAV, "карточка сущности", "к" to "описанию")
                where = Where.Showcase(info.kind, info.id, info.title)
            }

            override fun open(info: io.tima.feature.chat.EntityCardInfo) {
                Journal.note(LogCode.NAV, "карточка сущности", "к" to "сущности")
                where = when (info.kind) {
                    "community" -> Where.Community(info.id)
                    "group" -> if (sociumDesk.insideOf("group", info.id)) Where.Chat(info.id, info.title) else Where.Showcase("group", info.id, info.title)
                    else -> if (info.inside || sociumDesk.typeOf("channel", info.id).reach == io.tima.domain.chat.EntityReach.Public) {
                        Where.ChannelFeed(info.id, info.title)
                    } else {
                        Where.Showcase("channel", info.id, info.title)
                    }
                }
            }

            // Подписка или вступление с ответом (заказчик 2026-12-10: «нужно обновлять статус без перезахода в переписку…
            // при нажатии должна изменить цвет на серый, и если проверка прошла на подписан — сменить название»). Работа —
            // в корне: карточка, ушедшая с экрана, подписку не обрывает. После — списки «Социума» перечитываются, порт
            // пересоздаётся, карточка спрашивает сведения заново и видит «внутри».
            override suspend fun join(info: io.tima.feature.chat.EntityCardInfo): Boolean {
                Journal.note(LogCode.NAV, "карточка сущности", "действие" to info.kind)
                val done = kotlinx.coroutines.CompletableDeferred<Boolean>()
                // В группу — с вопросом и «Рассказать на Стене» (ПЛАН-(ОЛ) ОЛ15); в секретную — сразу: событий о ней нет.
                val group = cardFacts.values.firstOrNull { info.kind == "group" && it.first.id == info.id }?.first
                if (group != null && !group.secret) {
                    sociumDesk.joinAsk = JoinAsk(info.id, info.title, open = group.public, onCancel = { done.complete(false) }, onSent = { bad -> done.complete(bad == null) })
                    return done.await()
                }
                scope.launch {
                    val ok = runCatching {
                        when (info.kind) {
                            "group" -> sociumDesk.askGroup(info.id, tell = false) == null
                            else -> network.channels.subscribe(info.id, true)
                        }
                    }.getOrDefault(false)
                    Journal.note(LogCode.NAV, "карточка сущности: подписка", "вид" to info.kind, "итог" to ok.toString())
                    // Число подписчиков сменилось — сведения этой сущности перечитать.
                    if (ok) cardFacts.entries.removeAll { it.value.first.id == info.id }
                    sociumDesk.social.refresh()
                    done.complete(ok)
                }
                return done.await()
            }
        }
    }
    // Ссылка снаружи (ПЛАН-(СЦ) §1.21): система отдала `https://tim-a.ru/e/<код>` — открываем, когда цепочки
    // восстановлены и замок снят, как нажатие уведомления.
    val linkTap by LinkTaps.pending.collectAsState()
    LaunchedEffect(linkTap, navDesk.startPlace.done, locked) {
        val url = linkTap ?: return@LaunchedEffect
        if (!navDesk.startPlace.done || locked) return@LaunchedEffect
        LinkTaps.pending.value = null
        Journal.note(LogCode.NAV, "ссылка снаружи")
        timaLink(url)
    }
    CompositionLocalProvider(
        io.tima.feature.chat.LocalTimaLink provides timaLink,
        io.tima.feature.chat.LocalEntityCard provides entityCard,
        LocalLooking provides looking,
        LocalSeenAfterMs provides seenAfter,
        io.tima.core.ui.LocalHeaderEdges provides headerEdges,
        io.tima.core.ui.LocalHeaderEmblem provides insideEmblem,
        io.tima.core.ui.LocalSubwindowEmblem provides insideSubEmblem,
        LocalActiveCall provides callLive.activeCall.takeIf { callDesk.callHost.active && window != Window.Call },
        // Панель перехода (ПЛАН-(ВО) ВО2): показана по умолчанию (Р2); скрыта настройкой — пузыри в шапке (ВО3).
        // Подсказка к панели — пока не закрыли (ВО8): «Понятно» и «Настройки» помечают её показанной.
        io.tima.feature.shell.LocalWindowNavTip provides if (navDesk.layoutNav && navDesk.navTipSeen == false) {
            io.tima.feature.shell.WindowNavTip(
                onClose = {
                    Journal.note(LogCode.NAV, "подсказка", "итог" to "close")
                    scope.launch { runCatching { environment.settings.put(MainLayoutKeys.NAV_TIP, "1") } }
                },
                onSettings = {
                    Journal.note(LogCode.NAV, "подсказка", "итог" to "settings")
                    scope.launch { runCatching { environment.settings.put(MainLayoutKeys.NAV_TIP, "1") } }
                    where = Where.Settings(SettingsItem.MAIN_WINDOW)
                },
            )
        } else {
            null
        },
        // Панель скрыта — пузыри «Телефона» и «Социума» в шапке (ВО3); нажатие — окно и вкладка последнего пришедшего.
        io.tima.feature.shell.LocalHeaderNotices provides if (navDesk.layoutNav) {
            emptyList()
        } else {
            io.tima.feature.shell.HEADER_NOTICE_WINDOWS.mapNotNull { w ->
                val tabs = headerTabsOf(w)
                val n = tabs.sumOf { chatsDesk.noticeCounts.tab(it) }
                if (n == 0) {
                    null
                } else {
                    io.tima.feature.shell.HeaderNotice(w, n) {
                        val tab = chatsDesk.noticeCounts.latest(tabs)?.let { headerTabOf(w, it) }
                        navigator.enter(w, Via.HeaderNotice)
                        tab?.let { navDesk.windowTabs.choose(w, it) }
                    }
                }
            }
        },
        io.tima.feature.shell.LocalMainLayout provides navDesk.layoutOrder,
        io.tima.feature.shell.LocalWindowNav provides if (navDesk.layoutNav) {
            io.tima.feature.shell.WindowNav(
                current = window,
                windows = io.tima.feature.shell.navWindows(),
                counters = windowCounters(chatsDesk.noticeCounts, wallDesk.pageNow.wall?.followersNew ?: 0),
                onSelect = { navDesk.goToWindow(it, Via.Panel) },
            )
        } else {
            null
        },
        io.tima.feature.shell.LocalWindowTabs provides navDesk.windowTabs,
        LocalInnerPopups provides innerPopups,
    ) {
    // Групповой звонок для окна 0 и области 3 широкого формата (ГЗ4, ГЗ8).
    val groupStage = callDesk.rememberGroupStage(groupView)
    androidx.compose.foundation.layout.Box(Modifier.fillMaxSize()) {
    Stage(
        modifier = Modifier.fillMaxSize(),
        // Свайп внутри сущности (ПЛАН-(МП) М21): после содержимого — у переписки свои горизонтальные жесты (перемотка
        // голосовых, выделение текста), и решают они первыми.
        mainModifier = if (where.swipesWindows) {
            Modifier.windowSwipe(
                onLeft = { switchWindow(InSide.Next) },
                onRight = { switchWindow(InSide.Previous) },
                beforeContent = false,
            )
        } else {
            Modifier
        },
        sizes = StageSizes(
            railCaption = when (stageStored[STAGE_RAIL]) {
                RAIL_CAPTIONS -> true
                RAIL_ICONS -> false
                else -> null
            },
            column = stageStored[STAGE_COLUMN]?.toIntOrNull()?.dp,
        ),
        onSizes = { chosen ->
            scope.launch {
                chosen.railCaption?.let { environment.settings.put(STAGE_RAIL, if (it) RAIL_CAPTIONS else RAIL_ICONS) }
                chosen.column?.let { environment.settings.put(STAGE_COLUMN, it.value.roundToInt().toString()) }
            }
        },
        // Рейка есть только на широких форматах: на телефоне окна меняют подокном.
        // Решает это Стан — он и не позовёт рейку там, где её нет в раскладке.
        rail = { layout ->
            Rail(
                layout = layout,
                current = window,
                // Рейка ПК — в точку окна: с его цепочкой подокон (ПЛАН-(МП) М3).
                onSelect = { selected -> navigator.enter(selected, Via.Rail) },
                counters = windowCounters(chatsDesk.noticeCounts, wallDesk.pageNow.wall?.followersNew ?: 0),
                onSettings = navDesk.toSettings,
                inCall = callDesk.callHost.active,
                bench = callDesk.benchState.on,
                onExit = onExit?.let { { accountsDesk.closeAsked = true } },
            )
        },
        column = {
            when (window) {
                // Окно 0 — звонок. Временное: пока идёт разговор. Экран чистый, всю
                // работу держит CallHost.
                Window.Call -> CallWindowRoute(
                    bookDesk,
                    callDesk,
                    navDesk,
                    settingsDesk,
                    callLive,
                    groupStage,
                    switchWindow,
                )

                Window.Phone -> PhoneWindowRoute(
                    accountsDesk,
                    bookDesk,
                    callDesk,
                    chatsDesk,
                    navDesk,
                    sociumDesk,
                    chatSections,
                    switchWindow,
                )

                Window.Social -> SocialWindowRoute(
                    accountsDesk,
                    bookDesk,
                    catalogDesk,
                    chatsDesk,
                    navDesk,
                    sociumDesk,
                    wallDesk,
                    switchWindow,
                    timaLink,
                )

                Window.Media -> MediaWindowRoute(accountsDesk, navDesk, switchWindow)

                Window.Activity -> ActivityWindowRoute(
                    accountsDesk,
                    bookDesk,
                    navDesk,
                    pointersDesk,
                    sociumDesk,
                    wallDesk,
                    pointerLooks.lookUpPointers,
                    pointerLooks.openPointer,
                    pointerLooks.pointerAuthorOf,
                    pointerLooks.pointerEntities,
                    pointerLooks.pointerLineOf,
                    switchWindow,
                )
                Window.Bench -> BenchWindowRoute(callDesk, switchWindow)

                Window.Page -> PageWindowRoute(accountsDesk, bookDesk, navDesk, sociumDesk, wallDesk, switchWindow)
            }
        },
        // Видео собеседника на широком формате — в области 3, пока открыто окно звонка.
        // Групповой — сетка участников там же, где видео собеседника (ГЗ8: ПК).
        wideMain = if (groupStage != null && window == Window.Call && callDesk.callHost.state.stage == CallStage.Connected) {
            { io.tima.feature.call.GroupCallBody(groupStage, groupView, withSelf = false, modifier = Modifier.fillMaxSize()) }
        } else {
            callDesk.callHost.remoteVideo.collectAsState().value
                ?.takeIf { window == Window.Call }
                ?.let { remote -> { CallVideo(remote, Modifier.fillMaxSize()) } }
        },
        main = when (val current = where) {
            Where.Nothing -> null

            is Where.Transfer -> {
                { TransferRoute(current, accountsDesk, onTransferTaken) }
            }

            is Where.Ownership -> {
                { OwnershipRoute(current, sociumDesk, bookDesk) }
            }

            is Where.Voice -> {
                { VoiceRoute(current, sociumDesk, voiceDesk, bookDesk) }
            }

            is Where.Thread -> {
                { ThreadRoute(current, bookDesk) }
            }

            is Where.Appeals -> {
                { AppealsRoute(current, bookDesk) }
            }

            is Where.ChannelFeed -> {
                { ChannelFeedRoute(current, catalogDesk, chatsDesk, navDesk, sociumDesk, wallDesk) }
            }

            is Where.Roles -> {
                { RolesRoute(current, sociumDesk, bookDesk) }
            }

            is Where.Invite -> {
                { InviteRoute(current) }
            }

            is Where.EntityReplies -> {
                { EntityRepliesRoute(current, bookDesk, sociumDesk) }
            }

            is Where.LinkMissing -> {
                { LinkMissingRoute(current) }
            }

            is Where.Community -> {
                { CommunityRoute(current, catalogDesk, sociumDesk, voiceDesk) }
            }

            is Where.VoiceRooms -> {
                { VoiceRoomsRoute(current, voiceDesk) }
            }

            is Where.ManageVoice -> {
                { ManageVoiceRoute(current, voiceDesk) }
            }

            is Where.ManageComposition -> {
                { ManageCompositionRoute(current) }
            }

            is Where.Showcase -> {
                { ShowcaseRoute(current, bookDesk, navDesk, sociumDesk) }
            }

            is Where.Manage -> {
                { ManageRoute(current, sociumDesk) }
            }

            is Where.ManageMain -> {
                { ManageMainRoute(current, sociumDesk) }
            }

            is Where.Comments -> {
                { CommentsRoute(current, bookDesk, sociumDesk) }
            }

            Where.NewVirtual -> {
                { NewVirtualRoute(accountsDesk, onVirtualCreated) }
            }

            Where.SelfPage -> {
                { SelfPageRoute(accountsDesk) }
            }

            Where.Profile -> {
                { ProfileRoute(accountsDesk) }
            }

            Where.New -> {
                { NewRoute(bookDesk) }
            }

            is Where.Settings -> {
                {
                    SettingsRoute(
                        current,
                        accountsDesk,
                        bookDesk,
                        callDesk,
                        chatsDesk,
                        eventsDesk,
                        navDesk,
                        settingsDesk,
                        sociumDesk,
                        updateDesk,
                        wallDesk,
                        accounts,
                        appearance,
                        askSecrets,
                        build,
                        callEngine,
                        cardOf,
                        deviceSecret,
                        diaryPolicy,
                        facts,
                        language,
                        loginStart,
                        onAppearance,
                        onLanguage,
                        onRereg,
                        onScanCode,
                        onSignOut,
                        pin,
                        unsent,
                        accountCopy,
                    )
                }
            }

            is Where.Certify -> {
                { CertifyRoute(current, askSecrets, deviceSecret) }
            }

            is Where.Link -> {
                { LinkRoute(current, askSecrets, deviceSecret) }
            }

            is Where.Chat -> {
                {
                    ChatRoute(
                        current,
                        accountsDesk,
                        bookDesk,
                        callDesk,
                        catalogDesk,
                        chatsDesk,
                        navDesk,
                        pointersDesk,
                        settingsDesk,
                        sociumDesk,
                        trustDesk,
                        voiceDesk,
                        wallDesk,
                        callEngine,
                    )
                }
            }

            is Where.Person -> {
                { PersonRoute(current, bookDesk, callDesk) }
            }

            Where.WallFollowers -> {
                { WallFollowersRoute(bookDesk, wallDesk) }
            }

            is Where.PersonWall -> {
                { PersonWallRoute(current, bookDesk, sociumDesk, wallDesk) }
            }

            Where.NewGroup -> {
                { NewGroupRoute() }
            }

            is Where.Subscribers -> {
                { SubscribersRoute(current, sociumDesk, bookDesk, catalogDesk) }
            }

            // «Содержимое» (СЦ20) и «Управление → Сообщения» (СЦ18) — следующими этапами; входов в них пока нет.
            is Where.EntityContent -> {
                { EntityContentRoute(current, sociumDesk) }
            }

            is Where.EntitySearch -> {
                { EntitySearchRoute(current, sociumDesk) }
            }

            is Where.ManageMessages -> {
                { ManageMessagesRoute(current, sociumDesk) }
            }

            is Where.NotifySettings -> {
                { NotifySettingsRoute(current, sociumDesk) }
            }

            is Where.Members -> {
                { MembersRoute(current, bookDesk, catalogDesk, chatsDesk, sociumDesk) }
            }

            is Where.Access -> {
                { AccessRoute(current) }
            }
        },
    )
    sociumDesk.JoinAskOverlay()
    // Уведомление внутри приложения — поверх содержимого, но под часами и замком (ПЛАН-(ВУ) §4).
    InsideLayer(
        inside = assembled.inside,
        now = insideNow,
        settings = environment.settings,
        place = insidePlace(window, where),
        talk = insideTalk(where),
        move = { navigator.lastMove },
        covered = { !looking || innerPopups.top != null || screenHold?.held == true },
        cards = people.cards,
        want = people::want,
        picture = { n -> people.picture(n.who) ?: sociumDesk.entityAvatars[n.who]?.let { "tima-media://$it" } },
        edges = headerEdges,
        sub = where != Where.Nothing,
        onOpen = openInside,
    )
    // Часы — пока строится окно, в которое перешли (Э4).
    HourglassLayer(navDesk.windowAwaited)
    // Замок пин-кода (ПЛАН-(ПН)) — поверх всего, но не поверх звонка: входящий принимается без
    // пина (Р11), а пин спрашивается, когда звонок кончился.
    if (locked && pin != null && lockWho != null && !callDesk.callHost.active) {
        PinLockLayer(pin, lockWho, onUnlocked, onLockCancel, lockOthers, onSwitchAccount)
    }
    // Замок — верхнее подокно; под ним — подокна, о которых сообщили сами экраны (поиск, листы
    // переписки). Песочные часы — не подокно: они не закрываются, а уходят сами.
    ScreenMarks(
        place,
        when {
            locked && pin != null && lockWho != null && !callDesk.callHost.active -> PopupCode.PIN_LOCK
            else -> innerPopups.top ?: PopupCode.NONE
        },
    )
    }
    }
}
