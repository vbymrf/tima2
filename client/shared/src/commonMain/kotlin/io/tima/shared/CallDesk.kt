package io.tima.shared

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import io.tima.core.call.CallEngine
import io.tima.core.call.CallStage
import io.tima.core.database.SqlChatBook
import io.tima.core.diag.Journal
import io.tima.core.diag.LogCode
import io.tima.core.network.GroupsOverHttp
import io.tima.core.ui.Tima
import io.tima.core.ui.words
import io.tima.domain.chat.ChatKind
import io.tima.domain.chat.ChatSummary
import io.tima.domain.chat.CreateGroupChat
import io.tima.domain.chat.PersonLook
import io.tima.domain.chat.RotateStep
import io.tima.domain.chat.line
import io.tima.feature.chat.CallsStore
import io.tima.feature.chat.PERSON_FIRST_LINE
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * **Звонок** — держатель темы (ПЛАН-(РК) РК5): журнал звонков, ведущий звонка и стенд (они у процесса,
 * [CallKeep]), вид и увеличение своего видео, фильтры, групповой звонок с приглашениями и то, кто создал
 * группу звонка.
 *
 * Книга, список чатов и Социум приходят держателями: звонок зовёт человека так же, как его зовёт книга.
 */
@Stable
internal class CallDesk(
    val core: AppCore,
    val chatsDesk: ChatsDesk,
    val bookDesk: BookDesk,
    val sociumDesk: SociumDesk,
    val callEngine: CallEngine?,
) : CoreNames by core {
    // Режим адаптации и увеличение (ПЛАН-(ЗН) ЗН5, ЗН8). Снимок берётся при начале звонка. Вид окна один (ЗН9).
    // ПК (движок с выбором устройств) — своя обрезка кнопками (ФЗ17, решение 10): ступень и сдвиг, без руки.
    val pcZoom = callEngine is io.tima.core.call.CallDevices
    private val callLookNowWarm = Warm(
        environment.settings.all().map {
            CallLookSnap(
                io.tima.core.call.CallLookKeys.adapt(it),
                if (pcZoom) io.tima.core.call.CallLookKeys.pcCrop(it) else io.tima.core.call.CallLookKeys.preset(it),
            )
        }.distinctUntilChanged(),
        CallLookSnap(adapt = false, preset = io.tima.core.call.CameraCrop.FULL),
    )
    val callLookNow get() = callLookNowWarm.value
    // Выбор увеличения — для строки в листе звонка (ФЗ11).
    private val zoomSavedWarm = Warm(
        environment.settings.all().map { io.tima.core.call.CallLookKeys.zoom(it) to io.tima.core.call.CallLookKeys.hand(it) }.distinctUntilChanged(),
        1f to io.tima.core.call.CallHand.Right,
    )
    val zoomSaved get() = zoomSavedWarm.value
    // Последний открытый раздел листа «Фильтры» (ФЗ9).
    private val filterSectionWarm = Warm(
        environment.settings.all().map { io.tima.core.call.FilterSection.of(it[io.tima.core.call.CallFilterKeys.SECTION]) }.distinctUntilChanged(),
        io.tima.core.call.FilterSection.Beauty,
    )
    val filterSection get() = filterSectionWarm.value
    var callLook by mutableStateOf<CallLookSnap?>(null)
    // Фильтры своего видео (ПЛАН-(ФЗ)): выбор помнится в настройках устройства (решение 6) и сразу уходит в движок.
    private val savedFiltersWarm = Warm(
        environment.settings.all().map { io.tima.core.call.CallFilterKeys.read(it) }.distinctUntilChanged(),
        null,
    )
    val savedFilters get() = savedFiltersWarm.value
    // Журнал звонков (Ж2): поток из базы плюс поход на сервер при открытии вкладки.
    //
    // Читается как переписка, наполняется иначе: переписка приезжает кадрами событий и
    // расшифровывается, а журнал сервер знает сам — сходили, записали, показали.
    val callsLog = CallsStore(
        log = environment.callLog,
        history = network.callHistory,
        scope = scope,
        me = session.userId,
        settings = environment.settings,
        now = { msNow() },
        // Просмотрено — на все устройства человека: сервер разошлёт «seen» лентой,
        // а здесь строки снимаются сразу, не дожидаясь её.
        seenRemote = { ids ->
            ids.forEach { assembled.notices.missedSeen(it) }
            network.calls.seen(ids)
        },
    )
    private val callsStateWarm = Warm(callsLog.state)
    val callsState get() = callsStateWarm.value
    // Звонок: окно 0 живёт, пока идёт разговор (макет 21-call.md, решение заказчика
    // 2026-09-19). Движок приходит от платформы — общий код Context не видит; `null`
    // означает «эта платформа звонить не умеет», и тогда окна 0 нет вовсе.
    // Стенд звонков — испытательный режим за флагом (ПЛАН-(С)-СТЕНДА-ЗВОНКОВ §4).
    //
    // **Заводится всегда, даже когда флаг выключен**, и это не расточительство: он
    // хранит выбранный набор публикации, а набор работает и без стенда — выключение
    // флага уносит обвязку, но не выбор. Замеров при выключенном флаге он не делает.
    //
    // Стенд и ведущий звонка — у процесса ([CallKeep], заказчик 2026-09-30, 1а): окно Android
    // пересоздаётся системой, и прогон со звонком не должны уходить вместе с ним.
    val kept = CallKeep.kept(session.deviceId, callEngine) { keepScope ->
        val bench = BenchStore(environment.settings, callEngine, keepScope)
        // Набор — ЛЯМБДОЙ, а не значением: `CallHost` живёт от запуска до запуска, а набор
        // меняют на экране стенда посреди его жизни. Снятый значением, он застыл бы на том,
        // что было выбрано при старте.
        //
        // Прогон — звонок при нажатой «Начать прогон» (`armed`), и кодек пресета в нём не
        // заменяется (заказчик 2026-09-25). Без неё звонок обычный, даже при включённом
        // испытательном режиме, — кодек по умению телефона.
        //
        // Испытательный режим выключен — набора нет вовсе: обычный звонок, H.264 или VP8,
        // потолок от сервера (ПЛАН-(В)-ВИДЕО.md В3, В5б). Стенд при этом не меняется.
        // «Видео при сворачивании» (1в) — ссылкой на поток настроек: меняют посреди жизни.
        val cameraInBackground = environment.settings.all()
            .map { io.tima.core.call.HardwareCodingKeys.cameraInBackground(it) }
            .stateIn(keepScope, kotlinx.coroutines.flow.SharingStarted.Eagerly, false)
        val host = CallHost(
            network.calls,
            callEngine,
            keepScope,
            preset = { bench.state.value.let { if (it.on) it.preset.copy(exact = it.armed) else null } },
            cameraInBackground = { cameraInBackground.value },
            ringback = io.tima.core.call.CallTones::ringback,
            busyTone = io.tima.core.call.CallTones::busy,
        )
        CallKeep.Kept(callEngine, bench, host)
    }
    val bench = kept.bench
    private val benchStateWarm = Warm(bench.state)
    val benchState get() = benchStateWarm.value
    val callHost = kept.host
    // Входящий звонок приходит каналом событий. Имя собеседника берём тем же механизмом,
    // что везде (Д14): карточка справочника поверх книги — иначе человек увидит
    // идентификатор вместо имени ровно в тот момент, когда решает, брать ли трубку.
    //
    // Каждое событие — по порядку, из очереди (`CallPings`, отчёт FTPB 2026-09-27). Раньше
    // окно читало одно значение, и «звонит» нового звонка затиралось «завершён» прошлого.
    // `callPingsSeen` — сколько событий съедено: по нему поручение из строки звонка ниже
    // узнаёт, что звонок мог стать нашим.
    var callPingsSeen by mutableStateOf(0L)
    // Названия групп для вызова в групповой звонок: список переписок собирается ниже, а
    // события звонка разбираются здесь (заполняется по списку, см. `groupTitleOf`).
    val groupTitles = androidx.compose.runtime.mutableStateMapOf<String, String>()
    // ── ПОРУЧЕНИЕ ИЗ СТРОКИ ЗВОНКА (ВЗ1, ВЗ2) ──────────────────────────────
    //
    // «Принять» на замке или нажатие на полноэкранный вызов поднимает окно; звонок к этому
    // времени мог ещё не дойти до `CallHost` (окно новое, лента применится через миг).
    // Поэтому ждём, пока звонок станет нашим, и только тогда исполняем.
    private val callOrderWarm = Warm(CallRequests.order)
    val callOrder get() = callOrderWarm.value
    // ── ГРУППОВОЙ ЗВОНОК (ПЛАН-(ГЗ)-ГРУППОВЫХ-ЗВОНКОВ ГЗ5–ГЗ7) ──────────────────────
    //
    // Настройка, журнал звонка, полоса «Идёт звонок» и приглашения — у [GroupCallDesk];
    // сам звонок — у [CallHost]. Приглашение — обычное сообщение со ссылкой на группу в
    // личную переписку: формат конверта не меняется (Plan.md §0.0, решение 5), а войти по
    // ссылке может только участник группы — это проверяет сервер.
    val groupDesk = GroupCallDesk(
        calls = network.calls,
        groups = GroupsOverHttp(network.groups),
        createChat = CreateGroupChat(
            groups = GroupsOverHttp(network.groups),
            directory = network.directory,
            chats = SqlChatBook(environment.db, environment.cipher),
            rotator = { groupId, reason ->
                if (assembled.keyOrchestrator.rotate(groupId, reason)) RotateStep.Rotated else RotateStep.Refused("ротация не удалась")
            },
        ),
        host = callHost,
        scope = scope,
        me = session.userId,
        sendTo = { userId, text -> environment.send.send(bookDesk.openPersonalChat(userId, null, null, "приглашение в звонок"), text) },
        // Новая временная группа — сразу в «Чаты»: её срок узнаём сверкой групп.
        onCallGroupCreated = { scope.launch { runCatching { assembled.receiver.syncGroups() } } },
        onShowCall = { showCall() },
        invitedBefore = { groupId ->
            runCatching { environment.settings.all().first()[INVITED_PREFIX + groupId] }.getOrNull()
                ?.split(',')?.filter { it.isNotBlank() }?.toSet().orEmpty()
        },
        rememberInvited = { groupId, who -> runCatching { environment.settings.put(INVITED_PREFIX + groupId, who.joinToString(",")) } },
        myTitle = {
            core.peopleCards[session.userId]?.let { me -> me.nick?.takeIf { it.isNotBlank() }?.let { "@$it" } ?: io.tima.domain.chat.selfName(me.userName) ?: me.name }
        },
    )
    private val callGroupsTtlWarm = Warm(assembled.callGroups)
    val callGroupsTtl get() = callGroupsTtlWarm.value
    // Короткое слово во вкладке «Звонки»: «Чат удалён», «Звонок сейчас не идёт» — и гаснет.
    var callsNote by mutableStateOf<String?>(null)
    // ── ГРУППА ЗВОНКА: СОЗДАТЕЛЬ ─────────────────────────────────────────────
    //
    // Заказчик 2026-10-02: имя человека (не ник), создавшего групповой звонок, — отдельной
    // строкой в окне звонка, в списках «Чаты» и «Группы», в шапке переписки; его аватар — с
    // «ГЗ» поверх. Создатель временной группы звонка — её владелец.
    // Владелец — из сверки групп при запуске; окно «Социум» знает его тоже, но загружается
    // только при открытии, и до того строки «кто создал» не было (проверка 2026-10-02).
    private val callOwnersWarm = Warm(assembled.callOwners)
    val callOwners get() = callOwnersWarm.value
    val callOwnerOf: (String) -> String? = { groupId ->
        groupId.takeIf { it in callGroupsTtl }?.let { gid ->
            callOwners[gid] ?: sociumDesk.socialState.mine.firstOrNull { it.groupId == gid }?.ownerId?.ifBlank { null }
        }
    }
    val callCreatorName: (String) -> String? = { groupId -> callOwnerOf(groupId)?.let(bookDesk.creatorNameOf) }
    val callCreatorFace: (String) -> String? = { groupId -> callOwnerOf(groupId)?.let(bookDesk.creatorFaceOf) }
    val callGroupOf: (ChatSummary) -> io.tima.feature.chat.CallGroupLook? = { chat ->
        if (chat.kind == ChatKind.Group && chat.chatId in callGroupsTtl) {
            io.tima.feature.chat.CallGroupLook(callCreatorName(chat.chatId), callCreatorFace(chat.chatId))
        } else {
            null
        }
    }
    /**
     * Начать звонок откуда угодно — из шапки переписки, из книги, с личной страницы.
     *
     * **Одно место, а не три копии.** Звонок — это три шага подряд: позвать `CallHost`,
     * перейти в окно 0 и **закрыть подокно**. Забытый третий шаг и был бедой первого
     * живого звонка (ЗВ1): звонок шёл под открытой перепиской, и его не было видно.
     * Три копии этой тройки разошлись бы на первой же правке.
     */
    val callPerson: (String, String, Boolean) -> Unit = { peerId, name, video ->
        callHost.start(peerId, name, video)
        showCall()
    }

    /** Держать подписки — зовётся при создании держателя. */
    @Composable
    fun hold() {
        callLookNowWarm.hold()
        zoomSavedWarm.hold()
        filterSectionWarm.hold()
        savedFiltersWarm.hold()
        callsStateWarm.hold()
        benchStateWarm.hold()
        callOrderWarm.hold()
        callGroupsTtlWarm.hold()
        callOwnersWarm.hold()
    }
}

/** Держатель звонка — один на `App`. */
@Composable
internal fun rememberCallDesk(
    core: AppCore,
    chatsDesk: ChatsDesk,
    bookDesk: BookDesk,
    sociumDesk: SociumDesk,
    callEngine: CallEngine?,
): CallDesk {
    val desk = remember(core, chatsDesk, bookDesk, sociumDesk, callEngine) { CallDesk(core, chatsDesk, bookDesk, sociumDesk, callEngine) }
    desk.hold()
    return desk
}

/** Стандарт звонка при обновлении: один раз, дальше выбор человека не трогается. */
@Composable
internal fun CallDesk.LookJobs() {
    // Стандарт при обновлении (ФЗ13, заказчик 2026-11-12, вариант «б»): один раз — увеличение 1.3× обеими (телефон),
    // фильтры включены, «Сглаживание» 50; дальше выбор человека не трогается.
    LaunchedEffect(pcZoom) {
        runCatching {
            val all = environment.settings.all().first()
            val writes = io.tima.core.call.CallDefaults.writes(all, phone = !pcZoom)
            if (writes.isNotEmpty()) {
                writes.forEach { (k, v) -> environment.settings.put(k, v) }
                Journal.note(LogCode.CALL, "стандарт звонка при обновлении", "что" to writes.keys.joinToString(" "))
            }
        }
    }
}

/**
 * Ведущий звонка: настройка устройств, аппаратное кодирование, события звонка с сервера, приказ из строки
 * уведомления, возврат после конца звонка и строка в журнале звонков.
 */
@Composable
internal fun CallDesk.HostJobs() {
    val wordsNow = Tima.words
    // Выбор микрофона, колонок и камеры — в движок с запуска (ПЛАН-(ПК)-ЗВОНКОВ-ПК).
    followCallSetup(callEngine as? io.tima.core.call.CallDevices, environment.settings)
    // Переключатели «Настройки → Звонки» — в движок, и в идущий звонок тоже (ПЛАН-(В)-ВИДЕО.md В4).
    LaunchedEffect(callEngine) {
        val live = callEngine ?: return@LaunchedEffect
        environment.settings.all().collect { live.setHardwareCoding(io.tima.core.call.HardwareCodingKeys.read(it)) }
    }
    LaunchedEffect(assembled) {
        assembled.callPings.each { callPing ->
            val parts = callPing.split("|")
            when {
                // **Сверяем, о каком звонке речь.** Раньше любой кадр `call.state` клал нашу
                // трубку: у человека может идти один звонок и висеть отказ по другому, и
                // чужой конец обрывал живой разговор.
                // Ответили на другом устройстве этого же человека: закрываем окно, звонок
                // не трогаем — он идёт там.
                parts.size == 3 && parts[0] == "перехвачен" ->
                    if (callHost.active && callHost.callIs(parts[1])) callHost.takenElsewhere()
                parts.size == 3 && parts[0] == "конец" ->
                    // Слово сервера едет дальше: `busy` означает, что собеседник занят
                    // другим разговором, и сказал это его собственный телефон.
                    if (callHost.active && callHost.callIs(parts[1])) callHost.ended(parts[2])
                // Собеседник вышел из комнаты — по вебхуку SFU, а не нажатием. Так кончается
                // звонок, у которого вторую сторону убили или она потеряла сеть насовсем:
                // нажимать «Завершить» там было некому.
                //
                // **Проверяем, чей уход.** Сегодня звонок один на один, и уход собеседника
                // его кончает; в группе уход одного из пятерых разговора не кончит, и менять
                // придётся здесь.
                parts.size == 3 && parts[0] == "ушёл" ->
                    if (callHost.active && callHost.peerIs(parts[2])) callHost.hangUp()
                // Вызов не забрало ни одно устройство собеседника. Трубку не кладём: это
                // слово о связи, а не о человеке (ADR-0025 §1а).
                parts.size == 3 && parts[0] == "недоступен" -> callHost.peerOffline(parts[1])
                // Вызов дошёл до телефона собеседника (ВЗ0а): «Вызов…» становится «Звонит».
                parts.size == 3 && parts[0] == "доставлен" -> callHost.peerRinging(parts[1])
                // Зовут в групповой звонок (ГЗ3): принять — войти в звонок группы.
                parts.size == 5 && parts[0] == "группа" -> {
                    val callId = parts[1]
                    val fromId = parts[2]
                    people.want(listOf(fromId))
                    val title = groupTitles[parts[4]] ?: wordsNow.groupCall.title
                    callHost.ringGroup(callId, parts[4], title, fromId, video = parts[3] == "video")
                    showCall()
                }
                // Команда создателя группового звонка — мне (решения 5, 6, 17).
                parts.size == 4 && parts[0] == "команда" -> callHost.controlled(parts[1], parts[2], parts[3])
                parts.size == 3 && parts[0].isNotEmpty() -> {
                    val (callId, fromId, kind) = parts
                    people.want(listOf(fromId))
                    callHost.ring(
                        callId = callId,
                        fromId = fromId,
                        // Словарь «Вида» здесь ещё не собран — он ниже; для входящего
                        // довольно того, как человек назвал себя сам. Имя из книги подставит
                        // экран, когда звонок откроется.
                        fromName = core.peopleCards[fromId]?.line(PersonLook.DEFAULT, PERSON_FIRST_LINE).orEmpty(),
                        video = kind == "video",
                    )
                    showCall()
                }
            }
            callPingsSeen++
        }
    }
    LaunchedEffect(callOrder, callHost.active, callPingsSeen) {
        val order = callOrder ?: return@LaunchedEffect
        if (!callHost.active || !callHost.callIs(order.callId)) return@LaunchedEffect
        CallRequests.done(order.callId)
        showCall()
        people.want(listOf(callHost.peerUserId))
        if (order.accept && callHost.incoming && callHost.state.stage != CallStage.Connected) {
            assembled.notices.callOver(order.callId)
            Journal.note(LogCode.CALL, "приняли из строки уведомления", "звонок" to order.callId.take(8))
            callHost.accept()
        }
    }
    // Отчёт 3TFA, 2026-12-07: окно ПК в трее не перерисовывается, и звонок, начавшийся и принятый на телефоне, пока оно
    // спрятано, для эффекта по ключу не случался вовсе — через час окно открылось на «Принять или отклонить».
    LaunchedEffect(navigator, callHost) { leaveEndedCall(navigator) { callHost.active } }
    LaunchedEffect(callHost.active) {
        // Разговор кончился — за строкой о нём идём сейчас, а не при следующем заходе
        // во вкладку. На журнал смотрят СРАЗУ после звонка, и строка, появляющаяся
        // через минуту, читается как потеря.
        //
        // Срабатывает и при запуске, когда звонка нет вовсе, — и это не лишнее: счётчик
        // пропущенных обязан быть верным до того, как во вкладку заглянут, а не после.
        if (!callHost.active) callsLog.callEnded()
    }
}

/** Групповой звонок: приглашения и полоса «Идёт звонок», сроки временных групп, события групп, слово во вкладке «Звонки». */
@Composable
internal fun CallDesk.GroupJobs() {
    LaunchedEffect(groupDesk) {
        people.want(listOf(session.userId))
        callHost.myUserId = { session.userId }
        callHost.onStarted = { groupId, _, invited -> groupDesk.sendInvites(groupId, invited) }
        // Строки звонка в переписке группы — у себя, в переписку не уходят (8б).
        callHost.onGroupLine = { groupId, key, text -> runCatching { environment.journal.note(groupId, key, text, msNow()) } }
    }
    // Сроки временных групп — при запуске, чтобы «удалится через» было видно сразу.
    LaunchedEffect(assembled) { runCatching { assembled.receiver.syncGroups() } }
    LaunchedEffect(assembled) {
        assembled.groupEvents.collect { (groupId, state) ->
            if (state == "deleted") groupDesk.live.remove(groupId) else groupDesk.refresh(groupId)
            groupDesk.inviteChanged(groupId, state, chatsDesk.groupTitleOf(groupId))
        }
    }
    LaunchedEffect(callsNote) {
        if (callsNote != null) {
            kotlinx.coroutines.delay(CALLS_NOTE_MS)
            callsNote = null
        }
    }
}

/** Снимок «как показывать звонок» на время одного звонка (ПЛАН-(ЗН)): вид, режим адаптации, увеличение с начала. */
internal data class CallLookSnap(val adapt: Boolean, val preset: io.tima.core.call.CameraCrop)

/** Кому уже уходило приглашение в группу звонка — ключ настроек устройства + номер группы. */
private const val INVITED_PREFIX = "call.group.invited."

/** Сколько висит короткое слово во вкладке «Звонки» («Чат удалён»). */
private const val CALLS_NOTE_MS = 2_500L
