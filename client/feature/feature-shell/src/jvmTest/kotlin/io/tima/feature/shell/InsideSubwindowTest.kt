package io.tima.feature.shell

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.tima.core.ui.HeaderEdges
import io.tima.core.ui.IconButton
import io.tima.core.ui.LocalFontFamily
import io.tima.core.ui.LocalHeaderEdges
import io.tima.core.ui.LocalSubwindowEmblem
import io.tima.core.ui.SubwindowEmblem
import io.tima.core.ui.SubwindowHeader
import io.tima.core.ui.Tima
import io.tima.core.ui.TimaColors
import io.tima.core.ui.TimaTheme
import io.tima.testui.ReferenceFont
import org.jetbrains.skia.Bitmap
import java.io.File
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Эмблема справа в шапке подокна (заказчик 2026-12-18): «встраивается на место названия, укорачивая сам текст, без изменения
 * размера и сдвига шапки, перед текущими кнопками».
 */
class InsideSubwindowTest {

    private var shown by mutableStateOf(false)
    private var toggled = 0
    private var persons = 0
    private var header = Rect.Zero
    private var button = Rect.Zero
    private var clock = 0L
    private val amber = TimaColors.light.activity.toArgb()

    private val notice = InsideNotice(
        items = listOf(InsideItem("k", InsideSign.Letter, "Пётр Громов", "Встречаемся в семь", "ПГ")),
        oneFace = false, open = false, look = InsideLook.Face, spinning = false, onToggle = { toggled++ }, onClose = {}, onOpen = {},
    )

    private fun scene(width: Int, edges: HeaderEdges? = HeaderEdges(), content: @Composable () -> Unit) =
        ImageComposeScene(width = width, height = 300, density = Density(1f)) {
            CompositionLocalProvider(
                LocalFontFamily provides ReferenceFont.family, LocalHeaderEdges provides edges,
                LocalSubwindowEmblem provides SubwindowEmblem({ shown }) { InsideEmblem(notice) },
            ) {
                TimaTheme(colors = TimaColors.light) { Box(Modifier.fillMaxSize().background(Tima.colors.surface)) { content() } }
            }
        }

    private fun ImageComposeScene.shot(name: String? = null): Bitmap {
        var image = render(clock)
        repeat(3) {
            clock += 16_000_000
            image = render(clock)
        }
        name?.let {
            File("build/снимки").mkdirs()
            image.encodeToData()?.bytes?.let { b -> File("build/снимки/$it.png").writeBytes(b) }
        }
        return Bitmap.makeFromImage(image)
    }

    private fun Bitmap.dots(want: Int, x: IntRange, y: IntRange): List<Pair<Int, Int>> = y.flatMap { yy ->
        x.filter { xx -> val c = getColor(xx, yy); listOf(16, 8, 0).all { sh -> abs(((c shr sh) and 0xff) - ((want shr sh) and 0xff)) <= 3 } }.map { it to yy }
    }

    /** Точки, не совпавшие на двух снимках. */
    private fun differs(a: Bitmap, b: Bitmap, x: IntRange, y: IntRange) = y.sumOf { yy -> x.count { a.getColor(it, yy) != b.getColor(it, yy) } }

    private fun ImageComposeScene.click(x: Float, y: Float) {
        sendPointerEvent(PointerEventType.Press, Offset(x, y))
        sendPointerEvent(PointerEventType.Release, Offset(x, y))
        clock += 400_000_000
        render(clock)
    }

    @Composable
    private fun Head(title: String, caption: String? = null, avatar: String? = null, buttons: Int = 1) = SubwindowHeader(
        title, onBack = {}, modifier = Modifier.onGloballyPositioned { header = it.boundsInWindow() }, caption = caption, avatar = avatar,
        right = {
            Row { repeat(buttons) { i -> IconButton("$i", onClick = {}, modifier = if (i == 0) Modifier.onGloballyPositioned { button = it.boundsInWindow() } else Modifier) } }
        },
        onMore = {}, onPerson = { persons++ },
    )

    @Test
    fun шапка_не_растёт_и_кнопки_не_двигаются_ни_при_каком_названии() {
        val titles = listOf(
            "Уведомления", "Наш двор", "Садовое товарищество «Берёзка»", "Секретная фраза и устройства для входа", "Достопримечательности", "Ы",
        )
        for (width in listOf(320, 360, 412)) for (title in titles) for (caption in listOf(null, "в сети")) for (buttons in 0..3) {
            shown = false
            val s = scene(width) { Head(title, caption, avatar = "НД", buttons = buttons) }
            try {
                val before = s.shot()
                val (h, b) = header to button
                shown = true
                val after = s.shot()
                val what = "$title, подпись $caption, кнопок $buttons, ширина $width"
                assertEquals(h, header, "шапка сдвинулась: $what")
                if (buttons > 0) assertEquals(b, button, "кнопка сдвинулась: $what")
                val dots = after.dots(amber, 0 until width, 0 until h.height.toInt())
                assertTrue(dots.size > 20, "эмблемы нет: $what")
                // Одна строка: эмблема левее кнопок. Кнопки ушли на вторую — она в конце первой.
                if (buttons > 0 && b.top < 20) assertTrue(dots.maxOf { it.first } < b.left, "эмблема на кнопке: $what")
                // Всё, что левее названия, — «назад» и аватар — точка в точку то же.
                assertEquals(0, differs(before, after, 0..80, 0 until h.height.toInt()), "слева изменилось: $what")
            } finally {
                s.close()
            }
        }
    }

    @Test
    fun короткое_название_не_тронуто_а_длинное_кончается_многоточием_того_же_кегля() {
        fun inked(title: String, on: Boolean, name: String): Pair<Int, Int> {
            shown = on
            val s = scene(360) { Head(title) }
            try {
                val shot = s.shot(name)
                // До эмблемы: число на ней — тем же чёрным.
                val ink = shot.dots(TimaColors.light.text.toArgb(), 66..200, 0 until header.height.toInt()).map { it.second }
                return ink.min() to ink.max()
            } finally {
                s.close()
            }
        }
        for ((title, name) in listOf("Наш двор" to "short", "Достопримечательность" to "word")) {
            assertEquals(inked(title, false, "inside-sub-$name-off"), inked(title, true, "inside-sub-$name-on"), "кегль или строка другие: $title")
        }
        // Две строки и остаются двумя.
        assertEquals(inked("Садовое товарищество Берёзка", false, "inside-sub-two-off"), inked("Садовое товарищество Берёзка", true, "inside-sub-two-on"))
    }

    @Test
    fun нажатие_на_эмблему_раскрывает_а_на_название_ведёт_к_человеку() {
        shown = true
        val s = scene(360) { Head("Пётр Громов", avatar = "ПГ") }
        try {
            s.shot()
            s.click(button.left - 12f - 18f, header.height / 2)
            assertEquals(1 to 0, toggled to persons)
            s.click(button.left - 12f - 18f, header.height / 2 - 16f)
            assertEquals(2 to 0, toggled to persons, "край эмблемы выше строки названия")
            s.click(120f, header.height / 2)
            assertEquals(2 to 1, toggled to persons)
        } finally {
            s.close()
        }
    }

    @Test
    fun на_пк_из_двух_шапок_подокна_эмблема_в_правой() {
        shown = true
        val edges = HeaderEdges()
        val s = scene(900, edges) {
            Row {
                for ((w, title) in listOf<Pair<Dp, String>>(300.dp to "Настройки", 600.dp to "Уведомления")) {
                    Column(Modifier.width(w)) { SubwindowHeader(title, onBack = {}, modifier = Modifier.fillMaxWidth()) }
                }
            }
        }
        try {
            val dots = s.shot("inside-sub-pc").dots(amber, 0..899, 0..60)
            assertTrue(dots.isNotEmpty() && dots.all { it.first > 800 }, "слева ${dots.count { it.first < 300 }}")
        } finally {
            s.close()
        }
    }

    @Test
    fun настройка_вида_под_названием_нынешний_по_нажатию_три() {
        val picked = mutableListOf<InsideLook>()
        fun draw(look: InsideLook, dark: Boolean, open: Boolean): Int {
            val s = ImageComposeScene(width = 400, height = 1500, density = Density(1f)) {
                CompositionLocalProvider(LocalFontFamily provides ReferenceFont.family) {
                    TimaTheme(colors = if (dark) TimaColors.dark else TimaColors.light) {
                        Box(Modifier.fillMaxSize().background(Tima.colors.surface)) {
                            NotificationsScreen(
                                inside = InsideRow(on = true, look = look, showText = true, replies = false, groups = false, hold = false, after = InsideAfter.Ten) { picked += it.look },
                            )
                        }
                    }
                }
            }
            try {
                val first = s.shot()
                val one = first.dots(amber, 0..399, 0..1499)
                assertTrue(one.isNotEmpty(), "образца нет: $look")
                if (open) {
                    s.click(200f, one.minOf { it.second } + 10f)
                    val all = s.shot("inside-look-${look.name.lowercase()}-${if (dark) "dark" else "light"}").dots(amber, 0..399, 0..1499)
                    // Образец мельче настоящего, и стрелка справа от него помещается.
                    assertTrue(all.maxOf { it.first } < 360, "образец на месте стрелки: ${all.maxOf { it.first }}")
                    assertTrue(all.size > one.size * 3, "три вида не раскрылись: ${one.size} → ${all.size}")
                }
                return one.maxOf { it.second } - one.minOf { it.second }
            } finally {
                s.close()
            }
        }
        for (dark in listOf(false, true)) draw(InsideLook.Two, dark, open = true)
        assertTrue(draw(InsideLook.One, false, open = false) < draw(InsideLook.Two, false, open = false), "одна строка ниже двух")
        draw(InsideLook.Face, false, open = true)
        assertEquals(emptyList(), picked, "раскрыть — ещё не выбрать")
    }
}
