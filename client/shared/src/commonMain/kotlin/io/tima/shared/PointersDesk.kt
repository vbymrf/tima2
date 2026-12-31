package io.tima.shared

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import io.tima.domain.chat.ChatLine
import io.tima.domain.chat.common
import io.tima.feature.chat.BookView
import io.tima.feature.chat.BookViewSheet
import io.tima.feature.chat.COMMON_SECTION
import io.tima.feature.chat.SectionsScreen
import io.tima.feature.chat.orderedSections
import kotlinx.coroutines.launch

/**
 * **Указатели** — держатель темы (ПЛАН-(РК) РК2): подборка устройства, свои разделы и свой «Вид»,
 * найденные сообщения и последний переход по указателю.
 */
@Stable
internal class PointersDesk(val core: AppCore) : CoreNames by core {
    // ── Указатели (ПЛАН-(УК)): подборка устройства, свои разделы и свой «Вид» под префиксом `pointers` ──
    private val pointerListWarm = Warm(environment.picks.pointers(), emptyList())
    val pointerList get() = pointerListWarm.value
    private val pointerShelfRowsWarm = Warm(environment.pointerSections.sections(), emptyList())
    val pointerShelfRows get() = pointerShelfRowsWarm.value
    val pointerShelves get() = pointerShelfRows.filterNot { it.common }
    val pointerCommon get() = pointerShelfRows.firstOrNull { it.common }
    var pointerView by mutableStateOf(BookView())
    var pointerViewSheet by mutableStateOf(false)
    var pointerSectionsScreen by mutableStateOf(false)
    var pointerSection by mutableStateOf("")
    var pointerOpened by mutableStateOf<String?>(null)
    // Найденные сообщения указателей: ключ — «переписка/номер».
    val pointerFound = androidx.compose.runtime.mutableStateMapOf<String, io.tima.domain.chat.FoundMessage>()
    // Последний переход по указателю — «назад» вкладки повторяет его (заказчик 2026-10-21); помнится один.
    var pointerLast by mutableStateOf<io.tima.domain.chat.Pointer?>(null)

    /** Держать подписки на подборку и разделы — зовётся при создании держателя. */
    @Composable
    fun hold() {
        pointerListWarm.hold()
        pointerShelfRowsWarm.hold()
    }
}

/** Держатель указателей — один на `App`. */
@Composable
internal fun rememberPointersDesk(core: AppCore): PointersDesk {
    val desk = remember(core) { PointersDesk(core) }
    desk.hold()
    return desk
}

/** «Вид» указателей читается из настроек устройства. */
@Composable
internal fun PointersDesk.Effects() {
    LaunchedEffect(environment) {
        environment.settings.all().collect { pointerView = BookView.from(it, BookView.POINTERS) }
    }
}

/**
 * Подокно «Вид» указателей с их журналом.
 *
 * Сущности указателей, строка сообщения и переход по указателю пока приходят параметрами: они считаются в
 * `App` из книги, Социума и переходов (ПЛАН-(РК), правило 6).
 *
 * @return `true` — окно на экране, и корень дальше не рисуется.
 */
@Composable
internal fun PointersDesk.ViewOverlay(
    pointerEntities: List<io.tima.feature.chat.PointerEntity>,
    pointerLineOf: (io.tima.domain.chat.Pointer) -> ChatLine,
    lookUpPointers: (List<io.tima.domain.chat.Pointer>) -> Unit,
    openPointer: (io.tima.domain.chat.Pointer) -> Unit,
    pointerAuthorOf: (ChatLine) -> String?,
    place: String,
): Boolean {
    if (pointerViewSheet) {
        BookViewSheet(
            view = pointerView,
            onChange = { changed ->
                pointerView = changed
                scope.launch { changed.save(environment.settings, BookView.POINTERS) }
            },
            onClose = { pointerViewSheet = false },
            onSections = {
                pointerViewSheet = false
                pointerSectionsScreen = true
            },
            forPeople = false,
            pointersLedger = { mod ->
                LaunchedEffect(pointerList) { lookUpPointers(pointerList) }
                io.tima.feature.chat.PointersLedgerPage(
                    entities = pointerEntities,
                    sections = pointerShelves,
                    common = pointerCommon,
                    lineOf = pointerLineOf,
                    onMove = { list, to -> scope.launch { environment.picks.moveTo(list, to) } },
                    onRemove = { list -> scope.launch { environment.picks.remove(list) } },
                    onJump = openPointer,
                    modifier = mod,
                    authorOf = pointerAuthorOf,
                )
            },
        )
        ScreenMarks(place, PopupCode.POINTER_VIEW)
        return true
    }
    return false
}

/**
 * Управление разделами указателей.
 *
 * @return `true` — окно на экране, и корень дальше не рисуется.
 */
@Composable
internal fun PointersDesk.SectionsOverlay(commonName: String, place: String): Boolean {
    // Разделы указателей — тот же экран, третий набор (ПЛАН-(УК) УК2).
    if (pointerSectionsScreen) {
        val shelves = environment.pointerSections
        SectionsScreen(
            sections = pointerShelves,
            countOf = { key -> pointerList.count { it.sectionId.ifEmpty { COMMON_SECTION } == key } },
            onAdd = { name, icon -> scope.launch { shelves.add(name.trim(), icon) } },
            onRename = { id, name, icon -> scope.launch { shelves.rename(id, name.trim(), icon) } },
            onMove = { id, up ->
                val list = orderedSections(pointerShelves, pointerCommon, commonName)
                val at = list.indexOfFirst { it.id == id }
                val to = if (up) at - 1 else at + 1
                if (at >= 0 && to in list.indices) {
                    val moved = list.toMutableList().apply { add(to, removeAt(at)) }
                    scope.launch {
                        if (pointerCommon == null && moved.last().id != COMMON_SECTION) shelves.setCommon(commonName, 0)
                        moved.forEachIndexed { place, section -> shelves.place(section.id, place) }
                    }
                }
            },
            onRemove = { id ->
                scope.launch { shelves.remove(id) }
                if (pointerSection == id) pointerSection = ""
            },
            onBack = { pointerSectionsScreen = false },
            forPeople = false,
            forPointers = true,
            common = pointerCommon,
            onRenameCommon = { name, icon -> scope.launch { shelves.setCommon(name.trim(), icon) } },
        )
        ScreenMarks(place, PopupCode.POINTER_SECTIONS)
        return true
    }
    return false
}
