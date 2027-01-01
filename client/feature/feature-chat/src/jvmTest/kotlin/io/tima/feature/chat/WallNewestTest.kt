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

/**
 * Новая запись «Друзей» видна сразу (realme, 2027-01-01): лента открылась на сохранённом, новое пришло секундой позже и
 * встало под нижним краем — число на вкладке уже погасло, а показать нечего.
 */
class WallNewestTest {

    private var opened = 0L
    private var entries by mutableStateOf((1L..12L).map(::entry))

    private fun entry(id: Long) = PageEntry(
        postId = id, level = 1, atMs = id * 60_000, authorId = "a", text = "запись $id", carriedBy = "a", sourceTitle = "группа", wallOwner = "a",
    )

    private fun withFeed(check: (ImageComposeScene) -> Unit) {
        val scene = ImageComposeScene(360, 700, Density(1f)) {
            CompositionLocalProvider(LocalFontFamily provides ReferenceFont.family) {
                TimaTheme(colors = TimaColors.light) {
                    Box(Modifier.fillMaxSize()) {
                        WallScreen(entries, loaded = true, friends = true, onOpenOriginal = { opened = it.postId })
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

    private var at = 0L
    private fun ImageComposeScene.settle() = repeat(12) { at += 16_000_000; render(at) }

    /** Какая запись у нижнего края: нажатие чуть выше её полосы эмоций открывает оригинал. */
    private fun ImageComposeScene.bottom(): Long {
        opened = 0
        var y = 690
        while (opened == 0L && y > 400) {
            sendPointerEvent(PointerEventType.Press, Offset(180f, y.toFloat()))
            sendPointerEvent(PointerEventType.Release, Offset(180f, y.toFloat()))
            settle()
            y -= 15
        }
        return opened
    }

    @Test
    fun новая_запись_встаёт_у_нижнего_края_а_не_под_ним() = withFeed { scene ->
        scene.settle()
        assertEquals(12, scene.bottom())
        entries = entries + entry(13)
        scene.settle()
        assertEquals(13, scene.bottom())
        entries = entries + entry(14) + entry(15) + entry(16)
        scene.settle()
        assertEquals(16, scene.bottom(), "пришло несколько разом")
    }

    @Test
    fun листал_старое_место_не_прыгает() = withFeed { scene ->
        scene.settle()
        repeat(6) {
            scene.sendPointerEvent(PointerEventType.Scroll, Offset(180f, 300f), scrollDelta = Offset(0f, -10f))
            scene.settle()
        }
        val before = scene.bottom()
        entries = entries + entry(13)
        scene.settle()
        assertEquals(before, scene.bottom())
    }
}
