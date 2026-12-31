package io.tima.shared

import androidx.compose.runtime.Composable
import androidx.compose.runtime.NonSkippableComposable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import io.tima.core.diag.Journal
import io.tima.core.diag.LogCode
import io.tima.core.media.decodeImage
import io.tima.core.ui.Tima
import io.tima.core.ui.words
import io.tima.domain.chat.ChatLine
import io.tima.domain.chat.MessageDisplay
import io.tima.domain.chat.line
import io.tima.feature.chat.ChatState
import io.tima.feature.chat.ChatStore
import io.tima.feature.shell.notice
import kotlinx.coroutines.launch

/*
 * Вложения переписки: файл открытым и «Сохранить как», фото перед отправкой, просмотр фото, меню файла.
 * Вынесены из `Chat` (ПЛАН-(РК) РК10) без изменения поведения.
 */

/**
 * **Вложение открытым и «Сохранить как»** — чем переписка достаёт файл или фото (Решения §6).
 *
 * До ПЛАН-(РК) РК10 это были местные функции `Chat`, замкнутые на её переменные. Объект замкнут на те же
 * значения и создаётся заново, когда любое из них сменилось, — поведение то же, но теперь этим могут
 * пользоваться листы, вынесенные из `Chat`.
 */
@Stable
internal class ChatFiles(
    private val postman: PostmanFiles?,
    private val network: ChatPorts,
    /** Надписи переписки — ими говорится, почему файл не открылся. */
    private val saved: io.tima.core.words.ChatWords,
    private val store: ChatStore,
    private val scope: kotlinx.coroutines.CoroutineScope,
    private val saver: (name: String, mime: String, bytes: ByteArray) -> Unit,
    private val folderSaver: (List<io.tima.core.media.SavedFile>) -> Unit,
) {
    // Файл открытым: из своей папки, иначе у почтальона; срок прошёл — попросили прислать снова
    // (Решения §6). Не вышло — сказать почему и вернуть `null`.
    // [again] — что повторить, если не вышло из-за связи: тогда полоса даёт кнопку (заказчик 2026-12-18).
    suspend fun plainOf(file: io.tima.domain.chat.RichMedia, say: (String) -> Unit, again: (() -> Unit)? = null): ByteArray? {
        val got = postman?.obtain(file)
            ?: network.media.download(file.mediaId)?.let { PostmanFiles.Obtained.Got(it) }
            ?: PostmanFiles.Obtained.Failed
        return when (got) {
            is PostmanFiles.Obtained.Got -> io.tima.core.encryption.MediaFiles.open(file.key, got.sealed).also { if (it == null) say(saved.fileGone) }
            PostmanFiles.Obtained.Asked -> null.also { say(saved.fileAsked) }
            PostmanFiles.Obtained.Failed -> null.also { if (again != null) store.offerAgain(saved.loadFailed, again) else say(saved.loadFailed) }
        }
    }
    fun saveFromChat(file: io.tima.domain.chat.RichMedia) {
        scope.launch {
            plainOf(file, store::said, again = { saveFromChat(file) })?.let { plain -> saver(savedName(file, 0), file.mime, plain) }
        }
    }
    /** Файлы и фото сообщений: один — «Сохранить как», несколько — группой в папку. */
    val saveFiles: (List<io.tima.domain.chat.RichMedia>) -> Unit = { files ->
        if (files.size == 1) {
            saveFromChat(files.single())
        } else if (files.isNotEmpty()) {
            scope.launch {
                val items = files.mapIndexedNotNull { i, m -> plainOf(m, store::said)?.let { io.tima.core.media.SavedFile(savedName(m, i + 1), m.mime, it) } }
                if (items.isNotEmpty()) folderSaver(items)
            }
        }
    }
}

/** Одно фото перед отправкой — в редакторе фото: его «Отправить» и шлёт (заказчик 2026-10-22). */
@NonSkippableComposable
@Composable
internal fun ChatSheets.SendDraftOverlay(store: ChatStore, photoMeasurer: androidx.compose.ui.text.TextMeasurer) {
    val photoWords = Tima.words.chat
    // Меню сообщения — после экрана, как и лист неотправленного: что позже, то сверху.
    sendDraft?.let { draft ->
        io.tima.feature.chat.PhotoEditor(
            source = draft.preview,
            saveLabel = photoWords.photoSend,
            onSave = { marks ->
                sendDraft = null
                if (marks.isEmpty) {
                    // Ничего не меняли — уходит исходник обычным путём.
                    Journal.note(LogCode.FILE_SEND, "одно фото через редактор — без изменений")
                    store.sendPhotos(listOf(draft.bytes to draft.mime))
                } else {
                    store.sendPhotoMade { side -> madePhoto(draft, marks, side, photoMeasurer) }
                }
            },
            onCancel = {
                sendDraft = null
                Journal.note(LogCode.FILE_SEND, "одно фото — отправка отменена в редакторе")
            },
        )
    }
}

/** Просмотр фото переписки: листание, сохранение, правка, «Поделиться» — и выбор, куда переслать. */
@NonSkippableComposable
@Composable
internal fun ChatSheets.PhotoOverlays(
    state: ChatState,
    store: ChatStore,
    chatFiles: ChatFiles,
    environment: Environment,
    network: ChatPorts,
    postman: PostmanFiles?,
    chatId: String,
    name: String?,
    scope: kotlinx.coroutines.CoroutineScope,
    myUserId: String,
    myName: String,
    forwardTargets: List<Pair<String, String>>,
    onForward: ((chatId: String, title: String, items: List<io.tima.feature.chat.Forwarded>) -> Unit)?,
    group: Boolean,
    peerUser: String?,
    goneFiles: Set<String>,
    wifiFiles: Set<String>,
    shareImage: ((bytes: ByteArray, mime: String) -> Boolean)?,
    saver: (name: String, mime: String, bytes: ByteArray) -> Unit,
) {
    val photoWords = Tima.words.chat
    photoOpen?.let { opened ->
        // Все фото переписки от старых к новым: «‹», «›» и смахивание вбок листают их (2026-10-18).
        val photos = remember(state.lines, state.names) {
            state.lines.asReversed().flatMap { line ->
                val rich = line.rich ?: return@flatMap emptyList()
                val from = if (line.outgoing) myName else line.senderId?.let { state.names[it]?.name } ?: name
                rich.blocks.filterIsInstance<io.tima.domain.chat.RichBlock.Album>()
                    .flatMap { album -> album.media.mapNotNull { rich.media.getOrNull(it) } }
                    .map { io.tima.feature.chat.PhotoAt(it, line, from) }
            }
        }
        val start = photos.indexOfFirst { it.media.mediaId == opened.mediaId }.coerceAtLeast(0)
        val say: (String) -> Unit = { photoNotice = it }
        io.tima.feature.chat.PhotoViewer(
            photos = photos.ifEmpty { listOf(io.tima.feature.chat.PhotoAt(opened, ChatLine(dedupKey = "", chatId = chatId, display = MessageDisplay.SENT, text = null, outgoing = false, atMs = 0, localId = 0), null)) },
            start = start,
            notice = photoNotice,
            onClose = { photoOpen = null; photoNotice = null },
            actions = io.tima.feature.chat.PhotoActions(
                save = { p, changed ->
                    scope.launch {
                        val plain = changed?.let { jpegOf(it) } ?: chatFiles.plainOf(p.media, say)
                        plain?.let { saver(p.media.name.ifBlank { "photo.jpg" }, if (changed != null) "image/jpeg" else p.media.mime, it) }
                    }
                },
                // Удалить — сообщение, в котором фото пришло; у всех — своё и отправленное.
                deleteForMe = { p -> photoOpen = null; store.deleteForMe(p.line) },
                deleteForAll = { p -> photoOpen = null; store.deleteForAllAsked(p.line) },
                forward = if (onForward != null && forwardTargets.isNotEmpty()) { p, changed -> forwardOf = p to changed } else null,
                share = { p, changed ->
                    if (shareImage == null) {
                        say(photoWords.photoShareNone)
                    } else {
                        scope.launch {
                            val plain = changed?.let { jpegOf(it) } ?: chatFiles.plainOf(p.media, say)
                            plain?.let { if (!shareImage(it, if (changed != null) "image/jpeg" else p.media.mime)) say(photoWords.photoShareNone) }
                        }
                    }
                },
                // Поворот и редактор (заказчик 2026-10-22, ПЛАН-(ИФ) ИФ5–ИФ7).
                load = { p -> chatFiles.plainOf(p.media, say)?.let { io.tima.core.media.decodeImage(it) } },
                // Листание пропускает фото, которого нет и не будет, и ждущее Wi-Fi (заказчик 2026-10-23).
                skip = { p -> p.media.mediaId in goneFiles || p.media.mediaId in wifiFiles },
                refusal = { p ->
                    when (val no = if (group) PhotoRefusal.Group else photoRefusal(p.line, environment.edit, chatId)) {
                        null -> null
                        PhotoRefusal.Group -> photoWords.photoEditGroup
                        PhotoRefusal.NotMine -> photoWords.photoEditNotMine
                        PhotoRefusal.NotSent -> photoWords.photoEditNotSent
                        PhotoRefusal.Limit -> photoWords.photoEditLimit
                        PhotoRefusal.KeyChanged -> photoWords.photoEditKeyChanged
                    }
                },
                commit = { changed ->
                    val peer = peerUser ?: myUserId.takeIf { it.isNotEmpty() }
                    val uploads = SealedUploads({ network.media }) { id, sealed, mime -> postman?.keepSent(id, sealed, photo = mime.startsWith("image/"), voice = mime == io.tima.domain.chat.SendAttachments.VOICE_MIME) }
                    val rules = io.tima.domain.chat.CachedMediaRules(environment.settings, { network.media.rules() }, ::msNow)
                    photoEditScope.launch {
                        for ((p, bmp) in changed) {
                            val index = p.line.rich?.media?.indexOfFirst { it.mediaId == p.media.mediaId } ?: -1
                            if (index < 0) continue
                            val ready = io.tima.core.media.PhotoPrep.fit(bmp, rules.rules().photoSide)
                            val up = uploads.upload(ready.full, "image/jpeg", chatId, peer)
                            if (up == null) {
                                Journal.trouble(LogCode.FILE_SEND, "изменённое фото не загрузилось", "файл" to p.media.mediaId.take(8))
                                store.said(photoWords.sendFailed)
                                continue
                            }
                            val media = io.tima.domain.chat.OutMedia(up.first, up.second, "image/jpeg", ready.width, ready.height, ready.full.size.toLong())
                            val result = environment.edit.replaceMedia(chatId, p.line.serverId, index, media)
                            Journal.note(LogCode.FILE_SEND, "фото изменено — правка", "итог" to result::class.simpleName, "место" to index)
                            if (result is io.tima.domain.chat.EditResult.Queued) {
                                // Прежний файл у почтальона больше не нужен (ПЛАН-(ИФ) ИФ-В2).
                                network.media.drop(p.media.mediaId)
                                store.said(photoWords.photoEditSent)
                            } else {
                                network.media.drop(up.first)
                                store.said(photoWords.photoEditRefused)
                            }
                        }
                    }
                },
            ),
        )
    }
    forwardOf?.let { (p, changed) ->
        io.tima.feature.chat.ChoiceSheet(
            title = photoWords.photoForwardTitle,
            items = forwardTargets.map { io.tima.feature.chat.Choice(title = it.second) },
            empty = photoWords.photoForwardTitle,
            onCancel = { forwardOf = null },
            onPick = { i ->
                val (target, title) = forwardTargets[i]
                forwardOf = null
                scope.launch {
                    val plain = changed?.let { jpegOf(it) } ?: chatFiles.plainOf(p.media, { photoNotice = it }) ?: return@launch
                    photoOpen = null
                    Journal.note(LogCode.FILE_SEND, "переслать", "вид" to "фото", "изменено" to (changed != null))
                    onForward?.invoke(target, title, listOf(io.tima.feature.chat.Forwarded.Photo(plain, if (changed != null) "image/jpeg" else p.media.mime)))
                }
            },
        )
    }
}

/** Меню файла (заказчик 2026-10-20) и выбор, куда его переслать. */
@NonSkippableComposable
@Composable
internal fun ChatSheets.FileOverlays(
    state: ChatState,
    store: ChatStore,
    chatFiles: ChatFiles,
    scope: kotlinx.coroutines.CoroutineScope,
    forwardTargets: List<Pair<String, String>>,
    onForward: ((chatId: String, title: String, items: List<io.tima.feature.chat.Forwarded>) -> Unit)?,
    shareFile: ((bytes: ByteArray, mime: String, name: String) -> Boolean)?,
    openFile: ((bytes: ByteArray, mime: String, name: String) -> Boolean)?,
) {
    val photoWords = Tima.words.chat
    fileFor?.let { file ->
        // Меню файла (заказчик 2026-10-20): «Открыть», «Сохранить как», «Поделиться», «Переслать»,
        // «Удалить у себя» — сообщение, в котором файл. Чего платформа не умеет — пункта нет.
        val owner = state.lines.firstOrNull { l -> l.rich?.media?.any { it.mediaId == file.mediaId } == true }
        val named = file.name.ifBlank { "file" }
        // Программа (apk и подобные) — «Открыть» нет (заказчик 2026-10-24, 2а#): установщик Android считал бы,
        // что ставит TIMA, а у неё есть разрешение ставить приложения — для своего обновления. «Сохранить
        // как» и установка из «Файлов» — тогда Android спросит разрешение у «Файлов».
        val program = io.tima.domain.chat.FileKinds.ofName(named).danger == io.tima.domain.chat.FileKinds.Danger.PROGRAM ||
            file.mime == "application/vnd.android.package-archive"
        val items = buildList<Pair<String, () -> Unit>> {
            fun open() {
                scope.launch {
                    val plain = chatFiles.plainOf(file, store::said, ::open) ?: return@launch
                    val opened = openFile?.invoke(plain, file.mime, named) ?: return@launch
                    Journal.note(LogCode.FILE_STORE, "открыть", "вышло" to opened)
                    if (!opened) store.said(photoWords.fileOpenNone)
                }
            }
            if (openFile != null && !program) add(photoWords.fileOpen to { open() })
            add(photoWords.fileSaveAs to { chatFiles.saveFromChat(file) })
            fun share() {
                scope.launch {
                    val plain = chatFiles.plainOf(file, store::said, ::share) ?: return@launch
                    if (shareFile?.invoke(plain, file.mime, named) == false) store.said(photoWords.fileOpenNone)
                }
            }
            if (shareFile != null) add(photoWords.menuShare to { share() })
            if (onForward != null && forwardTargets.isNotEmpty()) add(photoWords.photoForward to { fileForward = file })
            if (owner != null) add(photoWords.menuDeleteForMe to { store.deleteForMe(owner) })
        }
        io.tima.feature.chat.ChoiceSheet(
            title = file.name.ifBlank { file.mime },
            items = items.map { (title, _) ->
                io.tima.feature.chat.Choice(title = title, about = if (program && title == photoWords.fileSaveAs) photoWords.fileProgramOwn else "")
            },
            empty = file.name,
            onCancel = { fileFor = null },
            onPick = { i ->
                fileFor = null
                items[i].second()
            },
        )
    }
    fileForward?.let { file ->
        io.tima.feature.chat.ChoiceSheet(
            title = photoWords.photoForwardTitle,
            items = forwardTargets.map { io.tima.feature.chat.Choice(title = it.second) },
            empty = photoWords.photoForwardTitle,
            onCancel = { fileForward = null },
            onPick = { i ->
                val (target, title) = forwardTargets[i]
                fileForward = null
                scope.launch {
                    val plain = chatFiles.plainOf(file, store::said, again = { fileForward = file }) ?: return@launch
                    Journal.note(LogCode.FILE_SEND, "переслать", "вид" to "файл")
                    onForward?.invoke(target, title, listOf(io.tima.feature.chat.Forwarded.File(plain, file.mime, file.name.ifBlank { "file" })))
                }
            },
        )
    }
}
