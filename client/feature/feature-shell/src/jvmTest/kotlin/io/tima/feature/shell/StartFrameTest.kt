package io.tima.feature.shell

import io.tima.core.ui.TimaColors
import io.tima.testui.bothThemes
import io.tima.testui.capture
import io.tima.testui.theme
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Каркас запуска: на телефоне — шапка и обозначенные строки, на широком формате — только фон. */
class StartFrameTest {

    @Test
    fun на_телефоне_шапка_с_логотипом() {
        for ((name, snapshot) in bothThemes("запуск-каркас", 360, 640) { StartFrame() }) {
            assertTrue(snapshot.patchHas(theme(name).navigation, y = 0 until 60, side = 8), "$name: плашки шапки нет — экран выглядит пустым")
            assertTrue(snapshot.patchHas(theme(name).inPlate, y = 0 until 60), "$name: нет логотипа")
        }
    }

    @Test
    fun на_широком_формате_только_фон() {
        val snapshot = capture("запуск-каркас-широкий", 1000, 640, dark = false) { StartFrame() }
        assertFalse(snapshot.patchHas(TimaColors.light.navigation, y = 0 until 60, side = 8), "шапка телефона поперёк раскладки ПК")
    }
}
