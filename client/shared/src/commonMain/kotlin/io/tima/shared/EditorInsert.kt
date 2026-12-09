package io.tima.shared

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import io.tima.core.diag.Journal
import io.tima.core.diag.LogCode
import io.tima.core.ui.Tima
import io.tima.core.ui.words
import io.tima.domain.chat.ComposedDoc
import io.tima.domain.chat.ComposedItem
import io.tima.domain.chat.ComposedWidget
import io.tima.domain.chat.OutMedia
import io.tima.feature.chat.EditorModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * «Вставка» редактора общей частью (заказчик 2026-11-30: «Добавь редактор для комментариев… он у нас же полностью может
 * работать в комментариях?»): картинка в сообщении, ссылка и «Облако», место, контакт, видео, аудио, поток и метки.
 * Вынесено из переписки без изменения поведения — переписка и комментарии зовут одно и то же. Своё у места остаётся у
 * места: ответ, подборка, подкладка, правка и уровни — у переписки. Окна вопросов рисует [EditorInsertSheets].
 */
internal class EditorInsert(
    /** Кнопка «Вставки»: `true` — обработана здесь; `false` — не наша, место решает само. */
    val onButton: (String) -> Boolean,
    /** Картинка — в документ: под ширину ряда 720, закрыта своим ключом, исходный файл — для смены ширины (Решения §3). */
    val insertPicture: (io.tima.core.media.PickedImage) -> Unit,
    /**
     * Перед отправкой: метки без своего видео не уходят (ПЛАН-(ВМ) Р9); картинка в ячейке уже ряда — под её ширину
     * (720 × доля), из исходного файла.
     */
    val fit: suspend (ComposedDoc) -> ComposedDoc,
    internal val ask: MutableState<String?>,
    internal val media: MutableState<String?>,
    internal val marks: MutableState<Pair<String?, Int>?>,
    internal val videoPicture: MutableState<((OutMedia?) -> Unit)?>,
    internal val pickForVideo: () -> Unit,
    internal val linkCards: io.tima.core.network.LinkCardsOverHttp,
    internal val uploads: SealedUploads,
)

/** Картинка, подготовленная и закрытая своим ключом, — в медиа документа; `null` — не вышло. */
private suspend fun uploadInline(uploads: SealedUploads, bytes: ByteArray, side: Int? = null): OutMedia? {
    val prepared = withContext(Dispatchers.Default) {
        if (side == null) io.tima.core.media.PhotoPrep.inline(bytes) else io.tima.core.media.PhotoPrep.inline(bytes, side)
    }
    val up = prepared?.let { uploads.upload(it.full, "image/jpeg", null, null) }
    return if (prepared != null && up != null) {
        OutMedia(up.first, up.second, "image/jpeg", prepared.width, prepared.height, prepared.full.size.toLong())
    } else {
        null
    }
}

@Composable
internal fun rememberEditorInsert(
    model: EditorModel,
    scope: CoroutineScope,
    uploads: SealedUploads,
    onNotice: (String?) -> Unit,
): EditorInsert {
    val ew = Tima.words.editor
    val notice by rememberUpdatedState(onNotice)
    val ask = remember { mutableStateOf<String?>(null) }
    // Вставка видео, аудио, потока (вид) и форма меток (к чему, сколько строк) — ПЛАН-(ВМ) §3.6–§3.8.
    val media = remember { mutableStateOf<String?>(null) }
    val marks = remember { mutableStateOf<Pair<String?, Int>?>(null) }
    fun put(widget: ComposedWidget) = model.insert(ComposedItem.Widget(widget))
    // Исходные файлы картинок черновика (Решения §3): сменилась ширина места — картинка заново из исходного.
    val sources = remember { mutableMapOf<String, ByteArray>() }
    fun insertPicture(picked: io.tima.core.media.PickedImage) {
        scope.launch {
            val image = uploadInline(uploads, picked.bytes)
            if (image == null) {
                notice(ew.pictureFailed)
            } else {
                notice(null)
                sources[image.mediaId] = picked.bytes
                put(ComposedWidget.Image(image))
            }
        }
    }
    val picture = io.tima.core.media.rememberPhotosPicker(1) { list -> list.firstOrNull()?.let(::insertPicture) }
    // Своя картинка видео (ПЛАН-(ВМ) Р43): тем же путём, что картинка в сообщении, но в виджет видео.
    val videoPicture = remember { mutableStateOf<((OutMedia?) -> Unit)?>(null) }
    val pictureForVideo = io.tima.core.media.rememberPhotosPicker(1) { list ->
        val done = videoPicture.value ?: return@rememberPhotosPicker
        val picked = list.firstOrNull() ?: return@rememberPhotosPicker done(null)
        scope.launch { done(uploadInline(uploads, picked.bytes)) }
    }
    val contact = io.tima.core.media.rememberContactPicker { c -> c?.let { put(ComposedWidget.Contact(it.name, it.phone)) } }
    val noPlaceAccess = Tima.words.chat.placeNoAccess
    val place = io.tima.core.media.rememberMyPlace { p ->
        if (p != null) put(ComposedWidget.Place(p.first, p.second)) else { notice(noPlaceAccess); ask.value = "place" }
    }
    val linkCards = remember { io.tima.core.network.LinkCardsOverHttp() }
    // Ссылке выбрали вид «Карточка» в «Свойствах» (ADR-0050 §3) — карточка из сети. Сама кнопка
    // карточкой не становится (заказчик 2026-10-20: «стала Карточкой… с лагом 2 секунды»).
    SideEffect {
        // «Свойства» видео, аудио или меток → «Редактировать метки» (заказчик 2026-10-24): нет меток — одна пустая строка.
        model.onEditMarks = { bind -> marks.value = bind to 1 }
        model.onLink = { url ->
            // Ссылка на сущность TIMA (2026-12-09) — карточку соберёт получатель из данных сервера; на сайт не ходим.
            if (io.tima.domain.chat.EntityInvites.linkKeyOf(url) == null) scope.launch {
                val card = linkCards.card(url) ?: return@launch
                val image = card.image?.let { bytes -> uploadInline(uploads, bytes) }
                model.replaceLink(url, ComposedWidget.Link(url, card.title, "card", card.description, image))
            }
        }
    }
    val fit: suspend (ComposedDoc) -> ComposedDoc = { doc ->
        val pruned = io.tima.domain.chat.ComposedMedia.prune(doc)
        pruned.copy(
            items = pruned.items.map { item ->
                if (item !is ComposedItem.Row) return@map item
                item.copy(
                    cells = item.cells.map { cell ->
                        val target = io.tima.core.media.PhotoPrep.INLINE_SIDE * cell.width / 100
                        cell.copy(
                            widgets = cell.widgets.map { w ->
                                val source = (w as? ComposedWidget.Image)?.media?.takeIf { it.width > target }?.let { sources[it.mediaId] }
                                if (source == null) return@map w
                                uploadInline(uploads, source, target)?.let { ComposedWidget.Image(it) } ?: w
                            },
                        )
                    },
                )
            },
        )
    }
    return EditorInsert(
        onButton = { key ->
            when (key) {
                "picture" -> { picture(); true }
                "link", "cloud" -> { ask.value = key; true }
                "place" -> { place?.invoke() ?: run { ask.value = "place" }; true }
                "contact" -> { contact?.invoke() ?: run { ask.value = "contact" }; true }
                // Видео, звук и метки по ссылке (ПЛАН-(ВМ) §3.6–§3.8).
                "video", "audio", "stream" -> { media.value = key; true }
                "marks" -> { marks.value = null to 0; true }
                else -> false
            }
        },
        insertPicture = ::insertPicture,
        fit = fit,
        ask = ask,
        media = media,
        marks = marks,
        videoPicture = videoPicture,
        pickForVideo = { pictureForVideo() },
        linkCards = linkCards,
        uploads = uploads,
    )
}

/** Окна вопросов «Вставки»: ссылка и «Облако», место, контакт, видео, аудио, поток, метки. Рисовать после редактора. */
@Composable
internal fun EditorInsertSheets(
    insert: EditorInsert,
    model: EditorModel,
    environment: Environment,
    scope: CoroutineScope,
    onNotice: (String?) -> Unit,
) {
    fun put(widget: ComposedWidget) = model.insert(ComposedItem.Widget(widget))
    insert.ask.value?.let { ask ->
        val settingsNow by environment.settings.all().collectAsState(initial = emptyMap())
        EditorAskSheet(
            ask = ask,
            scope = scope,
            cards = insert.linkCards,
            cardsOn = settingsNow[LINK_CARDS_KEY] != "0",
            linkColor = settingsNow[LINK_COLOR_KEY].orEmpty(),
            onLinkColor = { c -> scope.launch { environment.settings.put(LINK_COLOR_KEY, c) } },
            cardImage = { bytes -> uploadInline(insert.uploads, bytes) },
            put = ::put,
            onNotice = onNotice,
            onClose = { insert.ask.value = null },
            doc = model.doc,
            // «Облако» видео или аудио → метки без числа: одна пустая строка (заказчик 2026-10-24).
            onMarks = { bind -> insert.marks.value = bind to 1 },
        )
    }
    insert.media.value?.let { kind ->
        io.tima.feature.chat.MediaWidgetAsk(
            kind = kind,
            doc = model.doc,
            ports = io.tima.feature.chat.MediaAskPorts(
                probe = { url -> probeStream(insert.linkCards, url) },
                pickPicture = { done -> insert.videoPicture.value = done; insert.pickForVideo() },
            ),
            onInsert = { widgets -> widgets.forEach(::put) },
            onMarks = { bind, n -> insert.media.value = null; insert.marks.value = bind to n },
            onClose = { insert.media.value = null },
        )
    }
    insert.marks.value?.let { (bind, n) ->
        io.tima.feature.chat.MarksAsk(
            doc = model.doc,
            bind = bind,
            count = n,
            onSave = { marks ->
                // Метки к этому видео уже есть — правятся на месте; к одному видео одни (Р11).
                val swapped = io.tima.domain.chat.ComposedMedia.replace(model.doc, { it is ComposedWidget.Marks && it.bind == marks.bind }, marks)
                if (swapped != null) model.layout { _, s -> swapped to s } else put(marks)
            },
            // «Удалить» — метки к этому видео убираются; их не было — ничего (заказчик 2026-10-24).
            onDelete = { b ->
                val left = io.tima.domain.chat.ComposedMedia.removeMarks(model.doc, b)
                if (left != model.doc) model.layout { _, s -> left to (if (s.item < left.items.size) s else io.tima.domain.chat.Spot((left.items.size - 1).coerceAtLeast(0))) }
            },
            onClose = { insert.marks.value = null },
        )
    }
}

/**
 * Редактор комментария (заказчик 2026-11-30: «Добавь редактор для комментариев»): тот же редактор, что у переписки, с той
 * же «Вставкой» ([EditorInsert]). Уровня нет — комментарий уходит туда, где написан. Документ — телом комментария;
 * [send] — `null`, если ушло, иначе что сказать. Перетащенный файл (ПК) уходит отдельным комментарием, у группы — только
 * ссылкой на облако.
 */
@Composable
internal fun CommentEditor(
    start: ComposedDoc,
    environment: Environment,
    scope: CoroutineScope,
    uploads: SealedUploads,
    filesByLink: Boolean,
    desktop: Boolean,
    sendFile: (bytes: ByteArray, mime: String, name: String) -> Unit,
    send: suspend (body: ByteArray, preview: String) -> String?,
    onClose: () -> Unit,
) {
    val model = remember { EditorModel(start, io.tima.core.encryption.TypedOverQuickMarkdown) }
    var notice by remember { mutableStateOf<String?>(null) }
    val ew = Tima.words.editor
    val failed = Tima.words.trouble.offline
    val insert = rememberEditorInsert(model, scope, uploads) { notice = it }
    io.tima.feature.chat.EditorScreen(
        model = model,
        levels = emptyList(),
        defaultLevel = 0,
        preview = io.tima.core.encryption.ComposedBodiesOverKodium::preview,
        problems = io.tima.core.encryption.ComposedBodiesOverKodium::problems,
        onBack = { doc ->
            Journal.note(LogCode.EDITOR, "комментарий: закрыт", "рядов" to doc.rows)
            onClose()
        },
        onSend = { doc ->
            scope.launch {
                val fitted = insert.fit(doc)
                val body = io.tima.core.encryption.ComposedBodiesOverKodium.encode(fitted, null)
                val preview = io.tima.core.encryption.ComposedBodiesOverKodium.content(fitted).displayText().take(120)
                val trouble = if (body == null) failed else send(body, preview)
                Journal.note(LogCode.EDITOR, "комментарий", "рядов" to fitted.rows, "ушёл" to (trouble == null))
                if (trouble == null) onClose() else notice = trouble
            }
        },
        notice = notice,
        desktop = desktop,
        onFiles = { files ->
            for (f in files) {
                when {
                    f.mime.startsWith("image/") -> insert.insertPicture(io.tima.core.media.PickedImage(f.bytes, f.mime))
                    filesByLink -> notice = ew.filesByLink
                    else -> { sendFile(f.bytes, f.mime, f.name); notice = ew.fileSentApart(f.name) }
                }
            }
        },
        onButton = { key ->
            notice = null
            insert.onButton(key)
        },
    )
    EditorInsertSheets(insert, model, environment, scope) { notice = it }
}
