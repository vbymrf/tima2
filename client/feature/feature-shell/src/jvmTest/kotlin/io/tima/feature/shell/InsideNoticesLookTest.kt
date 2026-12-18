package io.tima.feature.shell

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.tima.core.ui.HeaderEdges
import io.tima.core.ui.LocalFontFamily
import io.tima.core.ui.LocalHeaderEdges
import io.tima.core.ui.LocalHeaderEmblem
import io.tima.core.ui.SubwindowHeader
import io.tima.core.ui.Tima
import io.tima.core.ui.TimaColors
import io.tima.core.ui.TimaTheme
import io.tima.core.ui.WindowHeader
import io.tima.testui.ReferenceFont
import org.jetbrains.skia.Bitmap
import java.io.File
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** Вид уведомлений внутри приложения (ПЛАН-(ВУ) §4): эмблема в шапке, карточка, раскрытый список, смахивание. */
class InsideNoticesLookTest {

    private var closed = 0
    private var toggled = 0
    private val opened = mutableListOf<String>()

    private fun item(i: Int, sign: InsideSign = InsideSign.Letter) = InsideItem(
        key = "k$i", sign = sign,
        title = when (sign) {
            InsideSign.Reply -> "Аня Ветрова · Новости района"
            InsideSign.Group -> "Аня Ветрова · Садоводы района"
            else -> "Пётр Громов"
        },
        text = if (sign == InsideSign.Missed) "Пропущенный звонок" else "Встречаемся в семь у входа, билеты у меня. Если опоздаешь — звони",
        letters = "ПГ", time = "14:0${i % 10}", alarm = sign == InsideSign.Missed,
    )

    private fun notice(count: Int, open: Boolean = false, two: Boolean = true) = InsideNotice(
        items = (1..count).map { item(it, InsideSign.entries[it % InsideSign.entries.size]) }, oneFace = false, open = open, look = if (two) InsideLook.Two else InsideLook.One, spinning = false,
        onToggle = { toggled++ }, onClose = { closed++ }, onOpen = { opened += it },
    )

    private fun scene(dark: Boolean = false, content: @Composable () -> Unit) = ImageComposeScene(width = 720, height = 1600, density = Density(2f)) {
        CompositionLocalProvider(LocalFontFamily provides ReferenceFont.family) {
            TimaTheme(colors = if (dark) TimaColors.dark else TimaColors.light) {
                Box(Modifier.fillMaxSize().background(Tima.colors.surface)) { content() }
            }
        }
    }

    private fun ImageComposeScene.shot(name: String): Bitmap {
        render(0)
        val image = render(16_000_000)
        File("build/снимки").mkdirs()
        image.encodeToData()?.bytes?.let { File("build/снимки/$name.png").writeBytes(it) }
        return Bitmap.makeFromImage(image)
    }

    private fun Bitmap.count(want: Color, x: IntRange, y: IntRange): Int {
        val d = want.toArgb()
        return y.sumOf { yy -> x.count { xx -> val c = getColor(xx, yy); listOf(16, 8, 0).all { sh -> abs(((c shr sh) and 0xff) - ((d shr sh) and 0xff)) <= 3 } } }
    }

    @Test
    fun эмблема_на_месте_логотипа_и_шапка_не_растёт() {
        fun height(emblem: Boolean): Int {
            var h = 0
            val s = scene {
                val n = notice(3)
                CompositionLocalProvider(LocalHeaderEmblem provides { logo -> if (emblem) InsideHeaderEmblem(n) else logo() }) {
                    WindowHeader("Социум", Modifier.onSizeChanged { h = it.height }, logo = "Т")
                }
            }
            try {
                val shot = s.shot("inside-header-$emblem")
                val amber = shot.count(TimaColors.light.activity, 20..130, 0..120)
                if (emblem) assertTrue(amber > 60, "янтарная дуга на месте логотипа: точек $amber") else assertEquals(0, amber)
            } finally {
                s.close()
            }
            return h
        }
        assertEquals(height(false), height(true))
    }

    @Test
    fun карточка_в_двух_темах_и_в_одну_строку_ниже() {
        var two = 0
        var one = 0
        for (dark in listOf(false, true)) {
            val s = scene(dark) {
                Column {
                    InsideCard(notice(1), 400.dp, Modifier.padding(8.dp).onSizeChanged { two = it.height })
                    InsideCard(notice(3), 400.dp, Modifier.padding(8.dp))
                    InsideCard(notice(3, two = false), 400.dp, Modifier.padding(8.dp).onSizeChanged { one = it.height })
                    InsideCard(notice(4, open = true), 400.dp, Modifier.padding(8.dp))
                }
            }
            try {
                val shot = s.shot("inside-cards-${if (dark) "dark" else "light"}")
                // Светлая бумага — цвет фона; тёмная — чуть светлее его: седьмая часть текста поверх.
                val theme = if (dark) TimaColors.dark else TimaColors.light
                val paper = if (dark) theme.text.copy(alpha = 0.14f).compositeOver(theme.surface) else theme.surface
                assertTrue(shot.count(paper, 300..600, 20..110) > 1000, "бумага карточки, тёмная=$dark")
            } finally {
                s.close()
            }
        }
        assertTrue(one < two, "одна строка $one ниже двух $two")
        assertTrue(one >= 36 * 2, "а нажать всё ещё есть куда: $one")
    }

    /** «Группы» — своей строкой среди показа внутри (ПЛАН-(УО) §5). */
    @Test
    fun настройка_групп_стоит_под_ответами() {
        val s = scene {
            NotificationsScreen(inside = InsideRow(on = true, look = InsideLook.Two, showText = true, replies = false, groups = true, hold = true, after = InsideAfter.Ten) {})
        }
        try {
            val shot = s.shot("notices-groups")
            assertTrue(shot.count(TimaColors.light.surface, 0..719, 0..1599) > 100_000)
        } finally {
            s.close()
        }
    }

    @Test
    fun раскрытый_список_не_выше_данного_и_раскрывается_из_шапки() {
        var card = 0
        var drop = 0
        val s = scene {
            Column {
                InsideCard(notice(40, open = true), 350.dp, Modifier.onSizeChanged { card = it.height })
                InsideDrop(notice(40, open = true), 350.dp, Modifier.onSizeChanged { drop = it.height })
            }
        }
        try {
            s.shot("inside-open")
            assertEquals(700, card)
            assertEquals(700, drop)
        } finally {
            s.close()
        }
    }

    @Test
    fun шапка_подокна_сообщает_край_под_который_ложится_карточка() {
        val edges = HeaderEdges()
        val s = scene {
            CompositionLocalProvider(LocalHeaderEdges provides edges) { SubwindowHeader("Оля Мерц", onBack = {}) }
        }
        try {
            s.render(0)
            val sub = assertNotNull(edges.sub)
            assertTrue(sub.bottom in 100f..140f, "низ шапки: ${sub.bottom}")
            assertEquals(720f, sub.width)
            assertEquals(null, edges.window)
        } finally {
            s.close()
        }
    }

    @Test
    fun смахнуть_в_любую_сторону_закрывает_нажатие_открывает() {
        for ((dx, dy) in listOf(0f to 120f, 0f to -120f, 160f to 0f, -160f to 0f)) {
            closed = 0
            val s = scene { InsideCard(notice(2), 400.dp, Modifier.padding(top = 100.dp, start = 100.dp, end = 60.dp)) }
            try {
                s.render(0)
                val start = Offset(420f, 250f)
                s.drag(start, dx, dy)
                assertEquals(1, closed, "смахнули на $dx, $dy")
            } finally {
                s.close()
            }
        }
        opened.clear()
        val s = scene { InsideCard(notice(2), 400.dp) }
        try {
            s.render(0)
            s.sendPointerEvent(PointerEventType.Press, Offset(300f, 50f))
            s.sendPointerEvent(PointerEventType.Release, Offset(300f, 50f))
            s.render(200_000_000)
            assertEquals(listOf("k2"), opened, "текст ведёт к последнему")
            s.sendPointerEvent(PointerEventType.Press, Offset(50f, 50f))
            s.sendPointerEvent(PointerEventType.Release, Offset(50f, 50f))
            s.render(400_000_000)
            assertEquals(1, toggled, "эмблема раскрывает")
        } finally {
            s.close()
        }
    }

    @Test
    fun в_раскрытом_списке_вниз_прокрутка_а_не_закрытие() {
        closed = 0
        val s = scene { InsideCard(notice(40, open = true), 350.dp) }
        try {
            s.render(0)
            s.drag(Offset(400f, 400f), 0f, 160f)
            assertEquals(0, closed)
            s.drag(Offset(400f, 400f), 200f, 0f)
            assertEquals(1, closed, "вбок — закрывает")
        } finally {
            s.close()
        }
    }

    private var clock = 16_000_000L

    private fun ImageComposeScene.drag(from: Offset, dx: Float, dy: Float) {
        sendPointerEvent(PointerEventType.Press, from)
        for (i in 1..8) {
            sendPointerEvent(PointerEventType.Move, from + Offset(dx * i / 8, dy * i / 8))
            clock += 16_000_000
            render(clock)
        }
        sendPointerEvent(PointerEventType.Release, from + Offset(dx, dy))
        clock += 16_000_000
        render(clock)
    }
}
