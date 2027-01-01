package io.tima.shared

import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import io.tima.domain.chat.NoticeTab
import io.tima.feature.shell.SettingsItem
import io.tima.feature.shell.Window
import io.tima.feature.shell.WindowTab
import io.tima.feature.shell.WindowTabs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Место при запуске — сразу, одним кадром (заказчик 2027-01-01: «при запуске мы совершаем ряд переходов»). */
class StartPlaceTest {

    private val nav = Navigator(mutableStateOf(Window.Phone))
    private val tabs = WindowTabs()
    private var locked by mutableStateOf(false)
    private val seen = mutableListOf<String>()

    private fun saved(vararg chain: Where, window: Window = Window.Phone) =
        mapOf(MainLayoutKeys.CHAINS to NavStore.encode(mapOf(window to chain.toList()), emptyList()))

    /** Что человек видел, кадр за кадром: место читается ниже, как в `App`. */
    private fun run(place: StartPlace, tap: String? = null, steps: (ImageComposeScene) -> Unit = {}) {
        val scene = ImageComposeScene(10, 10, Density(1f)) {
            place.Open(locked, tap)
            val now = (if (locked) "замок " else "") + nav.window.name + ":" + whereCode(nav.where)
            SideEffect { seen += now }
        }
        try {
            scene.settle()
            steps(scene)
        } finally {
            scene.close()
        }
    }

    private var at = 0L
    private fun ImageComposeScene.settle() = repeat(4) { at += 16_000_000; render(at) }

    @Test
    fun первый_же_кадр_там_где_человек_был() {
        run(StartPlace(nav, tabs, saved(Where.Chat("c1", "Аня"), Where.Person("u1"))))
        assertEquals(setOf("Phone:" + whereCode(Where.Person("u1"))), seen.toSet(), "главное окно не мелькает")
        assertEquals(listOf(Where.Chat("c1", "Аня"), Where.Person("u1")), nav.chain())
    }

    /** Обновились из «Настройки → Обновление»: событию «Обновление встало» нужен пустой `where` — его нет ни кадра. */
    @Test
    fun после_обновления_сразу_настройки() {
        run(StartPlace(nav, tabs, saved(Where.Settings(SettingsItem.UPDATE))))
        assertEquals(setOf("Phone:settings.update"), seen.toSet())
    }

    @Test
    fun открыли_уведомлением_сразу_в_него_и_один_раз() {
        val code = NoticeTaps.code(NoticeTab.Groups, "g1")
        val place = StartPlace(nav, tabs, saved(Where.Chat("c1", "Аня")))
        run(place, tap = code)
        assertEquals(setOf("Social:" + whereCode(Where.Chat("g1", null))), seen.toSet(), "ни главного окна, ни прежней переписки")
        assertEquals(WindowTab.Catalogue, tabs.of(Window.Social, listOf(WindowTab.Feed, WindowTab.Catalogue)))
        // Эффект, который ждёт нажатий, получает то же самое — человек тем временем уже вышел.
        nav.back()
        place.tapped(code)
        assertEquals(Where.Nothing, nav.where, "исполненное второй раз не исполняется")
        // А нажали снова — открывается.
        place.tapped(code)
        assertEquals(Where.Chat("g1", null), nav.where)
    }

    @Test
    fun замок_раньше_места_а_снят_сразу_место() {
        locked = true
        val place = StartPlace(nav, tabs, saved(Where.Chat("c1", "Аня")))
        run(place) { scene ->
            assertEquals(setOf("замок Phone:" + whereCode(Where.Nothing)), seen.toSet(), "до пин-кода место не встаёт (М13)")
            assertTrue(!place.done)
            seen.clear()
            locked = false
            scene.settle()
            assertEquals(setOf("Phone:" + whereCode(Where.Chat("c1", null))), seen.toSet(), "главное окно между замком и местом не мелькает")
        }
    }

    @Test
    fun уже_перешёл_хранимое_не_перебивает() {
        nav.open(Where.Settings(SettingsItem.DEVICES))
        run(StartPlace(nav, tabs, saved(Where.Chat("c1", "Аня"))))
        assertEquals(listOf<Where>(Where.Settings(SettingsItem.DEVICES)), nav.chain())
    }

    @Test
    fun хранить_нечего_главное_окно() {
        val place = StartPlace(nav, tabs, emptyMap())
        run(place)
        assertEquals(setOf("Phone:" + whereCode(Where.Nothing)), seen.toSet())
        assertTrue(place.done)
    }
}
