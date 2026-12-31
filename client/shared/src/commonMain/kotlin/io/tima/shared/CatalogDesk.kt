package io.tima.shared

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import io.tima.domain.chat.common
import io.tima.feature.chat.BookView
import io.tima.feature.chat.BookViewSheet
import io.tima.feature.chat.COMMON_SECTION
import io.tima.feature.chat.SectionsScreen
import io.tima.feature.chat.orderedSections
import kotlinx.coroutines.launch

/**
 * **Разделы каталога сообществ** — держатель темы (ПЛАН-(РК) РК2): набор разделов, свой «Вид» каталога
 * Социума, выбранный раздел и свёрнутые разделы гармошки.
 */
@Stable
internal class CatalogDesk(val core: AppCore) : CoreNames by core {
    /** Разделы набора сообществ — поток из базы, читают каталог Социума, меню чата и мастер. */
    private val communityRowsWarm = Warm(environment.communitySections.sections(), emptyList())
    val communityRows get() = communityRowsWarm.value
    /** Обычные разделы набора сообществ и отдельно «Общий» — как у книги. */
    val communityShelves get() = communityRows.filterNot { it.common }
    val communityCommon get() = communityRows.firstOrNull { it.common }
    // ── «Вид» набора сообществ: каталог Социума (решение заказчика 2026-09-18) ──
    // Свой вид под своим префиксом настроек: у набора сообществ свои разделы, и как их
    // показывать — тоже своё. Читается тем же потоком настроек, что и вид книги.
    // В памяти — сразу, в настройки — следом: `save` пишет шесть ключей по одному, и вид,
    // выведенный из настроек на полпути, затирал бы второе нажатие первым (так и вышло на
    // Redmi 2026-09-18: «Папки» не удержались после «Ярлычков»).
    var communityView by mutableStateOf(BookView())
    var communityViewSheet by mutableStateOf(false)
    var communitySectionsScreen by mutableStateOf(false)
    /** Выбранный раздел в каталоге и свёрнутые разделы гармошки. */
    var catalogSection by mutableStateOf("")
    var catalogCollapsed by mutableStateOf(setOf<String>())

    /** Держать подписку на разделы — зовётся при создании держателя. */
    @Composable
    fun hold() {
        communityRowsWarm.hold()
    }
}

/** Держатель разделов каталога — один на `App`. */
@Composable
internal fun rememberCatalogDesk(core: AppCore): CatalogDesk {
    val desk = remember(core) { CatalogDesk(core) }
    desk.hold()
    return desk
}

/** «Вид» каталога читается из настроек устройства. */
@Composable
internal fun CatalogDesk.Effects() {
    LaunchedEffect(environment) {
        environment.settings.all().collect { communityView = BookView.from(it, BookView.COMMUNITY) }
    }
}

/**
 * Управление набором разделов сообществ — тот же экран, что у книги, другой набор.
 *
 * @return `true` — окно на экране, и корень дальше не рисуется.
 */
@Composable
internal fun CatalogDesk.SectionsOverlay(chatsDesk: ChatsDesk, commonName: String, place: String): Boolean {
    // Управление набором сообществ — тот же экран, что у книги, другой набор.
    if (communitySectionsScreen) {
        val shelves = environment.communitySections
        SectionsScreen(
            sections = communityShelves,
            // «Общий» приходит своим ключом, а у групп он — ПУСТОЙ раздел: переводим.
            countOf = { key ->
                val id = if (key == COMMON_SECTION) "" else key
                chatsDesk.listState.groups.count { it.sectionId == id }
            },
            onAdd = { name, icon -> scope.launch { shelves.add(name.trim(), icon) } },
            onRename = { id, name, icon -> scope.launch { shelves.rename(id, name.trim(), icon) } },
            onMove = { id, up ->
                // Ровно как у книги (`BookStore.moveSection`): «Общий» стоит в общем
                // порядке, места проставляются всему списку заново, а его строка заводится
                // только если после перестановки он перестал быть последним.
                val list = orderedSections(communityShelves, communityCommon, commonName)
                val at = list.indexOfFirst { it.id == id }
                val to = if (up) at - 1 else at + 1
                if (at >= 0 && to in list.indices) {
                    val moved = list.toMutableList().apply { add(to, removeAt(at)) }
                    scope.launch {
                        if (communityCommon == null && moved.last().id != COMMON_SECTION) {
                            shelves.setCommon(commonName, 0)
                        }
                        moved.forEachIndexed { place, section -> shelves.place(section.id, place) }
                    }
                }
            },
            onRemove = { id ->
                scope.launch { shelves.remove(id) }
                if (catalogSection == id) catalogSection = ""
            },
            onBack = { communitySectionsScreen = false },
            // Набор про сообщества: на полках группы, а не люди, и слова экрана — их.
            forPeople = false,
            common = communityCommon,
            onRenameCommon = { name, icon -> scope.launch { shelves.setCommon(name.trim(), icon) } },
        )
        ScreenMarks(place, PopupCode.COMMUNITY_SECTIONS)
        return true
    }
    return false
}

/**
 * Подокно «Вид» каталога сообществ.
 *
 * @return `true` — окно на экране, и корень дальше не рисуется.
 */
@Composable
internal fun CatalogDesk.ViewOverlay(place: String): Boolean {
    if (communityViewSheet) {
        BookViewSheet(
            view = communityView,
            onChange = { changed ->
                communityView = changed
                scope.launch { changed.save(environment.settings, BookView.COMMUNITY) }
            },
            onClose = { communityViewSheet = false },
            onSections = {
                communityViewSheet = false
                communitySectionsScreen = true
            },
            forPeople = false,
            withList = true,
        )
        ScreenMarks(place, PopupCode.COMMUNITY_VIEW)
        return true
    }
    return false
}
