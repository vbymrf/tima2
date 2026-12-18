package io.tima.shared

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.tima.core.ui.HeaderEdges
import io.tima.core.ui.LocalFontFamily
import io.tima.core.ui.LocalHeaderEdges
import io.tima.core.ui.LocalHeaderEmblem
import io.tima.core.ui.LocalSubwindowEmblem
import io.tima.core.ui.Stage
import io.tima.core.ui.SubwindowEmblem
import io.tima.core.ui.SubwindowHeader
import io.tima.core.ui.Tima
import io.tima.core.ui.TimaColors
import io.tima.core.ui.TimaTheme
import io.tima.core.ui.WindowHeader
import io.tima.core.ui.headerEdge
import io.tima.feature.shell.InsideEmblem
import io.tima.feature.shell.InsideHeaderEmblem
import io.tima.feature.shell.InsideItem
import io.tima.feature.shell.InsideLook
import io.tima.feature.shell.InsideNotice
import io.tima.feature.shell.InsideSign
import io.tima.testui.ReferenceFont
import org.jetbrains.skia.Bitmap
import java.io.File
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Где встаёт уведомление внутри приложения (ПЛАН-(ВУ) §4, §6): на телефоне — под шапкой подокна и закреплённым; на ПК
 * (ВУ-В2, 2в — как на телефоне) — эмблема на логотипе колонки и карточка во всю правую колонку, список не закрыт.
 */
class InsideHostTest {

    private var folded = 0
    private val amber = TimaColors.light.activity.toArgb()

    private fun notice(open: Boolean, look: InsideLook = InsideLook.Two) = InsideNotice(
        items = (1..30).map { InsideItem("k$it", InsideSign.Letter, "Пётр Громов", "Встречаемся в семь у входа", "ПГ", time = "14:05") },
        oneFace = false, open = open, look = look, spinning = false, onToggle = {}, onClose = {}, onOpen = {},
    )

    private fun scene(width: Int, height: Int, n: InsideNotice, sub: Boolean, pinned: Boolean, talk: Boolean = sub): ImageComposeScene {
        val edges = HeaderEdges()
        return ImageComposeScene(width = width, height = height, density = Density(1f)) {
            CompositionLocalProvider(
                LocalFontFamily provides ReferenceFont.family, LocalHeaderEdges provides edges,
                LocalHeaderEmblem provides { _ -> InsideHeaderEmblem(n) },
                LocalSubwindowEmblem provides SubwindowEmblem({ !talk || n.look == InsideLook.Face }) { InsideEmblem(n) },
            ) {
                TimaTheme(colors = TimaColors.light) {
                    Box(Modifier.fillMaxSize().background(Tima.colors.surface)) {
                        Stage(
                            column = { WindowHeader("Социум", logo = "Т") },
                            rail = { Box(Modifier.fillMaxSize().background(Tima.colors.functional)) },
                            main = if (!sub) null else ({
                                Column(Modifier.fillMaxSize().background(Tima.colors.surface)) {
                                    SubwindowHeader("Новости района", onBack = {})
                                    if (pinned) Box(Modifier.headerEdge().fillMaxWidth().height(40.dp).background(Tima.colors.functional))
                                }
                            }),
                        )
                        InsideHost(n, edges, sub = sub, talk = talk, onFold = { folded++ })
                    }
                }
            }
        }
    }

    /** Точки янтаря: рамка эмблемы есть только у неё — по ним видно, где эмблема и где карточка. */
    private fun ImageComposeScene.ambers(name: String): List<Pair<Int, Int>> {
        // Края шапок известны после первой раскладки: карточка встаёт на втором кадре.
        render(0)
        render(16_000_000)
        val image = render(32_000_000)
        File("build/снимки").mkdirs()
        image.encodeToData()?.bytes?.let { File("build/снимки/$name.png").writeBytes(it) }
        val b = Bitmap.makeFromImage(image)
        fun near(c: Int) = listOf(16, 8, 0).all { sh -> abs(((c shr sh) and 0xff) - ((amber shr sh) and 0xff)) <= 3 }
        return (0 until b.height).flatMap { y -> (0 until b.width).filter { x -> near(b.getColor(x, y)) }.map { it to y } }
    }

    @Test
    fun телефон_подокно_карточка_под_закреплённым() {
        for ((pinned, from) in listOf(false to 56, true to 96)) {
            val s = scene(360, 700, notice(open = false), sub = true, pinned = pinned)
            try {
                val dots = s.ambers("inside-host-phone-$pinned")
                assertTrue(dots.isNotEmpty(), "карточка нарисована")
                assertTrue(dots.all { (_, y) -> y in from..from + 70 }, "под шапкой${if (pinned) " и закреплённым" else ""}: ${dots.minOf { it.second }}")
            } finally {
                s.close()
            }
        }
    }

    @Test
    fun телефон_основное_окно_только_эмблема_а_раскрытое_не_выше_половины() {
        val closed = scene(360, 700, notice(open = false), sub = false, pinned = false)
        try {
            val dots = closed.ambers("inside-host-main")
            assertTrue(dots.isNotEmpty() && dots.all { (x, y) -> x < 70 && y < 60 }, "только на месте логотипа")
        } finally {
            closed.close()
        }
        val open = scene(360, 700, notice(open = true), sub = false, pinned = false)
        try {
            open.ambers("inside-host-main-open")
            // Ниже половины экрана — список кончился: нажатие туда сворачивает, а не открывает строку.
            open.sendPointerEvent(PointerEventType.Press, Offset(180f, 600f))
            open.sendPointerEvent(PointerEventType.Release, Offset(180f, 600f))
            open.render(48_000_000)
            assertEquals(1, folded)
        } finally {
            open.close()
        }
    }

    @Test
    fun телефон_настройки_и_только_аватар_эмблема_в_шапке_справа_а_карточки_нет() {
        for ((look, talk) in listOf(InsideLook.Two to false, InsideLook.Face to true)) {
            val closed = scene(360, 700, notice(open = false, look), sub = true, pinned = true, talk = talk)
            try {
                val dots = closed.ambers("inside-host-sub-$look")
                assertTrue(dots.isNotEmpty() && dots.all { (x, y) -> x > 300 && y < 56 }, "вид $look, разговор $talk: не только в шапке справа")
            } finally {
                closed.close()
            }
            folded = 0
            val open = scene(360, 700, notice(open = true, look), sub = true, pinned = true, talk = talk)
            try {
                open.ambers("inside-host-sub-open-$look")
                open.sendPointerEvent(PointerEventType.Press, Offset(180f, 600f))
                open.sendPointerEvent(PointerEventType.Release, Offset(180f, 600f))
                open.render(48_000_000)
                assertEquals(1, folded, "раскрытый список — из-под шапки, нажатие мимо сворачивает")
            } finally {
                open.close()
            }
        }
    }

    @Test
    fun пк_эмблема_в_колонке_и_карточка_во_всю_правую_колонку() {
        val s = scene(1440, 900, notice(open = false), sub = true, pinned = false)
        try {
            val dots = s.ambers("inside-host-pc")
            // Рейка 260 и колонка 360: правая колонка — с 620.
            val left = dots.filter { (x, _) -> x < 620 }
            val right = dots.filter { (x, _) -> x >= 620 }
            assertTrue(left.isNotEmpty() && left.all { (_, y) -> y < 60 }, "эмблема — в шапке колонки списка")
            assertTrue(right.isNotEmpty() && right.all { (_, y) -> y in 56..130 }, "карточка — под шапкой правой колонки")
        } finally {
            s.close()
        }
    }
}
