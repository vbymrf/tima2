package io.tima.shared

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.time.TimeSource
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import androidx.compose.runtime.remember
import io.tima.core.diag.Journal
import io.tima.core.notify.platformNotifier
import io.tima.core.notify.soundChoiceOf
import io.tima.core.notify.SoundKeys
import io.tima.feature.chat.BookView
import io.tima.core.diag.LogCode
import io.tima.core.database.TimaDatabase
import io.tima.domain.account.Session
import io.tima.core.encryption.DeviceTokenSignerOverKodium
import io.tima.core.encryption.deviceIdentityFrom
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Сборка приложения: где конкретные подсистемы соединяются в одно.
 *
 * ── ЗАЧЕМ ОТДЕЛЬНЫЙ ФАЙЛ ────────────────────────────────────────────────────
 *
 * `Root.kt` совмещал четыре обязанности: сборку подсистем, запуск фоновых циклов,
 * навигацию и сборку Store для каждого окна. Пока окон было три, это читалось; на
 * семи стало 598 строк и 46 импортов, и каждое новое окно правило тот же файл, что
 * и все остальные, — то есть очередь на merge там, где по смыслу пересечения нет.
 *
 * Здесь — только «кто из чего состоит». Ни навигации, ни `@Composable`-разметки, ни
 * циклов: они в [Корень] и [ФоновыеЦиклы] соответственно.
 */
class Assembled(
    /** Кто мы для сервера: нужен экранам, которым важен свой идентификатор. */
    val session: Session,
    val environment: Environment,
    val network: Network,
    val sender: Sender,
    /**
     * Второй проход очереди — групповой.
     *
     * Отдельно от [sender], потому что до отправки у них разное всё: личному нужны ключ
     * эпохи escrow и устройства собеседника, групповому — версия ключа группы либо
     * ничего, если сообщение открытое.
     */
    val groupSender: GroupSender,
    val receiver: Receiver,
    /**
     * Уведомления — У5.
     *
     * Здесь, а не в композиции: строку снимает и тот, кто открыл переписку (окно), и тот,
     * кто получил конец звонка (канал). Общее место у них одно — сборка.
     */
    val notices: Notices,
    /** Уведомления внутри приложения (ПЛАН-(ВУ)) — карточка и эмблема рисуются из их состояния. */
    val inside: io.tima.domain.chat.InAppNotices,
    /** Ответы и упоминания в группах (ПЛАН-(УО)) — и список «Общение → Ответы» с ними. */
    val groupAnswers: GroupAnswers,
    val keyOrchestrator: GroupKeyOrchestrator,
    /**
     * Штампы отправителей из событий о сообщениях — потоком, по той же причине, что и
     * звонок ниже: карточки людей живут в `Root`, а канал — всё время работы.
     */
    val senderStamps: MutableSharedFlow<SenderStamp> = MutableSharedFlow(extraBufferCapacity = 64),
    /**
     * Звонок «под вашей записью ответили» (ADR-0024, следствие 5).
     *
     * Поток, а не обратный вызов: экран страницы появляется и исчезает, а канал живёт всё
     * время работы приложения. Отдавать ему ссылку на живой экран значило бы держать
     * закрытый экран в памяти ради события, которое ему уже некуда показать.
     *
     * Значение — номер записи, под которой ответили; каждое событие меняет его, и этого
     * достаточно, чтобы открытая страница перечиталась.
     */
    val commentPings: StateFlow<Long>,
    /**
     * Ревизии копии аккаунта, о которых сказал сервер: вид → ревизия (ЖУ9). Приносит
     * приёмник, читает тот, кто держит копию.
     */
    val storeChanges: StateFlow<Map<String, Long>>,
    /**
     * Входящий звонок из канала: `callId|fromUserId|kind`, пусто — никто не звонит.
     *
     * Строкой, а не своим типом: сборка не должна знать устройства звонка, а тому, кто
     * его держит, довольно трёх слов сервера.
     *
     * **Очередь, а не значение** (2026-09-27, отчёт FTPB). Значение переживало пересборку
     * экрана, но хранило одно последнее — и «звонит» нового звонка затёрлось «завершён»
     * прошлого, пришедшим через 8 мс. Очередь держит несъеденное, пока окна нет, и
     * отдаёт всё по порядку. Подробно — [CallPings].
     */
    val callPings: CallPings,
    /**
     * Сервер отказался работать с этой сборкой: она ниже порога совместимости (О5).
     *
     * Поток, а не событие: ответ не меняется до обновления, и экран, пересобравшись,
     * обязан снова его увидеть. Разбудит он проверку версии — порог показывает она, и
     * два места, решающих «пора обновиться», разошлись бы на первой же правке.
     */
    val outdated: StateFlow<Boolean>,
    /**
     * В группе начался или кончился звонок, или временная группа удалена: `(groupId,
     * live | ended | deleted)` (ПЛАН-(ГЗ)-ГРУППОВЫХ-ЗВОНКОВ). Полоса «Идёт звонок» и список групп.
     */
    val groupEvents: MutableSharedFlow<Pair<String, String>> = MutableSharedFlow(extraBufferCapacity = 32),
    /** Временные группы звонка и когда удалятся, мс — «удалится через N ч» (решение 11). */
    val callGroups: MutableStateFlow<Map<String, Long>> = MutableStateFlow(emptyMap()),
    /** Создатель временной группы звонка — `groupId → userId` (строка «кто создал»). */
    val callOwners: MutableStateFlow<Map<String, String>> = MutableStateFlow(emptyMap()),
    /** С номера начали заново, а это устройство — прежней личности (ДУ6). */
    val identityReplaced: MutableStateFlow<Boolean> = MutableStateFlow(false),
    /** Группы, где ждёт заявка новой личности (ДУ6). */
    val identityClaims: MutableStateFlow<Set<String>> = MutableStateFlow(emptySet()),
    /** К личности добавилось новое устройство — его платформа; `null` — события нет (Р48). */
    val deviceAdded: MutableStateFlow<String?> = MutableStateFlow(null),
    /** Последнее событие перерегистрации (ДУ9) — до закрытия извещения. */
    val rereg: MutableStateFlow<io.tima.core.network.EventStreamProtocol.Decision.Rereg?> = MutableStateFlow(null),
    /** Копия ключей по модели Matrix (§3а): пополнение, ключ из фразы, восстановление. */
    val keyCopy: KeyCopyService? = null,
    /** Переписки, чью историю передало своё устройство (ИУ3), — забрать. */
    val historyReady: MutableSharedFlow<String> = MutableSharedFlow(extraBufferCapacity = 64),
    /** «Доставлено», «прочитано», «печатает», «в сети» (ПЛАН-(ОП)); `null` — не собрано (проверки). */
    val liveStates: LiveStates? = null,
    /**
     * Ключ этого устройства вместе с ключами эпох (ПЛАН-(ПС) ПС3). Перезаворачивать свою историю
     * (ИУ2) и открывать её — только им: выведенный заново из секрета ключей эпох не знает.
     */
    val identity: io.tima.core.encryption.DeviceIdentity? = null,
)

/** Публикация ключа эпохи при запуске: попыток и пауза между ними (растёт). */
private const val EPOCH_PUBLISH_TRIES = 5
private const val EPOCH_PUBLISH_PAUSE_MS = 10_000L

/**
 * Готовая сборка для устройства — та же самая, что у процесса (У2).
 *
 * Сама сборка живёт в [ChannelHost], а не в композиции: канал обязан держаться и когда
 * окна нет вовсе, иначе уведомление приходит ровно тогда, когда оно не нужно.
 * `remember` здесь остаётся только затем, чтобы не спрашивать её на каждую перерисовку.
 *
 * **При запуске окно её не ждёт** (беда 2026-12-31, решение заказчика 2027-01-01): сборка идёт секунды, и первый
 * кадр стоял в ней весь. Теперь она собирается на фоновом потоке, а окно тем временем рисует каркас. Окно
 * пересоздала система — готовая отдаётся сразу, каркас не мелькает.
 *
 * **Первому окну процесса каркас — и тогда, когда состав уже готов** (328): с ключом по первому обращению он готов
 * раньше первого кадра, а само окно на слабом телефоне строится полторы секунды — без каркаса человек ждал бы их
 * перед пустым экраном.
 *
 * Смена аккаунта — как прежде: каркас посреди работы закрыл бы открытые окна и начал их заново.
 *
 * @return `null` — ещё собирается.
 */
@Composable
fun assemble(
    entry: Entry,
    device: Entry.Device,
    build: Build = Build(),
    deviceDatabase: (String) -> TimaDatabase,
    firstAccount: String? = null,
): Assembled? {
    val id = device.session.deviceId
    fun collect() = ChannelHost.assembled(id) { buildAssembled(entry, device, build, deviceDatabase, firstAccount) }
    val first = remember { device }
    var made by remember(device) { mutableStateOf(if (device !== first) collect() else ChannelHost.ready(id)?.takeIf { frameShown }) }
    if (made == null) {
        LaunchedEffect(device) {
            val started = TimeSource.Monotonic.markNow()
            val done = withContext(Dispatchers.Default) { collect().also { it.environment.prepareFirstFrame() } }
            Journal.note(LogCode.APP_START, "состав собран — каркас сменяется окном", "ждали мс" to started.elapsedNow().inWholeMilliseconds)
            // Второй кадр значит, что первый нарисован. Со сроком: окно могут открыть свёрнутым, кадров тогда нет.
            withTimeoutOrNull(FRAME_WAIT_MS) { repeat(2) { withFrameNanos { } } }
            frameShown = true
            made = done
        }
    }
    return made
}

/** Первое окно этого процесса уже показало каркас — следующим он не нужен. */
private var frameShown = false
private const val FRAME_WAIT_MS = 500L

/**
 * Собрать всё для заведённого устройства.
 *
 * **Не `@Composable` и не `remember`** — У2. Зовёт это [ChannelHost] ровно один раз на
 * устройство, и зовёт не только окно: службе, поднятой после перезагрузки телефона,
 * собирать всё это надо самой, а композиции у неё нет и не будет.
 */
fun buildAssembled(
    entry: Entry,
    device: Entry.Device,
    /** Чем сборка называет себя серверу: без этого «устарело» сказать нечем. */
    build: Build = Build(),
    /**
     * Открыть базу по **имени файла**. Имя считает общий код (`databaseFor`), а не
     * приложение: правило именования одно на все платформы, и два одинаковых правила в
     * двух приложениях однажды разошлись бы.
     */
    deviceDatabase: (String) -> TimaDatabase,
    /**
     * Первый заведённый аккаунт: за ним остаётся прежнее имя базы.
     *
     * Иначе человек, уже пользующийся приложением, после обновления открыл бы пустую
     * базу — переписка осталась бы в файле, которого никто больше не ищет.
     */
    firstAccount: String? = null,
): Assembled =
    run {
        val databaseName = databaseFor(device.session.userId, firstAccount, entry.relinkedDevice(device.session.userId))
        val environment = Environment.open(
            deviceDatabase(databaseName),
            device.secret,
            device.session.userId,
            device.session.deviceId,
            media = DeviceFolders.of(databaseName),
        )
        // ── ВЕРНУТЬ В ОЧЕРЕДЬ ТО, ЧТО ЗАСТРЯЛО В ПРОШЛЫЙ РАЗ ────────────────
        //
        // Android убивает приложение когда захочет, в том числе посреди отправки. Запись
        // остаётся в `SENDING` или `SEALED`, а отправитель берёт только `QUEUED` — и она
        // не уходит **никогда**. Очередь при этом не пуста, и человек видит «ждёт».
        //
        // Машина для этого была написана, покрыта проверками и **никем не вызвана**:
        // `recoverOnStart` звал только тестовый стенд. Цена — realme 2026-09-23: одно
        // сообщение стояло пять суток, а журнал каждые пять секунд писал «повтор не
        // помог», не называя причины. В `Outbox` при этом прямо записано, что в v1 такое
        // сообщение «пропадало без следа для человека», — и v2 повторила это в точности,
        // потому что строки вызова не было.
        //
        // Место выбрано так, чтобы забыть было нельзя: сборка одна на аккаунт, и
        // `Assembled` без восстановленной очереди теперь не собирается.
        // ── И РОВНО ОДИН РАЗ НА ПРОЦЕСС ─────────────────────────────────────
        //
        // С У2 сборка кэшируется в `ChannelHost` и строится один раз на устройство за
        // жизнь процесса — то есть набор ниже стал почти избыточен. Почти: службу и окно
        // ничто не мешает поднять «одновременно», и тогда в кэш заглянут двое. Набор
        // держит обещание «ровно один раз» независимо от того, кто спросил первым.
        //
        // Восстановление отвечает на вопрос «что застряло, пока нас убили». Позови его
        // посреди жизни процесса — и оно выдернет из `SENDING` запись, которую прямо
        // сейчас отправляют: отправитель вернётся с результатом, а записи в `SENDING`
        // уже нет.
        //
        // Стоило падения при запуске на realme 2026-09-23 — в первый же день, когда
        // восстановление доехало до телефона: «результат для записи в состоянии QUEUED,
        // а попытка идёт только из SENDING». Два круга запуска видны в дневнике: дважды
        // `APP-START`, дважды сверка групп.
        //
        // Набор по устройству, а не один флаг: смена аккаунта — другое устройство и
        // другая очередь, и её восстановить надо.
        val recovered = if (recoveredDevices.add(device.session.deviceId)) {
            environment.queue.recoverOnStart()
        } else {
            0
        }
        if (recovered > 0) {
            Journal.note(
                LogCode.QUEUE_RECOVERED,
                "очередь восстановлена после обрыва",
                "вернулось" to recovered,
            )
        }

        // Ключи шифрования на эпоху (ПЛАН-(ПС) ПС3): ключ текущей эпохи заводится ДО сборки —
        // устройство держит его с первой секунды; публикация — в фоне, после сети.
        val epochRing = EpochKeyRing(entry.epochKeys(device.session.userId), ::msNow)
        val identity = deviceIdentityFrom(device.secret).withEpochKeys(epochRing.prepare())

        // Подпись ключом ЭТОГО устройства — то, чем обновляется просроченный токен
        // (находка 2026-09-06). Ключ выводится из секрета, который здесь уже открыт:
        // второй путь к хранилищу означал бы второе место, где его можно потерять.
        val signer = DeviceTokenSignerOverKodium(identity)
        val network = Network.create(
            session = device.session,
            host = entry.host,
            sign = signer::sign,
            // Новый токен переживает перезапуск: иначе каждый запуск начинался бы с
            // обновления, а первый запрос до него — с 401.
            remember = { session -> entry.rememberSession(session) },
            build = build,
        )

        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.Default).launch {
            // Сеть при запуске поднимается не сразу — несколько попыток, дальше до следующего запуска.
            repeat(EPOCH_PUBLISH_TRIES) { attempt ->
                if (epochRing.publish(network.keys, identity, device.session.deviceId, untaken = { network.history.untaken() })) return@launch
                kotlinx.coroutines.delay(EPOCH_PUBLISH_PAUSE_MS * (attempt + 1))
            }
        }

        // Оркестр ключей собирается ЗДЕСЬ, а не внутри приёмника: ему нужны escrow,
        // крипта, сеть и хранилище разом — это работа сборки, а не канала.
        val keyOrchestrator = GroupKeyOrchestrator(
            environment = environment,
            network = network,
            identity = identity,
            msNow = ::msNow,
        )

        // Звонки о комментариях: канал кладёт сюда, страница читает. Заводится здесь,
        // потому что живёт столько же, сколько сборка, — а не столько, сколько экран.
        val senderStamps = MutableSharedFlow<SenderStamp>(extraBufferCapacity = 64)
        val commentPings = MutableStateFlow(0L)
        val storeChanges = MutableStateFlow<Map<String, Long>>(emptyMap())
        val callPings = CallPings()
        val outdated = MutableStateFlow(false)
        val groupEvents = MutableSharedFlow<Pair<String, String>>(extraBufferCapacity = 32)
        val callGroups = MutableStateFlow<Map<String, Long>>(emptyMap())
        val callOwners = MutableStateFlow<Map<String, String>>(emptyMap())
        val identityReplaced = MutableStateFlow(false)
        val identityClaims = MutableStateFlow<Set<String>>(emptySet())
        val deviceAdded = MutableStateFlow<String?>(null)
        val rereg = MutableStateFlow<io.tima.core.network.EventStreamProtocol.Decision.Rereg?>(null)
        val historyReady = MutableSharedFlow<String>(extraBufferCapacity = 64)

        // ── УВЕДОМЛЕНИЯ СОБИРАЮТСЯ ЗДЕСЬ, А НЕ В ОКНЕ (У5) ──────────────────
        //
        // Показ платформенный (`platformNotifier`), правила общие, а зовёт их приёмник —
        // тот, кто первым узнаёт о событии. Собери это в композиции, и уведомление
        // приходило бы только при открытом окне, то есть тогда, когда оно не нужно.
        // «Доставлено», «прочитано», «печатает», «в сети» (ПЛАН-(ОП)): у процесса, рядом с
        // приёмником — лента приходит каналом, который живёт и без окна.
        val liveStates = LiveStates(
            api = network.states,
            settings = environment.settings,
            scope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.Default),
            catalogue = { network.channels.mine()?.map { it.channelId }?.toSet() },
        )

        // Разбор тела — в журнал (ПЛАН-(ЖС) §2, §4): без оформления, медленный разбор строки ввода и
        // показа. Одна строка на сочетание правил за запуск: лента пересобирается часто, а сказать
        // «это было» достаточно раз.
        val markupSeen = mutableSetOf<String>()
        io.tima.core.encryption.CodecWatch.markupDropped = { rules, bytes ->
            val key = rules.joinToString(",")
            if (markupSeen.add(key)) Journal.note(LogCode.MSG_MARKUP, "показано без оформления", "правила" to key, "разметка байт" to bytes)
        }
        io.tima.core.encryption.CodecWatch.slowParse = { length, ms ->
            Journal.note(LogCode.MD_PARSE, "разбор строки медленный", "длина" to length, "мс" to ms)
        }
        io.tima.core.encryption.CodecWatch.slowRender = { blocks, ms ->
            Journal.note(LogCode.RENDER_SLOW, "показ сообщения медленный", "блоков" to blocks, "мс" to ms)
        }

        // Уведомления внутри приложения (ПЛАН-(ВУ)): настройки — устройства, читаются потоком: решать надо сразу, по приходу.
        val insideSettings = kotlinx.coroutines.flow.MutableStateFlow(io.tima.domain.chat.InAppSettings())
        val insideScope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.Default)
        insideScope.launch { environment.settings.all().collect { insideSettings.value = InsideKeys.settings(it) } }
        val inside = io.tima.domain.chat.InAppNotices({ insideSettings.value }, skew = { io.tima.core.network.ServerClock.offsetMillis }) { msNow() }
        val notices = Notices(
            notifier = platformNotifier(),
            inside = inside,
            repliesMuted = { kind, id -> liveStates.isMuted(kind, id) },
            me = device.session.userId,
            // «Отключить уведомления» — копия настройки сервера (ПЛАН-(ОУ)).
            mutedOf = { chatId, group -> liveStates.isMuted(if (group) "group" else "chat", chatId) },
            groupTitle = { id -> environment.chatTitles.of(id) },
            // Строка книги — из местной базы, без сети: уведомление не должно ждать
            // сервера, чтобы назвать знакомого.
            entryOf = { id -> environment.book.everyone().first().firstOrNull { it.userId == id } },
            // Карточка нужна ради НИКА незнакомца, и только. Не нашлась — строка
            // остаётся безымянной, и это правильнее выдуманного имени.
            cardOf = { id -> runCatching { network.directory.cards(listOf(id))?.get(id) }.getOrNull() },
            // Тот же порядок полей, что в списках: заказчик уже распространил
            // «Отображать пользователя как» на журнал звонков 2026-09-19.
            look = { BookView.from(environment.settings.all().first()).look() },
            // Выбор звуков — в настройках устройства, не синхронизируется (§4 плана).
            ringFor = { userId ->
                val all = environment.settings.all().first()
                all[SoundKeys.ringOf(userId)]?.takeIf { it.isNotBlank() }?.let(::soundChoiceOf)
                    ?: soundChoiceOf(all[SoundKeys.RING])
            },
            messageSound = { soundChoiceOf(environment.settings.all().first()[SoundKeys.MESSAGE]) },
            // Журнал уведомлений — в базе аккаунта (ПЛАН-(ЖУ)-ЖУРНАЛА-УВЕДОМЛЕНИЙ.md, ЖУ1).
            journal = environment.noticeJournal,
            // Тихие часы — в настройках устройства, по местным часам (заказчик 2026-10-01).
            quiet = { QuietHours.read(environment.settings.all().first()) },
        )

        val insideReplies = InsideReplies(
            network = network, inside = inside, enabled = { insideSettings.value.on && insideSettings.value.replies },
            mayShow = notices::mayShowReply, nameOf = notices::nameForInside,
        )

        // Ответы и упоминания в группах (ПЛАН-(УО)): сообщение — по номеру, тем же разбором, что у «Указателей».
        lateinit var receiver: Receiver
        val groupAnswers = GroupAnswers(
            notices = notices, inside = inside, card = { inside.groupsOn },
            me = { network.directory.cards(listOf(device.session.userId))?.get(device.session.userId) },
            find = { groupId, messageId -> receiver.pointerFinder.find("group", groupId, messageId) },
            titleOf = { environment.chatTitles.of(it) },
            read = { groupId, messageId -> liveStates.tops.value["group:$groupId"].let { it != null && it.unread == 0 && it.topId >= messageId } },
            catchUp = { groupId, messageId -> if ((liveStates.tops.value["group:$groupId"]?.topId ?: 0) < messageId) liveStates.refresh() },
            rows = { network.threads.commentReplies() },
        )

        // Копия ключей (модель Matrix, §3а): пополняют все устройства, секрет — только телефон (Р46).
        val keyCopy = KeyCopyService(
            api = network.keyCopy,
            keys = network.keys,
            history = network.history,
            userId = device.session.userId,
            deviceId = device.session.deviceId,
            identity = identity,
            scope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.Default),
            secrets = if (entry.platform.server in io.tima.domain.account.PHONES) entry.keyCopySecrets(device.session.userId) else null,
            localGroupKeys = {
                val book = environment.groupKeyBook
                book.groupsWithKeys().flatMap { g -> book.versions(g).mapNotNull { v -> book.key(g, v)?.let { Triple(g, v, it) } } }
            },
            settings = environment.settings,
            localMessageKeys = {
                val keys = io.tima.core.database.SqlMessageKeys(environment.db, environment.cipher)
                keys.chats().associateWith { keys.of(it) }
            },
        )
        environment.onGroupKeyStored = keyCopy::feedGroupKey
        // Новое в открытой группе или канале — строка «Новое сообщение в группе» / «Новое в канале»
        // без текста (ПЛАН-(ОУ)). Число каналов гаснет при открытии «Социума» (заказчик 2026-10-08).
        liveStates.onTopRaised = { kind, entityId, topId -> notices.entityNew(kind, entityId, topId) }
        liveStates.onTopCleared = { kind, entityId, by -> notices.entityRead(kind, entityId, by) }

        val addressing = io.tima.domain.chat.GroupAddressing(
            me = device.session.userId,
            now = { io.tima.core.network.ServerClock.now() },
            members = { groupId -> mentionable(network.groups.members(groupId)) },
            cards = { ids ->
                network.directory.cards(ids)
                    .also { if (it == null) Journal.trouble(LogCode.NOTICE, "ники для упоминаний не получены", "человек" to ids.size) }
            },
        )

        Assembled(
            session = device.session,
            environment = environment,
            network = network,
            identity = identity,
            sender = Sender(
                environment = environment,
                network = network,
                session = device.session,
                identity = identity,
                keyCopy = keyCopy,
            ),
            groupSender = GroupSender(
                environment = environment,
                network = network,
                session = device.session,
                identity = identity,
                rotate = keyOrchestrator::rotate,
                stale = keyOrchestrator::keyStale,
                addressing = addressing,
            ),
            receiver = Receiver(
                environment = environment,
                network = network,
                session = device.session,
                identity = identity,
                keyOrchestrator = keyOrchestrator,
                liveStates = liveStates,
                onComment = { _, postId -> commentPings.value = postId },
                onStoreChanged = { kind, revision ->
                    val known = storeChanges.value
                    if (revision > (known[kind] ?: 0)) storeChanges.value = known + (kind to revision)
                },
                onCall = { callId, from, kind -> callPings.send("$callId|$from|$kind") },
                // Со звонком что-то стало. Слово сервера нужно там, где до комнаты не
                // дошло: собеседник отклонил или не смог ответить, а движок SFU про это
                // не знает — в комнату никто не входил.
                //
                // ── КОНЕЦ ОПРЕДЕЛЯЕТСЯ ОТ ОБРАТНОГО ─────────────────────────
                //
                // Здесь стоял перечень «declined или ended», и он **пропускал `missed`** —
                // ровно то слово, которым сервер отвечает на неотвеченный звонок
                // (`calls.go`: состояние было `ringing`, значит `missed`). Собеседник
                // отказывался, сервер честно слал уведомление, клиент его выбрасывал — и
                // звонящий слушал «Звоним…» без конца. Поймано отчётами `PXE8` и `H48Q`
                // 2026-09-20: между `/end` у одного и ручной отменой у другого — двадцать
                // пять секунд тишины.
                //
                // Причём `declined` звонки не посылают вовсе: это слово из другого места
                // сервера. То есть перечень был неверен с обеих сторон сразу.
                //
                // Поэтому теперь наоборот: **продолжается только «answered»**, всё
                // остальное — конец. Свой перечень конечных состояний обещал бы, что мы
                // знаем их все, а сервер волен завести новое, и молчание было бы тем же.
                onCallState = { callId, state ->
                    when (state) {
                        // Мы и так знаем: это наш собственный ответ.
                        "answered" -> Unit
                        // **Ответили на другом нашем устройстве.** Окно надо закрыть, а
                        // звонок — НЕ трогать: он идёт, просто не здесь. Слово отдельное
                        // именно поэтому: попади оно в «конец», сосед оборвал бы живой
                        // разговор запросом `/end`, и выглядело бы это как беда связи.
                        "taken" -> callPings.send("перехвачен|$callId|$state")
                        else -> callPings.send("конец|$callId|$state")
                    }
                },
                // Причина конца едет тем же кадром: `busy` — собеседник занят другим
                // разговором, и сказал об этом его собственный телефон.
                // Ушедший из комнаты. Решает не приёмник: **кто именно ушёл**, знает
                // только тот, кто ведёт звонок, — в группе уход одного из пятерых
                // разговора не кончает. Сюда едет идентификатор, а выводы делает `Root`.
                onCallLeft = { callId, userId -> callPings.send("ушёл|$callId|$userId") },
                onCallUnreachable = { callId -> callPings.send("недоступен|$callId|-") },
                // Вызов дошёл до телефона собеседника — у звонящего «Звонит» (ВЗ0а).
                onCallDelivered = { callId -> callPings.send("доставлен|$callId|-") },
                // Групповой звонок (ПЛАН-(ГЗ)-ГРУППОВЫХ-ЗВОНКОВ ГЗ3): вызов в группу — своим словом,
                // команды создателя — своим; события группы — полосе «Идёт звонок».
                onGroupCall = { callId, from, kind, groupId -> callPings.send("группа|$callId|$from|$kind|$groupId") },
                onCallControl = { callId, action, by -> callPings.send("команда|$callId|$action|$by") },
                onGroupEvent = { groupId, state -> groupEvents.tryEmit(groupId to state) },
                onCallGroups = { callGroups.value = it },
                onCallOwners = { callOwners.value = it },
                onIdentityReplaced = { identityReplaced.value = true },
                onDeviceAdded = { deviceAdded.value = it },
                onRereg = { rereg.value = it },
                keyCopy = keyCopy,
                onIdentityClaim = { g -> identityClaims.value = identityClaims.value + g },
                onHistoryReady = { chat -> historyReady.tryEmit(chat) },
                // Просьба о ключах переписки — своё устройство или собеседник (2026-10-06).
                chatKeyHelper = ChatKeyHelper(
                    history = network.history,
                    keys = network.keys,
                    trustGate = environment.trustGate,
                    myUserId = device.session.userId,
                    myDeviceId = device.session.deviceId,
                    identity = { identity },
                    peerOf = { chatId -> environment.chatFacts.peerOf(chatId) },
                    localKey = io.tima.core.database.SqlMessageKeys(environment.db, environment.cipher)::get,
                ),
                onStamp = { senderStamps.tryEmit(it) },
                onOutdated = { outdated.value = true },
                notices = notices,
                inside = inside,
                onAnswer = { d -> insideScope.launch { runCatching { insideReplies.comment(d) } } },
                onThreadAnswer = { d -> insideScope.launch { runCatching { insideReplies.thread(d) } } },
                onGroupAnswer = { d -> insideScope.launch { runCatching { groupAnswers.arrived(d) } } },
            ).also { receiver = it },
            notices = notices,
            inside = inside,
            groupAnswers = groupAnswers,
            keyOrchestrator = keyOrchestrator,
            commentPings = commentPings,
            storeChanges = storeChanges,
            callPings = callPings,
            outdated = outdated,
            senderStamps = senderStamps,
            groupEvents = groupEvents,
            callGroups = callGroups,
            callOwners = callOwners,
            identityReplaced = identityReplaced,
            identityClaims = identityClaims,
            deviceAdded = deviceAdded,
            rereg = rereg,
            keyCopy = keyCopy,
            historyReady = historyReady,
            liveStates = liveStates,
        )
    }

/**
 * Устройства, очередь которых уже восстанавливали в этом процессе.
 *
 * Вне состава экрана намеренно: `remember` переживает пересборку, но не переживает смену
 * ключа, а нужно «один раз, пока жив процесс».
 */
private val recoveredDevices = mutableSetOf<String>()
