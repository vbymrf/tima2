package io.tima.shared

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import io.tima.core.contacts.platformInvite
import io.tima.core.database.SqlChatBook
import io.tima.core.database.SqlGroupKeys
import io.tima.core.diag.Journal
import io.tima.core.diag.LogCode
import io.tima.core.media.decodeImage
import io.tima.core.network.GroupKeyRecoveryOverHttp
import io.tima.core.network.GroupsOverHttp
import io.tima.core.ui.Tima
import io.tima.core.ui.words
import io.tima.domain.account.Session
import io.tima.domain.chat.ChatKind
import io.tima.domain.chat.ChatLine
import io.tima.domain.chat.ChatPeople
import io.tima.domain.chat.CommentEntry
import io.tima.domain.chat.Contact
import io.tima.domain.chat.CreateChannel
import io.tima.domain.chat.CreateCommunity
import io.tima.domain.chat.CreateGroupChat
import io.tima.domain.chat.DeadMessages
import io.tima.domain.chat.GroupKeyRotator
import io.tima.domain.chat.GroupKind
import io.tima.domain.chat.HealGroupKey
import io.tima.domain.chat.ManageGroupMembers
import io.tima.domain.chat.MessageCircle
import io.tima.domain.chat.NarrowMessageLevel
import io.tima.domain.chat.PersonLook
import io.tima.domain.chat.RequestGroupKeys
import io.tima.domain.chat.Section
import io.tima.domain.chat.line
import io.tima.feature.chat.ChatScreen
import io.tima.feature.chat.ChatStore
import io.tima.feature.group.InviteCandidate
import io.tima.feature.group.MemberScreen
import io.tima.feature.group.MembersStore
import io.tima.feature.group.NewGroupScreen
import io.tima.feature.group.NewGroupStore
import io.tima.feature.group.Step
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.datetime.toLocalDateTime

/*
 * Переписка — сборка её store со всеми портами и экран; новая группа и состав группы; помощники фото и файлов.
 * Вынесены из Root.kt (ПЛАН-(РФ) РФ3) без изменения поведения.
 */

@Composable
internal fun Chat(
    environment: Environment,
    network: ChatPorts,
    /** ПК: стрелки ленты редактора и перетаскивание файлов (Решения §10.2). */
    desktop: Boolean = false,
    /** Файлы почтальона: своя папка, повторная просьба (Решения §6). `null` — без папки. */
    postman: PostmanFiles? = null,
    /** «Доставлено», «прочитано», «печатает», «в сети» — личной переписке (ПЛАН-(ОП)). */
    liveStates: LiveStates? = null,
    /** Забрать новое открытой группы (ПЛАН-(ОУ) ОУ6) → номер позднейшего на сервере. */
    onPullGroupNew: suspend (String) -> Long = { 0L },
    /** Это устройство — им подписывается просьба о ключе группы (Р42). */
    myDeviceId: String,
    chatId: String,
    name: String?,
    scope: kotlinx.coroutines.CoroutineScope,
    onBack: () -> Unit,
    onMembers: () -> Unit,
    /** «Показывать уровень сообщений» со страницы сущности — запомненная галочка (ПЛАН-(СЦ) §1.7, 2). */
    circlesInitial: Boolean = false,
    /** Отчёт о проблеме из подокна неотправленного — с причиной и тем, ждёт оно или отказано. */
    onReportFailed: ((reason: String?, waiting: Boolean) -> Unit)? = null,
    /** Лечение группы без ключа при открытии; `null` — лечить нечем. */
    heal: HealGroupKey? = null,
    /** Меню «•••» (Р5): разделы набора сообществ и перенос. `null` — меню нет. */
    shelves: List<Section> = emptyList(),
    onMoveToShelf: ((chatId: String, sectionId: String) -> Unit)? = null,
    currentShelf: String = "",
    /**
     * Уведомления — чтобы пока переписка на экране, о ней не уведомляли (У10).
     *
     * `null` — уведомлять нечем: так собирают экран в проверках.
     */
    notices: Notices? = null,
    /** Люди за идентификаторами авторов; `null` — только идентификаторы. */
    people: People? = null,
    /** Как называть авторов — «Вид» набора сообществ. */
    authorLook: PersonLook = PersonLook.DEFAULT,
    /** Владелец группы — его полоса салатовая. */
    ownerId: String? = null,
    /** Выбранные участниками цвета полос: человек → номер оттенка (сервер 0053). */
    hues: Map<String, Int> = emptyMap(),
    /** Вид группы — от него круги сообщений; `null` — все, как было. */
    kind: GroupKind? = null,
    /** Сообщество группы: подборка сообщений — его (Решения §11.2); `null` — своя у группы. */
    community: String? = null,
    myUserId: String = "",
    /**
     * Разобрать недоступное заново — когда сервер сказал, что ключ сообщения у устройства уже
     * есть (2026-10-06). `null` — нечем: так собирают экран в проверках.
     */
    reopenUnreadable: (suspend () -> Int)? = null,
    /** «Открыть через фразу» (план КК, КК4): переписка, слова, группа ли. `null` — нечем (проверки). */
    openByPhrase: (suspend (String, List<String>, Boolean) -> io.tima.domain.chat.PhraseOpen)? = null,
    /** «Сохранить на Стену» (ПЛАН-(ОЛ) §4): правило этой переписки; `null` — нельзя (секретная, проверки). */
    wallSave: WallSave? = null,
    /** ПК: «Передать с телефона» в окне недоступного (КК4). */
    fromPhoneMay: Boolean = false,
    /** Где аватар автора в группе — «Вид» в «Социуме»; в личной переписке аватара нет. */
    avatarLook: io.tima.core.ui.AvatarLook = io.tima.core.ui.AvatarLook.Free,
    /** Нажатие на аватар автора — его страница. */
    onAuthor: ((String) -> Unit)? = null,
    /** Как меня зовут — для образца «мой пузырь глазами остальных». */
    myName: String = "",
    /** Открыли группу: обновить владельца и цвета участников. */
    onOpened: (String) -> Unit = {},
    /** Поставить или сбросить (`null`) мой цвет; `done(беда)` — итог, `null` — вышло. */
    onMyColor: ((chatId: String, hue: Int?, done: (String?) -> Unit) -> Unit)? = null,
    /** Нажали на аватар с именем в шапке — личная страница собеседника; `null` — группа. */
    onPerson: (() -> Unit)? = null,
    /** Картинка аватара собеседника в шапке. */
    peerFace: String? = null,
    /** Позвонить собеседнику; `null` — у группы или там, где звонить нечем. */
    onCall: (() -> Unit)? = null,
    /** Видеозвонок — пункт «•••» личной переписки (ЗВ6). */
    onVideoCall: (() -> Unit)? = null,
    /** Разделы книги для «•••» личной переписки: раздел переписки — раздел собеседника. */
    bookSections: List<Section> = emptyList(),
    currentBookSection: String = "",
    onMoveToBookSection: ((chatId: String, sectionId: String) -> Unit)? = null,
    /** Групповой звонок — пункт «⋯» (ГЗ7); `null` — нечем звонить. */
    onGroupCall: (() -> Unit)? = null,
    /** Р54: идёт перерегистрация, это прежняя личность — ответ на своё сообщение придёт не сюда. */
    reregWarn: Boolean = false,
    /** Идущий звонок группы — полоса «Идёт звонок»; `null` — звонка нет. */
    groupCall: io.tima.core.call.GroupCallLive? = null,
    /** Следить за звонком группы, пока она открыта. */
    onWatchGroupCall: (suspend () -> Unit)? = null,
    onJoinGroupCall: (String) -> Unit = {},
    /** Я уже в звонке этой группы — «Присоединиться» не нужно. */
    inCallHere: Boolean = false,
    /** Я автор чата звонка: «Повторить звонок», пока звонок не идёт. `null` — не автор. */
    onRepeatGroupCall: (() -> Unit)? = null,
    /** Временная группа звонка — когда удалится, мс (решение 11). */
    ttlUntilMs: Long? = null,
    /** Группа звонка: имя создателя и его аватар (заказчик 2026-10-02). */
    callCreator: String? = null,
    callCreatorFace: String? = null,
    inviteOf: (ChatLine) -> io.tima.feature.chat.CallInvite? = { null },
    onInvite: (ChatLine) -> Unit = {},
    /** Закреплённое (ПЛАН-(ЗО) ЗО3): общий снимок устройства; `null` — закреплять нечем. */
    pins: io.tima.domain.chat.ChatPins? = null,
    /** Могу ли закреплять: личная — да, группа — модератор и выше. */
    pinMay: Boolean = false,
    /** Текст шапки группы — окно «Описание» (ЗО4); `null` — у личной. */
    onShowcase: (() -> Unit)? = null,
    /** Владельцу группы — поставить суперсообщение по номеру (ЗО5). */
    setSuper: (suspend (Long) -> Boolean)? = null,
    /** Черновик описания из «Управление → Сообщения» (СЦ18): открыть редактор с ним; `onSuperTaken` — взят. */
    superDraft: io.tima.domain.chat.ShowcaseDraft? = null,
    /** Удалить сообщение уровня 0, которое заменила правка (СЦ18). */
    dropShowcase: (suspend (Long) -> Boolean)? = null,
    onSuperTaken: () -> Unit = {},
    /** Сообщение по номеру — вставленное, подкладка, переход (Решения §11.3–§11.4). */
    finder: io.tima.domain.chat.MessageFinder? = null,
    /** Буфер переходов переписки (ПЛАН-(БП)); `null` — только в памяти. */
    jumpPlace: io.tima.feature.chat.JumpPlace? = null,
    /** Шапка ветки нажата — в эту переписку к корню ветки (заказчик 2026-12-09); `null` — шапка не нажимается. */
    onThreadRoot: ((rootId: Long) -> Unit)? = null,
    /** Вид группы из базы устройства; `null` — личная или ещё не сверялась. */
    groupKind: GroupKind? = null,
    /** Открыть другую переписку — из сообщения, показанного одним. */
    onOpenChat: ((String) -> Unit)? = null,
    /** Куда переслать фото из просмотра: переписки, кроме этой — номер и название. */
    forwardTargets: List<Pair<String, String>> = emptyList(),
    /** Переслать фото: открыть ту переписку, фото уйдёт там. */
    onForward: ((chatId: String, title: String, items: List<io.tima.feature.chat.Forwarded>) -> Unit)? = null,
    /** Пересланное сюда из другой переписки — отправить; `onIncomingTaken` — ушло. */
    incoming: List<io.tima.feature.chat.Forwarded>? = null,
    onIncomingTaken: () -> Unit = {},
    /** Проигрыватель голосовых — один на приложение (ПЛАН-(ВМ) §2.4). */
    voiceHub: io.tima.feature.chat.VoiceHub? = null,
    /** Имя микрофона для голосовых (ПК: выбранный для звонков); `null` — по умолчанию. */
    voiceMic: () -> String? = { null },
) {
    // Меню переписки и выбор закреплённого — держателем (ПЛАН-(РК) РК10): `ChatSheets.kt`. Создаётся выше ветки:
    // это состояние открытую ветку переживало и переживает.
    val chatMenus = remember { ChatMenus() }
    // Групповая ли переписка — решает столбец `kind`, а не догадка по идентификатору.
    // От этого зависит трое: показывать ли автора у реплик, спрашивать ли имена и есть ли
    // вход в состав.
    val group = remember(chatId) {
        environment.chatFacts.kindOf(chatId) == ChatKind.Group
    }
    // Группа любого вида — «зашли, забрали» (ПЛАН-(ОУ) ОУ6; личная — с 2026-11-30, ПЛАН-(СЦ) §1.19, 3): тело её
    // сообщений к телефону само не приходит. Открыли — забрали новое и поставили отметку на сервер; пока открыта, новое
    // по вершине — так же. Без сети — показываем, что уже есть.
    val groupTop = liveStates?.tops?.collectAsState()?.value?.get("group:$chatId")?.topId
    val publicGroup = group && liveStates != null
    // Увидел ли человек переписку (заказчик 2026-10-20): окно на экране без замка и звонка поверх,
    // столько подряд, сколько в настройке (по умолчанию секунда, 2026-12-17). Только тогда — «прочитано» и снятие уведомлений; мелькнувшая — не считается.
    val seen = rememberSeen(chatId)
    LaunchedEffect(chatId, publicGroup, groupTop, seen) {
        if (!publicGroup || liveStates == null) return@LaunchedEffect
        val newest = runCatching { onPullGroupNew(chatId) }.getOrDefault(0L)
        if (newest > 0 && seen) liveStates.readEntity("group", chatId, newest)
    }
    // Собеседник личной переписки — ему «печатает», за его «в сети» смотрим (ПЛАН-(ОП)).
    val peerUser = remember(chatId, group) { if (group) null else environment.chatFacts.peerOf(chatId) }
    val live = liveStates?.takeIf { peerUser != null }
    if (live != null && peerUser != null) {
        DisposableEffect(chatId, peerUser) {
            live.watch(peerUser)
            onDispose {
                live.watch(null)
                live.stopTyping()
            }
        }
    }
    // Пока переписку видят — уведомлений о ней нет (У10): человек читает её глазами,
    // и строка в шторке была бы уведомлением о том, что он уже видит. `DisposableEffect`,
    // а не `LaunchedEffect`: уход с экрана обязан снять отметку, иначе закрытая переписка
    // останется «открытой» навсегда и замолчит насовсем.
    //
    // Отметка — только когда переписку **увидели** ([rememberSeen], 2026-10-20): открыли кнопкой
    // звонка, стоит замок, свёрнуто — не увидели, и «прочитано» отправителю было бы неправдой.
    //
    // Здесь — только тишина. Снять уведомления, отдать отметку своим устройствам и «прочитано»
    // собеседнику — одно последствие одного события, [readEffects] ниже (2026-11-16).
    DisposableEffect(chatId, notices, seen) {
        if (seen) notices?.watching(chatId)
        onDispose { if (seen) notices?.watching(null) }
    }
    // Всё, что следует из «прочитано», — разом и в одном месте; решает `ChatStore` по признаку
    // «переписку видят». Раньше «прочитано» собеседнику уходило отсюда при первом показе входящего,
    // а уведомления снимались через 3 секунды: у отправителя зелёные галочки, у получателя — уведомление.
    val readEffects = remember(chatId, notices, live) {
        io.tima.domain.chat.ReadEffects { id, upTo ->
            // Вторая защита (беда 2026-11-20): «прочитано» — только если эта переписка сейчас на экране. Иначе ни снятия
            // уведомлений, ни отметки своим устройствам, ни «прочитано» собеседнику: одно событие — одно правило.
            if (notices == null || notices.onScreen(id)) {
                notices?.viewed(id, "просмотрена")
                seenUpTo(environment, id)
                live?.read(id, upTo)
            } else {
                Journal.note(LogCode.NOTICE, "прочитано не отмечено: переписки нет на экране", "чат" to id.take(8))
            }
        }
    }
    // Store — из реестра (беда 2026-11-20): один на переписку, со счётом ссылок. Экран берёт его и при уходе
    // отпускает; простаивающий минуту останавливается — его наблюдатели больше не читают базу. Прежде store
    // заводился при каждом открытии, и его наблюдатели жили до конца процесса.
    val storeKey = "$myUserId/$chatId"
    val store = remember(storeKey) { io.tima.feature.chat.ChatStores.registry.acquire(storeKey) {
        ChatAssembly.store(
            chatId = chatId, group = group, environment = environment, network = network, scope = scope,
            myDeviceId = myDeviceId, myUserId = myUserId, peerUser = peerUser, community = community,
            reopenUnreadable = reopenUnreadable, heal = heal, people = people, postman = postman,
            openByPhrase = openByPhrase, fromPhoneMay = fromPhoneMay,
            pins = pins, pinMay = pinMay, setSuper = setSuper, finder = finder,
            readEffects = readEffects, dropShowcase = dropShowcase,
        )
    } }
    // Запомненная на странице галочка уровня (ПЛАН-(СЦ) §1.7, 2) — при каждом входе, а не только первом.
    LaunchedEffect(chatId, circlesInitial) { if (group) store.circlesShown(circlesInitial) }
    // Вид группы — первым: от него зависит, нужен ли ей ключ (заказчик 2026-10-21).
    LaunchedEffect(store, groupKind) { store.groupKind(groupKind) }
    val state by store.state.collectAsState()
    LaunchedEffect(pinMay) { store.pinAllowed(pinMay) }
    // «Прочитано» — только пока переписку видят (2026-10-20). Строка в журнале — по ней проверяется,
    // что открытая кнопкой звонка, под замком или свёрнутая переписка прочитанной не стала.
    var wasSeen by remember(store) { mutableStateOf(false) }
    LaunchedEffect(store, seen) {
        store.seen(seen)
        if (seen != wasSeen) Journal.note(LogCode.STATES, if (seen) "переписка видна — прочитано" else "переписка не видна", "чат" to chatId.take(8))
        wasSeen = seen
    }
    // Ушли с экрана переписки — её больше не видят. Без этого store, живущий на общем `scope`, оставался со
    // «вижу» и отмечал прочитанным всё, что приходило в эту переписку потом: уведомление снималось через
    // 20–30 мс с причиной «просмотрена» (заказчик 2026-11-20, Samsung: «уведомление снимается сразу как приходит»).
    DisposableEffect(store) {
        onDispose {
            store.seen(false)
            io.tima.feature.chat.ChatStores.registry.release(storeKey, scope)
            Journal.note(LogCode.STATES, "переписка закрыта — не видна", "чат" to chatId.take(8), "store живых" to io.tima.feature.chat.ChatStores.registry.size)
        }
    }
    LaunchedEffect(superDraft) {
        superDraft?.let { d ->
            store.composeSuper(d.doc, asSuper = d.asSuper, replaces = d.replaces)
            onSuperTaken()
        }
    }
    // Ветка открыта — показываем её вместо переписки (ADR-0024): `ChatSheets.kt`. «Назад» из ветки возвращает в переписку.
    if (ChatThreadOverlay(state, store, authorLook, myUserId, onThreadRoot)) return
    LaunchedEffect(chatId, group) { if (group) onOpened(chatId) }
    if (group && onWatchGroupCall != null) LaunchedEffect(chatId) { onWatchGroupCall() }
    // Листы поверх ленты — держателем (ПЛАН-(РК) РК10): `ChatSheets.kt`. Создаётся ниже ветки, как создавалось это
    // состояние: открытая ветка рисуется вместо переписки, и листы после неё начинаются заново.
    val chatSheets = remember { ChatSheets(chatMenus) }
    // Забранные получателем файлы почтальона — галочки у своих (Решения §6).
    // Голосовые подряд (ПЛАН-(ВМ) Р40): следующее — новее в этой переписке; не голосовое — стоп.
    SideEffect { voiceHub?.next = { id -> io.tima.feature.chat.nextVoiceAfter(state.lines, id) } }
    val fetchedFiles by (postman?.fetched ?: remember { kotlinx.coroutines.flow.MutableStateFlow(emptySet<String>()) }).collectAsState()
    val goneFiles by (postman?.gone ?: remember { kotlinx.coroutines.flow.MutableStateFlow(emptySet<String>()) }).collectAsState()
    val wifiFiles by (postman?.waitingWifi ?: remember { kotlinx.coroutines.flow.MutableStateFlow(emptySet<String>()) }).collectAsState()
    val failedFiles by (postman?.failed ?: remember { kotlinx.coroutines.flow.MutableStateFlow(emptyMap<String, String>()) }).collectAsState()
    val shareImage = io.tima.core.media.rememberShareImage()
    val shareFile = io.tima.core.media.rememberShareFile()
    val openFile = io.tima.core.media.rememberOpenFile()
    // Надписи редактора при сведении — тем же набором текста, что и на экране.
    val photoMeasurer = androidx.compose.ui.text.rememberTextMeasurer()
    fun sendOne(bytes: ByteArray, mime: String) {
        scope.launch {
            val bmp = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                io.tima.core.media.decodeImage(bytes, atLeast = io.tima.core.media.PhotoPrep.FULL_SIDE)
            }
            if (bmp != null) chatSheets.sendDraft = SendDraft(bytes, mime, bmp) else store.sendPhotos(listOf(bytes to mime))
        }
    }
    // Скрепка и галерея — общей частью панели (ПЛАН-(СЦ) СЦ24): переписка — первая на ней; одно фото — в редактор фото.
    val panelAttach = rememberPanelAttach(store, filesByLink = store.filesByLink, onOnePhoto = ::sendOne)
    val attachItems = panelAttach.items
    val attachHandler = panelAttach.onAttach
    // «Сохранить как» (Решения §6): скачать у почтальона, открыть ключом из тела, отдать системе.
    val saved = Tima.words.chat
    val saver = io.tima.core.media.rememberFileSaver { ok ->
        Journal.note(LogCode.FILE_STORE, "сохранено как", "вышло" to ok)
        if (!ok) store.said(saved.fileRefused(""))
    }
    // «Сохранить как» группой — в выбранную папку (заказчик 2026-10-22).
    val folderSaver = io.tima.core.media.rememberFolderSaver { count ->
        Journal.note(LogCode.FILE_STORE, "сохранено группой", "файлов" to count)
        store.said(saved.savedFiles(count))
    }
    // Вложение открытым и «Сохранить как» — объектом (ПЛАН-(РК) РК10): `ChatFiles` в `ChatMediaSheets.kt`. Прежде это были
    // местные функции, замкнутые на те же значения; сменится любое из них — объект создаётся заново.
    val chatFiles = remember(postman, network, saved, store, scope, saver, folderSaver) {
        ChatFiles(postman, network, saved, store, scope, saver, folderSaver)
    }
    // Пересланное сюда фото — уходит, как только переписка готова (у группы — известен её вид:
    // от него круг быстрой отправки).
    LaunchedEffect(incoming, kind) {
        val items = incoming ?: return@LaunchedEffect
        if (group && kind == null) return@LaunchedEffect
        store.sendForwarded(items)
        onIncomingTaken()
        Journal.note(LogCode.FILE_SEND, "переслано сюда", "сколько" to items.size)
    }
    // Выбор нескольких сообщений (заказчик 2026-10-19) — свой у каждой переписки: `ChatPicked` в `ChatSheets.kt`.
    val chatPicked = remember(chatId) { ChatPicked() }
    // Копия целиком (заказчик 2026-10-22): вставленное и подкладка — по этой переписке, как на экране.
    val copyWords = Tima.words.chat
    val copyYou = Tima.words.socium.you
    val fullText: (ChatLine) -> String = { line ->
        val quoteLook = io.tima.feature.chat.chatLooks(state, name ?: copyWords.someone, authorLook, copyWords.someone, copyYou).second
        io.tima.feature.chat.copyText(line, quoteLook, copyWords.copyUnavailable, copyWords.deleted)
    }
    val shareOut = remember { io.tima.core.contacts.platformInvite() }
    // Выбран круг, которого у группы этого вида нет (остался с прежней сборки или от
    // другой группы) — сбросить на первый допустимый, иначе отправка получит 400.
    LaunchedEffect(kind, state.level) {
        val allowed = kind?.circles?.filter { setSuper != null || it != io.tima.domain.chat.MessageCircle.Everyone } ?: return@LaunchedEffect
        if (allowed.none { it.level == state.level }) store.circleChosen(allowed.first().level)
    }
    // Быстрая отправка из строки ввода (Решения §9): личная группа — −1, публичная — 2. Выбора
    // над строкой нет; другой уровень ставит редактор.
    LaunchedEffect(kind) { kind?.let { store.circleChosen(it.quickLevel) } }
    // Листы переписки — подокна в паре меток для сценариев (ПЛАН-(МО)).
    InnerPopup(PopupCode.CHAT_MENU, chatSheets.chatMenu)
    InnerPopup(PopupCode.CHAT_FAILED, chatSheets.failed != null)
    InnerPopup(PopupCode.CHAT_COLOR, chatSheets.myColor)
    InnerPopup(PopupCode.CHAT_MESSAGE, chatSheets.menuFor != null)
    InnerPopup(PopupCode.CHAT_EDITOR, state.editorOpen)
    // Отправители, чья личность отменена владельцем (ДУ6, Р30) — из настроек аккаунта.
    // Поток запомнен: `settings.all()` каждый раз новый, и подписка без remember снималась и
    // ставилась заново на каждую перерисовку — раз в секунду, пока открыта переписка
    // (ПЛАН-(БС) Э5.2). Выборка — не на главном потоке, и только когда она изменилась.
    val cancelledSenders by remember(environment) {
        environment.settings.all()
            .map { all -> all.keys.filter { it.startsWith(IdentityChain.CANCELLED_PREFIX) }.map { it.removePrefix(IdentityChain.CANCELLED_PREFIX) }.toSet() }
            .distinctUntilChanged()
            .flowOn(Dispatchers.Default)
    }.collectAsState(initial = emptySet())
    // Повтор нажатия — в шаги открытого черновика (2#); проскочившая копия виджета — в журнал (3#).
    DisposableEffect(store) {
        store.copyLog = { kind -> Journal.note(LogCode.EDITOR, "возможная копия", "вид" to kind) }
        val off = io.tima.core.ui.OnePressLog.listen { tag, skipped, _ -> store.draftNote(io.tima.domain.chat.DraftSteps.repeat(tag, skipped)) }
        onDispose {
            off()
            store.copyLog = null
        }
    }
    val receipts by (live?.receipts ?: remember { kotlinx.coroutines.flow.MutableStateFlow(emptyMap<String, io.tima.feature.chat.ChatReceipt>()) }).collectAsState()
    val typingNow by (live?.typing ?: remember { kotlinx.coroutines.flow.MutableStateFlow(emptyMap<String, Long>()) }).collectAsState()
    val presenceNow by (live?.presence ?: remember { kotlinx.coroutines.flow.MutableStateFlow(emptyMap<String, LiveStates.Seen>()) }).collectAsState()
    // Секунды — чтобы «печатает» и «в сети» гасли по сроку и без нового сигнала.
    var tickMs by remember { mutableStateOf(msNow()) }
    LaunchedEffect(live) {
        while (live != null) {
            kotlinx.coroutines.delay(1_000)
            tickMs = msNow()
        }
    }
    val mutedNow by (liveStates?.muted ?: remember { kotlinx.coroutines.flow.MutableStateFlow(emptySet<String>()) }).collectAsState()
    // Строка статуса — производное: секундный тик пересчитывает только её, а переписка
    // перерисовывается, лишь когда строка сменилась (ПЛАН-(БС) Э5.2).
    val chatWords = Tima.words.chat
    val callWords = Tima.words.callLog
    val peerLine by remember(live, chatId, peerUser, chatWords, callWords) {
        derivedStateOf {
            if (live == null) {
                null
            } else {
                val seen = peerUser?.let { presenceNow[it] }
                io.tima.feature.chat.peerStatus(
                    chatWords, callWords,
                    typing = (typingNow[chatId] ?: 0) > tickMs,
                    online = seen?.onlineAt(tickMs) == true,
                    lastSeenMs = seen?.lastSeenMs ?: 0,
                )
            }
        }
    }
    androidx.compose.runtime.CompositionLocalProvider(
        io.tima.feature.chat.LocalChatSelection provides io.tima.feature.chat.ChatSelection(chatPicked.chosenLines.map { it.dedupKey }.toSet(), chatPicked.chooseToggle),
    ) {
        ChatScreen(
            onPeek = if (finder != null) store::peek else null,
            onOlder = store::older,
            onReach = store::reach,
            onPlace = store::savePlace,
            onPeekClose = store::peekClosed,
            onUnpin = if (pins != null) store::unpin else null,
            onPinsRemove = if (pins != null) store::pinRemove else null,
            onPinsRename = if (pins != null) store::pinRename else null,
            onShowcase = onShowcase,
            cancelledSenders = cancelledSenders,
            // Строка ввода правит набранное без знаков (ADR-0048).
            source = io.tima.core.encryption.TypedOverQuickMarkdown,
            state = state,
            receipt = receipts[chatId],
            onPerson = onPerson,
            onCall = onCall,
            peerFace = if (ttlUntilMs != null) callCreatorFace else peerFace,
            callCreator = callCreator,
            callGroup = ttlUntilMs != null,
            authorLook = authorLook,
            ownerId = ownerId,
            hues = hues,
            peer = name ?: "Без имени",
            onSet = { text ->
                store.draftChanged(text)
                // «Печатаю» собеседнику — пока набирают; стёрли — «перестал» (ПЛАН-(ОП)).
                if (live != null && peerUser != null) {
                    if (text.isBlank()) live.stopTyping() else live.typed(chatId, peerUser)
                }
            },
            onSend = {
                live?.stopTyping()
                store.sendPressed()
            },
            onBack = onBack,
            onCloseMessage = store::noticeDismissed,
            onRequestKey = store::requestKey,
            // Нажатие на «Не расшифровано» — окно «Ждём ключ…» (план КК, КК4).
            onAskChatKeys = store::unreadableTapped,
            onKeyWaitClose = store::keyWaitClosed,
            onPhraseOpen = store::phraseOpenStarted,
            onOpenByPhrase = store::openByPhrasePressed,
            onFromPhone = store::fromPhonePressed,
            avatarLook = avatarLook,
            onAuthor = onAuthor,
            onPhrase = store::changedPhrase,
            onMembers = if (group) onMembers else null,
            onMore = if ((group && onMoveToShelf != null) || (!group && onMoveToBookSection != null)) { { chatSheets.chatMenu = true } } else null,
            // Круг предлагается только в группе: в личной переписке всё зашифровано и
            // адресовано одному человеку — выбирать нечего.
            circle = if (group) MessageCircle.of(state.level) else null,
            circles = kind?.circles?.filter { setSuper != null || it != io.tima.domain.chat.MessageCircle.Everyone } ?: MessageCircle.entries,
            onCircle = if (group) { chosen -> store.circleChosen(chosen.level) } else null,
            // Сужение живёт рядом с меткой круга: показ включён — значит человек занят
            // доступом, а не чтением. Выключен — реплики выглядят как обычно.
            onNarrow = if (group) { messageId, was, to -> store.narrowAsked(messageId, was, to) } else null,
            onNarrowConfirm = store::narrowConfirmed,
            onDeleteConfirm = store::deleteForAllConfirmed,
            onEditCancel = store::editCancelled,
            onReplyCancel = store::replyCancelled,
            onEmojiSend = store::sendEmoji,
            onEditor = if (store.canCompose) ({
                store.openEditor()
                Journal.note(LogCode.EDITOR, "открыт")
            }) else null,
            composed = state.composed?.let { io.tima.feature.chat.ComposedLook(it.firstLine, it.rows) },
            onComposedDrop = {
                store.dropComposed()
                Journal.note(LogCode.EDITOR, "корзина")
            },
            onComposedRestore = if (state.droppedComposed != null) ({
                store.restoreComposed()
                Journal.note(LogCode.EDITOR, "вернуть")
            }) else null,
            onJump = { what, chain -> Journal.note(LogCode.JUMP, if (what == "to") "к сообщению" else "назад или вперёд", "точек" to chain, "буфер" to jumpPlace?.key?.substringBefore(':')) },
            jumpPlace = jumpPlace,
            onAttach = if (store.canAttach) attachHandler else null,
            attachItems = attachItems,
            // Голосовое (ПЛАН-(ВМ) §2.5): в личной и в группе; разрешение — как у звонка, без камеры.
            voice = if (store.canAttach) panelVoice(voiceMic, store::sendVoice) else null,
            attachments = io.tima.feature.chat.AttachmentActions(
                // Идёт выбор — нажатие на фото отмечает его сообщение, а не открывает (2026-10-19).
            openPhoto = { photo ->
                val owner = state.lines.firstOrNull { l -> l.rich?.media?.any { it.mediaId == photo.mediaId } == true }
                if (chatPicked.chosenLines.isNotEmpty() && owner != null) chatPicked.chooseToggle(owner) else chatSheets.photoOpen = photo
            },
            selectPhoto = { photo ->
                state.lines.firstOrNull { l -> l.rich?.media?.any { it.mediaId == photo.mediaId } == true }?.let(chatPicked.chooseToggle)
            },
                saveFile = { file -> chatFiles.saveFromChat(file) },
                fetched = { id -> id in fetchedFiles },
                gone = { id -> id in goneFiles },
                waitsWifi = { id -> id in wifiFiles },
                failed = { id -> id in failedFiles },
                again = { file -> postman?.again(file) },
                voice = voiceHub,
                fileMenu = { file ->
                    // Идёт выбор — нажатие отмечает сообщение с файлом, как у фото.
                    val owner = state.lines.firstOrNull { l -> l.rich?.media?.any { it.mediaId == file.mediaId } == true }
                    if (chatPicked.chosenLines.isNotEmpty() && owner != null) chatPicked.chooseToggle(owner) else chatSheets.fileFor = file
                },
            ),
            onMenu = { line -> chatSheets.menuFor = line },
            onSelect = { line -> chatSheets.selectFor = line },
            // Показ доступности — только в группе: в личной переписке круга нет.
            onCircles = if (group) store::circlesShown else null,
            // Ветка — только в группе: в личной переписке отвечать некому, кроме одного
            // собеседника, и разговор о реплике совпадает с самой перепиской.
            onThread = if (group) store::threadOpened else null,
            onFailed = { line -> chatSheets.failed = line },
            // Временная группа звонка: «удалится через N ч» под названием (решение 11).
            caption = ttlUntilMs?.let { Tima.words.groupCall.ttl(((it - msNow()) / 3_600_000L).toInt().coerceAtLeast(0)) } ?: peerLine,
            // Полоса «Идёт звонок · Присоединиться» над лентой группы (решение 3а). В личной
            // переписке прежней личности во время перерегистрации — предупреждение (Р54).
            banner = if (reregWarn && !group) {
                { io.tima.feature.chat.GroupCallBanner(text = Tima.words.auth.reregSenderWarn, joinLabel = null, onJoin = {}) }
            } else groupCall?.takeIf { group }?.let { live ->
                {
                    val inRoom = live.members.count { it.inRoom }
                    val minutes = ((msNow() - live.startedAtMs) / 60_000L).toInt().coerceAtLeast(0)
                    io.tima.feature.chat.GroupCallBanner(
                        text = if (live.paused) Tima.words.groupCall.livePaused else Tima.words.groupCall.live(inRoom, minutes),
                        joinLabel = if (inCallHere) null else Tima.words.groupCall.join,
                        onJoin = { onJoinGroupCall(live.callId) },
                    )
                }
            } ?: onRepeatGroupCall?.takeIf { group && !inCallHere }?.let { repeat ->
                {
                    io.tima.feature.chat.GroupCallBanner(
                        text = Tima.words.groupCall.inviteEnded,
                        joinLabel = Tima.words.groupCall.repeat,
                        onJoin = repeat,
                    )
                }
            },
            invite = inviteOf,
            onInvite = onInvite,
        )
    }
    chatPicked.SelectionOverlays(chatSheets, store, chatFiles, fullText, scope, wallSave, forwardTargets, onForward)

    chatSheets.FailedOverlay(store, onReportFailed)
    chatSheets.SendDraftOverlay(store, photoMeasurer)
    chatSheets.PhotoOverlays(
        state,
        store,
        chatFiles,
        environment,
        network,
        postman,
        chatId,
        name,
        scope,
        myUserId,
        myName,
        forwardTargets,
        onForward,
        group,
        peerUser,
        goneFiles,
        wifiFiles,
        shareImage,
        saver,
    )
    chatSheets.FileOverlays(state, store, chatFiles, scope, forwardTargets, onForward, shareFile, openFile)
    chatSheets.SelectOverlay(store, fullText)
    ChatEditorOverlay(
        state,
        store,
        environment,
        network,
        desktop,
        chatId,
        name,
        scope,
        authorLook,
        kind,
        community,
        setSuper,
        group,
        peerUser,
    )
    PanelAttachDialogs(panelAttach, store, environment, remember { SealedUploads({ network.media }) }, scope)
    ChatPeekOverlay(state, store, chatId, authorLook, onOpenChat)
    chatSheets.MessageMenuOverlay(
        state,
        store,
        chatFiles,
        chatId,
        scope,
        community,
        wallSave,
        pins,
        group,
        shareOut,
    )
    chatSheets.PinOverlays(state, store)
    chatSheets.ChatMenuOverlays(
        state,
        liveStates,
        chatId,
        shelves,
        onMoveToShelf,
        currentShelf,
        hues,
        myUserId,
        myName,
        onMyColor,
        onVideoCall,
        bookSections,
        currentBookSection,
        onMoveToBookSection,
        onGroupCall,
        group,
        mutedNow,
    )
}

/**
 * Реплика переписки глазами подокна разговора.
 *
 * Ветка в группе и комментарии канала показываются одним подокном (ADR-0024): механизм
 * один, а слова на экране разные. Отсюда и перевод — не потому, что типы «похожи», а
 * потому что это одно и то же: сообщение, у которого назван корень.
 *
 * Текста нет — значит не расшифровалось. Строка всё равно остаётся: человек должен видеть,
 * что ответ был, иначе он ждёт продолжения разговора, которого, по его сведениям, нет.
 */
internal fun ChatLine.asComment(root: Long, thread: Long = 0, replyTo: Long = 0) = CommentEntry(
    // Ещё не дошедший до сервера — местным номером со знаком минус: ключ пузыря не должен совпасть с серверным.
    postId = if (serverId != 0L) serverId else -localId,
    authorId = senderId.orEmpty(),
    text = text ?: "Сообщение не читается",
    atMs = atMs,
    parentPostId = root,
    threadCommentId = thread,
    replyTo = replyTo,
)

/** Ветка группы, разложенная по вложениям: верхний уровень, ответы под ним, все — по номеру. */
internal class ThreadNesting(
    val top: List<CommentEntry>,
    val replies: Map<Long, List<CommentEntry>>,
    val byId: Map<Long, CommentEntry>,
)

/**
 * Вложение одно (ПЛАН-(КВ), решение 5): ответ на сообщение ветки — по блоку ответа в теле — ложится под комментарий
 * верхнего уровня, ответ на ответ — туда же; ответ на сам корень, на чужое или на неизвестное — верхний уровень.
 */
internal fun threadNesting(lines: List<ChatLine>, root: Long): ThreadNesting {
    val topOf = HashMap<Long, Long>()
    val top = ArrayList<CommentEntry>()
    val replies = LinkedHashMap<Long, MutableList<CommentEntry>>()
    val byId = HashMap<Long, CommentEntry>()
    for (line in lines.sortedBy { it.atMs }) {
        val target = line.rich?.blocks?.filterIsInstance<io.tima.domain.chat.RichBlock.Reply>()?.firstOrNull()?.messageId ?: 0L
        val thread = topOf[target]
        val entry = if (thread != null && target != root && target != 0L) {
            line.asComment(root, thread = thread, replyTo = target)
        } else {
            line.asComment(root)
        }
        topOf[entry.postId] = if (entry.threadCommentId != 0L) entry.threadCommentId else entry.postId
        byId[entry.postId] = entry
        if (entry.threadCommentId == 0L) top += entry.copy(replies = 0)
        else replies.getOrPut(entry.threadCommentId) { ArrayList() } += entry
    }
    val counted = top.map { it.copy(replies = replies[it.postId]?.size ?: 0) }
    return ThreadNesting(counted, replies, byId)
}

/**
 * Новая группа: подокно создания.
 *
 * Собирается здесь, потому что случай использования требует троих сразу — групп на
 * сервере, справочника и книги переписок. Домен их объявляет, а сводит приложение.
 */
@Composable
internal fun NewGroup(
    environment: Environment,
    network: GroupPorts,
    /**
     * Каналы и сообщества мастера. Отдельным параметром, а не через [network]: тот про
     * группы, а мастер создаёт три разные вещи, и складывать всё в один порт значило бы
     * связать группы с сообществами без нужды.
     */
    social: ChatPorts,
    scope: kotlinx.coroutines.CoroutineScope,
    onBack: () -> Unit,
    onCreated: (String, String) -> Unit,
    /** Выпуск первого ключа при рождении группы. */
    rotator: GroupKeyRotator? = null,
) {
    val store = remember {
        NewGroupStore(
            creation = CreateGroupChat(
                groups = GroupsOverHttp(network.groups),
                directory = network.directory,
                chats = SqlChatBook(environment.db, environment.cipher),
                // Первый ключ — при рождении группы, как в v1. Без этого группа немая:
                // отправка отвечает NoKey, а просить ключ не у кого (2026-09-16…18).
                rotator = rotator,
            ),
            scope = scope,
            // Раздел при создании (Р5): набор сообществ и куда положить созданное.
            shelves = environment.communitySections,
            chatSections = environment.communitySections,
            // Канал и сообщество перестали быть серыми: у мастера есть чем их выполнить.
            // Звуковой чат остаётся серым — он ждёт реализации (решение заказчика
            // 2026-09-08), и признак «готов» считается по наличию случая, а не по флагу.
            channels = CreateChannel(social.channels),
            communities = CreateCommunity(social.communities),
            linkable = { social.communities.linkable() },
            // «Секретная» — сразу после рождения (ПЛАН-(СЦ) СЦ2).
            secrecy = social.invites,
            // Имя для ссылки — проверяется до, занимается сразу после рождения (ПЛАН-(СЦ) §1.21).
            names = social.invites,
        )
    }
    val state by store.state.collectAsState()
    // «Рассказать на Стене» (ПЛАН-(ОЛ) ОЛ15): включён по умолчанию; у секретной группы события нет.
    var tellOnWall by remember { mutableStateOf(true) }
    LaunchedEffect(state.created) {
        val gid = state.created ?: return@LaunchedEffect
        if (tellOnWall && !state.secret && state.section == io.tima.feature.group.Section.Group) {
            val ok = social.walls?.announce(gid, "created") == true
            Journal.note(LogCode.NAV, "рассказать на Стене", "о чём" to "создал", "итог" to ok.toString())
        }
    }

    // Группа создана — открываем её. Оставаться на экране создания нечем: он своё сделал,
    // а человек ждёт переписку, а не подтверждение.
    LaunchedEffect(state.created) {
        state.created?.let { groupId ->
            // Непозванные показываются на самом экране; если они есть, переход не спешим
            // делать — иначе список номеров мелькнёт и исчезнет.
            if (state.notInvited.isEmpty()) {
                onCreated(groupId, state.title)
                store.reset()
            }
        }
    }

    NewGroupScreen(
        state = state,
        onSection = store::choseSection,
        onKind = store::choseKind,
        onJoining = store::choseJoining,
        onForward = store::forward,
        onExplain = store::explain,
        onTitle = store::changedTitle,
        onDescription = store::changedDescription,
        onNumber = store::changedNumber,
        onCountryCode = store::changedCountryCode,
        onAddNumber = store::addNumber,
        onRemoveNumber = store::removeNumber,
        onCreate = store::create,
        onShelf = store::choseShelf,
        onNewShelf = store::changedNewShelf,
        onCreateShelf = store::createShelf,
        // Уйти с экрана, когда он задержался ради непозванных: без этой кнопки уйти было
        // нечем, а прежняя «Создать» заводила ещё одну группу.
        onOpenCreated = {
            state.created?.let { groupId ->
                onCreated(groupId, state.title)
                store.reset()
            }
        },
        ready = store::ready,
        onCatalogue = store::choseCatalogue,
        onComments = store::choseComments,
        onSecret = store::choseSecret,
        tellOnWall = tellOnWall,
        onTell = { tellOnWall = it },
        onLinkName = if (store.namesAllowed) store::changedLinkName else null,
        onItem = store::choseItem,
        // «Назад» с первого шага закрывает мастер, с остальных — шаг назад: человек,
        // ошибшийся на третьем шаге, не должен начинать заново.
        onBack = {
            if (state.step == Step.Section) {
                onBack()
                store.reset()
            } else {
                store.back()
            }
        },
    )
}

/**
 * Состав группы: подокно участников.
 *
 * Ротация ключа при смене состава собирается здесь же — ей нужны escrow, крипта, сеть и
 * хранилище разом, то есть ровно то, чего домен не видит.
 */
@Composable
internal fun Members(
    environment: Environment,
    network: GroupPorts,
    session: Session,
    groupId: String,
    scope: kotlinx.coroutines.CoroutineScope,
    onBack: () -> Unit,
    /** Открыть подокно «Доступ»: просьбы и выдача третьего круга. */
    onAccess: () -> Unit = {},
    /** Вид группы из базы устройства: открытой смена состава ключа не трогает. */
    groupKind: GroupKind? = null,
    people: ChatPeople? = null,
    look: PersonLook = PersonLook.DEFAULT,
    contacts: List<InviteCandidate>? = null,
    /** Полоса вкладок страницы сущности (ПЛАН-(СЦ) СЦ6). */
    tabs: (@Composable () -> Unit)? = null,
    /**
     * Секретная группа (ПЛАН-(СЦ) СЦ2): «добавить из книги» — послать приглашение; `null` — добавлять, как раньше.
     */
    onInviteCard: ((String) -> Unit)? = null,
    /** Участник без роли (СЦ19): только список имён. */
    namesOnly: Boolean = false,
    /** Нажатие на участника — его страница (2026-11-23). */
    onPerson: ((String) -> Unit)? = null,
) {
    val kindNow by rememberUpdatedState(groupKind)
    val lookNow by rememberUpdatedState(look)
    val store = remember(groupId) {
        MembersStore(
            members = ManageGroupMembers(
                groups = GroupsOverHttp(network.groups),
                directory = network.directory,
                nicknames = network.directory,
                rotator = GroupKeyRotation(
                    groups = network.groups,
                    deviceKeys = network.keys,
                    escrow = network.escrow,
                    groupKeys = network.groupKeys,
                    book = SqlGroupKeys(environment.db, environment.cipher, onPut = { g, v, k -> environment.onGroupKeyStored?.invoke(g, v, k) }),
                    msNow = ::msNow,
                    // Ключ группы — только доверенным устройствам (ДУ3): без этого смена
                    // состава из «Участников» обходила проверку.
                    trust = environment.trustGate,
                ),
                kind = { kindNow },
            ),
            groupId = groupId,
            myUserId = session.userId,
            scope = scope,
            people = people,
        )
    }
    val state by store.state.collectAsState()

    // Состав спрашивается при открытии: он меняется чужими руками, и показывать
    // вчерашний список значит показывать неправду.
    LaunchedEffect(groupId) { store.refresh() }

    // Просьбы вступить (СЦ5): очередь сервер отдаёт владельцу и админу; остальным блока нет.
    val asks = remember(groupId) {
        JoinAsks(
            list = { network.groups.joinRequests(groupId) },
            answer = { uid, accept -> network.groups.answerJoinRequest(groupId, uid, accept) },
            nameOf = { uid -> people?.person(uid)?.line(lookNow) ?: ("…" + uid.takeLast(6)) },
        )
    }
    LaunchedEffect(groupId) { asks.refresh() }

    // Заявки новых личностей (ДУ6, Р9): видят и решают владелец и модераторы; остальным
    // сервер их не отдаёт, и блока нет.
    var claims by remember(groupId) { mutableStateOf<List<io.tima.feature.group.IdentityClaimLine>>(emptyList()) }
    var claimsRev by remember(groupId) { mutableStateOf(0) }
    LaunchedEffect(groupId, claimsRev) {
        val raw = network.groups.identityClaims(groupId).orEmpty()
        suspend fun name(id: String): String =
            people?.person(id)?.let { io.tima.domain.chat.selfName(it.userName) ?: it.name ?: it.nick?.let { n -> "@$n" } } ?: ("…" + id.takeLast(6))
        claims = raw.map { c -> io.tima.feature.group.IdentityClaimLine(c.userId, name(c.userId), name(c.fromUserId)) }
    }

    MemberScreen(
        tabs = tabs,
        namesOnly = namesOnly,
        onPerson = onPerson,
        me = session.userId,
        // Роли и бан (ПЛАН-(СЦ) СЦ6) — ручками сервера; после — состав заново.
        onRole = { uid, role ->
            scope.launch {
                val ok = (network as? ChatPorts)?.invites?.setRole(groupId, uid, role) ?: false
                Journal.note(LogCode.NAV, "роль участника", "роль" to role, "вышло" to ok)
                store.refresh()
            }
        },
        onBan = { uid ->
            scope.launch {
                val ok = (network as? ChatPorts)?.invites?.ban(groupId, uid, 24 * 3600L) ?: false
                Journal.note(LogCode.NAV, "бан участника", "вышло" to ok)
                store.refresh()
            }
        },
        state = asks.refusal?.let { code ->
            state.copy(trouble = Tima.words.trouble.run { if (code == "no_connection") noConnection else reason(code) })
        } ?: state,
        onNumber = store::changedNumber,
        onCountryCode = store::changedCountryCode,
        onInvite = store::invite,
        onRemove = store::remove,
        onBack = onBack,
        onAccess = onAccess,
        look = look,
        onNick = store::changedNick,
        onInviteNick = store::inviteByNick,
        contacts = contacts,
        onContacts = store::contactsSheet,
        onInviteUser = onInviteCard ?: store::inviteUser,
        asks = asks.lines,
        onAnswerAsk = { uid, accept -> scope.launch { if (asks.answerTo(uid, accept)) store.refresh() } },
        claims = claims,
        onConfirmClaim = { userId ->
            scope.launch {
                if (network.groups.confirmIdentityClaim(groupId, userId)) {
                    claimsRev++
                    store.refresh()
                }
            }
        },
    )
}

/**
 * Сводные счётчики непрочитанного по окнам.
 *
 * Число сегодня одно и настоящее — непрочитанные сообщения окна 1. У остальных окон
 * его нет, и подставлять туда ноль было бы не честнее: ноль означает «прочитано всё»,
 * а правда в том, что считать нечего — социального слоя на сервере нет.
 */
/**
 * Отметка «просмотрено до» — время последнего входящего в открытой переписке (ЖУ9). Только
 * в базу устройства: в копию аккаунта она уйдёт одной отправкой в конце сессии.
 */
internal fun seenUpTo(environment: Environment, chatId: String) {
    kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Default).launch {
        runCatching {
            val upto = environment.readState.lastIncomingTs(chatId)
            if (upto > 0) environment.readState.markLocal(chatId, upto)
        }
    }
}

/**
 * Повтор и удаление отказанного — поверх очереди. Журнал получает пару к `QUEUE-REFUSED`:
 * что сделал человек, с какой прежней причиной и каким новым кругом.
 */
internal fun deadMessages(environment: Environment): DeadMessages = object : DeadMessages {
    override suspend fun retry(dedupKey: String, level: Int): Boolean {
        val before = environment.queue.entry(dedupKey)
        val done = environment.queue.retryDead(dedupKey, level)
        Journal.note(
            LogCode.QUEUE_RETRY, "человек повторил отказанное",
            "действие" to "повтор", "причина" to (before?.failReason ?: "не сохранена"),
            "круг" to level, "переписка" to (before?.chatId ?: "?"), "вышло" to done,
        )
        return done
    }

    override suspend fun delete(dedupKey: String): Boolean {
        val before = environment.queue.entry(dedupKey)
        val done = environment.queue.deleteUnsent(dedupKey)
        Journal.note(
            LogCode.QUEUE_RETRY, "человек убрал неотправленное",
            "действие" to "удалить", "состояние" to (before?.state?.name ?: "?"),
            "причина" to (before?.failReason ?: "не сохранена"),
            "переписка" to (before?.chatId ?: "?"), "вышло" to done,
        )
        return done
    }
}

/** Что спросить у человека, прежде чем отправить вложение (ВЫБОР-РЕАЛИЗАЦИИ §11.2а). */
internal sealed interface AttachAsk {
    /** Файл в группе — ссылкой на облако; [kind]: `file`, `document`, `audio`, `video`. */
    data class Cloud(val kind: String) : AttachAsk

    /** Раздел скрепки «Из облака» (заказчик 2026-10-24): ссылка и название; [kind] — `file`, `video`, `audio`. */
    data class FromCloud(val kind: String) : AttachAsk
    data object Place : AttachAsk
    data object Contact : AttachAsk
}

/** Что собрано в редакторе — числами, без текста (ПЛАН-(ЖС) §4): рядов, ячеек, виджетов по видам. */
internal fun composedFacts(doc: io.tima.domain.chat.ComposedDoc): Array<Pair<String, Any?>> {
    val rows = doc.items.filterIsInstance<io.tima.domain.chat.ComposedItem.Row>()
    val widgets = doc.items.filterIsInstance<io.tima.domain.chat.ComposedItem.Widget>().map { it.widget } + rows.flatMap { r -> r.cells.flatMap { it.widgets } }
    val kinds = widgets.groupingBy { it::class.simpleName.orEmpty().lowercase() }.eachCount().entries.joinToString(",") { "${it.key}:${it.value}" }
    return arrayOf("рядов" to doc.rows, "ячеек" to rows.sumOf { it.cells.size }, "виджеты" to kinds.ifEmpty { "нет" })
}

/** Изменённое в просмотре фото — JPEG для «Сохранить как», «Переслать», «Поделиться». */
internal fun jpegOf(image: androidx.compose.ui.graphics.ImageBitmap): ByteArray = io.tima.core.media.PhotoPrep.fit(image).full

/** Почему правку фото уже не отправить (заказчик 2026-10-22: «нажали — сообщение почему»). */
internal enum class PhotoRefusal { Group, NotMine, NotSent, Limit, KeyChanged }

/**
 * Можно ли досылать правку фото (ADR-0045 §5, ADR-0052): своё, отправлено, правок меньше трёх и тот же
 * месяц UTC, что у исходного, — в личной переписке ключ меняется с месяцем, и правку после смены
 * сервер не примет. Проверка здесь, а не только у сервера: после отказа прежний файл уже убран бы.
 * `null` — можно.
 */
internal fun photoRefusal(line: ChatLine, edit: io.tima.domain.chat.EditMessage, chatId: String, now: Long = msNow()): PhotoRefusal? {
    if (!line.outgoing) return PhotoRefusal.NotMine
    if (line.serverId <= 0 || line.atMs <= 0) return PhotoRefusal.NotSent
    fun month(ms: Long) = kotlinx.datetime.Instant.fromEpochMilliseconds(ms).toLocalDateTime(kotlinx.datetime.TimeZone.UTC).let { it.year * 12 + it.monthNumber }
    if (month(line.atMs) != month(now)) return PhotoRefusal.KeyChanged
    return when (edit.refusal(chatId, line.serverId)) {
        null -> null
        io.tima.domain.chat.EditResult.Limit -> PhotoRefusal.Limit
        io.tima.domain.chat.EditResult.NotMine -> PhotoRefusal.NotMine
        else -> PhotoRefusal.NotSent
    }
}

/** Одно фото перед отправкой: исходные байты и уменьшенная копия для редактора. */
internal class SendDraft(val bytes: ByteArray, val mime: String, val preview: androidx.compose.ui.graphics.ImageBitmap)

/**
 * Свести правку одного фото на исходнике (ADR-0052, заказчик 2026-10-22: «делаем обработку в редакторе…
 * а потом при нажатии кнопки масштабируем до 1280»). Исходник читается заново таким, чтобы видимое после
 * рамки было не меньше [side], но не больше 4096 по стороне — потолок памяти; не прочиталось или не
 * хватило памяти — сводится на копии редактора.
 */
internal fun madePhoto(
    draft: SendDraft,
    marks: io.tima.core.media.PhotoMarks,
    side: Int,
    measurer: androidx.compose.ui.text.TextMeasurer? = null,
): io.tima.core.media.PhotoPrep.Prepared? {
    val preview = draft.preview
    val visible = io.tima.core.media.PhotoLayers.outSize(preview.width, preview.height, marks)
    val need = side.toFloat() / maxOf(visible.width, visible.height)
    val source = if (need <= 1f) {
        preview
    } else {
        val atLeast = kotlin.math.ceil(minOf(preview.width, preview.height) * need).toInt()
        runCatching { io.tima.core.media.decodeImage(draft.bytes, atLeast = atLeast, maxSide = MADE_MAX_SIDE) }.getOrNull() ?: preview
    }
    val made = runCatching { io.tima.core.media.PhotoLayers.render(source, marks, measurer) }.getOrNull()
        ?: runCatching { io.tima.core.media.PhotoLayers.render(preview, marks, measurer) }.getOrNull()
        ?: return null
    Journal.note(
        LogCode.FILE_SEND, "одно фото через редактор — сведено",
        "исходник" to "${source.width}x${source.height}", "итог" to "${made.width}x${made.height}",
    )
    return io.tima.core.media.PhotoPrep.fit(made, side)
}

/** Файлы и фото сообщения вне пузыря — то, что сохраняется «Сохранить как». */
internal fun filesOf(line: ChatLine): List<io.tima.domain.chat.RichMedia> =
    line.rich?.takeIf { !line.deleted }?.let { PostmanFiles.outsideOf(it) }.orEmpty()

/** Имя сохраняемого: своё, у фото — «photo.jpg», в группе — с номером. */
internal fun savedName(m: io.tima.domain.chat.RichMedia, n: Int): String = m.name.ifBlank {
    val ext = if (m.mime.startsWith("image/")) "jpg" else "bin"
    if (n > 0) "photo-$n.$ext" else "photo.$ext"
}


/**
 * Сборка store переписки со всеми его портами (ПЛАН-(РФ) РФ3): что откуда берётся — в одном месте, а не посреди
 * экрана. Значения приходят параметрами — те же, что `Chat()` получает сама; поведение прежнее.
 */
internal object ChatAssembly {
    fun store(
        chatId: String,
        group: Boolean,
        environment: Environment,
        network: ChatPorts,
        scope: kotlinx.coroutines.CoroutineScope,
        myDeviceId: String,
        myUserId: String,
        peerUser: String?,
        community: String?,
        reopenUnreadable: (suspend () -> Int)?,
        heal: HealGroupKey?,
        people: People?,
        postman: PostmanFiles?,
        openByPhrase: (suspend (String, List<String>, Boolean) -> io.tima.domain.chat.PhraseOpen)?,
        fromPhoneMay: Boolean,
        pins: io.tima.domain.chat.ChatPins?,
        pinMay: Boolean,
        setSuper: (suspend (Long) -> Boolean)?,
        finder: io.tima.domain.chat.MessageFinder?,
        readEffects: io.tima.domain.chat.ReadEffects? = null,
        dropShowcase: (suspend (Long) -> Boolean)? = null,
    ): ChatStore =
        ChatStore(
            chatId = chatId,
            me = myUserId,
            observe = environment.chat,
            send = environment.send,
            scope = scope,
            // Где остановились — у каждой переписки своё (ПЛАН-(МП) М2).
            places = ChatPlacesInSettings(environment.settings),
            markRead = readEffects?.let { environment.reading.with(it) } ?: environment.reading,
            seenAtStart = false,
            // Запрос недостающего ключа и имена авторов — только у группы: у личной
            // переписки просить не у кого, а собеседник назван в шапке.
            requestKeys = if (group) {
                // Просьба подписывается фразой (Р42): без подписывающего она уходила неподписанной и
                // получала 403 даже с введённой фразой (живая проверка 2026-10-06, п. 1.7).
                RequestGroupKeys(
                    // «Недостающих нет» — дело в ключе подписи автора: повтор сходит за ним (КК2).
                    reopen = { reopenUnreadable?.invoke() },
                    recovery = GroupKeyRecoveryOverHttp(network.keyRecovery) { gid, words ->
                        io.tima.core.encryption.RecoverySignature.sign(words, gid, myDeviceId)
                    },
                )
            } else {
                null
            },
            // Лечение группы без ключа при открытии: обёртки, а если ключа не было ни у
            // кого — первый выпуск. Стенд 2026-09-16…18: группы рождались без ключа.
            heal = if (group) heal else null,
            names = if (group) people else null,
            // Аватар автора: медиа из справочника, байты из медиа-хранилища. Только в
            // группе — в личной переписке подписи у реплик нет вовсе.
            faces = if (group) people else null,
            // Повтор и удаление отказанного — поверх очереди, с журналом «отказ → повтор».
            dead = deadMessages(environment),
            // Сужение — только в группе: у личного сообщения круга нет, оно зашифровано и
            // адресовано одному человеку.
            narrow = if (group) NarrowMessageLevel(network.messageLevels) else null,
            // Ключей нет вовсе — значит группа молчит целиком, и сказать об этом надо
            // прямо. Спрашивается у книги ключей, а не у сети: ответ нужен и офлайн.
            anyKey = if (group) {
                { environment.groupKeyBook.latestVersion(chatId) != null }
            } else {
                null
            },
            // Личная переписка: недоступное сообщение — просьба ключей у своих устройств и
            // собеседника (заказчик 2026-10-06). Ответ приходит событием `recovery.msg_ready`,
            // и история догоняется сама. Незаверенное устройство подписывает просьбу фразой.
            askChatKeys = if (!group) {
                { words, named ->
                    val signature = words?.let { io.tima.core.encryption.RecoverySignature.sign(it, chatId, myDeviceId) }
                    when (val r = network.history.recover(chatId, signature, named)) {
                        is io.tima.core.network.HistoryApi.Recover.Asked -> {
                            Journal.note(
                                LogCode.DEVICE_TRUST, "ключи переписки запрошены", "переписка" to chatId.take(8),
                                "названо" to named.size, "вернут" to r.missing, "уже есть" to r.ready,
                                "потеряно" to r.lost.size, "помощников" to r.helpers, "по фразе" to (signature != null),
                            )
                            // Потерянное запоминается: ключа к нему нет ни у кого, и просить его
                            // снова — будить чужие устройства зря.
                            if (r.lost.isNotEmpty()) {
                                val key = CHAT_KEYS_LOST + chatId
                                runCatching {
                                    val before = environment.settings.all().first()[key].orEmpty()
                                        .split(',').mapNotNull { it.toLongOrNull() }.toSet()
                                    environment.settings.put(key, (before + r.lost).sortedDescending().joinToString(","))
                                }
                            }
                            // Ключ сообщения у устройства уже есть — дело не в нём: разобрать заново,
                            // подтянув ключи подписи отправителей.
                            if (r.ready > 0) runCatching { reopenUnreadable?.invoke() }
                            when {
                                r.missing > 0 && r.helpers > 0 -> io.tima.domain.chat.RequestKeysStep.Asked(r.helpers)
                                r.missing > 0 -> io.tima.domain.chat.RequestKeysStep.NoHelpers
                                r.lost.isNotEmpty() && r.ready == 0 -> io.tima.domain.chat.RequestKeysStep.Lost(r.lost.size)
                                else -> io.tima.domain.chat.RequestKeysStep.NothingMissing
                            }
                        }
                        // Устройство не заверено — просьбу подписывает фраза; опечатка в фразе
                        // приходит тем же отказом.
                        is io.tima.core.network.HistoryApi.Recover.Refused ->
                            if (r.code == "bad_identity_sig" || r.code == "phrase_required") {
                                Journal.note(LogCode.DEVICE_TRUST, "ключи переписки — нужна фраза", "переписка" to chatId.take(8), "с фразой" to (words != null))
                                io.tima.domain.chat.RequestKeysStep.NeedsSecretPhrase
                            } else {
                                Journal.trouble(LogCode.DEVICE_TRUST, "просьба о ключах переписки отклонена", "код" to r.code)
                                io.tima.domain.chat.RequestKeysStep.Refused(r.code)
                            }
                        io.tima.core.network.HistoryApi.Recover.Offline -> io.tima.domain.chat.RequestKeysStep.Offline(0)
                    }
                }
            } else {
                null
            },
            lostKeys = if (!group) {
                {
                    runCatching { environment.settings.all().first()[CHAT_KEYS_LOST + chatId] }.getOrNull().orEmpty()
                        .split(',').mapNotNull { it.toLongOrNull() }.toSet()
                }
            } else {
                null
            },
            openByPhrase = openByPhrase?.let { open -> { words -> open(chatId, words, group) } },
            fromPhoneMay = fromPhoneMay,
            // Сами — один раз на переписку в сутки, в личной и в группе: каждое открытие с
            // недоступным сообщением будило бы чужие устройства заново.
            autoAskAllowed = {
                val key = CHAT_KEYS_ASKED + chatId
                val last = runCatching { environment.settings.all().first()[key]?.toLongOrNull() }.getOrNull() ?: 0L
                val now = msNow()
                (now - last >= CHAT_KEYS_AGAIN_MS).also { if (it) runCatching { environment.settings.put(key, now.toString()) } }
            },
            // Меню сообщения (Решения §11.1): правка, удаление у себя и у всех, подборка.
            edit = environment.edit,
            deleter = io.tima.domain.chat.DeleteMessage(environment.removal, network.removal),
            picks = environment.picks,
            pickLevel = io.tima.domain.chat.MessagePicks.levelOf(chatId, group, community),
            drafts = LoggedDrafts(environment.drafts),
            // Вложения (Решения §2, §3, §6): файл закрыт своим ключом до выхода с устройства.
            attach = io.tima.domain.chat.SendAttachments(
                queue = environment.queue,
                uploads = SealedUploads({ network.media }) { id, sealed, mime ->
                    postman?.keepSent(id, sealed, photo = mime.startsWith("image/"), voice = mime == io.tima.domain.chat.SendAttachments.VOICE_MIME)
                },
                bodies = io.tima.core.encryption.AttachmentBodiesOverKodium,
                keys = io.tima.core.outbox.UuidDedupKeys,
                // Правила приёма — от сервера, не чаще раза в сутки (ПЛАН-(ИФ) ИФ2).
                source = io.tima.domain.chat.CachedMediaRules(environment.settings, { network.media.rules() }, ::msNow),
            ),
            peerId = if (group) null else (peerUser ?: myUserId.takeIf { it.isNotEmpty() }),
            selfChat = !group && (peerUser == null || peerUser == myUserId),
            // Редактор (Решения §10): документ собирается тем же конвейером, что и набранное.
            composer = io.tima.domain.chat.SendComposed(
                queue = environment.queue,
                bodies = io.tima.core.encryption.ComposedBodiesOverKodium,
                keys = io.tima.core.outbox.UuidDedupKeys,
                // Продолжение своего уровня — в группе: в личной один уровень (Решения §11.3).
                continuations = if (group) environment.continuations else null,
            ),
            pins = pins,
            pinMay = pinMay,
            setSuper = setSuper,
            finder = finder,
            dropShowcase = dropShowcase,
        ).also { s ->
            // Недоступное по ссылке (ПЛАН-(ЖС)): причина и уровень, без номеров чужих переписок.
            s.attachLog = { reason -> Journal.note(LogCode.FILE_SEND, "отказ", "причина" to reason) }
            s.refLog = { kind, number, reason, level ->
                Journal.note(
                    LogCode.REF_UNAVAILABLE, "недоступно по ссылке", "вид" to kind, "номер" to number,
                    "причина" to reason, "уровень" to (level ?: -1),
                )
            }
            s.pinLog = { on, step ->
                val outcome = when (step) {
                    io.tima.domain.chat.PinStep.Done -> "сделано"
                    is io.tima.domain.chat.PinStep.Refused -> step.code
                    io.tima.domain.chat.PinStep.Offline -> "нет сети"
                }
                if (step == io.tima.domain.chat.PinStep.Done) {
                    Journal.note(LogCode.PIN_MSG, if (on) "закреплено" else "снято", "группа" to group)
                } else {
                    Journal.trouble(LogCode.PIN_MSG, if (on) "не закреплено" else "не снято", "группа" to group, "итог" to outcome)
                }
            }
        }
}

/**
 * «Сохранить на Стену» в этой переписке (ПЛАН-(ОЛ) §4): что можно, какой строкой подписать пункт и как сохранить.
 *
 * Публичная группа — ссылкой на источник; личная группа и своё личное — **копией**, своей записью без ссылки
 * (они зашифрованы, а Стена — открытый канал): пункт подписан красным — сообщение увидят другие. Секретное — нельзя
 * вовсе: правила нет.
 */
class WallSave(
    /** Можно ли это сообщение: отправленное, с текстом; в личной — только своё. */
    val allowed: (io.tima.domain.chat.ChatLine) -> Boolean,
    /** Копией (своя запись) или ссылкой. */
    val copy: Boolean,
    /** Строка под пунктом меню. */
    val note: String,
    /** Сохранить; ответ — строка для плашки («Сохранено на Стену», «Уже на Стене», беда). */
    val save: suspend (List<io.tima.domain.chat.ChatLine>) -> String?,
)
