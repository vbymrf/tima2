package io.tima.shared

import androidx.compose.runtime.Composable
import androidx.compose.runtime.NonSkippableComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import io.tima.core.diag.Journal
import io.tima.core.diag.LogCode
import io.tima.core.ui.Tima
import io.tima.core.ui.words
import io.tima.domain.chat.GroupKind
import io.tima.domain.chat.PersonLook
import io.tima.domain.chat.line
import io.tima.feature.chat.ChatState
import io.tima.feature.chat.ChatStore
import io.tima.feature.shell.notice
import kotlinx.coroutines.launch

/*
 * Редактор сообщений поверх переписки. Вынесен из `Chat` (ПЛАН-(РК) РК10) без изменения поведения.
 */

/** Редактор сообщений поверх переписки (Решения §10) с листами «Ответ», «Подборка» и «Подкладка». */
@NonSkippableComposable
@Composable
internal fun ChatEditorOverlay(
    state: ChatState,
    store: ChatStore,
    environment: Environment,
    network: ChatPorts,
    desktop: Boolean,
    chatId: String,
    name: String?,
    scope: kotlinx.coroutines.CoroutineScope,
    authorLook: PersonLook,
    kind: GroupKind?,
    community: String?,
    setSuper: (suspend (Long) -> Boolean)?,
    group: Boolean,
    peerUser: String?,
) {
    // Редактор поверх переписки (Решения §10). Модель живёт, пока окно открыто: закрыли — документ
    // ушёл черновиком в store, следующее открытие начнёт историю заново.
    if (state.editorOpen) {
        // Правка своего сообщения (ряд, виджет) — документ исходного; иначе собранный черновик.
        val editingDoc = remember { state.editDoc != null }
        val cw = Tima.words.chat
        val editorModel = remember { io.tima.feature.chat.EditorModel(state.editDoc ?: state.composed ?: io.tima.domain.chat.ComposedDoc(), io.tima.core.encryption.TypedOverQuickMarkdown) }
        val ew = Tima.words.editor
        // Заголовок пункта, которым подборка или подкладка встаёт в список (2026-10-21).
        val refItemWord = Tima.words.chat.refItem
        var editorNotice by remember { mutableStateOf<String?>(null) }
        var editorChoice by remember { mutableStateOf<String?>(null) }
        fun put(widget: io.tima.domain.chat.ComposedWidget) = editorModel.insert(io.tima.domain.chat.ComposedItem.Widget(widget))
        // «Вставка» — общей частью с комментариями (EditorInsert.kt, заказчик 2026-11-30); своё у переписки — ответ,
        // подборка, подкладка, правка и уровни.
        val editorUploads = remember { SealedUploads({ network.media }) }
        val insert = rememberEditorInsert(editorModel, scope, editorUploads) { editorNotice = it }
        val replyLines = remember(state.lines) { state.lines.filter { !it.outgoing && it.serverId > 0 }.take(30) }
        val pickList = remember(editorChoice) {
            if (editorChoice == "picks" || editorChoice == "underlay") environment.picks.list(io.tima.domain.chat.MessagePicks.levelOf(chatId, group, community)) else emptyList()
        }
        // Ответ и вставленное в просмотре — как в ленте (заказчик 2026-10-20).
        io.tima.feature.chat.ChatLooks(state, name ?: "Без имени", authorLook) {
        io.tima.feature.chat.EditorScreen(
            model = editorModel,
            // Правка уходит уровнем исходного — уровень не выбирается.
            levels = if (editingDoc) emptyList() else kind?.circles?.filter { setSuper != null || it != io.tima.domain.chat.MessageCircle.Everyone } ?: listOf(io.tima.domain.chat.MessageCircle.Secret),
            title = if (editingDoc) Tima.words.chat.editing else null,
            defaultLevel = state.level,
            preview = io.tima.core.encryption.ComposedBodiesOverKodium::preview,
            problems = io.tima.core.encryption.ComposedBodiesOverKodium::problems,
            onBack = { doc ->
                if (editingDoc) {
                    store.editorEditCancelled()
                    Journal.note(LogCode.EDITOR, "правка отменена")
                } else {
                    store.editorBack(doc)
                    Journal.note(LogCode.EDITOR, "закрыт", "рядов" to doc.rows)
                }
            },
            onDraft = store::editorDraft,
            onSend = send@{ doc ->
                if (editingDoc) {
                    when (val r = store.editorEditSend(doc)) {
                        io.tima.domain.chat.EditResult.Structure -> editorNotice = cw.editStructure
                        io.tima.domain.chat.EditResult.Empty -> editorNotice = cw.editImpossible
                        is io.tima.domain.chat.EditResult.TooLarge -> editorNotice = cw.editImpossible
                        is io.tima.domain.chat.EditResult.Queued -> Journal.note(LogCode.EDITOR, "правка отправлена", "рядов" to doc.rows)
                        null -> Unit
                        else -> Journal.note(LogCode.EDITOR, "правка", "исход" to r::class.simpleName.orEmpty())
                    }
                    return@send
                }
                scope.launch {
                    // Метки без своего видео не уходят, картинки в ячейках — под ширину ячейки (EditorInsert.fit).
                    val fitted = insert.fit(doc)
                    when (val result = store.sendComposed(fitted)) {
                        is io.tima.domain.chat.ComposedResult.Queued, is io.tima.domain.chat.ComposedResult.ContinuationFirst ->
                            Journal.note(LogCode.EDITOR, "отправлено", *composedFacts(fitted), "продолжение" to (result is io.tima.domain.chat.ComposedResult.ContinuationFirst))
                        is io.tima.domain.chat.ComposedResult.Invalid ->
                            Journal.trouble(LogCode.EDITOR_REFUSED, "не отправлено", "правила" to result.problems.size, *composedFacts(fitted))
                        is io.tima.domain.chat.ComposedResult.TableTooWide ->
                            Journal.trouble(LogCode.EDITOR_REFUSED, "не отправлено", "таблица" to "больше ${result.maxColumns} столбцов")
                        else -> Unit
                    }
                }
            },
            notice = editorNotice,
            desktop = desktop,
            // Перетащили файлы (ПК): картинка — в сообщение; прочее — отдельным сообщением вне пузыря (Решения §2).
            onFiles = { files ->
                for (f in files) {
                    when {
                        f.mime.startsWith("image/") -> insert.insertPicture(io.tima.core.media.PickedImage(f.bytes, f.mime))
                        group -> editorNotice = ew.filesByLink
                        else -> { store.sendFile(f.bytes, f.mime, f.name); editorNotice = ew.fileSentApart(f.name) }
                    }
                }
            },
            // Раздел «Вставка» (Решения §10.4): виджет встаёт после куска, где курсор.
            onButton = { key ->
                editorNotice = null
                when (key) {
                    "reply", "picks", "underlay" -> { editorChoice = key; true }
                    else -> insert.onButton(key)
                }
            },
        )
        }
        EditorInsertSheets(insert, editorModel, environment, scope) { editorNotice = it }
        when (editorChoice) {
            "reply" -> io.tima.feature.chat.ChoiceSheet(
                place = io.tima.core.ui.TextPlace.MESSAGES,
                title = ew.replyTitle,
                items = replyLines.map { line ->
                    io.tima.feature.chat.Choice(
                        title = line.senderId?.let { state.names[it]?.name } ?: name.orEmpty(),
                        about = line.text.orEmpty(),
                    )
                },
                empty = ew.replyEmpty,
                onCancel = { editorChoice = null },
                onPick = { i ->
                    val line = replyLines[i]
                    editorChoice = null
                    put(
                        io.tima.domain.chat.ComposedWidget.Reply(
                            io.tima.domain.chat.ReplyTarget(if (group) "group" else "personal", chatId, line.serverId, line.senderId ?: peerUser.orEmpty()),
                        ),
                    )
                },
            )
            // Подкладка (Решения §11.3): из подборки — ссылкой; в группе — ещё и новое продолжение своего уровня.
            // Подкладка (ADR-0050 §1): несколько сообщений целиком в конец, вне пузыря; «Списком» — список
            // подборок по строке; в группе — ещё и новое продолжение своего уровня.
            "underlay" -> io.tima.feature.chat.ManyChoiceSheet(
                place = io.tima.core.ui.TextPlace.MESSAGES,
                title = ew.button("underlay"),
                items = pickList.map { pick ->
                    val here = if (pick.chatId == chatId) state.lines.firstOrNull { it.serverId == pick.serverId } else null
                    io.tima.feature.chat.Choice(title = here?.text ?: ew.pickElsewhere(pick.serverId))
                },
                empty = ew.picksEmpty,
                max = io.tima.domain.chat.MessagePicks.UNDERLAY_MAX,
                maxList = io.tima.domain.chat.MessagePicks.MAX,
                asList = ew.asList,
                insert = ew.insertPicked,
                picked = ew::pickedOf,
                head = if (group) io.tima.feature.chat.Choice(ew.underlayNew, ew.underlayNewAbout) else null,
                onHead = {
                    editorChoice = null
                    // Закрытая часть — уровнем выше открытого: по умолчанию «по разрешению» (3).
                    val levels = kind?.circles?.filter { setSuper != null || it != io.tima.domain.chat.MessageCircle.Everyone }?.map { it.level }.orEmpty()
                    editorModel.addContinuation(if (3 in levels) 3 else levels.maxOrNull() ?: 2)
                },
                onCancel = { editorChoice = null },
                onPick = { indices, asList ->
                    editorChoice = null
                    val picked = indices.map { pickList[it] }
                    fun refKind(pick: io.tima.domain.chat.Pick) = if (pick.chatId == chatId && !group) "personal" else "group"
                    // Несколько сообщений — по одной строке у каждого; одно — целиком (заказчик 2026-10-20).
                    val lines = if (picked.size > 1) 1 else 0
                    if (asList) {
                        // «Списком» (заказчик 2026-10-20): пункт на сообщение без заголовка — получатель
                        // покажет имя владельца или «Сообщение»; под ним сообщение. Подкладку в пункт
                        // разметка не кладёт (MarkupRules, ADR-0050) — пока в пункте подборка.
                        val items = picked.map { pick ->
                            io.tima.domain.chat.ComposedListItem(
                                1, refItemWord,
                                widgets = listOf(io.tima.domain.chat.ComposedWidget.Quoted(refKind(pick), pick.chatId, pick.serverId, author = false, lines = maxOf(lines, 1))),
                            )
                        }
                        editorModel.insert(io.tima.domain.chat.ComposedItem.ItemList(items))
                    } else {
                        // На строку курсора, как любой виджет (заказчик 2026-10-21); несколько — друг под другом.
                        for (pick in picked) {
                            editorModel.insert(
                                io.tima.domain.chat.ComposedItem.Widget(io.tima.domain.chat.ComposedWidget.Underlay(refKind(pick), pick.chatId, pick.serverId, lines = lines)),
                            )
                        }
                    }
                    Journal.note(LogCode.PICKS, "подкладка", "сообщений" to picked.size, "списком" to asList)
                },
            )
            // Подборка — одно или несколько сообщений (заказчик 2026-10-21: «вернуть возможность вставлять
            // несколько Подборок»); несколько встают списком — пункт «Сообщение», под ним подборка.
            "picks" -> io.tima.feature.chat.ManyChoiceSheet(
                place = io.tima.core.ui.TextPlace.MESSAGES,
                title = ew.picksTitle,
                items = pickList.map { pick ->
                    val here = if (pick.chatId == chatId) state.lines.firstOrNull { it.serverId == pick.serverId } else null
                    io.tima.feature.chat.Choice(title = here?.text ?: ew.pickElsewhere(pick.serverId))
                },
                empty = ew.picksEmpty,
                max = io.tima.domain.chat.MessagePicks.MAX,
                maxList = io.tima.domain.chat.MessagePicks.MAX,
                asList = "",
                insert = ew.insertPicked,
                picked = ew::pickedOf,
                onCancel = { editorChoice = null },
                onPick = { indices, _ ->
                    editorChoice = null
                    // Вид ссылки — по переписке, где сообщение лежит: своя группа — `group`, иначе личная.
                    fun quotedOf(pick: io.tima.domain.chat.Pick): io.tima.domain.chat.ComposedWidget.Quoted {
                        val kind = if (pick.chatId == chatId && group) "group" else if (pick.chatId == chatId) "personal" else "group"
                        return io.tima.domain.chat.ComposedWidget.Quoted(kind, pick.chatId, pick.serverId)
                    }
                    val picked = indices.map { pickList[it] }
                    if (picked.size == 1) {
                        put(quotedOf(picked.single()))
                    } else {
                        val items = picked.map { pick ->
                            io.tima.domain.chat.ComposedListItem(1, refItemWord, widgets = listOf(quotedOf(pick).copy(author = false, lines = 1)))
                        }
                        editorModel.insert(io.tima.domain.chat.ComposedItem.ItemList(items))
                    }
                    Journal.note(LogCode.PICKS, "вставлено", "сообщений" to picked.size, "уровень" to io.tima.domain.chat.MessagePicks.levelOf(chatId, group, community).substringBefore(':'), "в подборке" to pickList.size)
                },
            )
        }
    }
}
