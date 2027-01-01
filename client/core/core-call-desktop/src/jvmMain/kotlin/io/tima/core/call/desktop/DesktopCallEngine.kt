package io.tima.core.call.desktop

import com.sun.jna.Pointer
import io.tima.core.call.CallDoor
import io.tima.core.call.CallPeer
import io.tima.core.call.BenchAttribute
import io.tima.core.call.PeerIncoming
import io.tima.core.call.GroupRoom
import io.tima.core.call.VideoPause
import io.tima.core.call.BASE_PRESET
import io.tima.core.call.BandWindow
import io.tima.core.call.EstimateNotes
import io.tima.core.call.IncomingBand
import io.tima.core.call.ReceiveLimit
import io.tima.core.call.ReceiveTeller
import io.tima.core.call.Resubscribe
import io.tima.core.call.SendLimit
import io.tima.core.call.cappedTo
import io.tima.core.call.userOfIdentity
import io.tima.core.call.CenterCrop
import io.tima.core.call.CameraCrop
import io.tima.core.call.CallEngine
import io.tima.core.call.CallQuality
import io.tima.core.call.CallStage
import io.tima.core.call.CallDevices
import io.tima.core.call.CallSetup
import io.tima.core.call.CallState
import io.tima.core.call.Degradation
import io.tima.core.call.LayerMode
import io.tima.core.call.VideoCodec
import io.tima.core.call.VideoPreset
import io.tima.core.call.PictureVideo
import io.tima.core.call.PublishPreset
import io.tima.core.call.VideoHandle
import io.tima.core.call.VideoPicture
import io.tima.core.diag.Journal
import io.tima.core.diag.LogCode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import livekit.proto.AudioEncoding
import livekit.proto.AudioSourceOptions
import livekit.proto.AudioSourceType
import livekit.proto.ConnectRequest
import livekit.proto.ConnectionQuality
import livekit.proto.ConnectionState
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import livekit.proto.CaptureVideoFrameRequest
import livekit.proto.SetPlayoutDeviceRequest
import livekit.proto.SetRecordingDeviceRequest
import livekit.proto.CreateAudioTrackRequest
import livekit.proto.CreateVideoTrackRequest
import livekit.proto.DegradationPreference
import livekit.proto.NewVideoSourceRequest
import livekit.proto.VideoBufferInfo
import livekit.proto.VideoEncoding
import livekit.proto.VideoSourceResolution
import livekit.proto.VideoSourceType
import livekit.proto.VideoCodec as LkVideoCodec
import livekit.proto.DisconnectRequest
import livekit.proto.FfiEvent
import livekit.proto.FfiRequest
import livekit.proto.GetAudioDevicesRequest
import livekit.proto.LocalTrackMuteRequest
import livekit.proto.NewAudioSourceRequest
import livekit.proto.NewPlatformAudioRequest
import livekit.proto.NewVideoStreamRequest
import livekit.proto.OwnedTrack
import livekit.proto.OwnedTrackPublication
import livekit.proto.PublishTrackRequest
import livekit.proto.ReadyForRoomEventRequest
import livekit.proto.RoomEvent
import livekit.proto.RoomOptions
import livekit.proto.SetSubscribedRequest
import livekit.proto.TrackKind
import livekit.proto.GetStatsRequest
import io.tima.core.call.RemoteVideoWatch
import io.tima.core.call.RemoteVideoLoss
import io.tima.core.call.CodecChoice
import io.tima.core.call.PeerCodecs
import livekit.proto.AttributesEntry
import livekit.proto.SetLocalAttributesRequest
import livekit.proto.UnpublishTrackRequest
import livekit.proto.TrackPublishOptions
import livekit.proto.TrackSource
import livekit.proto.VideoBufferType
import livekit.proto.VideoRotation
import livekit.proto.VideoStreamEvent
import livekit.proto.VideoStreamType

/**
 * Звонок на ПК — `livekit-ffi`, маршрут A (doc_mig/ПЛАН-(ПК)-ЗВОНКОВ-ПК.md).
 *
 * Ведёт себя как `LiveKitCallEngine` на Android — те же стадии, те же слова в журнале,
 * те же правила «кто в комнате» и «разговор кончился». Отличается устройством: SDK здесь
 * не объект Kotlin, а сервер внутри нативной библиотеки, и говорим мы с ним сообщениями.
 *
 * ── ЗВУК ДЕЛАЕТ LIBWEBRTC, А НЕ МЫ ──────────────────────────────────────────
 *
 * `PlatformAudio` включает ADM WebRTC — тот же модуль, что работает с микрофоном на
 * Android. Он сам берёт микрофон Windows, сам играет собеседника в колонки и **сам
 * подаёт сыгранное в эхоподавление**: образец для APM у него в руках. Своего захвата и
 * вывода звука у нас нет, и это главное, что спасает маршрут A (§2б плана).
 *
 * ── ПОТОКИ ──────────────────────────────────────────────────────────────────
 *
 * Всё состояние движка меняется на одном потоке ([worker]): события комнаты приходят из
 * потоков библиотеки, и обработка их там же дала бы гонки с командами экрана. Исключение
 * одно — кадры видео: они разбираются прямо в потоке библиотеки, потому что их тридцать в
 * секунду и очередь им только мешает.
 */
class DesktopCallEngine private constructor(private val scope: CoroutineScope) : CallEngine, CallDevices, io.tima.core.call.FilterPreview {

    companion object {
        /**
         * Движок — если библиотека на месте. Иначе `null`, и ПК остаётся без звонков
         * честно (ПК0): «Принять» не показывается вовсе.
         */
        fun createOrNull(scope: CoroutineScope): DesktopCallEngine? {
            if (Ffi.libraryFile() == null) {
                Journal.trouble(LogCode.CALL, "нет библиотеки звонков ПК — звонков на этом ПК не будет")
                return null
            }
            return DesktopCallEngine(scope)
        }
    }

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    private val worker = Dispatchers.IO.limitedParallelism(1)

    private val _state = MutableStateFlow(CallState())
    override val state: StateFlow<CallState> = _state.asStateFlow()

    private val _localVideo = MutableStateFlow<VideoHandle?>(null)
    override val localVideo: StateFlow<VideoHandle?> = _localVideo.asStateFlow()

    private val _remoteVideo = MutableStateFlow<VideoHandle?>(null)
    override val remoteVideo: StateFlow<VideoHandle?> = _remoteVideo.asStateFlow()

    // ── ГРУППОВОЙ ЗВОНОК (ПЛАН-(ГЗ)-ГРУППОВЫХ-ЗВОНКОВ ГЗ8) ─────────────────────────────
    private val _peers = MutableStateFlow<List<CallPeer>>(emptyList())
    override val peers: StateFlow<List<CallPeer>> = _peers.asStateFlow()

    /** Группа идущего звонка; `null` — звонок на двоих. */
    @Volatile
    private var group: GroupRoom? = null

    /**
     * Картинки участников группового: по потоку кадров. Читается потоком библиотеки при
     * каждом кадре — отсюда потокобезопасная таблица.
     */
    private val groupRemotes = java.util.concurrent.ConcurrentHashMap<Long, GroupRemote>()

    private class GroupRemote(val identity: String, val sid: String, val track: Long, val stream: Long, val handle: Frames)

    /** Атрибуты участников — «свернул приложение» у каждого (1б). */
    private val peerAttributes = HashMap<String, Map<String, String>>()

    /** Кто говорит — по `active_speakers_changed`. */
    private var speaking = emptySet<String>()

    /** Потолок высоты своего видео по числу участников; `null` — не урезано. */
    private var ceilingHeight: Int? = null

    // Входящее видео группового — по каждому участнику (заказчик 2026-10-01).
    private val peerLoss = java.util.concurrent.ConcurrentHashMap<String, RemoteVideoLoss>()
    private val peerNumbers = java.util.concurrent.ConcurrentHashMap<String, PeerIncoming>()
    private var groupJob: Job? = null
    private var benchSaid = ""

    // ── ПОЛОСА (ПЛАН-(ПЗ)-ПОЛОСЫ-ЗВОНКА.md, 2026-10-15) ─────────────────────────
    //
    // Правила общие с телефоном (`Bandwidth.kt`); у ПК свои ограничения библиотеки:
    // - события «сервер приостановил видео» livekit-ffi не отдаёт (проверено до v0.12.83) — паузу
    //   выводим по признакам (ПЗ2);
    // - битрейт камеры на ходу не меняется — по слову собеседника камера переопубликуется, не
    //   чаще раза в 10 с (ПЗ7);
    // - видимости вида и флага кодера (ПЗ3) у ПК нет.

    private var receiveTeller: ReceiveTeller? = null
    private var sendLimit: SendLimit? = null
    private var peerReceiveSaid: Int? = null
    private var benchLimitSaid = false
    /** Потолок битрейта камеры по слову собеседника, кбит/с; `null` — потолок сервера (ПЗ7). */
    private var limitKbps: Int? = null
    private var limitPublishedAt = 0L
    private val resubscribe = Resubscribe()
    /** Чьё видео, по признакам, сервер держит на паузе (ПЗ2). */
    private val inferredPaused = HashSet<String>()
    @Volatile private var lastEstimate: Double? = null

    private fun ordinaryCall(): Boolean = preset?.name == BASE_PRESET

    private fun ceilingKbps(): Int = (preset?.video?.bitrate ?: 800_000) / 1000

    /** Два опроса без новых байт подряд — признаки паузы (ПЗ2). */
    private class PausePoll {
        var last = -1L
        var still = 0
    }

    /**
     * ПЗ2: пауза сервера по признакам. Видео шло (байты были), собеседник его не выключал (камера
     * не приглушена, атрибут `tima.video` пуст), мы его принимаем и смотрим, звонок идёт — а новых
     * байт нет 6 с. Тогда, скорее всего, его погасил сервер нехваткой полосы (`allow_pause`), и
     * человек видит «Видео выключено: не хватает связи», а не «видео не приходит».
     */
    private fun inferPause(identity: String, kto: String, poll: PausePoll, bytes: Long?, eligible: Boolean) {
        val flowing = bytes != null && poll.last >= 0 && bytes > poll.last
        if (eligible && bytes != null && bytes > 0 && bytes == poll.last) poll.still++ else if (flowing || !eligible) poll.still = 0
        if (bytes != null) poll.last = bytes
        val now = identity in inferredPaused
        if (!now && poll.still >= PAUSE_STILL_POLLS) {
            inferredPaused += identity
            _state.value = _state.value.copy(videoPaused = true)
            Journal.trouble(LogCode.CALL_PAUSE, "похоже, сервер приостановил видео собеседника — по признакам", "кто" to kto, "без новых байт с" to poll.still * LOSS_EVERY_MS / 1000)
            if (group != null) resubscribe.paused(identity, System.currentTimeMillis())
        } else if (now && (flowing || !eligible)) {
            inferredPaused -= identity
            _state.value = _state.value.copy(videoPaused = inferredPaused.isNotEmpty())
            resubscribe.resumed(identity)
            Journal.note(
                LogCode.CALL_PAUSE,
                if (flowing) "видео собеседника снова идёт — пауза по признакам кончилась" else "пауза по признакам снята — видео не ждём",
                "кто" to kto,
            )
        }
    }

    /** Атрибут участника — одним ключом; ответ — ошибка словами или `null`. */
    private suspend fun setAttribute(key: String, value: String): String? {
        if (localParticipant == 0L) return "нет комнаты"
        val answer = Ffi.call(PUBLISH_TIMEOUT_MS) { id ->
            FfiRequest(
                set_local_attributes = SetLocalAttributesRequest(
                    local_participant_handle = localParticipant,
                    attributes = listOf(AttributesEntry(key = key, value_ = value)),
                    request_async_id = id,
                ),
            )
        }?.set_local_attributes ?: return "нет ответа"
        return answer.error
    }

    /** Выбранная пара кандидатов из статистики — оценка полосы и счётчики соединения. */
    private fun selectedPair(stats: List<livekit.proto.RtcStats>): livekit.proto.CandidatePairStats? {
        val pairs = stats.mapNotNull { it.candidate_pair?.candidate_pair }
        return pairs.firstOrNull { it.nominated && it.state == livekit.proto.IceCandidatePairState.PAIR_SUCCEEDED }
            ?: pairs.firstOrNull { it.state == livekit.proto.IceCandidatePairState.PAIR_SUCCEEDED }
    }

    private fun estimateNote(notes: EstimateNotes, now: Long, estimate: Double?) {
        notes.next(now, estimate, _state.value.videoPaused)?.let { note ->
            val kbps = note.kbps
            if (kbps == null) {
                Journal.note(LogCode.CALL_ADAPT, "оценки приёма у WebRTC нет", "пауза сервера" to note.paused)
            } else {
                Journal.note(LogCode.CALL_ADAPT, "оценка приёма", "кбит/с" to kbps.toInt(), "пауза сервера" to note.paused)
            }
        }
    }

    /**
     * Звонок на двоих, отправитель (ПЗ7): битрейт камеры по слову собеседника. На ходу его у
     * livekit-ffi не сменить — камера переопубликуется с новым потолком, не чаще раза в 10 с.
     */
    private suspend fun applyPeerLimit() {
        val identity = others.firstOrNull { it != myIdentity } ?: return
        val told = ReceiveLimit.read(peerAttributes[identity]?.get(ReceiveLimit.ATTRIBUTE))
        if (told != peerReceiveSaid) {
            peerReceiveSaid = told
            if (told != null) {
                Journal.note(LogCode.CALL_ADAPT, "собеседник сказал, сколько к нему пролезает", "кбит/с" to told)
            } else {
                Journal.note(LogCode.CALL_ADAPT, "собеседник снял ограничение приёма")
            }
        }
        if (!ordinaryCall()) {
            if (told != null && !benchLimitSaid) {
                benchLimitSaid = true
                Journal.note(LogCode.CALL_ADAPT, "набор стенда — ПЗ7 не применён", "собеседник принимает кбит/с" to told)
            }
            return
        }
        val limit = sendLimit ?: return
        val now = System.currentTimeMillis()
        // Пока нельзя переопубликовать — слово собеседника не тратим: SendLimit считает ступени
        // от момента, когда битрейт поставлен на деле.
        if (cameraSid.isNotEmpty() && now - limitPublishedAt < REPUBLISH_LIMIT_EVERY_MS) return
        limit.next(now, told) ?: return
        val ceiling = ceilingKbps()
        val want = limit.current.takeIf { it < ceiling }
        if (want == limitKbps) return
        val was = limitKbps ?: ceiling
        limitKbps = want
        val codec = cameraCodec
        if (cameraSid.isEmpty() || codec == null) return
        limitPublishedAt = now
        val kbps = want ?: ceiling
        Journal.note(
            LogCode.CALL_ADAPT,
            if (kbps < was) "видео понижено под приём собеседника — камера переопубликована" else "видео повышено — камера переопубликована",
            "кбит/с" to kbps, "было" to was,
        )
        republishCamera(codec)
    }

    /** Чьё видео принимать (страница сетки); `null` — всех. */
    @Volatile
    private var visiblePeers: Set<String>? = null

    // ── Комната. Всё — ручки библиотеки; 0 — нет. ───────────────────────────
    private var room = 0L
    private var localParticipant = 0L
    private var myIdentity = ""
    private var roomState = ConnectionState.CONN_DISCONNECTED
    private val others = LinkedHashSet<String>()

    /**
     * Всё, что библиотека отдала нам во владение и что надо вернуть по концу звонка.
     *
     * Ручка, не отданная назад, держит объект внутри библиотеки до конца процесса. За
     * день звонков это участники, публикации и дорожки каждого из них — утечка, которой
     * не видно, пока ПК не начнёт тормозить.
     */
    private val owned = ArrayList<Long>()

    /** Чужие публикации по sid: нужны, чтобы отписаться от видео (ЗВ11). */
    private val publications = HashMap<String, Publication>()

    private class Publication(val handle: Long, val kind: TrackKind, val identity: String, val screen: Boolean = false)

    /** Камеры, которые собеседник выключил, — по `track_muted`; для [watchLoss]. */
    private val mutedSids = HashSet<String>()

    /** Наблюдатель «видео собеседника нет» — см. [watchLoss]. */
    private var lossJob: Job? = null

    // ── Кто что раскодирует (ПЛАН-(В)-ВИДЕО.md В5) ─────────────────────────────
    /** Что сказал каждый собеседник; нет ключа — ещё не сказал. */
    private val peerCodecs = HashMap<String, Set<VideoCodec>>()

    /** Когда впервые увидели собеседника без слова — ждём [PeerCodecs.WAIT_MS]. */
    private val peerSeen = HashMap<String, Long>()

    /** Собеседники, про которых в журнал уже написано «не сказал». */
    private val peerSilent = HashSet<String>()
    private var peersJob: Job? = null

    /** Публикация камеры: sid — чтобы снять её при смене кодека, и её кодек. */
    private var cameraSid = ""
    private var cameraCodec: VideoCodec? = null

    // ── Звук ────────────────────────────────────────────────────────────────
    private var platformAudio = 0L
    private var micSource = 0L
    private var micTrack = 0L

    // ── Камера (ПК4) ────────────────────────────────────────────────────────
    private var camera: Camera? = null
    private var cameraSource = 0L
    private var cameraTrack = 0L
    private var cameraJob: Job? = null

    /** Пресет публикации звонка: кодек и полоса камеры берутся из него. */
    private var preset: PublishPreset? = null

    // ── Видео собеседника ───────────────────────────────────────────────────
    private class Remote(val sid: String, val track: Long, val stream: Long, val handle: Frames)

    /** Читается потоком библиотеки при каждом кадре — отсюда `@Volatile`. */
    @Volatile
    private var remote: Remote? = null

    private var takeRemote = true
    private var everAnswered = false
    private var brokeAt = 0L

    private val events = Channel<RoomEvent>(Channel.UNLIMITED)
    private var pump: Job? = null

    /**
     * Слушатель событий библиотеки. Кадры — сразу, комната — в очередь на [worker].
     * Ждать здесь нельзя: это поток библиотеки.
     */
    private val listener: (FfiEvent) -> Unit = { event ->
        event.video_stream_event?.let { onVideo(it) }
        event.room_event?.let { events.trySend(it) }
    }

    override suspend fun connect(door: CallDoor, publish: PublishPreset?) = withContext(worker) {
        Ffi.start()?.let { why ->
            Journal.trouble(LogCode.CALL, "движок звонков ПК не загрузился", "причина" to why)
            _state.value = CallState(stage = CallStage.Ended, callId = door.callId, trouble = why)
            return@withContext
        }
        // Комната одна (беда 2026-11-18, отчёт CGER): новый вход при живой прежней — прежнюю отключить, а не бросить
        // в звонке без хозяина. [connects] — номер входа: пока этот ждал ответа, мог начаться следующий.
        val mine = ++connects
        if (room != 0L) {
            Journal.note(LogCode.CALL, "новый вход при живой комнате — прежнюю отключаю", "звонок" to door.callId.take(8))
            val target = room
            Ffi.call(DISCONNECT_TIMEOUT_MS) { id ->
                FfiRequest(disconnect = DisconnectRequest(room_handle = target, request_async_id = id))
            }
        }
        closeRoom()
        preset = publish
        everAnswered = false
        takeRemote = true
        group = door.group
        ceilingHeight = null
        receiveTeller = ReceiveTeller((publish?.video?.bitrate ?: 800_000) / 1000)
        sendLimit = SendLimit((publish?.video?.bitrate ?: 800_000) / 1000)
        peerReceiveSaid = null
        benchLimitSaid = false
        limitKbps = null
        limitPublishedAt = 0L
        resubscribe.forget(emptySet())
        inferredPaused.clear()
        lastEstimate = null
        _state.value = CallState(stage = CallStage.Connecting, callId = door.callId, roomPaused = door.group?.paused == true)
        Ffi.listen(listener)
        pump = scope.launch(worker) { for (event in events) onRoom(event) }

        openAudio()

        val answer = Ffi.call(CONNECT_TIMEOUT_MS) { id ->
            FfiRequest(
                connect = ConnectRequest(
                    url = door.url,
                    token = door.token,
                    options = RoomOptions(
                        auto_subscribe = true,
                        adaptive_stream = publish?.video?.adaptiveStream ?: true,
                        dynacast = publish?.video?.dynacast ?: true,
                    ),
                    request_async_id = id,
                ),
            )
        }?.connect
        val result = answer?.result
        if (mine != connects) {
            // Пока ждали ответа, начался другой вход — этот устарел: его комнату отключить и звонок не трогать.
            Journal.note(LogCode.CALL, "вход устарел — его комнату отключаю", "звонок" to door.callId.take(8))
            result?.let { stale ->
                val target = stale.room.handle.id
                Ffi.call(DISCONNECT_TIMEOUT_MS) { id ->
                    FfiRequest(disconnect = DisconnectRequest(room_handle = target, request_async_id = id))
                }
                Ffi.drop(stale.local_participant.handle.id)
                Ffi.drop(target)
            }
            return@withContext
        }
        if (result == null) {
            val why = answer?.error ?: "нет ответа за ${CONNECT_TIMEOUT_MS / 1000} с"
            // Причина словами и в состоянии: звонок, который «просто не начался», — худшее
            // из состояний (то же правило, что на Android).
            Journal.trouble(LogCode.CALL, "в комнату не вошли", "причина" to why)
            closeRoom()
            _state.value = _state.value.copy(stage = CallStage.Ended, trouble = why)
            return@withContext
        }
        room = result.room.handle.id
        owned += room
        localParticipant = result.local_participant.handle.id
        owned += localParticipant
        myIdentity = result.local_participant.info.identity
        roomPaused(result.room.info.metadata)
        for (who in result.participants) {
            owned += who.participant.handle.id
            others += who.participant.info.identity
            who.publications.forEach { remember(who.participant.info.identity, it) }
            heard(who.participant.info.identity, who.participant.info.attributes)
        }
        roomState = ConnectionState.CONN_CONNECTED
        // События комнаты библиотека держит у себя, пока мы не скажем «готов»: иначе
        // подписка на дорожку собеседника пришла бы раньше, чем мы узнали номер комнаты.
        Ffi.request(FfiRequest(ready_for_room_event = ReadyForRoomEventRequest(room_handle = room)))
        Journal.note(LogCode.CALL, "вошли в комнату", "комната" to door.room)
        settle(door.callId)
        announceDecoding()
        publishMicrophone(publish)
        watchLoss()
        watchPeers()
        if (group != null) watchGroupIncoming()
    }

    /** Что знаем о входящем видео одного участника между опросами. */
    private class PeerWatch {
        /** Принятые байты видео при прошлом опросе — для замера входящего (ПЗ4). */
        var bandGot = -1L
        val pause = PausePoll()
        var qpSum = -1L
        var qpFrames = -1L
        var said = ""
        var got = -1L
        var froze = 0
        var misaligned = ""
        val watch = RemoteVideoWatch()
        var told: RemoteVideoLoss? = null
    }

    /**
     * Входящее видео группового — по каждому участнику, те же строки, что на Android:
     * `кто=` — первые 8 знаков номера (заказчик 2026-10-01). Заодно — свой набор атрибутом
     * для журнала стенда участников и выбор, чьё видео принимать (страница сетки).
     */
    private fun watchGroupIncoming() {
        groupJob?.cancel()
        groupJob = scope.launch(worker) {
            val known = HashMap<String, PeerWatch>()
            val videoBand = BandWindow()
            val allBand = BandWindow()
            var pairGot = -1L
            var wasArriving = false
            val notes = EstimateNotes()
            while (isActive) {
                delay(LOSS_EVERY_MS)
                announceBench()
                applyVisible()
                val present = HashSet<String>()
                var videoSum = 0.0
                var arriving = false
                var fresh = false
                var pairBytes: Long? = null
                var estimate: Double? = null
                for (identity in others.toList()) {
                    if (identity == myIdentity) continue
                    present += identity
                    val me = known.getOrPut(identity) { PeerWatch() }
                    val kto = userOfIdentity(identity).take(8)
                    val published = publications.entries.any { (sid, p) ->
                        p.kind == TrackKind.KIND_VIDEO && p.identity == identity && sid !in mutedSids
                    }
                    var bytes: Long? = null
                    var frames: Long? = null
                    var codec: String? = null
                    groupRemotes.values.firstOrNull { it.identity == identity }?.let { r ->
                        val stats = runCatching {
                            Ffi.call(STATS_TIMEOUT_MS) { id ->
                                FfiRequest(get_stats = GetStatsRequest(track_handle = r.track, request_async_id = id))
                            }?.get_stats?.stats
                        }.getOrNull().orEmpty()
                        if (pairBytes == null) {
                            selectedPair(stats)?.let { pair ->
                                pairBytes = pair.bytes_received
                                estimate = pair.available_incoming_bitrate.takeIf { it > 0 }?.div(1000)
                            }
                        }
                        val inbound = stats.mapNotNull { it.inbound_rtp }.firstOrNull { it.stream.kind == "video" } ?: return@let
                        val got = inbound.inbound
                        bytes = got.bytes_received
                        frames = got.frames_decoded.toLong()
                        codec = inbound.stream.codec_id.let { id ->
                            stats.mapNotNull { it.codec }.firstOrNull { it.rtc.id == id }?.codec?.mime_type?.removePrefix("video/")
                        }
                        val kbit = if (me.got < 0) -1L else (got.bytes_received - me.got) * 8 / (LOSS_EVERY_MS / 1000) / 1000
                        me.got = got.bytes_received
                        val decodeMs = if (got.frames_decoded > 0) Math.round(got.total_decode_time * 10_000 / got.frames_decoded) / 10.0 else null
                        val size = "${got.frame_width}×${got.frame_height}"
                        if (got.freeze_count > me.froze) {
                            me.froze = got.freeze_count
                            Journal.trouble(LogCode.CALL, "видео участника замирало", "кто" to kto, "раз" to got.freeze_count)
                        }
                        if (got.frame_width > 0 && !CenterCrop.aligned(got.frame_width, got.frame_height) && size != me.misaligned) {
                            Journal.trouble(LogCode.CALL, "пришло некратное", "кто" to kto, "кадр" to size, "раскодировщик" to got.decoder_implementation)
                        }
                        me.misaligned = size
                        val decodedNow = got.frames_decoded.toLong()
                        val qp = if (me.qpFrames >= 0 && decodedNow > me.qpFrames) {
                            (got.qp_sum - me.qpSum).toDouble() / (decodedNow - me.qpFrames)
                        } else {
                            null
                        }
                        me.qpSum = got.qp_sum
                        me.qpFrames = decodedNow
                        peerNumbers[identity] = PeerIncoming(
                            frame = size, codec = codec, kbit = kbit.takeIf { it >= 0 }, decoder = got.decoder_implementation.ifBlank { "—" },
                            decodeMs = decodeMs, dropped = got.frames_dropped.toLong(), freezes = got.freeze_count.toLong(),
                            fps = got.frames_per_second, qp = qp,
                        )
                        val line = size + "|" + (kbit / 100) + "|" + got.decoder_implementation + "|" + codec
                        if (line != me.said) {
                            me.said = line
                            Journal.note(
                                LogCode.CALL, "приходящее видео участника",
                                "кто" to kto, "кадр" to size, "кодек" to (codec ?: "—"),
                                "кбит/с" to if (kbit < 0) "считаем" else kbit.toString(),
                                "раскодировщик" to got.decoder_implementation.ifBlank { "—" },
                                "раскод мс" to (decodeMs ?: "—"), "выброшено" to got.frames_dropped,
                            )
                        }
                    }
                    val shownHere = visiblePeers?.contains(identity) != false

                    // ── Полоса: входящее (ПЗ4) и пауза по признакам (ПЗ2) ────────────────
                    val said = peerAttributes[identity]?.get(VideoPause.ATTRIBUTE)
                    val sending = published && said != VideoPause.PAUSED && said != VideoPause.WEAK
                    val watched = takeRemote && shownHere
                    if (sending && watched) {
                        arriving = true
                        val b = bytes
                        if (b == null || me.bandGot < 0 || b < me.bandGot) fresh = true else videoSum += (b - me.bandGot) * 8.0 / LOSS_EVERY_MS
                        if (b != null) me.bandGot = b
                    }
                    inferPause(
                        identity, kto, me.pause, bytes,
                        eligible = sending && watched && !_state.value.roomPaused && _state.value.stage == CallStage.Connected,
                    )

                    val loss = me.watch.next(
                        RemoteVideoWatch.Poll(
                            published = published,
                            excused = !takeRemote || !shownHere || _state.value.roomPaused || _state.value.stage != CallStage.Connected ||
                                identity in inferredPaused,
                            bytes = bytes,
                            frames = frames,
                            codec = codec,
                        ),
                    )
                    if (loss != me.told) {
                        me.told = loss
                        if (loss == null) peerLoss.remove(identity) else peerLoss[identity] = loss
                        when (loss) {
                            null -> Journal.note(LogCode.CALL, "видео участника снова показывается", "кто" to kto)
                            RemoteVideoLoss.NotArriving -> Journal.trouble(LogCode.CALL, "видео участника не приходит", "кто" to kto)
                            is RemoteVideoLoss.NotDecoding -> Journal.trouble(LogCode.CALL, "видео участника не раскодируется", "кто" to kto, "кодек" to loss.codec)
                        }
                    }
                }
                known.keys.retainAll(present)
                peerLoss.keys.retainAll(present)
                peerNumbers.keys.retainAll(present)
                if (inferredPaused.retainAll(present)) _state.value = _state.value.copy(videoPaused = inferredPaused.isNotEmpty())
                resubscribe.forget(inferredPaused.toSet())

                // ── Входящее за 10 с (ПЗ4), оценка приёма (ПЗ3), повторная подача (ПЗ5) ──
                val now = System.currentTimeMillis()
                val total = pairBytes
                if (total != null && pairGot >= 0 && total >= pairGot) allBand.add(now, (total - pairGot) * 8.0 / LOSS_EVERY_MS)
                if (total != null) pairGot = total
                if (arriving && !wasArriving) videoBand.clear()
                wasArriving = arriving
                if (arriving && !fresh) videoBand.add(now, videoSum)
                lastEstimate = estimate
                estimateNote(notes, now, estimate)
                val videoAvg = videoBand.average(now)
                val allAvg = allBand.average(now)
                val st = _state.value
                val band = IncomingBand(
                    videoKbps = videoAvg,
                    allKbps = allAvg,
                    videoArriving = arriving,
                    measurable = takeRemote && !st.roomPaused && st.stage == CallStage.Connected &&
                        (if (arriving) videoAvg != null else allAvg != null),
                )
                if (band != st.incomingBand) _state.value = st.copy(incomingBand = band)
                for (due in resubscribe.due(now)) {
                    val kto = userOfIdentity(due.key).take(8)
                    val handles = publications.values.filter { it.kind == TrackKind.KIND_VIDEO && it.identity == due.key }.map { it.handle }
                    if (handles.isEmpty()) continue
                    Journal.note(
                        LogCode.CALL_PAUSE, "повторная подача видео участника",
                        "кто" to kto, "попытка" to due.attempt, "пауза с" to (due.pausedMs / 1000),
                        "оценка приёма кбит/с" to (lastEstimate?.toInt() ?: "—"),
                    )
                    for (h in handles) subscribe(h, false)
                    delay(RESUBSCRIBE_PAUSE_MS)
                    for (h in handles) subscribe(h, true)
                }
                publishPeers()
            }
        }
    }

    /** Свой набор участникам — атрибутом, только перемену (журнал стенда, 5а). */
    private suspend fun announceBench() {
        if (localParticipant == 0L) return
        val cam = camera
        val size = if (cam != null) "${cam.width}×${cam.height}" else "—"
        val crop = if (preset?.video?.noCrop == true) "без обрезки" else "обрезка 16"
        val text = listOf(preset?.name ?: "—", (cameraCodec?.name ?: "—") + " " + size, "прог ПК", crop).joinToString(" · ")
        if (text == benchSaid) return
        benchSaid = text
        val target = localParticipant
        Ffi.call(PUBLISH_TIMEOUT_MS) { id ->
            FfiRequest(
                set_local_attributes = SetLocalAttributesRequest(
                    local_participant_handle = target,
                    attributes = listOf(AttributesEntry(key = BenchAttribute.ATTRIBUTE, value_ = text)),
                    request_async_id = id,
                ),
            )
        }
    }

    /** Принимать видео только видимых на странице сетки (заказчик 2026-10-01, 2а). */
    private fun applyVisible() {
        val want = visiblePeers
        for ((sid, p) in publications) {
            if (p.kind != TrackKind.KIND_VIDEO || p.identity == myIdentity) continue
            val on = takeRemote && (want == null || p.identity in want)
            // Только перемену: подписка — запрос к библиотеке, а опрос идёт раз в 3 с.
            if (subscribedAs[sid] == on) continue
            subscribedAs[sid] = on
            subscribe(p.handle, on)
        }
    }

    /** Чью подписку уже ставили — по sid публикации. */
    private val subscribedAs = HashMap<String, Boolean>()

    override suspend fun setVisiblePeers(identities: Set<String>?) {
        visiblePeers = identities
    }

    /**
     * Сказать собеседникам, что ПК раскодирует (ПЛАН-(В)-ВИДЕО.md В5), и записать, чем он
     * кодирует и раскодирует (В1). Всё программное: аппаратных кодеров в сборке
     * `livekit-ffi` под Windows нет (ADR-0031). AV1 ПК объявляет, но раскодировщика AV1
     * у него нет — в «принимаем» его нет.
     */
    private suspend fun announceDecoding() {
        Journal.note(
            LogCode.CALL, "кодеки ПК",
            *VideoCodec.entries.map { codec ->
                codec.name to ("код " + (if (codec in PC_ENCODES) "прог" else "нет") +
                    " · раскод " + (if (codec in PC_DECODES) "прог" else "нет"))
            }.toTypedArray(),
        )
        val answer = Ffi.call(PUBLISH_TIMEOUT_MS) { id ->
            FfiRequest(
                set_local_attributes = SetLocalAttributesRequest(
                    local_participant_handle = localParticipant,
                    attributes = listOf(AttributesEntry(key = PeerCodecs.ATTRIBUTE, value_ = PeerCodecs.write(PC_DECODES))),
                    request_async_id = id,
                ),
            )
        }?.set_local_attributes
        if (answer == null || answer.error != null) {
            Journal.trouble(LogCode.CALL, "не сказали собеседнику, что принимаем", "причина" to (answer?.error ?: "нет ответа"))
        }
        Journal.note(LogCode.CALL, "принимаем видео", "кодеки" to PC_DECODES.joinToString(", ") { it.name })
    }

    /** Собеседник сказал, что принимает, — или сказал заново. */
    private fun heard(identity: String, attributes: Map<String, String>) {
        peerAttributes[identity] = attributes
        // Групповой: у участника слабая связь — его видео выключено его телефоном (ПЗ4).
        val weak = peerAttributes.values.any { it[VideoPause.ATTRIBUTE] == VideoPause.WEAK }
        if (weak != _state.value.peerWeak) {
            _state.value = _state.value.copy(peerWeak = weak)
            Journal.note(LogCode.CALL_ADAPT, if (weak) "у собеседника слабая связь — его видео выключено" else "у собеседника видео снова идёт после слабой связи")
        }
        if (group != null) publishPeers()
        val told = PeerCodecs.read(attributes[PeerCodecs.ATTRIBUTE]) ?: return
        if (peerCodecs.put(identity, told) != told) {
            Journal.note(LogCode.CALL, "собеседник принимает", "кодеки" to told.joinToString(", ") { it.name })
        }
    }

    /**
     * Кодек под собеседников. `null` — решать пока нечего: прогон стенда (кодек набора —
     * закон) или собеседник вошёл и ещё не сказал.
     */
    private fun codecForPeers(): VideoCodec? {
        val publish = preset ?: return null
        if (publish.exact) return null
        val now = System.currentTimeMillis()
        val peers = mutableListOf<Set<VideoCodec>?>()
        for (identity in others) {
            val told = peerCodecs[identity]
            if (told != null) {
                peers += told
                continue
            }
            val seen = peerSeen.getOrPut(identity) { now }
            if (now - seen < PeerCodecs.WAIT_MS) return null
            if (peerSilent.add(identity)) {
                Journal.trouble(LogCode.CALL, "собеседник не сказал, что принимает — шлём VP8", "ждали мс" to PeerCodecs.WAIT_MS)
            }
            peers += null
        }
        return PeerCodecs.choose(publish.video.codec, PC_ENCODES, peers)
    }

    /**
     * Пересматривать кодек камеры посреди звонка — собеседник вошёл, сказал, что примет,
     * или не сказал ничего за [PeerCodecs.WAIT_MS]. Опубликованную камеру — переопубликовать.
     */
    private fun watchPeers() {
        peersJob?.cancel()
        peersJob = scope.launch(worker) {
            while (isActive) {
                delay(PEERS_EVERY_MS)
                if (group == null) applyPeerLimit()
                if (cameraSid.isEmpty()) continue
                val codec = codecForPeers() ?: continue
                if (codec == cameraCodec) continue
                Journal.note(LogCode.CALL, "кодек сменён под собеседника", "был" to (cameraCodec?.name ?: "—"), "стал" to codec.name)
                republishCamera(codec)
            }
        }
    }

    /**
     * Снять публикацию камеры и опубликовать ту же дорожку другим кодеком. Кодек
     * выбирается при публикации, у живой его не сменить; дорожка и источник остаются —
     * камера не закрывается.
     */
    private suspend fun republishCamera(codec: VideoCodec) {
        val sid = cameraSid
        val answer = Ffi.call(PUBLISH_TIMEOUT_MS) { id ->
            FfiRequest(
                unpublish_track = UnpublishTrackRequest(
                    local_participant_handle = localParticipant,
                    track_sid = sid,
                    stop_on_unpublish = false,
                    request_async_id = id,
                ),
            )
        }?.unpublish_track
        if (answer == null || answer.error != null) {
            Journal.trouble(LogCode.CALL, "публикацию камеры не сняли", "причина" to (answer?.error ?: "нет ответа"))
            return
        }
        cameraSid = ""
        val video = preset?.video ?: VideoPreset()
        if (publishCameraTrack(video, codec)) Journal.note(LogCode.CALL, "камера переопубликована", "кодек" to codec.name)
    }

    /**
     * Видео собеседника нет, хотя он его показывает, — и почему ([RemoteVideoWatch],
     * заказчик 2026-09-29: «делаем и для ПК»). Правило общее с телефоном, данные — из
     * статистики `livekit-ffi`: байты и кадры входящего видео и его кодек.
     *
     * На ПК это важнее, чем кажется: он заявляет, что показывает AV1, а декодера AV1 в его
     * сборке нет (ADR-0031) — такое видео придёт и не покажется.
     */
    private fun watchLoss() {
        lossJob?.cancel()
        lossJob = scope.launch(worker) {
            val watch = RemoteVideoWatch()
            var told: RemoteVideoLoss? = null
            // Полоса на двоих (ПЗ7, ПЗ3, ПЗ2).
            val estimates = BandWindow()
            val arrived = BandWindow()
            var pairGot = -1L
            val notes = EstimateNotes()
            val pausePoll = PausePoll()
            var decoderSaid = ""
            var froze = 0
            var inMisaligned = ""
            var outMisaligned = ""
            while (isActive) {
                delay(LOSS_EVERY_MS)
                val published = publications.entries.any { (sid, p) ->
                    p.kind == TrackKind.KIND_VIDEO && p.identity != myIdentity && sid !in mutedSids
                }
                var bytes: Long? = null
                var frames: Long? = null
                var codec: String? = null
                var pairBytes: Long? = null
                var estimate: Double? = null
                remote?.let { shown ->
                    val stats = runCatching {
                        Ffi.call(STATS_TIMEOUT_MS) { id ->
                            FfiRequest(get_stats = GetStatsRequest(track_handle = shown.track, request_async_id = id))
                        }?.get_stats?.stats
                    }.getOrNull().orEmpty()
                    selectedPair(stats)?.let { pair ->
                        pairBytes = pair.bytes_received
                        estimate = pair.available_incoming_bitrate.takeIf { it > 0 }?.div(1000)
                    }
                    val inbound = stats.mapNotNull { it.inbound_rtp }.firstOrNull { it.stream.kind == "video" }
                    bytes = inbound?.inbound?.bytes_received
                    frames = inbound?.inbound?.frames_decoded?.toLong()
                    // Чем раскодируется и замирало ли (ПЛАН-(В)-ВИДЕО.md В1) — только смену.
                    inbound?.inbound?.let { got ->
                        if (got.decoder_implementation.isNotBlank() && got.decoder_implementation != decoderSaid) {
                            decoderSaid = got.decoder_implementation
                            val decoded = got.frames_decoded
                            Journal.note(
                                LogCode.CALL, "раскодировщик видео собеседника",
                                "имя" to got.decoder_implementation,
                                "раскод мс" to if (decoded > 0) (Math.round(got.total_decode_time * 10_000 / decoded) / 10.0) else "—",
                                "выброшено" to got.frames_dropped,
                            )
                        }
                        if (got.freeze_count > froze) {
                            froze = got.freeze_count
                            Journal.trouble(LogCode.CALL, "видео собеседника замирало", "раз" to got.freeze_count)
                        }
                        // Пришло некратное (ПЛАН-(В)-ВИДЕО.md В2.4) — отправитель вне обрезки.
                        val size = "${got.frame_width}×${got.frame_height}"
                        if (got.frame_width > 0 && !CenterCrop.aligned(got.frame_width, got.frame_height) && size != inMisaligned) {
                            Journal.trouble(LogCode.CALL, "пришло некратное", "кадр" to size, "раскодировщик" to got.decoder_implementation)
                        }
                        inMisaligned = size
                    }
                    codec = inbound?.stream?.codec_id?.let { id ->
                        stats.mapNotNull { it.codec }.firstOrNull { it.rtc.id == id }?.codec?.mime_type?.removePrefix("video/")
                    }
                }
                // Ушло некратное (ПЛАН-(В)-ВИДЕО.md В2.4): верхний слой режется до передачи
                // (В2.2), нижние слои simulcast ужимает сам LiveKit — они и попадут сюда.
                val track = cameraTrack
                if (track != 0L) {
                    val sizes = runCatching {
                        Ffi.call(STATS_TIMEOUT_MS) { id ->
                            FfiRequest(get_stats = GetStatsRequest(track_handle = track, request_async_id = id))
                        }?.get_stats?.stats
                    }.getOrNull().orEmpty()
                        .mapNotNull { it.outbound_rtp?.outbound }
                        .filter { it.frame_width > 0 && !CenterCrop.aligned(it.frame_width, it.frame_height) }
                        .map { "${it.frame_width}×${it.frame_height}" }
                    val said = sizes.joinToString(", ")
                    if (said.isNotEmpty() && said != outMisaligned) {
                        Journal.trouble(LogCode.CALL, "ушло некратное", "кадр" to said, "путь" to "ПК")
                    }
                    outMisaligned = said
                }

                // Групповой — пропажа по каждому участнику ведёт watchGroupIncoming.
                if (group != null) continue

                // ── Полоса на двоих ──────────────────────────────────────────────────
                val peerId = others.firstOrNull { it != myIdentity }
                if (peerId != null) {
                    val said = peerAttributes[peerId]?.get(VideoPause.ATTRIBUTE)
                    val st = _state.value
                    inferPause(
                        peerId, userOfIdentity(peerId).take(8), pausePoll, bytes,
                        eligible = published && said != VideoPause.PAUSED && said != VideoPause.WEAK && takeRemote &&
                            st.stage == CallStage.Connected,
                    )
                }
                val at = System.currentTimeMillis()
                val e = estimate
                lastEstimate = e
                if (e != null) estimates.add(at, e)
                val pb = pairBytes
                if (pb != null && pairGot >= 0 && pb >= pairGot) arrived.add(at, (pb - pairGot) * 8.0 / LOSS_EVERY_MS)
                if (pb != null) pairGot = pb
                if (remote != null) {
                    estimateNote(notes, at, e)
                    val paused = _state.value.videoPaused
                    receiveTeller?.next(at, estimates.average(at), paused, arrived.average(at))?.let { change ->
                        val why = setAttribute(ReceiveLimit.ATTRIBUTE, ReceiveLimit.write(change.kbps))
                        if (why != null) Journal.trouble(LogCode.CALL_ADAPT, "не сказали собеседнику, сколько к нам пролезает", "причина" to why)
                        val kbps = change.kbps
                        if (kbps != null) {
                            Journal.note(
                                LogCode.CALL_ADAPT, "сказали собеседнику: к нам пролезает",
                                "кбит/с" to kbps, "оценка за 10 с" to (estimates.average(at)?.toInt() ?: "—"), "пауза сервера" to paused,
                            )
                        } else {
                            Journal.note(LogCode.CALL_ADAPT, "сказали собеседнику: ограничения приёма нет", "оценка за 10 с" to (estimates.average(at)?.toInt() ?: "—"))
                        }
                    }
                }
                val now = _state.value
                val loss = watch.next(
                    RemoteVideoWatch.Poll(
                        published = published,
                        // Скрыто нами или погашено сервером — у этого свои события.
                        excused = !now.remoteVideoTaken || now.videoPaused || now.stage != CallStage.Connected,
                        bytes = bytes,
                        frames = frames,
                        codec = codec,
                    ),
                )
                if (loss == told) continue
                told = loss
                _state.value = _state.value.copy(remoteVideoLoss = loss)
                when (loss) {
                    null -> Journal.note(LogCode.CALL, "видео собеседника снова показывается")
                    RemoteVideoLoss.NotArriving -> Journal.trouble(LogCode.CALL, "видео собеседника не приходит", "показывает" to published)
                    is RemoteVideoLoss.NotDecoding -> Journal.trouble(LogCode.CALL, "видео собеседника не раскодируется", "кодек" to loss.codec)
                }
            }
        }
    }

    /**
     * Микрофон и колонки через ADM WebRTC.
     *
     * Устройства пишутся в журнал **именами**: «звука нет» на ПК — это чаще всего не тот
     * микрофон, и без названия его не отличить от сломанного.
     */
    private fun openAudio() {
        if (platformAudio != 0L) return
        val answer = runCatching {
            Ffi.request(FfiRequest(new_platform_audio = NewPlatformAudioRequest())).new_platform_audio
        }.getOrNull()
        val audio = answer?.platform_audio
        if (audio == null) {
            val why = answer?.error ?: "звук ПК не открылся"
            Journal.trouble(LogCode.CALL_DEVICE, "микрофон и колонки не открылись", "причина" to why)
            _state.value = _state.value.copy(notice = why)
            return
        }
        platformAudio = audio.handle.id
        val devices = runCatching {
            Ffi.request(
                FfiRequest(get_audio_devices = GetAudioDevicesRequest(platform_audio_handle = platformAudio)),
            ).get_audio_devices
        }.getOrNull()
        // Выбор человека (настройка «Микрофон и камера») — до создания дорожки: ADM
        // пишет с того устройства, что выбрано в момент публикации.
        pickDevices(platformAudio)
        Journal.note(
            LogCode.CALL_DEVICE, "звук ПК открыт",
            "микрофонов" to audio.info.recording_device_count,
            "колонок" to audio.info.playout_device_count,
            "микрофоны" to devices?.recording_devices?.joinToString(" | ") { it.name }.orEmpty(),
            "выбран" to (setup.microphone?.let { id -> devices?.recording_devices?.firstOrNull { it.guid == id }?.name } ?: "по умолчанию"),
        )
        if (audio.info.recording_device_count == 0) {
            // Звонок идёт и без микрофона — собеседника слышно. Но сказать надо сразу, а
            // не ждать, пока он спросит «ты меня слышишь?».
            _state.value = _state.value.copy(notice = "на ПК нет микрофона")
        }
    }

    /**
     * Поднять микрофон — отдельно от входа и с повтором, по тем же причинам, что на
     * Android: отказ дорожки — не «в комнату не вошли», и публикующее соединение может
     * быть ещё не готово.
     */
    private suspend fun publishMicrophone(publish: PublishPreset?) {
        if (platformAudio == 0L) return
        if (micTrack == 0L) {
            micSource = Ffi.request(
                FfiRequest(
                    new_audio_source = NewAudioSourceRequest(
                        type = AudioSourceType.AUDIO_SOURCE_PLATFORM,
                        // Эхо, шум и усиление — APM WebRTC. Нейросеть поверх — срез ПК7.
                        options = setup.audioOptions(),
                        platform_audio_handle = platformAudio,
                    ),
                ),
            ).new_audio_source?.source?.handle?.id ?: 0L
            micTrack = Ffi.request(
                FfiRequest(create_audio_track = CreateAudioTrackRequest(name = "microphone", source_handle = micSource)),
            ).create_audio_track?.track?.handle?.id ?: 0L
        }
        var last = "дорожка не поднялась"
        repeat(PUBLISH_TRIES) { attemptNo ->
            val answer = Ffi.call(PUBLISH_TIMEOUT_MS) { id ->
                FfiRequest(
                    publish_track = PublishTrackRequest(
                        local_participant_handle = localParticipant,
                        track_handle = micTrack,
                        options = TrackPublishOptions(
                            source = TrackSource.SOURCE_MICROPHONE,
                            dtx = publish?.audio?.dtx ?: true,
                            red = publish?.audio?.red ?: true,
                            audio_encoding = publish?.audio?.bitrate?.let { AudioEncoding(max_bitrate = it.toLong()) },
                        ),
                        request_async_id = id,
                    ),
                )
            }?.publish_track
            val publication = answer?.publication
            if (publication != null) {
                owned += publication.handle.id
                _state.value = _state.value.copy(microphoneOn = true)
                Journal.note(LogCode.CALL, "микрофон опубликован", "попытка" to attemptNo + 1)
                return
            }
            last = answer?.error ?: "нет ответа"
            delay(PUBLISH_RETRY_MS)
        }
        Journal.trouble(LogCode.CALL, "микрофон не опубликован", "причина" to last)
        _state.value = _state.value.copy(notice = last)
    }

    /** Событие комнаты — на [worker], по одному. */
    private fun onRoom(event: RoomEvent) {
        if (event.room_handle != room || room == 0L) return
        val callId = _state.value.callId
        event.participant_connected?.let {
            owned += it.info.handle.id
            others += it.info.info.identity
            heard(it.info.info.identity, it.info.info.attributes)
            settle(callId)
        }
        event.participant_attributes_changed?.let { changed ->
            heard(changed.participant_identity, changed.attributes.associate { it.key to it.value_ })
        }
        event.participant_disconnected?.let { gone ->
            others -= gone.participant_identity
            peerAttributes -= gone.participant_identity
            groupRemotes.entries.removeAll { (_, r) -> (r.identity == gone.participant_identity).also { if (it) dropRemote(r) } }
            peerCodecs -= gone.participant_identity
            peerSeen -= gone.participant_identity
            publications.entries.removeAll { (_, p) -> (p.identity == gone.participant_identity).also { if (it) Ffi.drop(p.handle) } }
            settle(callId)
        }
        event.connection_state_changed?.let {
            roomState = it.state
            settle(callId)
        }
        event.reconnecting?.let {
            if (brokeAt == 0L) {
                brokeAt = System.nanoTime()
                Journal.trouble(LogCode.CALL, "связь потеряна, возвращаемся")
            }
        }
        event.reconnected?.let {
            if (brokeAt != 0L) {
                val took = (System.nanoTime() - brokeAt) / 1_000_000_000.0
                brokeAt = 0L
                Journal.note(LogCode.CALL, "связь вернулась", "заняло с" to took.toString())
            }
        }
        event.disconnected?.let {
            Journal.note(LogCode.CALL, "комната закрылась", "причина" to it.reason.name)
            roomState = ConnectionState.CONN_DISCONNECTED
            settle(callId)
        }
        event.connection_quality_changed?.let {
            if (it.participant_identity != myIdentity) return@let
            val ours = when (it.quality) {
                ConnectionQuality.QUALITY_EXCELLENT -> CallQuality.Excellent
                ConnectionQuality.QUALITY_GOOD -> CallQuality.Good
                ConnectionQuality.QUALITY_POOR -> CallQuality.Poor
                ConnectionQuality.QUALITY_LOST -> CallQuality.Lost
            }
            if (ours != _state.value.quality) {
                _state.value = _state.value.copy(quality = ours)
                Journal.note(LogCode.CALL, "оценка связи от SFU", "стала" to ours.name)
            }
        }
        // Дорожки собеседника — в журнал (`CALL-TRACK`, 2026-10-15, отчёт 379C). Паузы сервера
        // (`CALL-PAUSE`) здесь нет: `livekit-ffi` не присылает события смены состояния потока —
        // оно есть только полем в сведениях о дорожке.
        event.track_published?.let {
            if (it.participant_identity != myIdentity) {
                Journal.note(LogCode.CALL_TRACK, "собеседник опубликовал дорожку", "вид" to trackKind(it.publication.info.kind), "кто" to userOfIdentity(it.participant_identity).take(8), "дорожка" to it.publication.info.sid.takeLast(6))
            }
            remember(it.participant_identity, it.publication)
            // Нажали «скрыть» заранее — чужая камера, включённая потом, к нам не приедет.
            if (!takeRemote && it.publication.info.kind == TrackKind.KIND_VIDEO) {
                subscribe(it.publication.handle.id, false)
            }
        }
        event.track_unpublished?.let { gone ->
            if (gone.participant_identity != myIdentity) {
                Journal.note(LogCode.CALL_TRACK, "собеседник снял дорожку", "вид" to (publications[gone.publication_sid]?.kind?.let(::trackKind) ?: "?"), "кто" to userOfIdentity(gone.participant_identity).take(8), "дорожка" to gone.publication_sid.takeLast(6))
            }
            publications.remove(gone.publication_sid)?.let { Ffi.drop(it.handle) }
        }
        event.track_subscribed?.let {
            Journal.note(LogCode.CALL_TRACK, "подписались на дорожку собеседника", "вид" to trackKind(it.track.info.kind), "кто" to userOfIdentity(it.participant_identity).take(8), "дорожка" to it.track.info.sid.takeLast(6))
            if (group != null) onGroupSubscribed(it.participant_identity, it.track) else onSubscribed(it.track)
        }
        event.track_unsubscribed?.let { gone ->
            Journal.note(LogCode.CALL_TRACK, "отписались от дорожки собеседника", "кто" to userOfIdentity(gone.participant_identity).take(8), "дорожка" to gone.track_sid.takeLast(6))
            if (remote?.sid == gone.track_sid) {
                val wasScreen = publications[gone.track_sid]?.screen == true
                stopRemote()
                // Собеседник кончил показ экрана (ЗН6) — его камера подписана, но потока у нас нет:
                // переподписка даёт её заново.
                if (wasScreen && takeRemote && group == null) {
                    for ((sid, p) in publications) {
                        if (sid != gone.track_sid && p.kind == TrackKind.KIND_VIDEO && p.identity != myIdentity) {
                            subscribe(p.handle, false)
                            subscribe(p.handle, true)
                        }
                    }
                }
            }
            groupRemotes.entries.removeAll { (_, r) -> (r.sid == gone.track_sid).also { if (it) dropRemote(r) } }
        }
        event.track_subscription_failed?.let {
            Journal.trouble(LogCode.CALL_TRACK, "подписка на дорожку собеседника не удалась", "кто" to userOfIdentity(it.participant_identity).take(8), "почему" to it.error.take(120))
        }
        event.track_muted?.let {
            if (it.participant_identity != myIdentity) {
                Journal.note(LogCode.CALL_TRACK, "собеседник выключил дорожку", "вид" to (publications[it.track_sid]?.kind?.let(::trackKind) ?: "?"), "кто" to userOfIdentity(it.participant_identity).take(8))
            }
            mutedSids += it.track_sid
            if (remote?.sid == it.track_sid) _state.value = _state.value.copy(remoteVideoShown = false)
        }
        event.track_unmuted?.let {
            if (it.participant_identity != myIdentity) {
                Journal.note(LogCode.CALL_TRACK, "собеседник включил дорожку", "вид" to (publications[it.track_sid]?.kind?.let(::trackKind) ?: "?"), "кто" to userOfIdentity(it.participant_identity).take(8))
            }
            mutedSids -= it.track_sid
            if (remote?.sid == it.track_sid) _state.value = _state.value.copy(remoteVideoShown = true)
        }
        event.active_speakers_changed?.let {
            speaking = it.participant_identities.toSet()
            val me = myIdentity in speaking
            if (me != _state.value.selfSpeaking) _state.value = _state.value.copy(selfSpeaking = me)
        }
        event.room_metadata_changed?.let { roomPaused(it.metadata) }
        if (group != null) publishPeers()
    }

    private fun trackKind(kind: TrackKind): String = when (kind) {
        TrackKind.KIND_VIDEO -> "видео"
        TrackKind.KIND_AUDIO -> "звук"
        else -> kind.name
    }

    /** Пауза создателя — в данных комнаты `{"paused":true}` (решение 5). */
    private fun roomPaused(metadata: String?) {
        val paused = io.tima.core.call.RoomMeta.paused(metadata)
        val pinned = io.tima.core.call.RoomMeta.pinned(metadata)
        if (pinned != _state.value.roomPinned) _state.value = _state.value.copy(roomPinned = pinned)
        if (paused == _state.value.roomPaused) return
        _state.value = _state.value.copy(roomPaused = paused)
        Journal.note(LogCode.CALL, "пауза группового звонка", "на паузе" to paused)
    }

    /**
     * Участники группового — список для окна 0 и журнала звонка: у кого микрофон и камера
     * (по публикациям и выключенным), кто говорит, кто свернул, чья картинка.
     */
    private fun publishPeers() {
        val list = others.filter { it != myIdentity }.map { identity ->
            val own = publications.entries.filter { it.value.identity == identity }
            val mic = own.any { (sid, p) -> p.kind == TrackKind.KIND_AUDIO && sid !in mutedSids }
            val cam = own.any { (sid, p) -> p.kind == TrackKind.KIND_VIDEO && sid !in mutedSids }
            // Показ экрана в групповом (2026-11-12): у участника две картинки — экран и камера; экран — вместо камеры.
            val pictures = groupRemotes.values.filter { it.identity == identity && it.sid !in mutedSids }
            val picture = pictures.firstOrNull { publications[it.sid]?.screen == true } ?: pictures.firstOrNull()
            CallPeer(
                identity = identity,
                userId = userOfIdentity(identity),
                microphoneOn = mic,
                cameraOn = cam,
                speaking = identity in speaking,
                paused = peerAttributes[identity]?.get(VideoPause.ATTRIBUTE) == VideoPause.PAUSED,
                video = picture?.handle?.takeIf { takeRemote },
                videoLoss = peerLoss[identity],
                bench = peerAttributes[identity]?.get(BenchAttribute.ATTRIBUTE)?.takeIf { it.isNotBlank() },
                incoming = peerNumbers[identity],
            )
        }.sortedBy { it.identity }
        if (list != _peers.value) _peers.value = list
    }

    /** Чужие звуковые дорожки — чтобы заглушить их стендом. */
    private val remoteAudio = mutableSetOf<Long>()

    /** Звук с сервера молчит (стенд, «Отключить динамик»). */
    @Volatile
    private var remoteSilent = false

    override suspend fun setRemoteAudioSilent(silent: Boolean) = withContext(worker) {
        if (remoteSilent == silent) return@withContext
        remoteSilent = silent
        Journal.note(LogCode.CALL, "стенд: звук с сервера", "играет" to !silent)
        for (handle in remoteAudio.toList()) enableRemote(handle, !silent)
    }

    /**
     * Выключенная чужая дорожка принимается и раскодируется, но в ADM идёт тишина — у
     * WebRTC это и есть «молчать, не отписываясь».
     */
    private fun enableRemote(handle: Long, on: Boolean) {
        runCatching {
            Ffi.request(FfiRequest(enable_remote_track = livekit.proto.EnableRemoteTrackRequest(track_handle = handle, enabled = on)))
        }.onFailure { Journal.trouble(LogCode.CALL, "стенд: звук с сервера не переключился", "причина" to (it.message ?: "?")) }
    }

    /** Чужая дорожка в групповом: видео — поток кадров на участника, звук играет ADM сам. */
    private fun onGroupSubscribed(identity: String, track: OwnedTrack) {
        if (track.info.kind != TrackKind.KIND_VIDEO) {
            owned += track.handle.id
            remoteAudio += track.handle.id
            if (remoteSilent) enableRemote(track.handle.id, false)
            return
        }
        val stream = runCatching {
            Ffi.request(
                FfiRequest(
                    new_video_stream = NewVideoStreamRequest(
                        track_handle = track.handle.id,
                        type = VideoStreamType.VIDEO_STREAM_NATIVE,
                        format = VideoBufferType.BGRA,
                        normalize_stride = true,
                    ),
                ),
            ).new_video_stream?.stream?.handle?.id
        }.getOrNull()
        if (stream == null) {
            Journal.trouble(LogCode.CALL, "видео участника не открылось")
            Ffi.drop(track.handle.id)
            return
        }
        groupRemotes[stream] = GroupRemote(identity, track.info.sid, track.handle.id, stream, Frames())
        Journal.note(LogCode.CALL, "видео участника идёт", "участников с видео" to groupRemotes.size)
    }

    private fun dropRemote(r: GroupRemote) {
        Ffi.drop(r.stream)
        Ffi.drop(r.track)
    }

    override suspend fun setVideoCeiling(height: Int?) = withContext(worker) {
        if (height == ceilingHeight) return@withContext
        ceilingHeight = height
        if (height == null) {
            Journal.note(LogCode.CALL, "групповой: участников много — только голос")
            setCamera(false)
            return@withContext
        }
        val was = preset ?: return@withContext
        val capped = was.cappedTo(height)
        if (capped == was) return@withContext
        preset = capped
        Journal.note(
            LogCode.CALL, "групповой: потолок видео по числу участников",
            "кадр" to ("" + capped.video.width + "×" + capped.video.height),
        )
        // Камера ПК открывается под размер набора: открыть заново — единственный путь.
        if (camera != null) {
            setCamera(false)
            setCamera(true)
        }
    }

    private fun remember(identity: String, publication: OwnedTrackPublication) {
        publications.put(
            publication.info.sid,
            Publication(publication.handle.id, publication.info.kind, identity, screen = publication.info.source == TrackSource.SOURCE_SCREENSHARE),
        )
            ?.let { Ffi.drop(it.handle) }
        if (publication.info.muted) mutedSids += publication.info.sid else mutedSids -= publication.info.sid
    }

    /**
     * Приехала чужая дорожка. Звук играет ADM сам — нам с ним делать нечего. Видео —
     * поток кадров BGRA, рисует его экран.
     */
    private fun onSubscribed(track: OwnedTrack) {
        if (track.info.kind != TrackKind.KIND_VIDEO) {
            owned += track.handle.id
            remoteAudio += track.handle.id
            if (remoteSilent) enableRemote(track.handle.id, false)
            return
        }
        // Идёт показ экрана собеседника (ЗН6) — его приглушённая камера картинку не перебивает.
        val shown = remote
        if (shown != null && publications[shown.sid]?.screen == true && publications[track.info.sid]?.screen != true) {
            owned += track.handle.id
            return
        }
        if (remote != null) stopRemote()
        val stream = runCatching {
            Ffi.request(
                FfiRequest(
                    new_video_stream = NewVideoStreamRequest(
                        track_handle = track.handle.id,
                        type = VideoStreamType.VIDEO_STREAM_NATIVE,
                        format = VideoBufferType.BGRA,
                        // Строка ровно в ширину: иначе на каждом кадре пришлось бы
                        // вырезать добивку, а у экрана нет на это причины.
                        normalize_stride = true,
                    ),
                ),
            ).new_video_stream?.stream?.handle?.id
        }.getOrNull()
        if (stream == null) {
            Journal.trouble(LogCode.CALL, "видео собеседника не открылось")
            Ffi.drop(track.handle.id)
            return
        }
        val handle = Frames()
        remote = Remote(track.info.sid, track.handle.id, stream, handle)
        _remoteVideo.value = handle
        _state.value = _state.value.copy(remoteVideoShown = !track.info.muted)
        Journal.note(LogCode.CALL, "видео собеседника идёт")
    }

    /**
     * Кадр собеседника для отчёта (ПЛАН-(В)-ВИДЕО.md В8) — последний показанный: на ПК кадры и
     * так приходят картинкой BGRA, ждать следующего незачем.
     */
    override suspend fun remoteFrame(): ByteArray? {
        val picture = remote?.handle?.pictures?.value ?: return null
        return runCatching {
            val image = java.awt.image.BufferedImage(picture.width, picture.height, java.awt.image.BufferedImage.TYPE_INT_RGB)
            val bgra = picture.bgra
            val pixels = IntArray(picture.width * picture.height) { i ->
                val b = bgra[i * 4].toInt() and 0xFF
                val g = bgra[i * 4 + 1].toInt() and 0xFF
                val r = bgra[i * 4 + 2].toInt() and 0xFF
                (r shl 16) or (g shl 8) or b
            }
            image.setRGB(0, 0, picture.width, picture.height, pixels, 0, picture.width)
            java.io.ByteArrayOutputStream().also { javax.imageio.ImageIO.write(image, "jpg", it) }.toByteArray()
        }.getOrNull()
    }

    private fun stopRemote() {
        val shown = remote ?: return
        remote = null
        Ffi.drop(shown.stream)
        Ffi.drop(shown.track)
        _remoteVideo.value = null
        _state.value = _state.value.copy(remoteVideoShown = false)
    }

    /**
     * Кадр собеседника — **в потоке библиотеки**, быстро: скопировать, отдать буфер назад,
     * повернуть, если телефон снимал боком.
     */
    private fun onVideo(event: VideoStreamEvent) {
        val frame = event.frame_received ?: return
        try {
            groupRemotes[event.stream_handle]?.let { r ->
                val info = frame.buffer.info
                val bytes = Pointer(info.data_ptr).getByteArray(0, info.width * info.height * 4)
                r.handle.pictures.value = turn(VideoPicture(info.width, info.height, bytes), frame.rotation)
                return
            }
            val shown = remote ?: return
            if (event.stream_handle != shown.stream) return
            val info = frame.buffer.info
            val width = info.width
            val height = info.height
            val bytes = Pointer(info.data_ptr).getByteArray(0, width * height * 4)
            shown.handle.pictures.value = turn(VideoPicture(width, height, bytes), frame.rotation)
        } finally {
            Ffi.drop(frame.buffer.handle.id)
        }
    }

    /**
     * Стадия — из состояния комнаты и участников вместе. Правило то же, что на Android:
     * «вошли» не значит «соединили», а пустая комната до ответа и после — разное.
     */
    /** Собеседник пропал после ответа — ждём возврата (беда 2026-11-15), как на Android. */
    private val peerAway = io.tima.core.call.PeerAway()
    private var peerAwayJob: Job? = null

    private fun settle(callId: String) {
        if (others.isNotEmpty()) everAnswered = true
        val alone = group == null && roomState == ConnectionState.CONN_CONNECTED && others.isEmpty() && everAnswered
        val wasAway = peerAway.started
        val waiting = peerAway.waiting(alone, System.currentTimeMillis())
        if (alone && !wasAway) {
            Journal.note(LogCode.CALL, "собеседник пропал из комнаты — ждём возврата", "сек" to io.tima.core.call.PeerAway.WAIT_MS / 1000)
            peerAwayJob?.cancel()
            peerAwayJob = scope.launch(worker) {
                delay(io.tima.core.call.PeerAway.WAIT_MS + 100)
                settle(callId)
            }
        } else if (!alone && wasAway) {
            peerAwayJob?.cancel()
            if (others.isNotEmpty()) Journal.note(LogCode.CALL, "собеседник вернулся — разговор идёт")
        }
        val stage = when {
            roomState == ConnectionState.CONN_DISCONNECTED -> CallStage.Ended
            roomState == ConnectionState.CONN_RECONNECTING -> CallStage.Reconnecting
            // Групповой: в комнате — в звонке, пустая комната не конец (ГЗ3).
            group != null -> CallStage.Connected
            others.isNotEmpty() -> CallStage.Connected
            everAnswered -> if (waiting) CallStage.Connected else CallStage.Ended
            else -> CallStage.Connecting
        }
        _state.value = _state.value.copy(
            callId = callId,
            others = others.toList(),
            inRoom = roomState == ConnectionState.CONN_CONNECTED,
            stage = stage,
            peerAway = waiting,
            peerLeft = group == null && stage == CallStage.Ended && everAnswered && roomState == ConnectionState.CONN_CONNECTED,
        )
        if (group != null) publishPeers()
    }

    /** Номер входа в комнату: устаревший вход узнаёт, что его место занято (беда 2026-11-18). */
    private var connects = 0

    override suspend fun disconnect() = withContext(worker) {
        connects++
        if (room != 0L) {
            val target = room
            Ffi.call(DISCONNECT_TIMEOUT_MS) { id ->
                FfiRequest(disconnect = DisconnectRequest(room_handle = target, request_async_id = id))
            }
        }
        closeRoom()
        _state.value = _state.value.copy(stage = CallStage.Ended)
    }

    override suspend fun reenter(door: CallDoor, publish: PublishPreset?) {
        // Звонок продолжается — кончается только комната (то же, что на Android).
        withContext(worker) {
            if (room != 0L) {
                val target = room
                Ffi.call(DISCONNECT_TIMEOUT_MS) { id ->
                    FfiRequest(disconnect = DisconnectRequest(room_handle = target, request_async_id = id))
                }
            }
            closeRoom()
        }
        connect(door, publish)
    }

    /**
     * Вернуть библиотеке всё, что брали за звонок, и погасить слушателей. Идемпотентно.
     *
     * Звук закрывается тоже: пока жива ручка `PlatformAudio`, Windows показывает, что
     * микрофон занят, — а звонок кончился.
     */
    private fun closeRoom() {
        Ffi.unlisten(listener)
        // Ожидание возврата собеседника кончается вместе с комнатой (беда 2026-12-31), как на Android.
        peerAway.reset()
        peerAwayJob?.cancel()
        peerAwayJob = null
        pump?.cancel()
        pump = null
        lossJob?.cancel()
        lossJob = null
        peersJob?.cancel()
        peersJob = null
        peerCodecs.clear()
        peerSeen.clear()
        peerSilent.clear()
        cameraSid = ""
        cameraCodec = null
        mutedSids.clear()
        // Показ экрана и приближение — на звонок (ЗН5, ЗН6): комната кончилась — кончились и они.
        screenJob?.cancel()
        screenJob = null
        if (screenTrack != 0L) {
            Ffi.drop(screenTrack)
            Ffi.drop(screenSource)
        }
        screenTrack = 0L
        screenSource = 0L
        screenSid = ""
        crop = CameraCrop.FULL
        while (events.tryReceive().isSuccess) Unit
        stopRemote()
        groupJob?.cancel()
        groupJob = null
        peerLoss.clear()
        peerNumbers.clear()
        benchSaid = ""
        visiblePeers = null
        subscribedAs.clear()
        // Картинки участников группового — назад библиотеке, список — пустой.
        for (r in groupRemotes.values) dropRemote(r)
        groupRemotes.clear()
        peerAttributes.clear()
        speaking = emptySet()
        _peers.value = emptyList()
        stopCamera()
        Ffi.drop(cameraTrack)
        Ffi.drop(cameraSource)
        cameraTrack = 0L
        cameraSource = 0L
        publications.values.forEach { Ffi.drop(it.handle) }
        publications.clear()
        owned.asReversed().forEach { Ffi.drop(it) }
        owned.clear()
        Ffi.drop(micTrack)
        Ffi.drop(micSource)
        Ffi.drop(platformAudio)
        micTrack = 0L
        micSource = 0L
        platformAudio = 0L
        room = 0L
        localParticipant = 0L
        myIdentity = ""
        others.clear()
        roomState = ConnectionState.CONN_DISCONNECTED
        brokeAt = 0L
        _localVideo.value = null
    }

    override suspend fun setMicrophone(on: Boolean) = withContext(worker) {
        if (micTrack == 0L) return@withContext
        val done = runCatching {
            Ffi.request(FfiRequest(local_track_mute = LocalTrackMuteRequest(track_handle = micTrack, mute = !on)))
        }.isSuccess
        // Состояние меняется, только если дорожка действительно приглушена.
        if (done) _state.value = _state.value.copy(microphoneOn = on)
    }

    /**
     * Камера ПК (ПК4). Включение — открыть устройство, при первом разе опубликовать
     * дорожку; выключение — **приглушить дорожку и закрыть устройство**.
     *
     * Приглушение, а не снятие дорожки — по контракту: возврат стоит одного RTT, а не
     * нового обмена SDP. Устройство же закрывается целиком: пока оно открыто, горит
     * лампочка камеры, и человек, выключивший камеру, ей верит больше, чем экрану.
     */
    override suspend fun setCamera(on: Boolean) = withContext(worker) {
        if (!on) {
            stopCamera()
            if (cameraTrack != 0L) mute(cameraTrack, true)
            _state.value = _state.value.copy(cameraOn = false)
            return@withContext
        }
        if (room == 0L || camera != null) return@withContext
        val video = preset?.video ?: VideoPreset()
        val opened = when (val result = Camera.open(video.width, video.height, video.fps, setup.camera)) {
            is Camera.Companion.Opened.Failed -> {
                Journal.trouble(LogCode.CALL_DEVICE, "камера не открылась", "причина" to result.why)
                _state.value = _state.value.copy(notice = result.why)
                return@withContext
            }
            is Camera.Companion.Opened.Ready -> result.camera
        }
        Journal.note(
            LogCode.CALL_DEVICE, "камера открыта",
            "камера" to opened.name, "кадр" to "${opened.width}×${opened.height}", "к/с" to opened.fps,
        )
        if (cameraTrack == 0L && !publishCamera(opened, video)) {
            opened.close()
            return@withContext
        }
        mute(cameraTrack, false)
        camera = opened
        val preview = Frames()
        _localVideo.value = preview
        val source = cameraSource
        cameraJob = scope.launch(Dispatchers.IO) { pumpCamera(opened, source, preview) }
        _state.value = _state.value.copy(cameraOn = true)
    }

    private fun mute(track: Long, muted: Boolean) {
        runCatching { Ffi.request(FfiRequest(local_track_mute = LocalTrackMuteRequest(track_handle = track, mute = muted))) }
    }

    /**
     * Опубликовать дорожку камеры — источник, дорожка, публикация. Кодек и полоса — из
     * пресета, как на Android; без пресета — VP8: его кодирует любой ПК программно, а
     * H.264 в сборке libwebrtc под Windows может и не оказаться.
     */
    private suspend fun publishCamera(opened: Camera, video: VideoPreset): Boolean {
        cameraSource = Ffi.request(
            FfiRequest(
                new_video_source = NewVideoSourceRequest(
                    type = VideoSourceType.VIDEO_SOURCE_NATIVE,
                    resolution = cutOf(opened).let { cut ->
                        VideoSourceResolution(width = cut?.alignedWidth ?: opened.width, height = cut?.alignedHeight ?: opened.height)
                    },
                ),
            ),
        ).new_video_source?.source?.handle?.id ?: 0L
        cameraTrack = Ffi.request(
            FfiRequest(create_video_track = CreateVideoTrackRequest(name = "camera", source_handle = cameraSource)),
        ).create_video_track?.track?.handle?.id ?: 0L
        // Кодек — под собеседников, если они уже сказали (ПЛАН-(В)-ВИДЕО.md В5); никого нет или
        // прогон — по набору и умению ПК. Пересмотрит [watchPeers].
        val publish = preset
        val codec = codecForPeers()
            ?: publish?.let { CodecChoice.pick(video.codec, null, PC_ENCODES, it.exact).chosen }
            ?: VideoCodec.VP8
        if (publishCameraTrack(video, codec)) return true
        Ffi.drop(cameraTrack)
        Ffi.drop(cameraSource)
        cameraTrack = 0L
        cameraSource = 0L
        return false
    }

    /**
     * Какую середину кадра камеры отдавать: кратную 16 (ПЛАН-(В)-ВИДЕО.md В2.2) или, с
     * снятой галочкой стенда «Обрезка до кратного 16», весь кадр.
     */
    private fun cutOf(opened: Camera): CenterCrop? =
        if (preset?.video?.noCrop == true) null else CenterCrop(opened.width, opened.height)

    /** Опубликовать уже созданную дорожку камеры кодеком [codec]. */
    private suspend fun publishCameraTrack(video: VideoPreset, chosen: VideoCodec): Boolean {
        val codec = chosen.toFfi()
        val answer = Ffi.call(PUBLISH_TIMEOUT_MS) { id ->
            FfiRequest(
                publish_track = PublishTrackRequest(
                    local_participant_handle = localParticipant,
                    track_handle = cameraTrack,
                    options = TrackPublishOptions(
                        source = TrackSource.SOURCE_CAMERA,
                        video_codec = codec,
                        video_encoding = VideoEncoding(
                            // Потолок по слову собеседника (ПЗ7) — ниже потолка сервера, не выше.
                            max_bitrate = minOf(video.bitrate, limitKbps?.times(1000) ?: Int.MAX_VALUE).toLong(),
                            max_framerate = video.fps.toDouble(),
                        ),
                        simulcast = video.layers == LayerMode.Simulcast,
                        degradation_preference = when (video.degradation) {
                            Degradation.MaintainResolution -> DegradationPreference.DEGRADATION_PREFERENCE_MAINTAIN_RESOLUTION
                            Degradation.MaintainFramerate -> DegradationPreference.DEGRADATION_PREFERENCE_MAINTAIN_FRAMERATE
                            Degradation.Balanced -> DegradationPreference.DEGRADATION_PREFERENCE_BALANCED
                        },
                    ),
                    request_async_id = id,
                ),
            )
        }?.publish_track
        val publication = answer?.publication
        if (publication == null) {
            val why = answer?.error ?: "нет ответа"
            Journal.trouble(LogCode.CALL, "камера не опубликована", "причина" to why)
            _state.value = _state.value.copy(notice = why)
            return false
        }
        owned += publication.handle.id
        cameraSid = publication.info.sid
        cameraCodec = chosen
        Journal.note(LogCode.CALL, "камера опубликована", "кодек" to codec.name)
        return true
    }

    /**
     * Кадры камеры — в движок и себе в угол. Опрос, а не обратный вызов: openpnp-capture
     * отдаёт «новый кадр есть» флагом. Ждём полкадра — задержка незаметная, а процессора
     * такой опрос не ест.
     */
    private suspend fun pumpCamera(opened: Camera, source: Long, preview: Frames) {
        val wait = (500L / opened.fps).coerceIn(5L, 50L)
        var shown = 0
        // ── ОБРЕЗКА ДО КРАТНОГО 16 (ПЛАН-(В)-ВИДЕО.md В2.2) ──────────────────────
        //
        // Кодирует LiveKit на Rust, программно, внутри себя — обёртку перед кодером не
        // вставить. Поэтому режется кадр **до передачи**: середина кратного 16 размера
        // указывается смещением начала и прежним шагом строки, без копирования. При
        // `MaintainResolution` (умолчание) WebRTC размер не ужимает, и верхний слой уходит
        // кратным; нижние слои simulcast он ужимает сам — их проверяет «ушло некратное».
        val cut = cutOf(opened)
        val (x, y, w, h) = if (cut == null || cut.none) listOf(0, 0, opened.width, opened.height) else cut.region(opened.width, opened.height)
        val offset = (y.toLong() * opened.width + x) * 3
        if (cut != null && !cut.none) {
            Journal.note(
                LogCode.CALL, "кодер: обрезка до кратного 16",
                "было" to "${opened.width}×${opened.height}", "стало" to "${w}×${h}", "кодер" to "ПК",
            )
        }
        while (currentCoroutineContext().isActive) {
            if (!opened.grab()) {
                delay(wait)
                continue
            }
            // Режим адаптации (ЗН5): часть кратной середины, тоже кратная 16, — смещением, без копии.
            val c = crop
            if (c.beyond) {
                // Ушли за край (вариант «а», 2026-11-10): кадр размером видимой части, чёрный, видимое — на своём месте.
                val ow = ((w / c.zoom).toInt() / 16 * 16).coerceAtLeast(16)
                val oh = ((h / c.zoom).toInt() / 16 * 16).coerceAtLeast(16)
                val cut = c.cut(w, h, 0, ow, oh)
                val size = ow * oh * 3
                val buf = framedMemory?.takeIf { it.size() == size.toLong() } ?: com.sun.jna.Memory(size.toLong()).also { framedMemory = it }
                buf.clear()
                val n = minOf(cut.src.width, cut.dst.width) * 3
                val row = ByteArray(n)
                for (line in 0 until minOf(cut.src.height, cut.dst.height)) {
                    opened.frame.read(((y + cut.src.top + line).toLong() * opened.width + x + cut.src.left) * 3, row, 0, n)
                    buf.write(((cut.dst.top + line).toLong() * ow + cut.dst.left) * 3, row, 0, n)
                }
                // Фильтры ПК (ФЗ15) — после обрезки, до отправки: собеседник и окошко видят одно и то же.
                val madeBeyond = filtered(Pointer.nativeValue(buf), ow, oh, ow * 3)
                runCatching {
                    Ffi.request(
                        FfiRequest(
                            capture_video_frame = CaptureVideoFrameRequest(
                                source_handle = source,
                                buffer = VideoBufferInfo(
                                    type = VideoBufferType.RGB24,
                                    width = ow,
                                    height = oh,
                                    data_ptr = madeBeyond?.let { Pointer.nativeValue(com.sun.jna.Native.getDirectBufferPointer(it)) } ?: Pointer.nativeValue(buf),
                                    stride = ow * 3,
                                ),
                                timestamp_us = System.nanoTime() / 1000,
                                rotation = VideoRotation.VIDEO_ROTATION_0,
                            ),
                        ),
                    )
                }
                cropFrames++
                if (shown++ % 2 == 0) preview.pictures.value = rgbToPicture(ow, oh, madeBeyond?.let { bytesOf(it) } ?: buf.getByteArray(0, size))
                continue
            }
            val part = if (c.full) null else c.region(w, h).let { r ->
                val pw = (r.width / 16 * 16).coerceAtLeast(16)
                val ph = (r.height / 16 * 16).coerceAtLeast(16)
                CameraCrop.Region(x + r.left + (r.width - pw) / 2, y + r.top + (r.height - ph) / 2, pw, ph)
            }
            val sentW = part?.width ?: w
            val sentH = part?.height ?: h
            val sentOffset = part?.let { (it.top.toLong() * opened.width + it.left) * 3 } ?: offset
            val made = filtered(Pointer.nativeValue(opened.frame) + sentOffset, sentW, sentH, opened.width * 3)
            runCatching {
                Ffi.request(
                    FfiRequest(
                        capture_video_frame = CaptureVideoFrameRequest(
                            source_handle = source,
                            buffer = VideoBufferInfo(
                                type = VideoBufferType.RGB24,
                                width = sentW,
                                height = sentH,
                                data_ptr = made?.let { Pointer.nativeValue(com.sun.jna.Native.getDirectBufferPointer(it)) } ?: (Pointer.nativeValue(opened.frame) + sentOffset),
                                stride = if (made != null) sentW * 3 else opened.width * 3,
                            ),
                            timestamp_us = System.nanoTime() / 1000,
                            rotation = VideoRotation.VIDEO_ROTATION_0,
                        ),
                    ),
                )
            }
            cropFrames++
            // Себе — через кадр: это проверка «я в кадре», а не второй видеопоток. Приближено —
            // себе то же, что уходит.
            if (shown++ % 2 == 0) {
                preview.pictures.value = when {
                    made != null -> rgbToPicture(sentW, sentH, bytesOf(made))
                    part == null -> rgbToPicture(opened)
                    else -> rgbToPicture(opened, part)
                }
            }
        }
    }

    // ── Устройства и проверка (настройка «Микрофон и камера») ──────────────

    override var setup: CallSetup = CallSetup()
        set(value) {
            val speakerChanged = value.speaker != field.speaker
            field = value
            // Идёт проверка — сменённые колонки подхватываются сразу, без выхода из
            // настроек (заказчик 2026-09-27). Имя ищется в перечне устройств: Java Sound
            // знает колонки по имени, а выбор хранится идентификатором Windows.
            val check = micCheck
            if (speakerChanged && check != null) {
                // Перечень — из нативной библиотеки, не на потоке экрана: сюда зовут и из него.
                scope.launch(Dispatchers.IO) {
                    check.speakerName = value.speaker?.let { id -> speakers().firstOrNull { it.id == id }?.name }
                    Journal.note(LogCode.CALL_DEVICE, "проверка: колонки сменены на ходу")
                }
            }
        }

    private val _micLevel = MutableStateFlow(0f)
    override val micLevel: StateFlow<Float> = _micLevel.asStateFlow()

    private val _preview = MutableStateFlow<VideoHandle?>(null)
    override val preview: StateFlow<VideoHandle?> = _preview.asStateFlow()

    private val _checkTrouble = MutableStateFlow<String?>(null)
    override val checkTrouble: StateFlow<String?> = _checkTrouble.asStateFlow()

    private var checkAudio = 0L
    private var checkSource = 0L
    private var checkTrack = 0L
    private var micCheck: MicCheck? = null
    private var checkApm: CheckApm? = null

    /** Слушать себя в колонках во время проверки. */
    private var listenSelf = false

    override fun listen(on: Boolean) {
        listenSelf = on
        micCheck?.listen = on
        Journal.note(LogCode.CALL_DEVICE, "проверка: слушать себя", "включено" to on)
    }
    private var checkJobs = listOf<Job>()

    /** Устройства звука. ADM их перечисляет только открытым — открываем на миг. */
    private fun audioDevices(): livekit.proto.GetAudioDevicesResponse? {
        if (Ffi.start() != null) return null
        val own = platformAudio.takeIf { it != 0L } ?: checkAudio.takeIf { it != 0L }
        val handle = own ?: runCatching {
            Ffi.request(FfiRequest(new_platform_audio = NewPlatformAudioRequest())).new_platform_audio?.platform_audio?.handle?.id
        }.getOrNull() ?: return null
        try {
            return runCatching {
                Ffi.request(FfiRequest(get_audio_devices = GetAudioDevicesRequest(platform_audio_handle = handle))).get_audio_devices
            }.getOrNull()
        } finally {
            if (own == null) Ffi.drop(handle)
        }
    }

    override fun microphones(): List<CallDevices.Device> =
        audioDevices()?.recording_devices.orEmpty().map { CallDevices.Device(it.guid ?: it.name, it.name) }

    override fun speakers(): List<CallDevices.Device> =
        audioDevices()?.playout_devices.orEmpty().map { CallDevices.Device(it.guid ?: it.name, it.name) }

    override fun cameras(): List<CallDevices.Device> =
        Camera.devices().map { (id, name) -> CallDevices.Device(id, name) }

    /** Поставить ADM выбранные микрофон и колонки. Пропавшее устройство — «по умолчанию». */
    private fun pickDevices(handle: Long) {
        setup.microphone?.let { id ->
            val answer = runCatching {
                Ffi.request(FfiRequest(set_recording_device = SetRecordingDeviceRequest(platform_audio_handle = handle, device_id = id)))
            }.getOrNull()?.set_recording_device
            answer?.error?.let { Journal.trouble(LogCode.CALL_DEVICE, "выбранный микрофон не встал", "причина" to it) }
        }
        setup.speaker?.let { id ->
            val answer = runCatching {
                Ffi.request(FfiRequest(set_playout_device = SetPlayoutDeviceRequest(platform_audio_handle = handle, device_id = id)))
            }.getOrNull()?.set_playout_device
            answer?.error?.let { Journal.trouble(LogCode.CALL_DEVICE, "выбранные колонки не встали", "причина" to it) }
        }
    }

    /**
     * Проверка без звонка: микрофон пишет [MicCheck] (ADM без звонка микрофон не пишет),
     * уровень — по самому звуку, по желанию — в колонки; камера показывает себя.
     *
     * Во время звонка проверки нет: микрофон и камера уже заняты звонком, и второе
     * открытие только помешало бы разговору.
     */
    override suspend fun startCheck() = withContext(worker) {
        closeCheck()
        _checkTrouble.value = null
        if (room != 0L) {
            _checkTrouble.value = "идёт звонок — проверка после него"
            return@withContext
        }
        val jobs = mutableListOf<Job>()
        // Имена выбранных устройств: Java Sound знает их по имени, не по идентификатору.
        val micName = setup.microphone?.let { id -> microphones().firstOrNull { it.id == id }?.name }
        val speakerName = setup.speaker?.let { id -> speakers().firstOrNull { it.id == id }?.name }
        Ffi.start()
        // Обработка — как в звонке: с выбранными эхо-, шумоподавлением и усилением.
        val apm = runCatching { CheckApm(setup, 48_000) }
            .onFailure { Journal.trouble(LogCode.CALL_DEVICE, "проверка: обработка звука не создалась", "причина" to (it.message ?: "?")) }
            .getOrNull()
        checkApm = apm
        val check = runCatching {
            MicCheck(
                micName, speakerName, apm,
                onTrouble = { why -> _checkTrouble.value = why },
                onStats = { raw, processed ->
                    Journal.note(
                        LogCode.CALL_DEVICE, "проверка: уровень речи",
                        "микрофон дБ" to raw, "после обработки дБ" to processed,
                        "усиление" to setup.autoGain, "шумодав" to setup.noiseSuppression,
                    )
                },
            )
        }
            .onFailure {
                _checkTrouble.value = "микрофон не открылся: " + (it.message ?: it::class.simpleName)
                Journal.trouble(LogCode.CALL_DEVICE, "проверка: микрофон не открылся", "причина" to (it.message ?: "?"))
            }
            .getOrNull()
        if (check != null) {
            check.listen = listenSelf
            micCheck = check
            jobs += scope.launch(Dispatchers.IO) {
                // Плавное падение — чтобы полоса не мигала между слогами.
                runCatching { check.run { level -> _micLevel.value = maxOf(level, _micLevel.value * 0.85f) } }
                _micLevel.value = 0f
            }
        }
        // Камера — отдельной задачей: открывается она секундами, и ждать её, чтобы
        // показать полосу микрофона и громкость, незачем.
        val cameraId = setup.camera
        jobs += scope.launch(Dispatchers.IO) {
            when (val opened = Camera.open(640, 480, 15, cameraId)) {
                is Camera.Companion.Opened.Ready -> {
                    val camera = opened.camera
                    try {
                        val frames = Frames()
                        _preview.value = frames
                        val wait = (500L / camera.fps).coerceIn(5L, 50L)
                        while (currentCoroutineContext().isActive) {
                            if (camera.grab()) frames.pictures.value = rgbToPicture(camera) else delay(wait)
                        }
                    } finally {
                        camera.close()
                        _preview.value = null
                    }
                }
                is Camera.Companion.Opened.Failed -> {
                    _preview.value = null
                    if (_checkTrouble.value == null) _checkTrouble.value = opened.why
                }
            }
        }
        checkJobs = jobs
        Journal.note(LogCode.CALL_DEVICE, "проверка устройств начата", "микрофон" to (setup.microphone ?: "по умолчанию"))
    }

    override suspend fun stopCheck() = withContext(worker) { closeCheck() }

    private fun closeCheck() {
        micCheck?.close()
        micCheck = null
        // Обработку закрываем после того, как поток проверки её отпустил.
        val apm = checkApm
        checkApm = null
        checkJobs.forEach { it.cancel() }
        if (apm != null) scope.launch(Dispatchers.IO) { delay(APM_GRACE_MS); apm.close() }
        checkJobs.forEach { it.cancel() }
        checkJobs = emptyList()
        _preview.value = null
        _micLevel.value = 0f
        Ffi.drop(checkTrack)
        Ffi.drop(checkSource)
        Ffi.drop(checkAudio)
        checkTrack = 0L
        checkSource = 0L
        checkAudio = 0L
    }

    override fun micVolume(): Float? = CoreAudio.microphone(setup.microphone)?.let { audio ->
        try {
            audio.volume()
        } finally {
            audio.close()
        }
    }

    override fun setMicVolume(value: Float) {
        CoreAudio.microphone(setup.microphone)?.let { audio ->
            try {
                audio.setVolume(value)
            } finally {
                audio.close()
            }
        }
        Journal.note(LogCode.CALL_DEVICE, "громкость микрофона", "стала" to (value * 100).toInt())
    }

    override fun playTest() {
        val name = setup.speaker?.let { id -> speakers().firstOrNull { it.id == id }?.name }
        SoundTest.play(name)
    }

    // ── Режим адаптации изображения (ПЛАН-(ЗН) ЗН5) ─────────────────────────
    /** Читается насосом камеры на каждом кадре — отсюда `@Volatile`. */
    @Volatile
    private var crop: CameraCrop = CameraCrop.FULL

    /** Кадр с полем за краем (вариант «а») — память на один размер, переиспользуется. */
    private var framedMemory: com.sun.jna.Memory? = null
    private var cropFrames = 0L
    private var cropSince = System.nanoTime()

    override suspend fun setCameraCrop(crop: CameraCrop) {
        val was = this.crop
        this.crop = crop.clamped()
        val now = System.nanoTime()
        val fps = ((cropFrames / ((now - cropSince) / 1e9)) * 10).toLong() / 10.0
        cropFrames = 0
        cropSince = now
        Journal.note(LogCode.CALL, "адаптация изображения", "стало" to this.crop.describe(), "было" to was.describe(), "к/с" to fps, "кодер" to "ПК")
    }

    // ── Показ экрана (ПЛАН-(ЗН) ЗН6) ─────────────────────────────────────────
    private var screenSource = 0L
    private var screenTrack = 0L
    private var screenSid = ""
    private var screenJob: Job? = null

    /** Была ли камера включена до показа экрана: кончили — возвращается как была. */
    private var screenCamera = false

    // ── Фильтры ПК (ПЛАН-(ФЗ) ФЗ15) ─────────────────────────────────────────────────────────────────────────────
    //
    // Тот же набор, что на телефоне, на видеокарте через OpenGL без окна (`DesktopFilters`). Камера на ПК одна и
    // смотрит на человека — «Лицо» и «Морщины» рисуются всегда. Нет OpenGL — строки «Фильтры» нет, звонок без них.

    // Одни на процесс: движков два (звонок и звуковой чат сообщества), и свои у каждого роняли ПК при запуске —
    // `DesktopFilters.shared`, 2026-12-31.
    private val studio by lazy { io.tima.core.call.DesktopFilters.shared(Ffi.libraryFile()?.parentFile) }

    /** Поднялся ли OpenGL: спрашивается один раз в фоне — первый вопрос создаёт контекст. */
    @Volatile
    private var glReady = false

    init {
        scope.launch(Dispatchers.IO) { glReady = studio.available }
    }

    /** Читается насосом камеры на каждом кадре. */
    @Volatile
    private var filters: io.tima.core.call.CallFilters = io.tima.core.call.CallFilters.OFF

    override val filterable: Boolean get() = glReady

    override suspend fun setFilters(filters: io.tima.core.call.CallFilters) {
        val was = this.filters
        this.filters = filters
        if (was.on != filters.on) Journal.note(LogCode.CALL, "фильтры ПК", "стало" to filters.describe(), "OpenGL" to glReady)
    }

    /** Кадр RGB24 по адресу [ptr] — через видеокарту; `null` — фильтров нет или не вышло: уйти как есть. */
    private fun filtered(ptr: Long, w: Int, h: Int, stride: Int, f: io.tima.core.call.CallFilters = filters): java.nio.ByteBuffer? {
        if (!f.active || !glReady) return null
        val len = stride.toLong() * (h - 1) + w * 3L
        return studio.process(Pointer(ptr).getByteBuffer(0, len), w, h, stride / 3, f)
    }

    private fun bytesOf(buffer: java.nio.ByteBuffer): ByteArray = ByteArray(buffer.remaining()).also { buffer.duplicate().get(it) }

    // ── Своё изображение с фильтрами без звонка (ФЗ12) ──

    private val _previewVideo = MutableStateFlow<VideoHandle?>(null)
    override val previewVideo: StateFlow<VideoHandle?> = _previewVideo.asStateFlow()
    private val _previewFront = MutableStateFlow(true)
    override val previewFront: StateFlow<Boolean> = _previewFront.asStateFlow()
    private val _previewTrouble = MutableStateFlow<String?>(null)
    override val previewTrouble: StateFlow<String?> = _previewTrouble.asStateFlow()
    override val previewSwitchable: Boolean get() = false

    @Volatile
    private var previewWanted: io.tima.core.call.CallFilters = io.tima.core.call.CallFilters.OFF
    private var previewJob: Job? = null

    override suspend fun startPreview(filters: io.tima.core.call.CallFilters) {
        previewWanted = filters
        if (previewJob != null) return
        if (_state.value.stage != CallStage.Idle && _state.value.stage != CallStage.Ended) {
            _previewTrouble.value = "Идёт звонок — камера занята"
            return
        }
        val cameraId = setup.camera
        previewJob = scope.launch(Dispatchers.IO) {
            when (val opened = Camera.open(1280, 720, 30, cameraId)) {
                is Camera.Companion.Opened.Ready -> {
                    val camera = opened.camera
                    try {
                        val frames = Frames()
                        _previewVideo.value = frames
                        _previewTrouble.value = null
                        Journal.note(LogCode.CALL, "фильтры ПК без звонка: камера открыта", "кадр" to "${camera.width}×${camera.height}")
                        val wait = (500L / camera.fps).coerceIn(5L, 50L)
                        while (currentCoroutineContext().isActive) {
                            if (!camera.grab()) {
                                delay(wait)
                                continue
                            }
                            val made = filtered(Pointer.nativeValue(camera.frame), camera.width, camera.height, camera.width * 3, previewWanted)
                            frames.pictures.value = if (made != null) rgbToPicture(camera.width, camera.height, bytesOf(made)) else rgbToPicture(camera)
                        }
                    } finally {
                        camera.close()
                        _previewVideo.value = null
                    }
                }
                is Camera.Companion.Opened.Failed -> {
                    _previewTrouble.value = opened.why
                    Journal.trouble(LogCode.CALL, "фильтры ПК без звонка: камера не открылась", "причина" to opened.why)
                }
            }
        }
    }

    override fun previewFilters(filters: io.tima.core.call.CallFilters) {
        previewWanted = filters
    }

    override suspend fun switchPreviewCamera() = Unit

    override suspend fun stopPreview() {
        previewJob?.cancel()
        previewJob?.join()
        previewJob = null
        Journal.note(LogCode.CALL, "фильтры ПК без звонка: камера отпущена")
    }

    override val screenShareable: Boolean get() = !java.awt.GraphicsEnvironment.isHeadless()

    override suspend fun setScreenShare(on: Boolean): Boolean = withContext(worker) {
        if (!on) {
            val was = screenTrack != 0L
            stopScreen()
            _state.value = _state.value.copy(screenSharing = false)
            if (was && screenCamera) setCamera(true)
            Journal.note(LogCode.CALL, "показ экрана остановлен", "камера вернулась" to (was && screenCamera), "кодер" to "ПК")
            return@withContext true
        }
        if (room == 0L || screenTrack != 0L) return@withContext false
        val bounds = runCatching {
            java.awt.GraphicsEnvironment.getLocalGraphicsEnvironment().defaultScreenDevice.defaultConfiguration.bounds
        }.getOrNull() ?: return@withContext false
        // Не шире 1280: экран уходит текстом и окнами, а не лицом, — частота важнее размера.
        val scale = minOf(1.0, SCREEN_WIDTH.toDouble() / bounds.width)
        val sw = (bounds.width * scale).toInt() / 16 * 16
        val sh = (bounds.height * scale).toInt() / 16 * 16
        screenSource = Ffi.request(
            FfiRequest(
                new_video_source = NewVideoSourceRequest(
                    type = VideoSourceType.VIDEO_SOURCE_NATIVE,
                    resolution = VideoSourceResolution(width = sw, height = sh),
                ),
            ),
        ).new_video_source?.source?.handle?.id ?: 0L
        screenTrack = Ffi.request(
            FfiRequest(create_video_track = CreateVideoTrackRequest(name = "screen", source_handle = screenSource)),
        ).create_video_track?.track?.handle?.id ?: 0L
        val answer = Ffi.call(PUBLISH_TIMEOUT_MS) { id ->
            FfiRequest(
                publish_track = PublishTrackRequest(
                    local_participant_handle = localParticipant,
                    track_handle = screenTrack,
                    options = TrackPublishOptions(
                        source = TrackSource.SOURCE_SCREENSHARE,
                        video_codec = VideoCodec.VP8.toFfi(),
                        video_encoding = VideoEncoding(max_bitrate = SCREEN_BITRATE, max_framerate = SCREEN_FPS.toDouble()),
                        simulcast = false,
                    ),
                    request_async_id = id,
                ),
            )
        }?.publish_track
        val publication = answer?.publication
        if (publication == null) {
            Journal.trouble(LogCode.CALL, "показ экрана не опубликован", "причина" to (answer?.error ?: "нет ответа"))
            Ffi.drop(screenTrack)
            Ffi.drop(screenSource)
            screenTrack = 0L
            screenSource = 0L
            return@withContext false
        }
        owned += publication.handle.id
        screenSid = publication.info.sid
        screenCamera = camera != null
        if (screenCamera) {
            stopCamera()
            if (cameraTrack != 0L) mute(cameraTrack, true)
            _state.value = _state.value.copy(cameraOn = false)
        }
        val preview = Frames()
        _localVideo.value = preview
        val source = screenSource
        screenJob = scope.launch(Dispatchers.IO) { pumpScreen(bounds, sw, sh, source, preview) }
        _state.value = _state.value.copy(screenSharing = true)
        Journal.note(LogCode.CALL, "показ экрана", "начат" to true, "кадр" to "${sw}×${sh}", "камера была" to screenCamera, "кодер" to "ПК")
        true
    }

    /** Снимок экрана — в движок; себе — через кадр. Снимает `Robot`: медленно, но без нативных библиотек. */
    private suspend fun pumpScreen(bounds: java.awt.Rectangle, sw: Int, sh: Int, source: Long, preview: Frames) {
        val robot = runCatching { java.awt.Robot() }.getOrNull() ?: return
        val scaled = java.awt.image.BufferedImage(sw, sh, java.awt.image.BufferedImage.TYPE_INT_RGB)
        val rgb = ByteArray(sw * sh * 3)
        val memory = com.sun.jna.Memory(rgb.size.toLong())
        val pixels = IntArray(sw * sh)
        var shown = 0
        while (currentCoroutineContext().isActive) {
            val started = System.currentTimeMillis()
            val shot = runCatching { robot.createScreenCapture(bounds) }.getOrNull()
            if (shot != null) {
                val g = scaled.createGraphics()
                g.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION, java.awt.RenderingHints.VALUE_INTERPOLATION_BILINEAR)
                g.drawImage(shot, 0, 0, sw, sh, null)
                g.dispose()
                scaled.getRGB(0, 0, sw, sh, pixels, 0, sw)
                var o = 0
                for (px in pixels) {
                    rgb[o] = (px shr 16).toByte()
                    rgb[o + 1] = (px shr 8).toByte()
                    rgb[o + 2] = px.toByte()
                    o += 3
                }
                memory.write(0, rgb, 0, rgb.size)
                runCatching {
                    Ffi.request(
                        FfiRequest(
                            capture_video_frame = CaptureVideoFrameRequest(
                                source_handle = source,
                                buffer = VideoBufferInfo(
                                    type = VideoBufferType.RGB24,
                                    width = sw,
                                    height = sh,
                                    data_ptr = Pointer.nativeValue(memory),
                                    stride = sw * 3,
                                ),
                                timestamp_us = System.nanoTime() / 1000,
                                rotation = VideoRotation.VIDEO_ROTATION_0,
                            ),
                        ),
                    )
                }
                if (shown++ % 2 == 0) preview.pictures.value = rgbToPicture(sw, sh, rgb)
            }
            delay((1000L / SCREEN_FPS - (System.currentTimeMillis() - started)).coerceAtLeast(10L))
        }
    }

    private suspend fun stopScreen() {
        screenJob?.cancel()
        screenJob = null
        if (screenTrack == 0L) return
        val sid = screenSid
        if (sid.isNotEmpty() && room != 0L) {
            Ffi.call(PUBLISH_TIMEOUT_MS) { id ->
                FfiRequest(
                    unpublish_track = UnpublishTrackRequest(
                        local_participant_handle = localParticipant,
                        track_sid = sid,
                        stop_on_unpublish = true,
                        request_async_id = id,
                    ),
                )
            }
        }
        Ffi.drop(screenTrack)
        Ffi.drop(screenSource)
        screenTrack = 0L
        screenSource = 0L
        screenSid = ""
        if (camera == null) _localVideo.value = null
    }

    private fun stopCamera() {
        cameraJob?.cancel()
        cameraJob = null
        camera?.close()
        camera = null
        _localVideo.value = null
    }

    override suspend fun announceWeak(weak: Boolean) = withContext(worker) {
        val why = setAttribute(VideoPause.ATTRIBUTE, if (weak) VideoPause.WEAK else "")
        if (why != null) Journal.trouble(LogCode.CALL_ADAPT, "не сказали собеседникам про слабую связь", "причина" to why)
    }

    override suspend fun setRemoteVideo(on: Boolean) = withContext(worker) {
        takeRemote = on
        for (p in publications.values) {
            if (p.kind == TrackKind.KIND_VIDEO) subscribe(p.handle, on)
        }
        if (!on) stopRemote()
        _state.value = _state.value.copy(remoteVideoTaken = on)
    }

    private fun subscribe(publication: Long, on: Boolean) {
        runCatching {
            Ffi.request(FfiRequest(set_subscribed = SetSubscribedRequest(subscribe = on, publication_handle = publication)))
        }.onFailure {
            Journal.trouble(LogCode.CALL, "подписка на видео не сменилась", "причина" to (it.message ?: "?"))
        }
    }
}

/** Ручка видео ПК: последний кадр потоком. */
internal class Frames : PictureVideo {
    override val pictures = MutableStateFlow<VideoPicture?>(null)
    override val cropped: Boolean get() = true
}

/**
 * Повернуть кадр, если его сняли боком.
 *
 * Телефон шлёт кадры как их видит датчик и отдельно — поворот: так дешевле, чем вращать
 * каждый кадр на телефоне. Android показывает их поверхностью libwebrtc, которая поворот
 * учитывает сама; у нас поверхности нет, и вращаем мы.
 */
internal fun turn(picture: VideoPicture, rotation: VideoRotation): VideoPicture {
    if (rotation == VideoRotation.VIDEO_ROTATION_0) return picture
    val w = picture.width
    val h = picture.height
    val src = picture.bgra
    val out = ByteArray(src.size)
    val turned = rotation == VideoRotation.VIDEO_ROTATION_90 || rotation == VideoRotation.VIDEO_ROTATION_270
    val outW = if (turned) h else w
    for (y in 0 until h) {
        for (x in 0 until w) {
            val (nx, ny) = when (rotation) {
                VideoRotation.VIDEO_ROTATION_90 -> (h - 1 - y) to x
                VideoRotation.VIDEO_ROTATION_180 -> (w - 1 - x) to (h - 1 - y)
                VideoRotation.VIDEO_ROTATION_270 -> y to (w - 1 - x)
                VideoRotation.VIDEO_ROTATION_0 -> x to y
            }
            System.arraycopy(src, (y * w + x) * 4, out, (ny * outW + nx) * 4, 4)
        }
    }
    return VideoPicture(outW, if (turned) w else h, out)
}

/** Наш кодек в кодек протокола. AV1 в нашем перечне нет — решение заказчика. */
private fun VideoCodec.toFfi(): LkVideoCodec = when (this) {
    VideoCodec.H264 -> LkVideoCodec.H264
    VideoCodec.VP9 -> LkVideoCodec.VP9
    VideoCodec.H265 -> LkVideoCodec.H265
    VideoCodec.VP8 -> LkVideoCodec.VP8
}

/** Кадр камеры R,G,B → BGRA для своего окошка. */
internal fun rgbToPicture(camera: Camera): VideoPicture =
    rgbToPicture(camera.width, camera.height, camera.frame.getByteArray(0, camera.width * camera.height * 3))

/** Часть кадра камеры — своё окошко при приближении (ЗН5): то же, что уходит собеседнику. */
internal fun rgbToPicture(camera: Camera, part: CameraCrop.Region): VideoPicture {
    val row = part.width * 3
    val rgb = ByteArray(row * part.height)
    for (line in 0 until part.height) {
        camera.frame.read(((part.top + line).toLong() * camera.width + part.left) * 3, rgb, line * row, row)
    }
    return rgbToPicture(part.width, part.height, rgb)
}

internal fun rgbToPicture(width: Int, height: Int, rgb: ByteArray): VideoPicture {
    val out = ByteArray(width * height * 4)
    var i = 0
    var o = 0
    while (i < rgb.size) {
        out[o] = rgb[i + 2]
        out[o + 1] = rgb[i + 1]
        out[o + 2] = rgb[i]
        out[o + 3] = -1
        i += 3
        o += 4
    }
    return VideoPicture(width, height, out)
}

/** Обработка звука по выбору человека — для звонка и для проверки одна и та же. */
private fun CallSetup.audioOptions() = AudioSourceOptions(
    echo_cancellation = echoCancellation,
    noise_suppression = noiseSuppression,
    auto_gain_control = autoGain,
)

/** Сколько ждать, пока поток проверки отпустит обработку, прежде чем её закрыть. */
private const val APM_GRACE_MS = 200L
private const val CONNECT_TIMEOUT_MS = 20_000L

/** Показ экрана ПК (ЗН6): ширина, частота и потолок полосы. */
private const val SCREEN_WIDTH = 1280
private const val SCREEN_FPS = 5
private const val SCREEN_BITRATE = 1_500_000L
private const val DISCONNECT_TIMEOUT_MS = 5_000L

/** Опрос «видео собеседника нет»: два пустых подряд — шесть секунд, как на телефоне. */
private const val LOSS_EVERY_MS = 3_000L
private const val STATS_TIMEOUT_MS = 2_000L
private const val PUBLISH_TIMEOUT_MS = 10_000L
private const val PUBLISH_TRIES = 3
private const val PUBLISH_RETRY_MS = 500L

/**
 * Что ПК кодирует и раскодирует — всё программно (ADR-0031): OpenH264 и libvpx. AV1 в
 * сборке кодируется, но не раскодируется, и в обычный звонок не берётся.
 */
private val PC_ENCODES = setOf(VideoCodec.H264, VideoCodec.VP8, VideoCodec.VP9)
private val PC_DECODES = setOf(VideoCodec.H264, VideoCodec.VP8, VideoCodec.VP9)

/** Как часто пересматриваем кодек под собеседников. */
private const val PEERS_EVERY_MS = 1_000L

/** Пауза сервера по признакам — столько опросов без новых байт подряд (ПЗ2): 6 с. */
private const val PAUSE_STILL_POLLS = 2

/** Битрейт по слову собеседника — перевыпуск камеры не чаще (ПЗ7). */
private const val REPUBLISH_LIMIT_EVERY_MS = 10_000L

/** Между отпиской и подпиской при повторной подаче (ПЗ5). */
private const val RESUBSCRIBE_PAUSE_MS = 300L
