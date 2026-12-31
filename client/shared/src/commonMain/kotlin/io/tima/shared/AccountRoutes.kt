package io.tima.shared

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import io.tima.core.call.CallEngine
import io.tima.core.encryption.deviceIdentityFrom
import io.tima.core.notify.BackgroundWatch
import io.tima.core.secrets.Account
import io.tima.core.ui.Appearance
import io.tima.core.words.Language
import io.tima.domain.account.TransferAcceptStep
import io.tima.domain.account.VirtualStep
import io.tima.domain.chat.line
import io.tima.feature.auth.DevicesStore
import io.tima.feature.auth.NewVirtualScreen
import io.tima.feature.auth.NewVirtualStep
import io.tima.feature.auth.TransferScreen
import io.tima.feature.chat.PERSON_FIRST_LINE
import io.tima.feature.chat.ProfileScreen
import io.tima.feature.shell.BackgroundTrouble
import io.tima.feature.shell.LoginStart
import io.tima.feature.shell.ProblemFacts
import io.tima.feature.shell.Snapshot
import io.tima.feature.shell.item
import io.tima.feature.shell.notice
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/*
 * Аккаунт и устройство: передача, виртуальный аккаунт, профиль, заверение, привязка, настройки.
 *
 * Маршруты подокон (ПЛАН-(РК) §3, §5): получатель — ядро, параметры — держатели тем, которые нужны подокну.
 */

/** Подокно `Where.Transfer` — перенесено из `App` дословно (ПЛАН-(РК) РК7). */
@Composable
internal fun AppCore.TransferRoute(
    current: Where.Transfer,
    accountsDesk: AccountsDesk,
    onTransferTaken: (TransferAcceptStep.Taken) -> Unit,
) {
    LaunchedEffect(current) {
        // Сторона задаётся тем, откуда пришли, а не переключателем на
        // экране: «передаю» и «принимаю» — разные намерения, и путать их
        // здесь дороже всего.
        val virtualId = current.virtualUserId
        if (virtualId != null) accountsDesk.transfer.giveCode(virtualId) else accountsDesk.transfer.takingSide(current.brought)
    }
    TransferScreen(
        state = accountsDesk.transferState,
        onGiveCode = { current.virtualUserId?.let(accountsDesk.transfer::giveCode) },
        onCancel = { accountsDesk.transfer.cancel() },
        onCode = accountsDesk.transfer::changedCode,
        onPhrase = accountsDesk.transfer::changedPhrase,
        onTake = accountsDesk.transfer::take,
        // «Назад» — закрыть звено, а не открыть родителя по имени (беда 2026-11-18: из подокна,
        // открытого не из родителя, такой «назад» уводил вперёд и замыкал круг).
        onBack = { where = Where.Nothing },
        onDone = {
            where = Where.Nothing
            accountsDesk.transferState.taken?.let(onTransferTaken)
        },
    )
}

/** Подокно `Where.NewVirtual` — перенесено из `App` дословно (ПЛАН-(РК) РК7). */
@Composable
internal fun AppCore.NewVirtualRoute(accountsDesk: AccountsDesk, onVirtualCreated: (VirtualStep.Created) -> Unit) {
    NewVirtualScreen(
        state = accountsDesk.newVirtualState,
        onNickname = accountsDesk.newVirtual::changedNickname,
        onNext = accountsDesk.newVirtual::toPhrase,
        onPhrase = accountsDesk.newVirtual::changedPhrase,
        onConfirm = accountsDesk.newVirtual::confirm,
        onBack = {
            // «Назад» с первого шага закрывает экран, со второго —
            // возвращает к нику. Решает это магазин: он знает, какой
            // шаг открыт, а навигация — нет.
            if (accountsDesk.newVirtualState.step == NewVirtualStep.Nickname) {
                where = Where.Nothing
            } else {
                accountsDesk.newVirtual.back()
            }
        },
        onDone = {
            // Слова записаны. Дальше вход в заведённый аккаунт: список и
            // секреты — уровнем выше, здесь только сказать, что готово.
            where = Where.Nothing
            accountsDesk.newVirtualState.created?.let(onVirtualCreated)
        },
    )
}

/** Подокно `Where.Profile` — перенесено из `App` дословно (ПЛАН-(РК) РК7). */
@Composable
internal fun AppCore.ProfileRoute(accountsDesk: AccountsDesk) {
    ProfileScreen(
        state = accountsDesk.profileState,
        onName = accountsDesk.profile::changedName,
        onNickname = accountsDesk.profile::changedNickname,
        onSave = accountsDesk.profile::save,
        onBack = { where = Where.Nothing },
        onAvatar = accountsDesk.profile::croppedAvatar,
        onAvatarRemove = accountsDesk.profile::removeAvatar,
    )
}

/** Подокно `Where.Settings` — перенесено из `App` дословно (ПЛАН-(РК) РК7). */
@Composable
internal fun AppCore.SettingsRoute(
    current: Where.Settings,
    accountsDesk: AccountsDesk,
    bookDesk: BookDesk,
    callDesk: CallDesk,
    chatsDesk: ChatsDesk,
    eventsDesk: EventsDesk,
    navDesk: NavDesk,
    settingsDesk: SettingsDesk,
    sociumDesk: SociumDesk,
    updateDesk: UpdateDesk,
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
    loginStart: LoginStart?,
    onAppearance: (Appearance) -> Unit,
    onLanguage: (Language) -> Unit,
    onRereg: (io.tima.domain.account.PrepareRereg.Ready) -> Unit,
    onScanCode: (() -> Unit)?,
    onSignOut: () -> Unit,
    pin: PinHost?,
    unsent: Map<String, Int>,
    accountCopy: BookCopySync,
) {
    Settings(
        // «Отключённые» — названия по списку переписок (ПЛАН-(ОУ)).
        mutedList = sociumDesk.mutedAll.map { key ->
            val id = key.substringAfter(':')
            val chat = chatsDesk.listState.chats.firstOrNull { it.chatId == id }
            key to (chat?.let { c -> bookDesk.personOfChat(c)?.line(bookDesk.bookStateForChats.view.look(), io.tima.feature.chat.PERSON_FIRST_LINE) ?: c.title } ?: id.take(8))
        },
        onUnmute = { key -> assembled.liveStates?.mute(key.substringBefore(':'), key.substringAfter(':'), false) },
        pin = pin,
        opened = current.item,
        onOpen = { where = Where.Settings(it) },
        onSignOut = onSignOut,
        onRereg = onRereg,
        onScanCode = onScanCode,
        accountCopy = accountCopy,
        network = network,
        scope = scope,
        platform = platform,
        build = build,
        appearance = appearance,
        onAppearance = onAppearance,
        deviceTrust = remember(askSecrets) {
            DeviceTrustActionsOverNetwork(
                keys = network.keys,
                users = network.directory,
                sms = network.sms,
                onPhrase = { w -> assembled.keyCopy?.onPhrase(w) },
                keyCopy = assembled.keyCopy,
                userId = assembled.session.userId,
                identity = deviceIdentityFrom(deviceSecret),
                asks = askSecrets,
                phone = platform.server in io.tima.domain.account.PHONES,
                // Заверенному по коду — ключи групп и история переписок (ИУ2).
                onCertified = { id, pub ->
                    scope.launch {
                        runCatching { assembled.keyOrchestrator.handOver(id, pub) }
                        HistoryHandover(network.history, assembled.session.deviceId, assembled.identity ?: deviceIdentityFrom(deviceSecret), network.keyCopy, assembled.keyCopy?.copyIdentity(), localKeys = io.tima.core.database.SqlMessageKeys(environment.db, environment.cipher)::of).handOver(id, pub)
                    }
                },
            )
        },
        language = language,
        onLanguage = onLanguage,
        locale = settingsDesk.locale,
        onIdentityRestored = { assembled.identityReplaced.value = false },
        onBack = { where = Where.Nothing },
        profile = accountsDesk.profile,
        profileState = accountsDesk.profileState,
        virtuals = accountsDesk.virtuals,
        virtualsState = accountsDesk.virtualsState,
        onNewVirtual = { where = Where.NewVirtual },
        accountRows = accountRows(accounts, session.userId, accountsDesk.profileState, cardOf, accountsDesk.virtualsState),
        onTransfer = { userId -> where = Where.Transfer(userId) },
        update = updateDesk.update,
        updateState = updateDesk.updateState,
        bench = callDesk.bench,
        benchState = callDesk.benchState,
        problemFacts = facts.copy(
            build = build.name,
            stream = build.stream,
            nickname = accountsDesk.profileState.nickname,
            userId = session.userId,
            deviceId = session.deviceId,
            signedIn = session.accessToken.isNotBlank(),
        ),
        origin = navDesk.cameFrom,
        problemDraft = settingsDesk.problemDraft,
        problemPhotos = settingsDesk.problemPhotos,
        problemKind = settingsDesk.problemKind,
        draftSteps = {
            io.tima.domain.chat.DraftSteps.report(LoggedDrafts(environment.drafts).withSuffix(io.tima.domain.chat.DraftSteps.SUFFIX))
        },
        reporting = updateDesk.reporting,
        diaryPolicy = diaryPolicy,
        callsLog = callDesk.callsLog,
        callsState = callDesk.callsState,
        deviceSettings = environment.settings,
        mediaFolder = environment.media,
        postman = assembled.receiver.postman,
        feedShelf = wallDesk.feedShelf,
        callDevices = callEngine as? io.tima.core.call.CallDevices,
        filterPreview = callEngine as? io.tima.core.call.FilterPreview,
        loginStart = loginStart,
        // Снимок считается ЗДЕСЬ и в момент открытия экрана: человек
        // жалуется тогда, когда у него не работает, — это и есть нужный
        // момент. Собрать его может только сборка: у неё есть и токен, и
        // очередь, и платформа.
        snapshot = {
            Snapshot(
                auth = network.tokenKeeper?.words() ?: "неизвестно",
                queued = unsent[session.userId] ?: 0,
                // Фон как есть сейчас (ВЗ0в): уведомления, канал «Звонки»,
                // экономия батареи, сколько живёт служба канала.
                permissions = io.tima.core.notify.BackgroundWatch.describe(),
                links = ChannelHost.linksHeard().orEmpty(),
                sessionFor = settingsDesk.startedWords(),
                events = EventQueue.describe(
                    presence = eventsDesk.eventPresence,
                    memory = eventsDesk.eventMemory,
                    laterUntil = mapOf(
                        EventKind.Notices to BackgroundTrouble.Notices,
                        EventKind.Calls to BackgroundTrouble.Calls,
                        EventKind.Battery to BackgroundTrouble.Battery,
                    ).mapNotNull { (kind, trouble) ->
                        eventsDesk.bgLater?.get(bgLaterKey(trouble))?.toLongOrNull()?.let { kind to it }
                    }.toMap(),
                    now = msNow(),
                ),
            )
        },
    )
}

/** Подокно `Where.Certify` — перенесено из `App` дословно (ПЛАН-(РК) РК7). */
@Composable
internal fun AppCore.CertifyRoute(current: Where.Certify, askSecrets: AskSecrets, deviceSecret: ByteArray) {
    val certifier = remember(askSecrets) {
        io.tima.feature.auth.DevicesStore(
            network.myFleet, scope,
            trust = DeviceTrustActionsOverNetwork(
                keys = network.keys,
                users = network.directory,
                sms = network.sms,
                onPhrase = { w -> assembled.keyCopy?.onPhrase(w) },
                keyCopy = assembled.keyCopy,
                userId = assembled.session.userId,
                identity = deviceIdentityFrom(deviceSecret),
                asks = askSecrets,
                phone = platform.server in io.tima.domain.account.PHONES,
                // Заверенному по коду — ключи групп и история переписок (ИУ2).
                onCertified = { id, pub ->
                    scope.launch {
                        runCatching { assembled.keyOrchestrator.handOver(id, pub) }
                        HistoryHandover(network.history, assembled.session.deviceId, assembled.identity ?: deviceIdentityFrom(deviceSecret), network.keyCopy, assembled.keyCopy?.copyIdentity(), localKeys = io.tima.core.database.SqlMessageKeys(environment.db, environment.cipher)::of).handOver(id, pub)
                    }
                },
            ),
        )
    }
    val cs by certifier.state.collectAsState()
    io.tima.feature.auth.CertifyScreen(
        busy = cs.trusting,
        notice = cs.trustNotice,
        onCertify = { certifier.certifyByCode(current.code) },
        onCancel = { where = Where.Nothing },
    )
}

/** Подокно `Where.Link` — перенесено из `App` дословно (ПЛАН-(РК) РК7). */
@Composable
internal fun AppCore.LinkRoute(current: Where.Link, askSecrets: AskSecrets, deviceSecret: ByteArray) {
    LinkConfirmation(
        network = network,
        deviceSecret = deviceSecret,
        signingKey = askSecrets.get(),
        code = current.code,
        scope = scope,
        onClose = { where = Where.Nothing },
        // Ключи групп — новому устройству в том же нажатии (ЖУ8); история личных
        // переписок — следом, в фоне: страниц может быть много (ИУ2).
        onTrusted = { id, pub ->
            assembled.keyOrchestrator.handOver(id, pub)
            scope.launch {
                HistoryHandover(network.history, assembled.session.deviceId, assembled.identity ?: deviceIdentityFrom(deviceSecret), network.keyCopy, assembled.keyCopy?.copyIdentity(), localKeys = io.tima.core.database.SqlMessageKeys(environment.db, environment.cipher)::of).handOver(id, pub)
            }
        },
    )
}
