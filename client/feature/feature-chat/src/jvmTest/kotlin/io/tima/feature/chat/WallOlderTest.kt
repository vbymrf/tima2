package io.tima.feature.chat

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.unit.Density
import io.tima.core.ui.LocalFontFamily
import io.tima.core.ui.TimaColors
import io.tima.core.ui.TimaTheme
import io.tima.domain.chat.PageEntry
import io.tima.testui.ReferenceFont
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Догрузка старого прокруткой вверх (ПЛАН-(ОЛ) ОЛ20) и выбор нескольких записей (§3.4). */
class WallOlderTest {
    private var entries by mutableStateOf((100L..140L).map(::entry))
    private var loading by mutableStateOf(false)
    private var selection by mutableStateOf<WallSelection?>(null)
    private var jump by mutableStateOf<Long?>(null)
    private var jumped = 0
    private var asked = 0
    /** Запрос идёт — второй не нужен: так ведёт себя хранилище. */
    private var busy = false
    private var at = 0L

    private fun entry(id: Long) = PageEntry(postId = id, level = 1, atMs = id * 60_000, authorId = "a", text = "запись $id", carriedBy = "a", sourceTitle = "группа")

    private fun withFeed(onOpen: (Long) -> Unit = {}, check: (ImageComposeScene) -> Unit) {
        val scene = ImageComposeScene(360, 700, Density(1f)) {
            CompositionLocalProvider(LocalFontFamily provides ReferenceFont.family) {
                TimaTheme(colors = TimaColors.light) {
                    Box(Modifier.fillMaxSize()) {
                        WallScreen(
                            entries, loaded = true, onOpenOriginal = { onOpen(it.postId) },
                            onOlder = { if (!busy) { busy = true; asked++ } }, olderLoading = loading, selection = selection,
                            jumpTo = jump, onJumped = { jump = null; jumped++ },
                        )
                    }
                }
            }
        }
        try {
            check(scene)
        } finally {
            scene.close()
        }
    }

    private fun ImageComposeScene.settle() = repeat(12) { at += 16_000_000; render(at) }

    private fun ImageComposeScene.wheelUp(times: Int) = repeat(times) {
        sendPointerEvent(PointerEventType.Scroll, Offset(180f, 300f), scrollDelta = Offset(0f, -20f))
        settle()
    }

    @Test
    fun старое_просится_у_края_а_не_при_открытии() = withFeed { scene ->
        scene.settle()
        assertEquals(0, asked, "внизу ленты старое ещё не нужно")
        scene.wheelUp(40)
        assertEquals(1, asked, "у самой старой записи подгрузка не началась")

        // Пришло — счёт заново; до нового края опять прокрутка.
        busy = false
        entries = (60L..99L).map(::entry) + entries
        scene.settle()
        assertEquals(1, asked)
        scene.wheelUp(40)
        assertEquals(2, asked)
    }

    @Test
    fun неудача_сама_не_повторяется() = withFeed { scene ->
        scene.settle()
        scene.wheelUp(40)
        assertEquals(1, asked)
        busy = false
        // Строка «Смотрим, что было раньше» появилась и пропала: сети нет — запросы не должны пойти по кругу.
        repeat(5) {
            loading = true
            scene.settle()
            loading = false
            scene.settle()
        }
        assertEquals(1, asked, "без сети запрос повторяется сам собой")
    }

    @Test
    fun короткая_лента_спрашивает_сразу() {
        entries = listOf(entry(5), entry(4))
        withFeed { scene ->
            scene.settle()
            assertEquals(1, asked, "на экране вся лента, прокрутить её нельзя — старое иначе не увидеть")
        }
    }

    /** Переход из указателя и с полосы закреплённой: запись у нижнего края, и новое снизу с неё не уводит. */
    @Test
    fun переход_ставит_на_запись_и_держит_на_ней() {
        val opened = mutableListOf<Long>()
        fun ImageComposeScene.press() {
            sendPointerEvent(PointerEventType.Press, Offset(150f, 660f))
            sendPointerEvent(PointerEventType.Release, Offset(150f, 660f))
            settle()
        }
        withFeed(onOpen = { opened += it }) { scene ->
            jump = 50
            scene.settle()
            assertEquals(0, jumped, "записи среди показанных нет — переход ждёт подгрузки")
            entries = (40L..99L).map(::entry) + entries
            scene.settle()
            assertEquals(1, jumped)
            scene.press()
            assertEquals(listOf(50L), opened, "у нижнего края не та запись")

            entries = entries + (141L..200L).map(::entry)
            scene.settle()
            scene.press()
            assertEquals(listOf(50L, 50L), opened, "новое снизу увело с записи")
        }
    }

    @Test
    fun при_выборе_нажатие_ставит_галочку_а_не_открывает() {
        val opened = mutableListOf<Long>()
        val toggled = mutableListOf<Long>()
        withFeed(onOpen = { opened += it }) { scene ->
            selection = WallSelection(setOf(140L), toggle = { toggled += it.postId }, bar = {})
            scene.settle()
            for (y in 600 downTo 300 step 15) {
                scene.sendPointerEvent(PointerEventType.Press, Offset(150f, y.toFloat()))
                scene.sendPointerEvent(PointerEventType.Release, Offset(150f, y.toFloat()))
                scene.settle()
            }
            assertTrue(toggled.isNotEmpty(), "нажатие не отметило запись")
            assertEquals(emptyList(), opened, "при выборе открылся оригинал")
        }
    }
}
