package io.tima.shared

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.NonSkippableComposable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import io.tima.core.diag.Journal
import io.tima.core.diag.LogCode
import io.tima.core.ui.Tima
import io.tima.core.ui.words
import io.tima.domain.chat.ChatLine
import io.tima.domain.chat.MessageDisplay
import io.tima.domain.chat.PersonLook
import io.tima.domain.chat.Section
import io.tima.domain.chat.letter
import io.tima.domain.chat.line
import io.tima.feature.chat.ChatMenuSheet
import io.tima.feature.chat.ChatState
import io.tima.feature.chat.ChatStore
import io.tima.feature.chat.CommentsScreen
import io.tima.feature.chat.CommentsState
import io.tima.feature.chat.FailedMessageSheet
import io.tima.feature.chat.MessageMenuSheet
import io.tima.feature.chat.MyColorSheet
import kotlinx.coroutines.launch

/*
 * Листы поверх ленты переписки: их состояние и они сами — меню сообщения и переписки, неотправленное,
 * выбор нескольких сообщений, закреплённое, ветка. Вынесены из `Chat` (ПЛАН-(РК) РК10) без изменения поведения.
 */

/**
 * Меню переписки и выбор закреплённого.
 *
 * Отдельным держателем из-за времени жизни: это состояние создаётся выше открытой ветки и её переживает,
 * а листы ([ChatSheets]) создаются ниже и после ветки начинаются заново. Так было, пока всё это лежало
 * переменными в `Chat`, и так осталось (ПЛАН-(РК) РК10).
 */
@Stable
internal class ChatMenus {
    var chatMenu by mutableStateOf(false)
    // Закреплённые группой (ПЛАН-(СЦ) СЦ12): окно выбора при уже закреплённом и подокно «Удалить часть».
    var pinChoice by mutableStateOf<ChatLine?>(null)
    var pinsChoosing by mutableStateOf(false)
}

/**
 * Выбранные сообщения (заказчик 2026-10-19) — свои у каждой переписки: держатель создаётся заново, когда
 * экран переходит к другой переписке.
 */
@Stable
internal class ChatPicked {
    var chosenLines by mutableStateOf<List<ChatLine>>(emptyList())
    val chooseToggle: (ChatLine) -> Unit = { line ->
        chosenLines = if (chosenLines.any { it.dedupKey == line.dedupKey }) chosenLines.filterNot { it.dedupKey == line.dedupKey } else chosenLines + line
    }
}

/**
 * **Листы поверх ленты переписки** — какое сообщение, фото или файл сейчас открыто (ПЛАН-(РК) РК10).
 *
 * ── ЗАЧЕМ ────────────────────────────────────────────────────────────────────
 *
 * Функция `Chat` набрала 37 952 байта кода — 58 % предела метода Java: каждый лист был написан прямо в
 * её теле, а его состояние — её переменной. Теперь состояние листов живёт здесь, а сами листы — функциями
 * этого держателя в `ChatSheets.kt`, `ChatMediaSheets.kt` и `ChatEditorSheet.kt`.
 *
 * ── ПЕРЕНОС ДОСЛОВНЫЙ ────────────────────────────────────────────────────────
 *
 * Поля называются так же, как назывались переменные `Chat`, поэтому код листов не переписывался.
 * Функции листов помечены `@NonSkippableComposable`: лист исполняется при каждой перерисовке переписки,
 * как исполнялся, пока был её куском. Часть листов читает то, чего Compose не видит, — часы в
 * «осталось до следующей попытки», — и пропуск перерисовки оставил бы на экране устаревшее.
 *
 * Меню «•••» и выбор закреплённого лежат в [ChatMenus]: у них другое время жизни. Здесь на них — только
 * те же имена, чтобы листу не приходилось знать о двух держателях.
 */
@Stable
internal class ChatSheets(private val menus: ChatMenus) {
    var chatMenu: Boolean
        get() = menus.chatMenu
        set(value) {
            menus.chatMenu = value
        }
    var pinChoice: ChatLine?
        get() = menus.pinChoice
        set(value) {
            menus.pinChoice = value
        }
    var pinsChoosing: Boolean
        get() = menus.pinsChoosing
        set(value) {
            menus.pinsChoosing = value
        }

    var failed by mutableStateOf<ChatLine?>(null)
    // Меню отправленного сообщения (Решения §11.1): на какое сообщение нажали.
    var menuFor by mutableStateOf<ChatLine?>(null)
    // Долгое нажатие — выделить часть и скопировать (Решения §11.1).
    var selectFor by mutableStateOf<ChatLine?>(null)
    // ── Вложения (Решения §2, §3, §6; ВЫБОР-РЕАЛИЗАЦИИ §11.2а) ─────────────────────
    var photoOpen by mutableStateOf<io.tima.domain.chat.RichMedia?>(null)
    // Просмотр фото: что сказать поверх фото, какое пересылается, «Поделиться» платформы.
    var photoNotice by mutableStateOf<String?>(null)
    var forwardOf by mutableStateOf<Pair<io.tima.feature.chat.PhotoAt, androidx.compose.ui.graphics.ImageBitmap?>?>(null)
    // Правка фото уходит, когда просмотр закрыт, — и может пережить сам экран переписки (ADR-0052).
    val photoEditScope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.Default)
    // Меню файла (заказчик 2026-10-20): на какой файл нажали; какой пересылается.
    var fileFor by mutableStateOf<io.tima.domain.chat.RichMedia?>(null)
    var fileForward by mutableStateOf<io.tima.domain.chat.RichMedia?>(null)
    // Одно фото — сначала в редактор фото, его «Отправить» и шлёт; «Отмена» — не отправлять (заказчик
    // 2026-10-22). Несколько — уходят сразу, как прежде. Не раскодировалось — уходит как есть: решает отправка.
    var sendDraft by mutableStateOf<SendDraft?>(null)
    var chosenDelete by mutableStateOf(false)
    var chosenForward by mutableStateOf(false)
    var myColor by mutableStateOf(false)
    var myColorTrouble by mutableStateOf<String?>(null)
}

/**
 * Открытая ветка группы — вместо переписки (ADR-0024).
 *
 * @return `true` — ветка на экране, и переписка под ней не рисуется: её листы и их состояние на это время уходят.
 */
@Composable
internal fun ChatThreadOverlay(state: ChatState, store: ChatStore, authorLook: PersonLook, myUserId: String, onThreadRoot: ((rootId: Long) -> Unit)?): Boolean {
    // Ветка открыта — показываем её вместо переписки, тем же подокном, что и комментарии
    // канала (ADR-0024: механизм один, на экране разные слова). «Назад» из ветки
    // возвращает в переписку, а не закрывает её: человек не уходил из группы.
    val someone = Tima.words.chat.someone
    // ПЛАН-(КВ), решение 13: ветка группы — то же окно комментариев, что у канала и «Описания»; вложение одно — ответ
    // на сообщение ветки (блок ответа в теле) ложится под комментарий верхнего уровня, ответ на ответ — туда же.
    var threadOpen by remember(state.thread?.rootId) { mutableStateOf(emptySet<Long>()) }
    state.thread?.let { open ->
        val nested = threadNesting(open.replies, open.rootId)
        CommentsScreen(
            state = CommentsState(
                entries = nested.top,
                replies = nested.replies,
                open = threadOpen,
                total = open.replies.size,
                replyTo = nested.byId[state.threadReply],
                level = open.root.level,
                loaded = true,
                draft = state.threadDraft,
            ),
            nameOf = { userId -> state.names[userId]?.line(authorLook) ?: someone },
            onBack = store::threadClosed,
            onDraft = store::threadDraftChanged,
            onSend = { store.threadSendPressed() },
            onReply = { entry -> store.threadReplyChanged(entry.postId) },
            onCancelReply = { store.threadReplyChanged(0) },
            onToggle = { id -> threadOpen = if (id in threadOpen) threadOpen - id else threadOpen + id },
            myId = myUserId,
            title = Tima.words.comments.comments,
            // Шапка — к сообщению, под которым ветка: ветка закрывается, переписка встаёт на корень.
            onHeader = onThreadRoot?.let { go -> { store.threadClosed(); go(open.rootId) } },
            // Сообщение ветки с фото, файлом, голосовым — оформленным, как в переписке.
            richOf = { e -> open.replies.firstOrNull { it.serverId == e.postId }?.rich },
        )
        return true
    }
    return false
}

/** Выбрано несколько сообщений: полоса действий внизу, «Удалить» и «Переслать» по выбранным. */
@NonSkippableComposable
@Composable
internal fun ChatPicked.SelectionOverlays(
    chatSheets: ChatSheets,
    store: ChatStore,
    chatFiles: ChatFiles,
    fullText: (ChatLine) -> String,
    scope: kotlinx.coroutines.CoroutineScope,
    wallSave: WallSave?,
    forwardTargets: List<Pair<String, String>>,
    onForward: ((chatId: String, title: String, items: List<io.tima.feature.chat.Forwarded>) -> Unit)?,
) {
    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
    val copiedWord = Tima.words.chat.copied
    if (chosenLines.isNotEmpty()) {
        androidx.compose.foundation.layout.Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
            io.tima.feature.chat.SelectionBar(
                count = chosenLines.size,
                onPick = if (chosenLines.any { it.serverId > 0 }) ({
                    store.pickedMany(chosenLines)
                    Journal.note(LogCode.PICKS, "добавить выбранные", "сколько" to chosenLines.size)
                    chosenLines = emptyList()
                }) else null,
                // Копируем сообщения с текстом, сохраняем только файлы и фото (заказчик 2026-10-22).
                onCopy = chosenLines.filter { filesOf(it).isEmpty() && !it.text.isNullOrBlank() }.takeIf { it.isNotEmpty() }?.let { texts ->
                    {
                        val text = texts.sortedBy { it.atMs }.map(fullText).filter(String::isNotBlank).joinToString("\n\n")
                        clipboard.setText(androidx.compose.ui.text.AnnotatedString(text))
                        store.said(copiedWord)
                        chosenLines = emptyList()
                    }
                },
                onSave = chosenLines.sortedBy { it.atMs }.flatMap(::filesOf).takeIf { it.isNotEmpty() }?.let { files ->
                    {
                        chatFiles.saveFiles(files)
                        chosenLines = emptyList()
                    }
                },
                onForward = if (onForward != null && forwardTargets.isNotEmpty()) ({ chatSheets.chosenForward = true }) else null,
                onDelete = { chatSheets.chosenDelete = true },
                onClose = { chosenLines = emptyList() },
                // «На Стену» — каждое выбранное отдельной записью; чужое личное и неотправленное — мимо.
                onToWall = wallSave?.let { ws ->
                    chosenLines.filter { ws.allowed(it) }.takeIf { it.isNotEmpty() }?.let { lines ->
                        {
                            scope.launch { ws.save(lines)?.let(store::said) }
                            chosenLines = emptyList()
                        }
                    }
                },
            )
        }
    }
    if (chatSheets.chosenDelete) {
        val cw = Tima.words.chat
        val own = chosenLines.all { it.outgoing && it.serverId > 0 }
        io.tima.feature.chat.ChoiceSheet(
            title = cw.deleteManyTitle(chosenLines.size),
            items = listOf(io.tima.feature.chat.Choice(cw.menuDeleteForMe)) +
                if (own) listOf(io.tima.feature.chat.Choice(cw.menuDeleteForAll)) else emptyList(),
            empty = cw.deleteManyTitle(chosenLines.size),
            onCancel = { chatSheets.chosenDelete = false },
            onPick = { i ->
                chatSheets.chosenDelete = false
                if (i == 0) store.deleteForMeMany(chosenLines) else store.deleteForAllManyAsked(chosenLines)
                chosenLines = emptyList()
            },
        )
    }
    if (chatSheets.chosenForward) {
        val cw = Tima.words.chat
        io.tima.feature.chat.ChoiceSheet(
            title = cw.photoForwardTitle,
            items = forwardTargets.map { io.tima.feature.chat.Choice(title = it.second) },
            empty = cw.photoForwardTitle,
            onCancel = { chatSheets.chosenForward = false },
            onPick = { i ->
                val (target, title) = forwardTargets[i]
                chatSheets.chosenForward = false
                val lines = chosenLines.sortedBy { it.atMs }
                chosenLines = emptyList()
                scope.launch {
                    // Фото — файлом от почтальона, остальное — знаками или документом редактора.
                    val items = lines.flatMap { line ->
                        val rich = line.rich
                        val photos = rich?.blocks?.filterIsInstance<io.tima.domain.chat.RichBlock.Album>()
                            ?.flatMap { a -> a.media.mapNotNull { rich.media.getOrNull(it) } }.orEmpty()
                        if (photos.isNotEmpty()) {
                            photos.mapNotNull { m -> chatFiles.plainOf(m, store::said)?.let { io.tima.feature.chat.Forwarded.Photo(it, m.mime) } }
                        } else {
                            listOfNotNull(store.forwardOf(line))
                        }
                    }
                    if (items.isEmpty()) {
                        store.said(cw.forwardNothing)
                    } else {
                        Journal.note(LogCode.FILE_SEND, "переслать", "сколько" to items.size)
                        onForward?.invoke(target, title, items)
                    }
                }
            },
        )
    }
}

/** Подокно неотправленного: причина, повтор, удаление, отчёт о проблеме. */
@NonSkippableComposable
@Composable
internal fun ChatSheets.FailedOverlay(
    store: ChatStore,
    onReportFailed: ((reason: String?, waiting: Boolean) -> Unit)?,
) {
    // Подокно неотправленного — ПОСЛЕ экрана переписки: что позже в композиции, то сверху.
    failed?.let { line ->
        val waiting = line.display == MessageDisplay.PENDING
        FailedMessageSheet(
            text = line.text,
            reason = line.failReason,
            onDelete = { store.deleteUnsent(line.dedupKey); failed = null },
            onReport = onReportFailed?.let { report -> { report(line.failReason, waiting); failed = null } },
            onClose = { failed = null },
            waiting = waiting,
            attempts = line.attempts,
            // Сколько осталось до следующей попытки; срока нет — очередь возьмётся ближайшим
            // проходом, и это честнее выдуманных секунд.
            secondsLeft = if (line.nextAttemptAtMs > 0) {
                ((line.nextAttemptAtMs - msNow()) / 1000).coerceAtLeast(0).toInt()
            } else {
                0
            },
            // Повтор — только у отказанного: ждущее очередь повторяет сама.
            onRetry = if (waiting) null else ({ store.retryDead(line.dedupKey); failed = null }),
        )
    }
}

/** «Скопировать текст»: выделить часть или скопировать всё. */
@NonSkippableComposable
@Composable
internal fun ChatSheets.SelectOverlay(store: ChatStore, fullText: (ChatLine) -> String) {
    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
    val copiedWord = Tima.words.chat.copied
    selectFor?.let { line ->
        // Целиком — со ссылками, вставленным и подкладкой (заказчик 2026-10-22).
        val text = fullText(line)
        io.tima.feature.chat.SelectSheet(
            text = text,
            onCopyAll = {
                clipboard.setText(androidx.compose.ui.text.AnnotatedString(text))
                store.said(copiedWord)
                selectFor = null
            },
            onClose = { selectFor = null },
        )
    }
}

/** Сообщение, показанное одним, — по ссылке из вставленного или подкладки (Решения §11.3–§11.4). */
@NonSkippableComposable
@Composable
internal fun ChatPeekOverlay(
    state: ChatState,
    store: ChatStore,
    chatId: String,
    authorLook: PersonLook,
    onOpenChat: ((String) -> Unit)?,
) {
    state.peek?.let { found ->
        val other = (found as? io.tima.domain.chat.FoundMessage.Found)?.line?.chatId?.takeIf { it != chatId }
        io.tima.feature.chat.PeekSheet(
            found = found,
            onClose = store::peekClosed,
            onOpenChat = if (other != null && onOpenChat != null) { { store.peekClosed(); onOpenChat(other) } } else null,
            author = (found as? io.tima.domain.chat.FoundMessage.Found)?.line?.senderId?.let { state.names[it]?.line(authorLook) },
        )
    }
}

/** Меню сообщения (Решения §11.1): ответ, правка, удаление, копия, подборка, Стена, закрепление. */
@NonSkippableComposable
@Composable
internal fun ChatSheets.MessageMenuOverlay(
    state: ChatState,
    store: ChatStore,
    chatFiles: ChatFiles,
    chatId: String,
    scope: kotlinx.coroutines.CoroutineScope,
    community: String?,
    wallSave: WallSave?,
    pins: io.tima.domain.chat.ChatPins?,
    group: Boolean,
    shareOut: io.tima.core.contacts.Invite,
) {
    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
    val copiedWord = Tima.words.chat.copied
    menuFor?.let { line ->
        val text = line.text
        val close = { menuFor = null }
        MessageMenuSheet(
            text = text?.take(160),
            own = line.outgoing,
            onClose = close,
            // Ответ — блок первым в разметке тела: ссылка зашифрована вместе с текстом.
            onReply = { store.replyStarted(line); close() },
            onEdit = if (line.edits < io.tima.domain.chat.EditMessage.MAX_EDITS) {
                { store.editStarted(line); close() }
            } else {
                null
            },
            onDeleteForMe = { store.deleteForMe(line); close() },
            onDeleteForAll = { store.deleteForAllAsked(line); close() },
            // Наружу — текст без знаков (Решения §11.5). Нечем поделиться (ПК) — копия в буфер.
            onShare = text?.let { t ->
                {
                    if (!shareOut.share(t)) {
                        clipboard.setText(androidx.compose.ui.text.AnnotatedString(t))
                        store.said(copiedWord)
                    }
                    close()
                }
            },
            // «Скопировать текст» — окно: выделить часть или скопировать всё (заказчик 2026-10-19:
            // прежнее долгое нажатие переехало сюда).
            // У файлов и фото — «Сохранить как» вместо «Скопировать текст» (заказчик 2026-10-22).
            onCopy = text?.takeIf { filesOf(line).isEmpty() }?.let { { selectFor = line; close() } },
            onSave = filesOf(line).takeIf { it.isNotEmpty() }?.let { files -> { chatFiles.saveFiles(files); close() } },
            onPick = {
                store.picked(line)
                Journal.note(LogCode.PICKS, "добавить", "уровень" to io.tima.domain.chat.MessagePicks.levelOf(chatId, group, community).substringBefore(':'))
                close()
            },
            onSaveToWall = wallSave?.takeIf { it.allowed(line) }?.let { ws -> { scope.launch { ws.save(listOf(line))?.let(store::said) }; close() } },
            saveToWallNote = wallSave?.note,
            saveToWallDanger = wallSave?.copy == true,
            // Закрепить и открепить (ПЛАН-(ЗО) ЗО3): у кого право и у отправленного.
            // Закреплённые группой (ПЛАН-(СЦ) СЦ12): «Открепить» убирает только это сообщение; «Закрепить», когда уже
            // закреплено, — окно выбора «Добавить · Заменить · Удалить все · Удалить часть · Отмена».
            onPin = if (pins != null && state.pinMay && line.serverId > 0) {
                {
                    val already = line.serverId in state.pinnedIds || state.pinned == line.serverId
                    when {
                        already -> store.pinRemove(listOf(line.serverId))
                        state.pinnedIds.isEmpty() && state.pinned == 0L -> store.pin(line)
                        else -> pinChoice = line
                    }
                    close()
                }
            } else {
                null
            },
            pinned = state.pinned == line.serverId || line.serverId in state.pinnedIds,
        )
    }
}

/** Закреплённые группой (ПЛАН-(СЦ) СЦ12): выбор «Добавить · Заменить · Удалить» и подокно «Удалить часть». */
@NonSkippableComposable
@Composable
internal fun ChatSheets.PinOverlays(state: ChatState, store: ChatStore) {
    pinChoice?.let { line ->
        io.tima.feature.chat.PinChoice(
            full = state.pinnedIds.size >= io.tima.domain.chat.PinBoard.MAX,
            onAdd = { store.pinAdd(line, replace = false); pinChoice = null },
            onReplace = { store.pinAdd(line, replace = true); pinChoice = null },
            onClear = { store.unpin(); pinChoice = null },
            onSome = { pinChoice = null; pinsChoosing = true },
            onCancel = { pinChoice = null },
        )
    }
    if (pinsChoosing && state.pinnedIds.isNotEmpty()) {
        io.tima.feature.chat.PinsSheet(
            title = state.pinTitle,
            items = state.pinnedIds.map { id -> id to state.lines.firstOrNull { it.serverId == id }?.takeUnless { it.deleted }?.text },
            may = state.pinMay,
            onOpen = { pinsChoosing = false },
            onRemove = { ids -> store.pinRemove(ids); pinsChoosing = false },
            onClear = { store.unpin(); pinsChoosing = false },
            onRename = store::pinRename,
            onClose = { pinsChoosing = false },
            startChoosing = true,
        )
    }
}

/** Меню «•••» переписки — группы и личной — и выбор своего цвета в группе. */
@NonSkippableComposable
@Composable
internal fun ChatSheets.ChatMenuOverlays(
    state: ChatState,
    liveStates: LiveStates?,
    chatId: String,
    shelves: List<Section>,
    onMoveToShelf: ((chatId: String, sectionId: String) -> Unit)?,
    currentShelf: String,
    hues: Map<String, Int>,
    myUserId: String,
    myName: String,
    onMyColor: ((chatId: String, hue: Int?, done: (String?) -> Unit) -> Unit)?,
    onVideoCall: (() -> Unit)?,
    bookSections: List<Section>,
    currentBookSection: String,
    onMoveToBookSection: ((chatId: String, sectionId: String) -> Unit)?,
    onGroupCall: (() -> Unit)?,
    group: Boolean,
    mutedNow: Set<String>,
) {
    if (chatMenu && group && onMoveToShelf != null) {
        ChatMenuSheet(
            sections = shelves,
            currentSection = currentShelf,
            onMoveTo = { sectionId -> onMoveToShelf(chatId, sectionId) },
            onClose = { chatMenu = false },
            // «Доступность» и «Участники» переехали на страницу сущности (ПЛАН-(СЦ) §1.6, 4; §1.7, 2).
            circlesShown = null,
            onCircles = null,
            onMembers = null,
            group = true,
            onMyColor = if (onMyColor != null) { { myColor = true } } else null,
            onGroupCall = onGroupCall,
            notifyOff = liveStates?.let { "group:$chatId" in mutedNow },
            onNotifyOff = liveStates?.let { l -> { off: Boolean -> l.mute("group", chatId, off) } },
        )
    }
    if (myColor && group && onMyColor != null) {
        // Занятые — буквой того, кто взял; свой номер в занятые не идёт.
        MyColorSheet(
            mine = hues[myUserId],
            taken = hues.filterKeys { it != myUserId }.entries.associate { (who, hue) ->
                hue to (state.names[who]?.letter() ?: "•")
            },
            members = maxOf(state.names.size + 1, hues.size),
            author = myName,
            letter = myName.firstOrNull { it.isLetterOrDigit() }?.uppercase() ?: "+",
            onPick = { hue -> onMyColor(chatId, hue) { myColorTrouble = it } },
            onReset = { onMyColor(chatId, null) { myColorTrouble = it } },
            onClose = { myColor = false; myColorTrouble = null },
            trouble = myColorTrouble,
        )
    }
    // Личная переписка: тот же лист, набор — разделы книги, без доступности и участников.
    if (chatMenu && !group && onMoveToBookSection != null) {
        ChatMenuSheet(
            sections = bookSections,
            currentSection = currentBookSection,
            onMoveTo = { sectionId -> onMoveToBookSection(chatId, sectionId) },
            onClose = { chatMenu = false },
            onVideoCall = onVideoCall,
            onGroupCall = onGroupCall,
            group = false,
            notifyOff = liveStates?.let { "chat:$chatId" in mutedNow },
            onNotifyOff = liveStates?.let { l -> { off: Boolean -> l.mute("chat", chatId, off) } },
        )
    }
}
