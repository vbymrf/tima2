package io.tima.feature.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import io.tima.domain.chat.MediaLinks
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.tima.core.ui.Caption
import io.tima.core.ui.IconButton
import io.tima.core.ui.ListLine
import io.tima.core.ui.Name
import io.tima.core.ui.TimaZones
import io.tima.core.ui.Tertiary
import io.tima.core.ui.Tima
import io.tima.core.ui.TimaSpacing
import io.tima.core.ui.TimaType
import io.tima.core.ui.LocalTextScale
import io.tima.core.ui.ProvidePlace
import io.tima.core.ui.TextPlace
import io.tima.core.ui.words
import kotlinx.coroutines.launch

/** Метки ссылок (СЦЕНАРИИ-ПО-ОКНАМ, «Переписка»). */
object LinkTags {
    /** «Перейти» под абзацем. */
    const val GO = "msg:link.go"
    const val ASK = "msg:link.ask"
    const val ASK_OPEN = "msg:link.ask.open"
    /** «Посмотреть» или «Прослушать» — в окне TIMA (2026-10-24). */
    const val ASK_PLAY = "msg:link.ask.play"
    const val ASK_CANCEL = "msg:link.ask.cancel"
    const val ASK_COPY = "msg:link.ask.copy"
    /** Рамка с адресом — длинный прокручивается внутри. */
    const val ASK_URL = "msg:link.ask.url"
}

/**
 * Что спрашивает окно перехода (заказчик 2026-10-20: «все кликабельные — через окно перехода… если
 * окно откроется в редакторе, переход заблокирован»): ссылка или сообщение. [blocked] — окно то же,
 * «Перейти» недоступно.
 */
sealed interface GateAsk {
    val blocked: Boolean

    data class Link(val url: String, override val blocked: Boolean = false) : GateAsk

    /** Переход к сообщению: кто и что в нём; [go] — сам переход. */
    data class Message(val name: String?, val preview: String?, val go: () -> Unit, override val blocked: Boolean = false) : GateAsk

    /** Файл по ссылке «Облака» (заказчик 2026-10-24): что за файл, опасен ли, открыть, сохранить. */
    data class CloudFile(val url: String, val title: String, override val blocked: Boolean = false) : GateAsk
}

/** До скольких МБ «Сохранить как» качает сама TIMA в выбранное место; больше — «Загрузчик» в «Загрузки». */
const val CLOUD_TIMA_MB = 50

/**
 * Что окну файла по ссылке нужно снаружи: начало файла (вид, размер, первые байты) и загрузка файла
 * кусками для «Сохранить как» — тем же безопасным загрузчиком, что карточки ссылок. `null` — сети нет
 * (снимки).
 */
class CloudPorts(
    val peek: (suspend (url: String) -> io.tima.domain.chat.CloudPeek?)? = null,
    /** Скачать кусками в `sink`, ход — в `progress`; вышло — сколько байт, нет — `null`. */
    val download: (suspend (url: String, sink: suspend (ByteArray, Int) -> Unit, progress: (Long) -> Unit) -> Long?)? = null,
)

/** Как открыть файл по ссылке «Облака» здесь: окном файла, а нет окна — как ссылку. */
@Composable
internal fun rememberCloudOpen(): (url: String, title: String) -> Unit {
    val gate = LocalGate.current
    val blocked = LocalGateBlocked.current
    val link = rememberLinkOpen()
    return { url, title -> if (gate != null) gate(GateAsk.CloudFile(url, title, blocked)) else link(url) }
}

/**
 * Открыть видео или звук в окне проигрывания (ПЛАН-(ВМ) §3.1) — ставит [LinkGate]: файлы и потоки —
 * в окне TIMA, сайты — пока браузером (ВМ6–ВМ8). `null` — окна нет (снимки, проверки).
 */
val LocalPlay = staticCompositionLocalOf<((PlayRequest) -> Unit)?> { null }

/** Окно перехода над всем приложением — ставит [LinkGate]; нет его (снимки, проверки) — переход сразу. */
val LocalGate = staticCompositionLocalOf<((GateAsk) -> Unit)?> { null }

/** Здесь переход заблокирован — редактор (заказчик 2026-10-20): окно показывается, «Перейти» — нет. */
val LocalGateBlocked = staticCompositionLocalOf { false }

/**
 * Открыть ссылку из сообщения. Всякая ссылка — сначала через окно с доменом и вопросом (заказчик
 * 2026-10-19: «Показывает домен и спрашивает. Для всех ссылок»). Прежний вход — для мест без окна.
 */
val LocalLinkOpen = staticCompositionLocalOf<((String) -> Unit)?> { null }

/**
 * Свои ссылки приложения: на сайтах TIMA (`EntityInvites.SITES`) — `…/e/<код или имя>` и `…/i/<номер>` (ПЛАН-(СЦ)
 * §1.21): сущность и карточка приглашения. Открываются внутри, без окна перехода. `true` — своя и открыта.
 */
val LocalTimaLink = staticCompositionLocalOf<((String) -> Boolean)?> { null }

/**
 * Подпись ссылки на сущность TIMA (заказчик 2026-12-09: «Перейти для веб-ссылок в любом случае меняем на тип сущности +
 * имя»): «Публичный канал Городские прогулки». Ответ — по сети, поэтому подвешенной функцией; `null` — не узнали.
 */
val LocalEntityLinkLabel = staticCompositionLocalOf<(suspend (String) -> String?)?> { null }

/** Подпись кнопки ссылки: у ссылки на сущность — вид и название, как только узнали; иначе — [fallback]. */
@Composable
internal fun entityLinkLabel(url: String, fallback: String): String {
    val resolve = LocalEntityLinkLabel.current
    if (resolve == null || io.tima.domain.chat.EntityInvites.linkKeyOf(url) == null) return fallback
    val label by androidx.compose.runtime.produceState<String?>(null, url) { value = resolve(url) }
    return label ?: fallback
}

/** Как открыть ссылку здесь: своя — внутри; иначе через окно перехода, а нет его — сразу. */
@Composable
internal fun rememberLinkOpen(): (String) -> Unit {
    val gate = LocalGate.current
    val blocked = LocalGateBlocked.current
    val old = LocalLinkOpen.current
    val uri = LocalUriHandler.current
    val own = LocalTimaLink.current
    val outer: (String) -> Unit = when {
        gate != null -> { url -> gate(GateAsk.Link(url, blocked)) }
        old != null -> old
        else -> { url -> runCatching { uri.openUri(url) } }
    }
    // Своя, ссылка на сущность `https://tim-a.ru/e/…` и приглашение `…/i/…` (ПЛАН-(СЦ) §1.21): внутри, без окна перехода.
    return { url -> if (!(io.tima.domain.chat.EntityInvites.isOwn(url) && own?.invoke(url) == true && !blocked)) outer(url) }
}

/**
 * Как перейти к сообщению здесь: через окно перехода — автор и строка из сообщения; нет окна —
 * сразу. Сам переход — [LocalOpenMessage] переписки.
 */
@Composable
internal fun rememberMessageOpen(): (kind: String, chatId: String, messageId: Long) -> Unit {
    val gate = LocalGate.current
    val blocked = LocalGateBlocked.current
    val look = LocalQuoteLook.current
    val open = LocalOpenMessage.current
    return { kind, chat, id ->
        if (gate == null) {
            open(kind, chat, id)
        } else {
            val l = look(kind, chat, id)
            gate(GateAsk.Message(l.name, l.text, { open(kind, chat, id) }, blocked))
        }
    }
}

/**
 * Окно перехода поверх всего приложения: у ссылки — домен крупно (его не подделать длинным путём) и
 * адрес целиком; у сообщения — автор и строка. «Перейти» переходит, «✕» — нет.
 */
@Composable
fun LinkGate(
    /** Строка журнала окна проигрывания (`PLAYER`). */
    onPlayer: (what: PlayerEvent, detail: String) -> Unit = { _, _ -> },
    /** Поток сайтов и память движка по сайту (ПЛАН-(ВМ) §3.3, §3.4). */
    playerPorts: PlayerPorts = PlayerPorts(),
    /** Окно файла по ссылке «Облака»: начало файла и файл целиком (2026-10-24). */
    cloudPorts: CloudPorts = CloudPorts(),
    content: @Composable () -> Unit,
) {
    var asked by remember { mutableStateOf<GateAsk?>(null) }
    // Видео или звук прямой ссылкой — своё окно проигрывания, а не браузер (ПЛАН-(ВМ) §3.1).
    var playing by remember { mutableStateOf<PlayRequest?>(null) }
    val uri = LocalUriHandler.current
    CompositionLocalProvider(
        LocalGate provides { ask -> asked = ask },
        LocalLinkOpen provides { url -> asked = GateAsk.Link(url) },
        LocalPlay provides { req ->
            if (MediaLinks.playsHere(req.url)) playing = req else runCatching { uri.openUri(req.url) }
        },
    ) {
        Box(Modifier.fillMaxSize()) {
            content()
            when (val ask = asked) {
                is GateAsk.Link -> {
                    // По ссылке не страница, а файл (заказчик 2026-10-24, 2а#) — окно файла: что за файл и не
                    // программа ли. Узнаётся тем же коротким запросом, что у «Облака», только по нажатию.
                    // Видео и звук, которые играют у нас, — не файл: окно проигрывания.
                    val media = MediaLinks.playsHere(ask.url)
                    var checked by remember(ask) { mutableStateOf<Pair<Boolean, io.tima.domain.chat.CloudPeek?>?>(null) }
                    androidx.compose.runtime.LaunchedEffect(ask) {
                        val peek = cloudPorts.peek
                        if (media || peek == null) return@LaunchedEffect
                        val p = peek(ask.url)
                        checked = io.tima.domain.chat.FileKinds.isFile(ask.url, p) to p
                    }
                    val found = checked
                    if (found != null && found.first) {
                        CloudFileAsk(
                            GateAsk.CloudFile(ask.url, "", ask.blocked),
                            ports = cloudPorts,
                            onOpen = {
                                asked = null
                                runCatching { uri.openUri(ask.url) }
                            },
                            onCancel = { asked = null },
                            preloaded = found.second,
                            fromLink = true,
                        )
                    } else {
                        // Видео и звук, которые играют у нас: «Посмотреть» или «Прослушать» — окно TIMA, «Перейти» —
                        // браузер (заказчик 2026-10-24); что по ссылке — словами.
                        LinkAsk(
                            url = ask.url,
                            blocked = ask.blocked,
                            checking = !media && cloudPorts.peek != null && found == null,
                            onOpen = {
                                asked = null
                                runCatching { uri.openUri(ask.url) }
                            },
                            onCancel = { asked = null },
                            onPlay = if (media) ({
                                asked = null
                                playing = PlayRequest(ask.url, startMs = (MediaLinks.startSeconds(ask.url) ?: 0) * 1000L)
                            }) else null,
                        )
                    }
                }
                is GateAsk.Message -> MessageAsk(
                    ask,
                    onOpen = {
                        asked = null
                        ask.go()
                    },
                    onCancel = { asked = null },
                )
                is GateAsk.CloudFile -> CloudFileAsk(
                    ask,
                    ports = cloudPorts,
                    onOpen = {
                        asked = null
                        runCatching { uri.openUri(ask.url) }
                    },
                    onCancel = { asked = null },
                )
                null -> Unit
            }
            playing?.let { req ->
                PlayerWindow(
                    request = req,
                    onClose = { playing = null },
                    onBrowser = { url ->
                        playing = null
                        runCatching { uri.openUri(url) }
                    },
                    onEvent = onPlayer,
                    ports = playerPorts,
                )
            }
        }
    }
}

/**
 * Окно ссылки — как меню сообщения (заказчик 2026-10-19): сверху домен крупно и «✕» справа, под ним
 * адрес целиком — только здесь он и виден; ниже строки «Перейти» и «Скопировать ссылку». В редакторе
 * «Перейти» недоступно.
 */
@Composable
private fun LinkAsk(
    url: String,
    blocked: Boolean,
    onOpen: () -> Unit,
    onCancel: () -> Unit,
    checking: Boolean = false,
    /** Видео или звук, которые играют у нас: «Посмотреть» или «Прослушать». `null` — обычная ссылка. */
    onPlay: (() -> Unit)? = null,
) {
    val colors = Tima.colors
    val w = Tima.words.chat
    val kind = if (onPlay != null) MediaLinks.kindOf(url) else null
    val listen = kind == MediaLinks.Kind.AUDIO_FILE
    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
    GateSheet(onCancel) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = TimaSpacing.about4, vertical = TimaSpacing.about2),
            horizontalArrangement = Arrangement.spacedBy(TimaSpacing.about3),
            verticalAlignment = Alignment.Top,
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                ProvidePlace(TextPlace.HEADERS) {
                    GateTitle(w.linkAskOpen)
                    Caption(hostText(url), fontSize = TimaType.sz3, weight = FontWeight.ExtraBold)
                }
                ProvidePlace(TextPlace.MENU) {
                    // Что по ссылке и где проиграем (заказчик 2026-10-24).
                    kind?.let { k ->
                        Caption(Tima.words.editor.linkPlays(mediaKey(k), io.tima.domain.chat.FileKinds.extOf(io.tima.domain.chat.FileKinds.nameOf(url))), fontSize = TimaType.sz5, weight = FontWeight.Bold)
                        Tertiary(w.linkPlayHint(listen))
                    }
                    UrlBox(url)
                    if (url.startsWith("http://")) Caption(Tima.words.editor.unsafeLink, fontSize = TimaType.sz5, color = colors.alarm)
                    if (checking) Tertiary(w.linkChecking, lineOne = true)
                }
            }
            IconButton(glyph = "✕", onClick = onCancel, modifier = Modifier.testTag(LinkTags.ASK_CANCEL))
        }
        if (onPlay != null && !blocked) LinkItem(if (listen) w.linkListen else w.linkWatch, LinkTags.ASK_PLAY, onPlay)
        GoItem(blocked, LinkTags.ASK_OPEN, onOpen)
        LinkItem(w.linkCopy, LinkTags.ASK_COPY) {
            clipboard.setText(AnnotatedString(url))
            onCancel()
        }
    }
}

/** Слово словаря для вида ссылки на видео или звук (`EditorWords.linkPlays`). */
private fun mediaKey(kind: MediaLinks.Kind): String = when (kind) {
    MediaLinks.Kind.YOUTUBE -> "youtube"
    MediaLinks.Kind.RUTUBE -> "rutube"
    MediaLinks.Kind.VK_VIDEO -> "vk"
    MediaLinks.Kind.VIDEO_FILE -> "video"
    MediaLinks.Kind.AUDIO_FILE -> "audio"
    MediaLinks.Kind.STREAM -> "stream"
}

/** Окно перехода к сообщению: автор, строка из сообщения, «Перейти» (в редакторе — недоступно), «✕». */
@Composable
private fun MessageAsk(ask: GateAsk.Message, onOpen: () -> Unit, onCancel: () -> Unit) {
    val w = Tima.words.chat
    GateSheet(onCancel) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = TimaSpacing.about4, vertical = TimaSpacing.about2),
            horizontalArrangement = Arrangement.spacedBy(TimaSpacing.about3),
            verticalAlignment = Alignment.Top,
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                ProvidePlace(TextPlace.HEADERS) { GateTitle(w.messageAsk) }
                ProvidePlace(TextPlace.MESSAGES) {
                    ask.name?.let { Caption(it, fontSize = TimaType.sz4, weight = FontWeight.ExtraBold) }
                    Caption(ask.preview ?: w.quotedElsewhere, fontSize = TimaType.sz4, color = Tima.colors.text2, maxLines = 3)
                }
            }
            IconButton(glyph = "✕", onClick = onCancel, modifier = Modifier.testTag(LinkTags.ASK_CANCEL))
        }
        GoItem(ask.blocked, LinkTags.ASK_OPEN, onOpen)
    }
}

/** Подложка окна перехода: тень на всё, снизу — лист. */
@Composable
private fun GateSheet(onCancel: () -> Unit, content: @Composable () -> Unit) {
    val colors = Tima.colors
    ProvidePlace(TextPlace.MENU) {
    Box(
        Modifier.fillMaxSize().background(colors.text.copy(alpha = 0.45f)).clickable(onClick = onCancel),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Column(
            Modifier.fillMaxWidth().padding(top = TimaZones.zone1).background(colors.surface).clickable(enabled = false) {}
                .testTag(LinkTags.ASK),
        ) { content() }
    }
    }
}

/** Метки окна файла по ссылке. */
object CloudTags {
    const val SHEET = "msg:cloud.ask"
    const val OPEN = "msg:cloud.open"
    const val SAVE = "msg:cloud.save"
    const val COPY = "msg:cloud.copy"
    const val WARN = "msg:cloud.warn"
}

/**
 * Окно файла по ссылке «Облака» (заказчик 2026-10-24) — как у нашего файла: сверху имя, что за файл
 * (по имени из адреса и по началу самого файла), размер, сайт и адрес; опасность — красным: программа,
 * «может быть опасным», подмена (назван картинкой, а внутри программа). «Открыть в браузере» — файл
 * отдаётся браузеру, TIMA его не открывает и не ставит; «Сохранить как» — до 50 МБ кусками в выбранный файл
 * (ПК — с пометкой «скачано из интернета»), больше — «Загрузчик» Android в «Загрузки»; «Скопировать ссылку».
 */
@Composable
private fun CloudFileAsk(
    ask: GateAsk.CloudFile,
    ports: CloudPorts,
    onOpen: () -> Unit,
    onCancel: () -> Unit,
    /** Начало файла уже спросили (ссылка, по которой файл) — второй раз не спрашиваем. */
    preloaded: io.tima.domain.chat.CloudPeek? = null,
    /** Пришли от обычной ссылки: «по ссылке не страница, а файл» (2а#). */
    fromLink: Boolean = false,
) {
    val colors = Tima.colors
    val w = Tima.words.chat
    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var peek by remember(ask.url) { mutableStateOf(preloaded) }
    var checking by remember(ask.url) { mutableStateOf(ports.peek != null && preloaded == null) }
    var said by remember(ask.url) { mutableStateOf<String?>(null) }
    androidx.compose.runtime.LaunchedEffect(ask.url) {
        if (preloaded != null) return@LaunchedEffect
        val p = ports.peek ?: return@LaunchedEffect
        peek = p(ask.url)
        checking = false
    }
    // «Сохранить как» (заказчик 2026-10-24): до 50 МБ — место выбирает человек, файл пишется кусками, с ходом
    // и отменой; больше — «Загрузчик» Android в «Загрузки».
    val system = io.tima.core.media.rememberSystemDownload()
    var progress by remember(ask.url) { mutableStateOf<Long?>(null) }
    var job by remember(ask.url) { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    val target = io.tima.core.media.rememberSaveTarget { t ->
        val download = ports.download
        if (t == null || download == null) {
            said = null
            return@rememberSaveTarget
        }
        progress = 0L
        job = scope.launch {
            var ok = false
            try {
                val got = download(peek?.url ?: ask.url, { b, n -> kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { t.write(b, n) } }) { done -> progress = done }
                ok = got != null
            } finally {
                t.finish(ok)
                progress = null
                job = null
                said = if (ok) w.cloudSaved else w.cloudSaveFailed
            }
        }
    }
    val name = peek?.name ?: io.tima.domain.chat.FileKinds.nameOf(peek?.url ?: ask.url).ifBlank { ask.title }
    val verdict = io.tima.domain.chat.FileKinds.verdict(name, peek?.head)
    val named = io.tima.domain.chat.FileKinds.ofName(name)
    val ext = io.tima.domain.chat.FileKinds.extOf(name)
    val size = peek?.size?.let { sizeText(it, w.sizeUnits) }
    GateSheet(onCancel) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = TimaSpacing.about4, vertical = TimaSpacing.about2).testTag(CloudTags.SHEET),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    ProvidePlace(TextPlace.HEADERS) {
                        GateTitle(if (fromLink) w.linkIsFile else w.cloudFileTitle)
                        Caption(ask.title.ifBlank { name.ifBlank { hostOf(ask.url) } }, fontSize = TimaType.sz3, weight = FontWeight.ExtraBold)
                    }
                }
                IconButton(glyph = "✕", onClick = onCancel, modifier = Modifier.testTag(LinkTags.ASK_CANCEL))
            }
            // Что за файл: описание, расширение, размер — одной строкой.
            ProvidePlace(TextPlace.MENU) {
                Caption(
                    listOfNotNull(w.fileKindName(verdict.kind.key), ext.takeIf { it.isNotEmpty() }?.uppercase(), size, name.takeIf { it.isNotBlank() && it != ask.title }).joinToString(" · "),
                    fontSize = TimaType.sz5, weight = FontWeight.Bold,
                )
            }
            ProvidePlace(TextPlace.HEADERS) {
                Caption(hostText(peek?.url ?: ask.url), fontSize = TimaType.sz3, weight = FontWeight.ExtraBold)
            }
            ProvidePlace(TextPlace.MENU) {
                UrlBox(ask.url)
                when {
                    verdict.disguised -> Caption(w.fileDisguised(w.fileKindName(named.key), w.fileKindName(verdict.kind.key)), fontSize = TimaType.sz5, weight = FontWeight.Bold, color = colors.alarm, modifier = Modifier.testTag(CloudTags.WARN))
                    verdict.kind.danger == io.tima.domain.chat.FileKinds.Danger.PROGRAM -> Caption(w.fileProgram, fontSize = TimaType.sz5, weight = FontWeight.Bold, color = colors.alarm, modifier = Modifier.testTag(CloudTags.WARN))
                    verdict.kind.danger == io.tima.domain.chat.FileKinds.Danger.RISKY -> Caption(w.fileRisky, fontSize = TimaType.sz5, color = colors.alarm, modifier = Modifier.testTag(CloudTags.WARN))
                    else -> Unit
                }
                if (ask.url.startsWith("http://")) Caption(Tima.words.editor.unsafeLink, fontSize = TimaType.sz5, color = colors.alarm)
                when {
                    checking -> Tertiary(w.cloudChecking, lineOne = true)
                    ports.peek != null && peek == null -> Tertiary(w.cloudNoAnswer)
                    else -> Unit
                }
                progress?.let { done ->
                    Tertiary(w.cloudProgress(sizeText(done, w.sizeUnits), peek?.size?.let { sizeText(it, w.sizeUnits) }))
                }
                said?.let { Tertiary(it) }
            }
        }
        if (ask.blocked) {
            GoItem(true, CloudTags.OPEN, onOpen)
        } else {
            LinkItem(w.cloudOpen, CloudTags.OPEN, onOpen)
        }
        // Имя без пути и служебных знаков, подмена — с настоящим расширением (1а#, пункт 1).
        val fileName = io.tima.domain.chat.FileKinds.safeName(name, verdict)
        val mime = peek?.type ?: io.tima.core.media.FileRules.mimeOf(fileName)
        val running = job
        if (running != null) {
            LinkItem(w.cloudCancel, CloudTags.SAVE) {
                running.cancel()
                said = w.cloudCancelled
            }
        } else if (ports.download != null || system != null) {
            LinkItem(Tima.words.chat.fileSaveAs, CloudTags.SAVE) {
                val from = peek?.url ?: ask.url
                // До 50 МБ (и размер неизвестен) — место выбирает человек, качает TIMA; больше — «Загрузчик»
                // Android в «Загрузки», и человеку это сказано (заказчик 2026-10-24).
                val big = (peek?.size ?: 0) > CLOUD_TIMA_MB * 1024L * 1024L
                if (big && system != null && io.tima.domain.chat.LinkSafety.allowed(from) && system(from, fileName, mime)) {
                    said = w.cloudBigToSystem(CLOUD_TIMA_MB)
                } else if (ports.download != null) {
                    said = w.cloudSaving
                    target(fileName, mime, from)
                } else {
                    said = w.cloudSaveFailed
                }
            }
        }
        LinkItem(w.linkCopy, CloudTags.COPY) {
            clipboard.setText(AnnotatedString(ask.url))
            onCancel()
        }
    }
}

/** «Перейти»; в редакторе — серой строкой «переход недоступен». */
@Composable
private fun GoItem(blocked: Boolean, tag: String, onOpen: () -> Unit) {
    val w = Tima.words.chat
    if (blocked) {
        ProvidePlace(TextPlace.MENU) {
            ListLine(
                modifier = Modifier.testTag(tag),
                middle = { Tertiary(w.gateBlocked, lineOne = true) },
            )
        }
    } else {
        LinkItem(w.linkGo, tag, onOpen)
    }
}

/** Действие окна перехода — строкой меню, по группе «Меню и настройки» (заказчик 2026-10-24). */
@Composable
private fun LinkItem(title: String, tag: String, onClick: () -> Unit) = ProvidePlace(TextPlace.MENU) {
    ListLine(
        modifier = Modifier.testTag(tag),
        onClick = onClick,
        middle = { Name(title) },
        right = { Tertiary("›", lineOne = true) },
    )
}

/**
 * Первая строка окна перехода — «Перейти по ссылке?», «Файл по ссылке»… — крупно и зелёным нашей шапки
 * (заказчик 2026-10-24); размер — по группе, которую задал вызывающий (шапки).
 */
@Composable
private fun GateTitle(text: String) =
    Caption(text, fontSize = TimaType.sz3, weight = FontWeight.ExtraBold, color = Tima.colors.navigation)

/**
 * Адрес целиком — в рамке до трёх строк, длинный прокручивается внутри (заказчик 2026-10-24, 2а#): окно не
 * растёт и действия не уезжают за край. Сайт над рамкой виден всегда.
 */
@Composable
private fun UrlBox(url: String) {
    val colors = Tima.colors
    val lines = with(androidx.compose.ui.platform.LocalDensity.current) { (TimaType.sz5 * LocalTextScale.current * 1.25f * 3).toDp() }
    Box(
        Modifier.fillMaxWidth()
            .border(1.dp, colors.line, RoundedCornerShape(6.dp))
            .heightIn(max = lines + 8.dp)
            .verticalScroll(androidx.compose.foundation.rememberScrollState())
            .padding(horizontal = 6.dp, vertical = 4.dp)
            .testTag(LinkTags.ASK_URL),
    ) {
        Caption(url, fontSize = TimaType.sz5, color = colors.text2)
    }
}

/** Синий пузырь «Перейти» — цвет ссылок из «Цветов». */
@Composable
internal fun LinkPill(label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val colors = Tima.colors
    Caption(
        label,
        fontSize = TimaType.sz5,
        weight = FontWeight.Bold,
        color = colors.onAccent,
        lineOne = true,
        modifier = modifier.background(colors.link, RoundedCornerShape(12.dp)).clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
    )
}

/** Подпись пузыря ссылки: «Перейти» (или название) и домен, длинный домен — с обрезкой. */
internal fun linkLabel(go: String, url: String): String {
    val host = hostOf(url)
    return "$go · " + if (host.length > MAX_HOST) host.take(MAX_HOST - 1) + "…" else host
}

private const val MAX_HOST = 24

/**
 * Ссылки абзаца — пузырями «Перейти · домен» под ним (заказчик 2026-10-19): сам адрес в тексте не
 * показывается, полный — только в окне перехода.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun LinksUnder(urls: List<String>) {
    if (urls.isEmpty()) return
    val open = rememberLinkOpen()
    val w = Tima.words.chat
    // Ссылка на сущность в пузыре переписки — карточкой (заказчик 2026-12-09, стиль «в пузыре»); остальные — кнопками.
    val cards = LocalEntityCards.current
    val (entity, plain) = urls.distinct().partition { cards && io.tima.domain.chat.EntityInvites.linkKeyOf(it) != null }
    if (plain.isNotEmpty()) {
        FlowRow(Modifier.padding(top = 2.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            for (url in plain) {
                LinkPill(entityLinkLabel(url, linkLabel(w.linkGo, url)), Modifier.testTag(LinkTags.GO)) { open(url) }
            }
        }
    }
    for (url in entity) {
        EntityLinkCard(url) {
            LinkPill(entityLinkLabel(url, linkLabel(w.linkGo, url)), Modifier.padding(top = 2.dp).testTag(LinkTags.GO)) { open(url) }
        }
    }
}

/**
 * Текст без вставленных адресов: адрес заменяется пузырём под абзацем. Лишние пробелы на месте
 * адреса сжимаются; оформление и метки сдвигаются вслед.
 */
internal fun withoutLinks(text: io.tima.domain.chat.RichText): io.tima.domain.chat.RichText {
    val cuts = text.spans.filter { it.kind == io.tima.domain.chat.SpanKind.LINK }
        .map { it.start.coerceIn(0, text.text.length) until it.end.coerceIn(0, text.text.length) }
    return cut(text, cuts)
}

private fun cut(text: io.tima.domain.chat.RichText, ranges: List<IntRange>): io.tima.domain.chat.RichText {
    if (ranges.isEmpty()) return text
    val gone = BooleanArray(text.text.length)
    for (r in ranges) for (i in r) if (i in gone.indices) gone[i] = true
    // Пробел перед вырезанным уходит вместе с ним — «сайт https://x.ru» → «сайт».
    for (r in ranges) {
        val before = r.first - 1
        val after = r.last + 1
        if (before >= 0 && text.text[before] == ' ' && (after >= text.text.length || text.text[after] == ' ' || text.text[after] == '\n')) gone[before] = true
    }
    val map = IntArray(text.text.length + 1)
    val out = StringBuilder()
    for (i in text.text.indices) {
        map[i] = out.length
        if (!gone[i]) out.append(text.text[i])
    }
    map[text.text.length] = out.length
    val spans = text.spans.filter { it.kind != io.tima.domain.chat.SpanKind.LINK }.mapNotNull { sp ->
        val a = map[sp.start.coerceIn(0, text.text.length)]
        val b = map[sp.end.coerceIn(0, text.text.length)]
        if (b > a) sp.copy(start = a, end = b) else null
    }
    val lead = out.length - out.trimStart().length
    val shown = out.toString().trim()
    return io.tima.domain.chat.RichText(shown, spans.mapNotNull { sp ->
        val a = (sp.start - lead).coerceIn(0, shown.length)
        val b = (sp.end - lead).coerceIn(0, shown.length)
        if (b > a) sp.copy(start = a, end = b) else null
    })
}

/** Адреса в простом тексте — одна грамматика с показом и редактором ([io.tima.domain.chat.TextLinks], ADR-0050 §3). */
internal fun urlsIn(text: String): List<IntRange> = io.tima.domain.chat.TextLinks.find(text)

/** Адрес для открытия: без схемы — с `https://`. */
internal fun openable(url: String): String = io.tima.domain.chat.TextLinks.openable(url)

/** Ссылка в тексте: цвет ссылок и нажатие — через [rememberLinkOpen]. */
internal fun AnnotatedString.Builder.linkAt(start: Int, end: Int, url: String, color: androidx.compose.ui.graphics.Color, open: (String) -> Unit) {
    addLink(
        LinkAnnotation.Clickable(url, TextLinkStyles(SpanStyle(color = color, fontWeight = FontWeight.SemiBold))) { open(url) },
        start,
        end,
    )
}

/** Простое сообщение без оформления: адреса в нём заменены пузырями «Перейти · домен» под текстом. */
@Composable
internal fun PlainWithLinks(text: String) {
    val ranges = remember(text) { urlsIn(text) }
    if (ranges.isEmpty()) {
        Caption(text, fontSize = TimaType.sz4)
        return
    }
    val rest = remember(text) { cut(io.tima.domain.chat.RichText(text), ranges).text }
    Column {
        if (rest.isNotBlank()) Caption(rest, fontSize = TimaType.sz4)
        LinksUnder(ranges.map { openable(text.substring(it)) })
    }
}
