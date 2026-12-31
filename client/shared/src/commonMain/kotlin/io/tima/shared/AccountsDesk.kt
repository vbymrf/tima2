package io.tima.shared

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import io.tima.core.call.CallStage
import io.tima.core.diag.Journal
import io.tima.core.diag.LogCode
import io.tima.core.encryption.AccountIdentitiesOverKodium
import io.tima.core.encryption.DeviceKeyFactoryOverKodium
import io.tima.core.encryption.IdentitySignerOverKodium
import io.tima.core.encryption.TransferProverOverKodium
import io.tima.core.media.decodeImage
import io.tima.core.network.TransferQr
import io.tima.core.secrets.Account
import io.tima.core.ui.Tima
import io.tima.core.ui.words
import io.tima.domain.account.CreateVirtual
import io.tima.domain.account.TransferVirtual
import io.tima.feature.auth.NewVirtualStore
import io.tima.feature.auth.TransferStore
import io.tima.feature.auth.VirtualsStore
import io.tima.feature.chat.ProfileStore
import io.tima.feature.shell.AccountLeavingSheet
import io.tima.feature.shell.CloseQuestionSheet
import io.tima.feature.shell.Window
import io.tima.feature.shell.WindowSwitchingScreen
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * **Аккаунты** — держатель темы (ПЛАН-(РК) РК2): свой профиль, виртуальные аккаунты, передача аккаунта
 * и то, что спрашивает панель «Переключение окон»: открыта ли она, уходим ли из аккаунта, закрываем ли
 * приложение.
 */
@Stable
internal class AccountsDesk(val core: AppCore) : CoreNames by core {
    var windowSwitcher by mutableStateOf(false)
    // Куда уходим, если очередь непуста. null — вопрос не задан: отдельного флага
    // «спрашиваем» не заводим, чтобы «спрашиваем, но некуда» не стало возможным.
    var leavingTo by mutableStateOf<String?>(null)
    // «Закрыть приложение» сначала спрашивает: закрыть или выйти (заказчик 2026-09-30, 3а).
    var closeAsked by mutableStateOf(false)

    // Номер сюда не приходит: в сессии его нет (userId, deviceId, токен), а
    // сервер отдаёт телефон только собеседникам по переписке. Строка номера в
    // профиле поэтому пуста — до тех пор, пока номер не начнёт храниться рядом
    // с сессией. Числится в ПЛАН-(Д)-КОНТАКТОВ.md, Д8.
    val profile = ProfileStore(profile = network.profile, phone = "", scope = scope, media = network.media)
    private val profileStateWarm = Warm(profile.state)
    val profileState get() = profileStateWarm.value
    // Виртуальный аккаунт: ник проверяется тем же профилем, что и свой, а создание
    // заверяется фразой владельца — кода из SMS у аккаунта без телефона не будет.
    val newVirtual = NewVirtualStore(
        create = CreateVirtual(
            api = network.virtuals,
            keys = DeviceKeyFactoryOverKodium,
            identities = AccountIdentitiesOverKodium,
            signer = IdentitySignerOverKodium,
            platform = platform.server,
        ),
        profile = network.profile,
        scope = scope,
    )
    private val newVirtualStateWarm = Warm(newVirtual.state)
    val newVirtualState get() = newVirtualStateWarm.value
    // Свои виртуальные аккаунты и передача: оба про распоряжение аккаунтом, оба живут
    // столько же, сколько окно.
    val virtuals = VirtualsStore(network.virtuals, scope)
    private val virtualsStateWarm = Warm(virtuals.state)
    val virtualsState get() = virtualsStateWarm.value
    val transfer = TransferStore(
        transfer = TransferVirtual(
            api = network.transfers,
            keys = DeviceKeyFactoryOverKodium,
            prover = TransferProverOverKodium,
            platform = platform.server,
        ),
        payloadOf = TransferQr::payload,
        parse = TransferQr::parse,
        scope = scope,
    )
    private val transferStateWarm = Warm(transfer.state)
    val transferState get() = transferStateWarm.value

    /** Держать подписки на состояние хранилищ — зовётся при создании держателя. */
    @Composable
    fun hold() {
        profileStateWarm.hold()
        newVirtualStateWarm.hold()
        virtualsStateWarm.hold()
        transferStateWarm.hold()
    }
}

/** Держатель аккаунтов — один на `App`. */
@Composable
internal fun rememberAccountsDesk(core: AppCore): AccountsDesk {
    val desk = remember(core) { AccountsDesk(core) }
    desk.hold()
    return desk
}

/** Строка журнала о панели переключения, свежая карточка аккаунта и «кто я» с сервера. */
@Composable
internal fun AccountsDesk.Effects(onCard: (name: String, phone: String, nickname: String) -> Unit) {
    // Панель «Переключение окон» — подокно без своего `Where`, и без этой строки её в
    // журнале не было вовсе.
    LaunchedEffect(windowSwitcher) { if (windowSwitcher) Journal.note(LogCode.SCREEN_OPEN, "switcher") }
    // Карточка аккаунта — свежая, когда профиль пришёл или изменился (2026-10-07): по ней подписан
    // аккаунт на замке, на входе и в панели переходов, и устаревшее имя там видно сразу. Пустой
    // профиль (ещё не загружен) карточку не затирает.
    LaunchedEffect(profileState.loadedName, profileState.savedNickname, profileState.phone) {
        if (profileState.loadedName.isNotBlank() || profileState.savedNickname.isNotBlank() || profileState.phone.isNotBlank()) {
            onCard(profileState.loadedName, profileState.phone, profileState.savedNickname)
        }
    }
    // Кто я — с сервера, один раз на сборку корня. Телефон отсюда уходит и в шапку
    // переключения окон: сессия его не хранит (0050).
    LaunchedEffect(profile) { profile.refresh() }
}

/**
 * «Закрыть приложение» сначала спрашивает: закрыть или выйти.
 *
 * @return `true` — вопрос на экране, и корень дальше не рисуется.
 */
@Composable
internal fun AccountsDesk.CloseQuestionOverlay(onExit: (() -> Unit)?, onLeave: (() -> Unit)?, place: String): Boolean {
    if (closeAsked && onExit != null) {
        CloseQuestionSheet(
            onClose = {
                closeAsked = false
                onExit()
            },
            onLeave = onLeave?.let { leave ->
                {
                    closeAsked = false
                    windowSwitcher = false
                    leave()
                }
            },
            onCancel = { closeAsked = false },
        )
        ScreenMarks(place, PopupCode.CLOSE_QUESTION)
        return true
    }
    return false
}

/**
 * Уход из аккаунта с непустой очередью отправки — вопрос, а не сообщение.
 *
 * @return `true` — вопрос на экране, и корень дальше не рисуется.
 */
@Composable
internal fun AccountsDesk.LeavingOverlay(unsent: Map<String, Int>, onSwitchAccount: (String) -> Unit, place: String): Boolean {
    // Уход из аккаунта с непустой очередью — вопрос, а не сообщение (Д11). Оба ответа
    // законны: молча уйти значит соврать про «отправляется», молча ждать — задержать
    // того, кто спешит.
    val leaving = leavingTo
    if (leaving != null) {
        AccountLeavingSheet(
            howMany = unsent[session.userId] ?: 0,
            // «Подождать» ничего не запускает: отправка и так идёт, пока мы в аккаунте.
            // Обещать здесь «сейчас дошлём» значило бы обещать сеть.
            onWait = { leavingTo = null },
            onLeaveNow = {
                leavingTo = null
                windowSwitcher = false
                onSwitchAccount(leaving)
            },
            onClose = { leavingTo = null },
        )
        ScreenMarks(place, PopupCode.ACCOUNT_LEAVING)
        return true
    }
    return false
}

/**
 * Панель «Переключение окон»: окна, звонок первой строкой, аккаунты и выход.
 *
 * Чужое здесь пока приходит параметрами — звонок, счётчики окон, Стена: их темы ещё лежат в `App`
 * (ПЛАН-(РК), правило 6). Когда они переедут в свои держатели, параметров станет меньше.
 *
 * @return `true` — панель на экране, и корень дальше не рисуется.
 */
@Composable
internal fun AccountsDesk.SwitcherOverlay(
    accounts: List<Account>,
    newsOf: suspend (String) -> Int?,
    cardOf: (String) -> io.tima.core.secrets.AccountCard?,
    lostOf: (String) -> Boolean,
    unsent: Map<String, Int>,
    onSwitchAccount: (String) -> Unit,
    onLeave: (() -> Unit)?,
    onExit: (() -> Unit)?,
    callHost: CallHost,
    benchState: BenchState,
    noticeCounts: io.tima.domain.chat.NoticeCounts,
    pageNow: io.tima.feature.chat.PageState,
    friendsState: io.tima.feature.chat.FriendsFeedState,
    goToWindow: (Window, Via) -> Unit,
    place: String,
): Boolean {
    // Полученное у других аккаунтов — спрашивается при открытии панели (заказчик 2026-10-07): у
    // каждого свой вход, и сообщения им сейчас не приходят — число знает только сервер.
    var accountNews by remember { mutableStateOf<Map<String, Int>>(emptyMap()) }
    LaunchedEffect(windowSwitcher) {
        if (!windowSwitcher) return@LaunchedEffect
        accounts.filter { it.userId != session.userId }.forEach { other ->
            launch {
                val n = runCatching { newsOf(other.userId) }.getOrNull() ?: return@launch
                accountNews = accountNews + (other.userId to n)
            }
        }
    }
    if (windowSwitcher) {
        // Подпись аккаунта — одна на всё приложение (2026-10-07): имя, @ник, служебное имя. У
        // текущего — из профиля: он свежее карточки.
        val accountTitles = accounts.map { account ->
            val card = cardOf(account.userId)
            account.userId to if (account.userId == session.userId) {
                io.tima.domain.account.AccountTitle.of(profileState.loadedName, profileState.savedNickname, account.userId)
            } else {
                io.tima.domain.account.AccountTitle.of(card?.name.orEmpty(), card?.nickname?.ifBlank { null } ?: account.nickname, account.userId)
            }
        }
        WindowSwitchingScreen(
            current = window,
            inCall = callHost.active,
            // Звонок первой строкой панели: окно 0 её не замещает, и без этой строки
            // входящий, пришедший при открытой панели, было нечем принять.
            onCall = if (callHost.active) {
                {
                    navigator.toCall()
                    windowSwitcher = false
                }
            } else {
                null
            },
            callRinging = callHost.incoming && callHost.state.stage != CallStage.Connected &&
                callHost.state.stage != CallStage.Ended,
            callPeer = callHost.peer,
            bench = benchState.on,
            // Имя, ник и телефон — из профиля (0050). До этого здесь стояли заглушки:
            // userId вместо имени и «@» с восемью знаками id вместо ника.
            name = profileState.name.ifBlank { Tima.words.chat.nameless },
            alias = profileState.savedNickname.takeIf { it.isNotBlank() }?.let { "@$it" } ?: "",
            phone = profileState.phone,
            avatar = remember(profileState.avatarBytes) { profileState.avatarBytes?.let(::decodeImage) },
            counters = windowCounters(noticeCounts, pageNow.wall?.followersNew ?: 0, friendsState.newCount),
            onSelect = { selected ->
                goToWindow(selected, Via.Switcher)
                windowSwitcher = false
            },
            onSettings = {
                where = Where.Settings()
                windowSwitcher = false
            },
            // Значок и своё имя в шапке — на свою страницу «Я»; правка профиля — с неё.
            onProfile = {
                where = Where.SelfPage
                windowSwitcher = false
            },
            // Аккаунты — здесь же: это единственное место, где человек видит, от чьего
            // лица он в приложении, и менять это надо там же, где смотрят.
            accounts = accountTitles,
            // Потерянный вход (2026-11-20) — бледно и «вход потерян»; такие не опрашиваются.
            lost = remember(windowSwitcher, accountNews) { accounts.map { it.userId }.filter { lostOf(it) }.toSet() },
            currentAccount = session.userId,
            unsent = unsent,
            // У текущего — непрочитанное окон: оно уже посчитано для чисел на окнах выше.
            news = accountNews + (session.userId to windowCounters(noticeCounts, pageNow.wall?.followersNew ?: 0, friendsState.newCount).values.sum()),
            onAccount = { userId ->
                if ((unsent[session.userId] ?: 0) > 0) {
                    leavingTo = userId
                } else {
                    windowSwitcher = false
                    onSwitchAccount(userId)
                }
            },
            // Виртуальный не заводит виртуальных — сервер это отвергает (Д10), и
            // предлагать здесь то, что не сработает, нельзя.
            // «Выйти» — сразу, «Закрыть приложение» — через вопрос (заказчик 2026-09-30).
            onLeave = onLeave?.let { leave ->
                {
                    windowSwitcher = false
                    leave()
                }
            },
            onExit = onExit?.let { { closeAsked = true } },
            onNewAccount = if (accounts.none { it.userId == session.userId && it.virtual }) {
                {
                    windowSwitcher = false
                    where = Where.NewVirtual
                }
            } else {
                null
            },
            onClose = { windowSwitcher = false },
        )
        ScreenMarks(place, PopupCode.SWITCHER)
        return true
    }
    return false
}
