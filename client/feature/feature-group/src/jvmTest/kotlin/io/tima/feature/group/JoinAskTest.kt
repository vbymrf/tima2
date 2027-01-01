package io.tima.feature.group

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.unit.Density
import io.tima.core.ui.LocalFontFamily
import io.tima.core.ui.TimaColors
import io.tima.core.ui.TimaTheme
import io.tima.testui.ReferenceFont
import io.tima.testui.capture
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** «Вступить в группу?» с «Рассказать на Стене» (ПЛАН-(ОЛ) ОЛ15): выключатель нажимается, мимо — отмена, внутри — нет. */
class JoinAskTest {
    private var tell by mutableStateOf(true)
    private val done = mutableListOf<String>()
    private var at = 0L

    private fun ImageComposeScene.tap(x: Int, y: Int) {
        sendPointerEvent(PointerEventType.Press, Offset(x.toFloat(), y.toFloat()))
        sendPointerEvent(PointerEventType.Release, Offset(x.toFloat(), y.toFloat()))
        repeat(6) { at += 16_000_000; render(at) }
    }

    @Test
    fun галочка_действие_и_отмена() {
        val scene = ImageComposeScene(360, 700, Density(1f)) {
            CompositionLocalProvider(LocalFontFamily provides ReferenceFont.family) {
                TimaTheme(colors = TimaColors.light) {
                    JoinAskPlate("Садоводы", open = true, tell = tell, onTell = { tell = it }, onCancel = { done += "отмена" }, onAct = { done += "рассказать=$tell" })
                }
            }
        }
        try {
            repeat(3) { at += 16_000_000; scene.render(at) }
            // Сверху вниз по левой половине плашки: название, галочка, «Отмена»; выключатель отзывается раньше кнопок.
            var y = 280
            while (tell && done.isEmpty() && y < 600) { scene.tap(70, y); y += 8 }
            assertEquals(false, tell, "выключатель не нажался")
            assertEquals(emptyList(), done, "нажатие по плашке закрыло её")
            // Действие — правая кнопка ниже галочки, с тем, что стоит на выключателе.
            while (done.isEmpty() && y < 650) { scene.tap(290, y); y += 8; if (tell) tell = false }
            assertEquals(listOf("рассказать=false"), done)
            scene.tap(180, 20)
            assertEquals("отмена", done.last(), "мимо плашки — отмена")
        } finally {
            scene.close()
        }
    }

    @Test
    fun публичная_и_личная_выглядят_по_разному() {
        val join = capture("просьба-публичная", 360, 420, dark = false) { JoinAskPlate("Садоводы", true, true, {}, {}, {}) }
        val ask = capture("просьба-личная", 360, 420, dark = false) { JoinAskPlate("Садоводы", false, true, {}, {}, {}) }
        assertTrue(join.difference(ask) > 0.0, "«Вступить» и «Попроситься» не различаются")
    }
}
