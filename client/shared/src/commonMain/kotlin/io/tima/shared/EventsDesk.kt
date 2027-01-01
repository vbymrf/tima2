package io.tima.shared

import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import io.tima.core.diag.Journal
import io.tima.core.diag.LogCode
import io.tima.core.network.AppVersionResult
import io.tima.core.notify.BackgroundWatch
import io.tima.core.notify.NotifyAccessWay
import io.tima.core.notify.askNotifyAccess
import io.tima.core.notify.backgroundFacts
import io.tima.core.notify.notifyAccessWay
import io.tima.core.ui.ButtonKind
import io.tima.core.ui.Tima
import io.tima.core.ui.words
import io.tima.domain.chat.line
import io.tima.feature.shell.BackgroundTrouble
import io.tima.feature.shell.Notice
import io.tima.feature.shell.NoticeAction
import io.tima.feature.shell.NoticeEntry
import io.tima.feature.shell.NoticeLine
import io.tima.feature.shell.NoticeQueueScreen
import io.tima.feature.shell.SettingsItem
import io.tima.feature.shell.UpdateGate
import io.tima.feature.shell.UpdateInstaller
import io.tima.feature.shell.UpdateMemory
import io.tima.feature.shell.UpdateNews
import io.tima.feature.shell.UpdateOffer
import io.tima.feature.shell.UpdateStore
import io.tima.feature.shell.notice
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * **Обновление и отчёты** — держатель темы (ПЛАН-(РК) РК2): магазин обновления, его состояние и досылка
 * отложенных отчётов. Живёт всё время, пока жив корень.
 */
@Stable
internal class UpdateDesk(
    val core: AppCore,
    val build: Build,
    installer: UpdateInstaller?,
    onLeaving: () -> Unit,
    updateMemory: UpdateMemory,
    reportsStore: ReportsStore,
) : CoreNames by core {
    // Обновление живёт на уровне окна, а не внутри вкладки настроек, и причина не в
    // экономии: у него два потребителя. Вкладка «Обновление» — один; второй — порог
    // совместимости (уровень 2), который обязан сработать до того, как человек куда-то
    // нажал. Два магазина означали бы два разных ответа сервера на один вопрос.
    val update = UpdateStore(
        versions = { versionOffer(network, platform) },
        scope = scope,
        installed = build.name,
        installedCode = build.code,
        stream = build.stream,
        installer = installer,
        onLeaving = onLeaving,
        memory = updateMemory,
    )
    private val updateStateWarm = Warm(update.state)
    val updateState get() = updateStateWarm.value

    // Отчёты, не ушедшие в прошлый раз, — включая записанные при падении. Досылка при
    // запуске, а не по кнопке: человек, у которого приложение закрылось само, второй раз
    // за отчётом не пойдёт (ПЛАН-(Б)-ОТЛАДКИ.md, Б7).
    val reporting = Reporting(network.problems, ReportQueue(reportsStore))

    /** Держать подписку на состояние обновления — зовётся при создании держателя. */
    @Composable
    fun hold() {
        updateStateWarm.hold()
    }
}

/** Держатель обновления — один на `App`. */
@Composable
internal fun rememberUpdateDesk(
    core: AppCore,
    build: Build,
    installer: UpdateInstaller?,
    onLeaving: () -> Unit,
    updateMemory: UpdateMemory,
    reportsStore: ReportsStore,
): UpdateDesk {
    val desk = remember(core) { UpdateDesk(core, build, installer, onLeaving, updateMemory, reportsStore) }
    desk.hold()
    return desk
}

/** Отметка запуска в журнале, обновление токена до первых вызовов и досылка отложенных отчётов. */
@Composable
internal fun UpdateDesk.StartJobs() {
    LaunchedEffect(assembled) {
        // Отметка запуска: без неё непонятно, к какому открытию приложения относятся
        // строки ниже, а отчёт присылают после нескольких запусков подряд.
        Journal.note(
            LogCode.APP_START,
            "приложение запущено",
            "версия" to build.name,
            "поток" to build.stream,
            "платформа" to platform.packageKind.ifBlank { platform.server },
            "аккаунт" to session.userId,
        )

        // Токен обновляется ДО первых вызовов, а не по первому отказу: приложение,
        // открытое через сутки, иначе начинало бы работу с череды 401 — их бы починил
        // перехват, но человек успел бы увидеть пустые списки (находка 2026-09-06).
        network.tokenKeeper?.renewIfStale()

        val sent = reporting.deliver()
        if (sent > 0) Journal.note(LogCode.REPORT_SENT, "досланы отложенные отчёты", "сколько" to sent)
    }
}

/**
 * Порог совместимости (уровень 2, О5): сервер сказал, что с этой сборкой больше не работает.
 *
 * @return `true` — порог на экране, и корень дальше не рисуется.
 */
@Composable
internal fun UpdateDesk.UpdateGateOverlay(place: String): Boolean {
    // ── ЖИВОЙ КАНАЛ ТОЖЕ УМЕЕТ СКАЗАТЬ «УСТАРЕЛО» ───────────────────────────
    //
    // Ручку версии спрашивают при запуске и по кнопке, а соединение живёт сутками.
    // Сборка, переставшая понимать кадры, до сих пор просто переставала получать
    // события — неотличимо от плохой сети. Теперь сервер отказывает словом, а мы по
    // этому слову перечитываем версию: порог показывает она, и двух мест, решающих
    // «пора обновиться», не заводим.
    val outdated by assembled.outdated.collectAsState()
    LaunchedEffect(outdated) { if (outdated) update.check() }
    // Порог совместимости (уровень 2, О5). Стоит раньше всего остального: сервер сказал,
    // что с этой сборкой больше не работает, и показывать список переписок значило бы
    // обещать доставку, которой не будет. Обходного пути нет намеренно — обходить нечего.
    LaunchedEffect(updateState.mustUpdate) {
        if (updateState.mustUpdate) Journal.note(LogCode.SCREEN_OPEN, "update.required")
    }
    if (updateState.mustUpdate) {
        UpdateGate(
            state = updateState,
            onInstall = update::ask,
            onConfirm = update::install,
            onDismiss = update::dismiss,
            canInstall = update.canInstall,
        )
        ScreenMarks(place, PopupCode.UPDATE_REQUIRED)
        return true
    }
    return false
}

/**
 * **Очередь событий** — сведения о каждом событии и память очереди (ПЛАН-(СБ)-СОБЫТИЙ).
 *
 * Создаётся в `App` ниже порога обновления, там же, где это состояние стояло раньше: оно не должно
 * переживать полноэкранные окна, которые в корне стоят выше (ПЛАН-(РК), правило 5).
 */
@Stable
internal class EventsDesk(val updateDesk: UpdateDesk, val trustDesk: TrustDesk) : CoreNames by updateDesk.core {
    val update get() = updateDesk.update
    val updateState get() = updateDesk.updateState

    // ── СОБЫТИЯ — ОДНОЙ ОЧЕРЕДЬЮ (ПЛАН-(СБ)-СОБЫТИЙ, заказчик 2026-09-27) ─────────────
    //
    // Здесь только сведения: есть ли каждое событие — да, нет или ещё не знаю. Что
    // открыть, что в списке и что «новое», решает [EventQueue]. До 2026-09-27 каждое
    // событие было своим `if`, важность — порядком этих `if`, и отсюда пять бед плана:
    // мелькание, подмена под пальцем, возврат после переписки, неправдивый журнал, два
    // события подряд.
    //
    // После порога обновления, а не до: там работать нельзя вовсе.

    // Беды фона (ВЗ0г). Сверка событийная: запуск процесса, возврат окна, входящий
    // (`BackgroundWatch`), — каждая сверка обновляет сведения.
    var bgFacts by mutableStateOf(backgroundFacts())
    // `null` — отметки «Позже» ещё не прочитаны. До 2026-09-27 здесь стоял пустой список,
    // и спрятанное на неделю мелькало при каждом запуске (Redmi, отчёт QN4N). Теперь
    // это «не знаю», и очередь такое событие не показывает.
    var bgLater by mutableStateOf<Map<String, String>?>(null)
    // ВЗ0б: разрешение на уведомления спрашивается само — один раз на установку, окном
    // системы. **Пока вопрос не отвечен, событие про уведомления — «не знаю»** (заказчик
    // 2026-09-27): иначе под системным окном стояло бы наше «включите уведомления» — два
    // вопроса об одном. Отказали — событие ждёт следующего запуска: переспрашивать в ту же
    // секунду незачем.
    var noticesAsk by mutableStateOf(NoticesAsk.Deciding)
    // Копии ключей нет — спросить фразу один раз и только на телефоне (план КК, КК7 б).
    var noCopyAsk by mutableStateOf<Boolean?>(null)
    var eventMemory by mutableStateOf(EventMemory())

    // ── Сведения для очереди ───────────────────────────────────────────────────
    val eventPresence: Map<EventKind, Presence>
        get() {
            val news = updateState.news
            val later = bgLater
            fun bgPresence(fact: Boolean?, trouble: BackgroundTrouble): Presence = when {
                // `null` — платформе спрашивать нечего (ПК): беды нет, а не «не знаю».
                fact != false -> Presence.No
                later == null -> Presence.Unknown
                (later[bgLaterKey(trouble)]?.toLongOrNull() ?: 0L) > msNow() -> Presence.No
                else -> Presence.Yes
            }
            val brokenNews = news as? UpdateNews.Broken
            val importantOffer = updateState.offer?.takeIf { updateState.important }
            return mapOf(
                EventKind.Update to when {
                    brokenNews != null || importantOffer != null -> Presence.Yes
                    updateState.expect -> Presence.Unknown
                    else -> Presence.No
                },
                EventKind.Notices to when (noticesAsk) {
                    NoticesAsk.Deciding, NoticesAsk.Asking -> Presence.Unknown
                    NoticesAsk.DeniedNow -> Presence.No
                    NoticesAsk.Settled -> bgPresence(bgFacts.notices, BackgroundTrouble.Notices)
                },
                // Без уведомлений неважно, выключен ли канал: включать его человек пойдёт в то же
                // место и увидит сам.
                EventKind.Calls to if (bgFacts.notices == false) Presence.No else bgPresence(bgFacts.calls, BackgroundTrouble.Calls),
                EventKind.Battery to bgPresence(bgFacts.awake, BackgroundTrouble.Battery),
                EventKind.Installed to if (news is UpdateNews.Installed) Presence.Yes else Presence.No,
                // ДУ6: с номера начали заново — важнее всего; заявки новых личностей в группы.
                EventKind.IdentityReplaced to if (trustDesk.identityReplaced) Presence.Yes else Presence.No,
                EventKind.IdentityClaim to if (trustDesk.identityClaims.isNotEmpty()) Presence.Yes else Presence.No,
                // Р48: к аккаунту добавлено новое устройство.
                EventKind.DeviceAdded to if (trustDesk.deviceAdded != null) Presence.Yes else Presence.No,
                EventKind.Uncertified to when (trustDesk.uncertified) {
                    true -> Presence.Yes
                    false -> Presence.No
                    null -> Presence.Unknown
                },
                // ДУ9: перерегистрация — извещение стороне.
                EventKind.Rereg to if (trustDesk.reregEvent != null) Presence.Yes else Presence.No,
                // Копии ключей нет — один раз на телефоне (план КК, КК7 б).
                EventKind.NoCopy to when (noCopyAsk) {
                    true -> Presence.Yes
                    false -> Presence.No
                    null -> Presence.Unknown
                },
            )
        }
}

/** Держатель очереди событий — на прежнем месте состояния очереди в `App`. */
@Composable
internal fun rememberEventsDesk(updateDesk: UpdateDesk, trustDesk: TrustDesk): EventsDesk =
    remember(updateDesk, trustDesk) { EventsDesk(updateDesk, trustDesk) }

/**
 * Фоновая работа очереди событий и её полноэкранное окно.
 *
 * @return `true` — событие на экране, и корень дальше не рисуется.
 */
@Composable
internal fun EventsDesk.EventsOverlay(callHost: CallHost, windowSwitcher: Boolean, locked: Boolean, place: String): Boolean {
    DisposableEffect(Unit) {
        BackgroundWatch.onCheck = { bgFacts = it }
        onDispose { BackgroundWatch.onCheck = null }
    }
    LaunchedEffect(Unit) { environment.settings.all().collect { bgLater = it } }
    // Исправленная беда забывает своё «Позже»: иначе, вернувшись, она молчала бы неделю.
    LaunchedEffect(bgFacts) {
        val fixed = buildList {
            if (bgFacts.notices == true) add(BackgroundTrouble.Notices)
            if (bgFacts.calls == true) add(BackgroundTrouble.Calls)
            if (bgFacts.awake == true) add(BackgroundTrouble.Battery)
        }
        val later = bgLater ?: environment.settings.all().first()
        for (t in fixed) {
            if (!later[bgLaterKey(t)].isNullOrEmpty()) environment.settings.put(bgLaterKey(t), "")
        }
    }
    LaunchedEffect(Unit) {
        val asked = environment.settings.all().first()[NOTICES_AUTO_ASKED]
        if (asked.isNullOrEmpty() && notifyAccessWay() == NotifyAccessWay.Ask) {
            noticesAsk = NoticesAsk.Asking
            environment.settings.put(NOTICES_AUTO_ASKED, "1")
            Journal.note(LogCode.BG_NOTICES, "спрашиваем разрешение на уведомления — первый запуск")
            askNotifyAccess {
                BackgroundWatch.check("ответ на разрешение уведомлений")
                noticesAsk = if (notifyAccessWay() == NotifyAccessWay.Given) NoticesAsk.Settled else NoticesAsk.DeniedNow
            }
        } else {
            noticesAsk = NoticesAsk.Settled
        }
    }
    val news = updateState.news
    // Факт установки пишется ЗДЕСЬ, а не в UpdateStore: оболочка про журнал не знает и
    // знать не должна — она зависит только от core-ui. Здесь же сходятся оба.
    LaunchedEffect(news) {
        when (news) {
            is UpdateNews.Installed -> Journal.note(
                LogCode.UPD_INSTALLED,
                "обновление встало",
                "версия" to news.versionName,
            )
            is UpdateNews.Broken -> Journal.trouble(
                LogCode.UPD_BROKEN,
                "установку начали и не довели",
                "хотели" to news.wanted,
                "осталось" to news.current,
            )
            else -> Unit
        }
    }
    // «Установку не довели» и важное обновление — одна карточка (заказчик 2026-09-27):
    // действие у них одно. Важное известно только от сервера: пока он не ответил и
    // другого повода нет — «не знаю».
    val brokenNews = news as? UpdateNews.Broken
    val importantOffer = updateState.offer?.takeIf { updateState.important }
    LaunchedEffect(assembled.session.userId) {
        val copy = assembled.keyCopy
        if (copy == null || platform.server !in io.tima.domain.account.PHONES) {
            noCopyAsk = false
            return@LaunchedEffect
        }
        if (runCatching { environment.settings.all().first()[NO_COPY_ASKED] }.getOrNull() != null) {
            noCopyAsk = false
            return@LaunchedEffect
        }
        kotlinx.coroutines.delay(60_000L)
        noCopyAsk = runCatching { copy.missing() }.getOrNull() ?: false
    }
    // Перерегистрация (ДУ9) идёт шагами — запуск, спор, окно, исход, — и каждое следующее событие
    // обязано показаться, даже если прежнее уже закрыли: очередь помнит закрытое до конца
    // запуска, и живьём 2026-10-05 «окно открылось» и «исход» на ПК не показались.
    LaunchedEffect(trustDesk.reregEvent) {
        if (trustDesk.reregEvent != null) eventMemory = eventMemory.copy(closed = eventMemory.closed - EventKind.Rereg)
    }
    // Показывать — на главном экране и не во время звонка: окно поверх разговора его бы
    // закрыло, а поверх переписки — оторвало бы от неё. Нельзя — очередь просто ждёт.
    // Панель «Переключение окон» тоже ждём (заказчик 2026-09-27): человек в ней выбирает,
    // куда идти, и событие, закрывшее её собой, отняло бы этот выбор.
    // И замок (2027-01-01): событие, показанное до пин-кода, тут же сменялось замком, а потом местом, где человек был.
    val eventView = EventQueue.view(
        eventPresence,
        eventMemory,
        allowed = !callHost.active && where == Where.Nothing && !windowSwitcher && !locked,
    )
    // Журнал: состав очереди — при каждом изменении; «показано» — когда на экране.
    LaunchedEffect(eventView.waiting) {
        Journal.note(LogCode.NOTICE, "очередь событий", "стоят" to eventView.waiting.joinToString(", ") { it.name }.ifEmpty { "—" })
    }
    LaunchedEffect(eventView.current) {
        val shown = eventView.current ?: return@LaunchedEffect
        eventMemory = EventQueue.shown(eventMemory, eventView)
        Journal.note(LogCode.NOTICE, "событие показано", "что" to shown.name, "номер" to "${eventView.position} из ${eventView.total}")
    }
    val openEvent = eventView.current
    if (openEvent != null) {
        val warn = Tima.words.settings2
        val upd = Tima.words.update
        fun close(kind: EventKind, how: String) {
            Journal.note(LogCode.NOTICE, "событие закрыто", "что" to kind.name, "чем" to how)
            eventMemory = EventQueue.close(eventMemory, kind)
        }
        val authWords = Tima.words.auth
        val socialWords = Tima.words.social
        val chatWords = Tima.words.chat
        fun lineTitle(kind: EventKind): String = when (kind) {
            EventKind.IdentityReplaced -> authWords.replacedTitle
            EventKind.IdentityClaim -> socialWords.identityClaims
            EventKind.DeviceAdded -> authWords.deviceAddedTitle
            EventKind.Uncertified -> authWords.uncertifiedTitle
            EventKind.NoCopy -> chatWords.noCopyTitle
            EventKind.Rereg -> authWords.reregTitle
            EventKind.Update -> upd.importantOut.takeIf { importantOffer != null } ?: upd.broken
            EventKind.Notices -> warn.eventsLineNotices
            EventKind.Calls -> warn.eventsLineCalls
            EventKind.Battery -> warn.eventsLineBattery
            EventKind.Installed -> upd.installed
        }
        fun background(kind: EventKind, trouble: BackgroundTrouble, text: String) = NoticeEntry(
            notice = io.tima.feature.shell.Notice(title = warn.warnTitle, text = text, details = listOf(warn.warnWhere)),
            actions = listOf(
                NoticeAction(warn.warnFix) {
                    close(kind, "Включить")
                    where = Where.Settings(SettingsItem.PERMISSIONS)
                },
                NoticeAction(warn.warnLater, ButtonKind.Quiet) {
                    close(kind, "Позже — на неделю")
                    scope.launch {
                        environment.settings.put(bgLaterKey(trouble), (msNow() + BG_LATER_MS).toString())
                    }
                },
            ),
        )
        val entry: NoticeEntry = when (openEvent) {
            // ДУ6: «С вашего номера начали заново» — отменить фразой на экране «Устройства».
            EventKind.IdentityReplaced -> NoticeEntry(
                notice = io.tima.feature.shell.Notice(title = Tima.words.auth.replacedTitle, text = Tima.words.auth.replacedAbout),
                actions = listOf(
                    NoticeAction(Tima.words.auth.replacedCancel, ButtonKind.Dangerous) {
                        close(EventKind.IdentityReplaced, "Отменить")
                        where = Where.Settings(SettingsItem.DEVICES)
                    },
                    NoticeAction(Tima.words.auth.replacedItsMe, ButtonKind.Quiet) {
                        close(EventKind.IdentityReplaced, "Это я")
                    },
                ),
            )
            // ДУ9: перерегистрация — текст стороны по §2б, «Открыть» ведёт к панели.
            EventKind.Rereg -> NoticeEntry(
                notice = io.tima.feature.shell.Notice(
                    title = if (trustDesk.reregEvent?.kind?.startsWith("phone_") == true) Tima.words.auth.phoneChangeTitle else Tima.words.auth.reregTitle,
                    text = reregNoticeText(trustDesk.reregEvent, assembled.session.userId, Tima.words.auth),
                ),
                actions = listOf(
                    NoticeAction(Tima.words.auth.deviceAddedOpen) {
                        close(EventKind.Rereg, "Открыть устройства")
                        assembled.rereg.value = null
                        where = Where.Settings(SettingsItem.DEVICES)
                    },
                    NoticeAction(warn.eventsGotIt, ButtonKind.Quiet) {
                        close(EventKind.Rereg, "Понятно")
                        assembled.rereg.value = null
                    },
                ),
            )
            // Р48: новое своё устройство. Обычно это смена телефона; не вы — отключить.
            EventKind.DeviceAdded -> NoticeEntry(
                notice = io.tima.feature.shell.Notice(
                    title = Tima.words.auth.deviceAddedTitle,
                    text = Tima.words.auth.deviceAddedText(trustDesk.deviceAdded.orEmpty()),
                ),
                actions = listOf(
                    NoticeAction(Tima.words.auth.deviceAddedOpen) {
                        close(EventKind.DeviceAdded, "Открыть устройства")
                        assembled.deviceAdded.value = null
                        where = Where.Settings(SettingsItem.DEVICES)
                    },
                    NoticeAction(warn.eventsGotIt, ButtonKind.Quiet) {
                        close(EventKind.DeviceAdded, "Понятно")
                        assembled.deviceAdded.value = null
                    },
                ),
            )
            // Устройство не заверено — к «Секретной фразе и устройствам», там «Подтвердить
            // фразой» или код заверения для телефона. «Позже» — до следующего запуска, а не на
            // неделю, как у разрешений: без заверения переписка не идёт вовсе.
            EventKind.Uncertified -> NoticeEntry(
                notice = io.tima.feature.shell.Notice(title = authWords.uncertifiedTitle, text = authWords.uncertifiedText),
                actions = listOf(
                    NoticeAction(authWords.uncertifiedConfirm) {
                        close(EventKind.Uncertified, "Подтвердить фразой")
                        where = Where.Settings(SettingsItem.DEVICES)
                    },
                    NoticeAction(warn.warnLater, ButtonKind.Quiet) { close(EventKind.Uncertified, "Позже") },
                ),
            )
            // Копии ключей нет (план КК, КК7 б): к «Секретной фразе и устройствам», там «Завести копию». Просьба
            // одна: и «Ввести фразу», и «Позже» её больше не показывают — строка на том экране остаётся.
            EventKind.NoCopy -> NoticeEntry(
                notice = io.tima.feature.shell.Notice(title = Tima.words.chat.noCopyTitle, text = Tima.words.chat.noCopyText),
                actions = listOf(
                    NoticeAction(Tima.words.chat.noCopyEnter) {
                        close(EventKind.NoCopy, "Ввести фразу")
                        scope.launch { runCatching { environment.settings.put(NO_COPY_ASKED, "1") } }
                        noCopyAsk = false
                        where = Where.Settings(SettingsItem.DEVICES)
                    },
                    NoticeAction(warn.warnLater, ButtonKind.Quiet) {
                        close(EventKind.NoCopy, "Позже")
                        scope.launch { runCatching { environment.settings.put(NO_COPY_ASKED, "1") } }
                        noCopyAsk = false
                    },
                ),
            )
            // Заявка новой личности в группу — к составу группы, там «Подтвердить».
            EventKind.IdentityClaim -> NoticeEntry(
                notice = io.tima.feature.shell.Notice(title = Tima.words.social.identityClaims, text = Tima.words.social.identityClaimConfirm),
                actions = listOf(
                    NoticeAction(Tima.words.social.identityClaimConfirm) {
                        close(EventKind.IdentityClaim, "Открыть")
                        trustDesk.identityClaims.firstOrNull()?.let { g ->
                            assembled.identityClaims.value = assembled.identityClaims.value - g
                            where = Where.Members(g, null)
                        }
                    },
                    NoticeAction(warn.warnLater, ButtonKind.Quiet) { close(EventKind.IdentityClaim, "Позже") },
                ),
            )
            // Действие уводит туда, где обновление и живёт, — на вкладку настроек
            // (решение заказчика 2026-09-06): установки внутри события нет вовсе.
            EventKind.Update -> NoticeEntry(
                notice = if (importantOffer != null) {
                    io.tima.feature.shell.Notice(
                        title = upd.importantOut,
                        text = upd.availableVersion(importantOffer.versionName),
                        details = listOfNotNull(
                            brokenNews?.let { upd.brokenText(it.wanted, it.current.ifBlank { upd.version }) },
                            importantOffer.notes.takeIf { it.isNotBlank() }?.let { upd.whatChanged(it) },
                            upd.oldMayMisbehave,
                        ),
                    )
                } else {
                    (brokenNews ?: UpdateNews.Broken("", "", "")).notice(upd)
                },
                actions = listOf(
                    NoticeAction(warn.eventsGoToUpdate, tag = io.tima.feature.shell.EVENTS_UPDATE_TAG) {
                        close(EventKind.Update, "Перейти к обновлению")
                        update.dismissNews()
                        where = Where.Settings(SettingsItem.UPDATE)
                    },
                    NoticeAction(warn.warnLater, ButtonKind.Quiet) {
                        close(EventKind.Update, "Позже")
                        update.dismissNews()
                    },
                ),
            )
            EventKind.Notices -> background(openEvent, BackgroundTrouble.Notices, warn.warnNotices)
            EventKind.Calls -> background(openEvent, BackgroundTrouble.Calls, warn.warnCalls)
            EventKind.Battery -> background(openEvent, BackgroundTrouble.Battery, warn.warnBattery)
            // Установилось — решать нечего, и вести некуда.
            EventKind.Installed -> NoticeEntry(
                notice = (news as? UpdateNews.Installed ?: UpdateNews.Installed("", "")).notice(upd),
                actions = listOf(
                    NoticeAction(warn.eventsGotIt) {
                        close(EventKind.Installed, "Понятно")
                        update.dismissNews()
                    },
                ),
            )
        }
        NoticeQueueScreen(
            current = entry,
            position = eventView.position,
            total = eventView.total,
            rest = eventView.rest.map { line ->
                NoticeLine(lineTitle(line.kind), line.fresh) {
                    Journal.note(LogCode.NOTICE, "открыто из списка", "что" to line.kind.name)
                    eventMemory = EventQueue.open(eventMemory, line.kind)
                }
            },
            onNext = if (eventView.rest.isNotEmpty()) ({ close(openEvent, "Следующее") }) else null,
            onSkipAll = {
                Journal.note(LogCode.NOTICE, "пропущены все — до следующего запуска", "сколько" to eventView.waiting.size)
                eventMemory = EventQueue.skipAll(eventMemory)
            },
        )
        ScreenMarks(place, PopupCode.NOTICE)
        return true
    }
    return false
}

/** Просьба фразы, когда копии ключей нет, уже была (план КК, КК7 б) — больше не показывается. */
private const val NO_COPY_ASKED = "keycopy.asked.v1"

/** Текст извещения о перерегистрации (ДУ9) — для этой стороны, тексты §2б. */
private fun reregNoticeText(
    e: io.tima.core.network.EventStreamProtocol.Decision.Rereg?,
    me: String,
    w: io.tima.core.words.AuthWords,
): String {
    if (e == null) return ""
    val isNew = e.newUserId == me
    val from = reregDate(e.windowFrom)
    val to = reregDate(e.windowTo)
    return when (e.kind) {
        // Смена номера (ДУ9): всем устройствам — «номер меняется», в окне — «пора подтвердить».
        "phone_started" -> w.phoneChangeOthers(e.phone)
        "phone_window" -> w.phoneChangeWindow(to)
        "phone_done" -> when (e.outcome) {
            "changed" -> w.phoneChangeDone(e.phone)
            "cancelled" -> w.phoneChangeCancelled
            else -> w.phoneChangeExpired
        }
        "started" -> w.reregOldAbout
        "disputed" -> if (isNew) w.reregDisputedNewAbout(from, to) else w.reregClaimedAbout(from, to)
        "window" -> if (isNew) w.reregWindowNew(to) else w.reregWindowOld(to)
        else -> when (e.outcome) {
            "extended" -> w.reregExtended(from, to)
            "new" -> if (isNew) w.reregNewWon else w.reregOldLost
            else -> if (isNew) w.reregNewLost("") else w.reregOldWon
        }
    }
}

/** Разрешение на уведомления спрошено само — один раз на установку (ВЗ0б). */
private const val NOTICES_AUTO_ASKED = "notices.autoAsked"

/** «Позже» — неделя (решение заказчика 2026-09-26). */
private const val BG_LATER_MS = 7L * 24 * 60 * 60 * 1000

/** Код журнала беды: уведомления и канал — `BG-NOTICES`, батарея — `BG-POWER`. */
/**
 * Где системный вопрос про уведомления (ВЗ0б) — для очереди событий: пока он не решён,
 * событие про уведомления — «не знаю» (заказчик 2026-09-27).
 */
internal enum class NoticesAsk {
    /** Ещё не прочитали, спрашивали ли в прошлые запуски. */
    Deciding,

    /** Системное окно на экране. */
    Asking,

    /** Отказали только что — событие ждёт следующего запуска. */
    DeniedNow,

    /** Спрашивать нечего или ответ «разрешить»: событие по обычным правилам. */
    Settled,
}

/**
 * Что предлагает сервер этой платформе.
 *
 * Платформу называем в самом вопросе: пакеты у ПК и телефона разные, а сервер без этого
 * слова отвечает про Android — так он отвечал до 2026-09-06, и установленные клиенты на
 * это рассчитывают (О1).
 *
 * Ошибки связи здесь становятся исключением, а не пустым ответом: `null` означает «сервер
 * обновления не раздаёт», и подменять им «мы не дозвонились» значило бы сказать человеку,
 * что обновлений нет, когда мы этого не знаем.
 */
private suspend fun versionOffer(network: DevicePorts, platform: Platform): UpdateOffer? =
    when (val answer = network.appVersion.latest(platform.packageKind)) {
        is AppVersionResult.Version -> UpdateOffer(
            versionCode = answer.versionCode,
            versionName = answer.versionName,
            url = answer.url,
            notes = answer.notes,
            stream = answer.stream,
            sha256 = answer.sha256,
            size = answer.size,
            minClient = answer.minClient,
            important = answer.important,
        )
        AppVersionResult.NotConfigured -> null
        is AppVersionResult.NoConnection -> error("нет связи")
        is AppVersionResult.Refused -> error("отказ ${answer.status}")
    }

