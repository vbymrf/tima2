package io.tima.feature.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.Density
import io.tima.core.ui.ActionPanel
import io.tima.core.ui.LineIcons
import io.tima.core.ui.LocalFontFamily
import io.tima.core.ui.PanelCell
import io.tima.core.ui.Tima
import io.tima.core.ui.TimaColors
import io.tima.core.ui.TimaTheme
import io.tima.domain.chat.ChatPerson
import io.tima.testui.ReferenceFont
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Действия на странице человека — одной плашкой, как у группы, по две в строке (заказчик 2026-12-18). */
class PersonPagePanelTest {

    private val pressed = mutableListOf<String>()
    private var height = 0

    private fun cells(count: Int) = listOf("Позвонить", "Видеозвонок", "Групповой звонок", "Написать", "Добавить в контакты", "Ещё одно").take(count)
        .map { name -> PanelCell(name, LineIcons.call, "t:$name", { pressed += name }) }

    private fun scene(width: Int, content: @androidx.compose.runtime.Composable () -> Unit) = ImageComposeScene(width, 900, Density(1f)) {
        CompositionLocalProvider(LocalFontFamily provides ReferenceFont.family) {
            TimaTheme(colors = TimaColors.light) { Box(Modifier.fillMaxSize().background(Tima.colors.surface)) { content() } }
        }
    }

    private fun ImageComposeScene.click(x: Int, y: Int) {
        sendPointerEvent(PointerEventType.Press, Offset(x.toFloat(), y.toFloat()))
        sendPointerEvent(PointerEventType.Release, Offset(x.toFloat(), y.toFloat()))
    }

    @Test
    fun строк_столько_сколько_нужно_и_последняя_во_всю_ширину() {
        val heights = (0..6).map { count ->
            height = 0
            val s = scene(360) { Column { ActionPanel(cells(count), Modifier.onSizeChanged { height = it.height }, perRow = 2) } }
            try {
                s.render(0)
                if (count == 5) {
                    val row = height / 3
                    for ((x, y) in listOf(60 to row / 2, 300 to row / 2, 60 to row * 3 / 2, 300 to row * 3 / 2, 60 to row * 5 / 2, 300 to row * 5 / 2)) s.click(x, y)
                    assertEquals(
                        listOf("Позвонить", "Видеозвонок", "Групповой звонок", "Написать", "Добавить в контакты", "Добавить в контакты"), pressed,
                        "пятая — на всю ширину, нажимается и слева, и справа",
                    )
                }
                height
            } finally {
                s.close()
            }
        }
        assertEquals(0, heights[0], "действий нет — плашки нет")
        assertEquals(heights[1], heights[2])
        assertEquals(heights[3], heights[4])
        assertEquals(heights[5], heights[6])
        assertEquals(heights[2] * 2 + 1, heights[4], "строка и черта между ними")
        assertEquals(heights[2] * 3 + 2, heights[6])
    }

    @Test
    fun страница_человека_целиком_в_контактах_и_нет() {
        for ((name, inContacts, calls) in listOf(Triple("new", false, true), Triple("known", true, true), Triple("nocalls", false, false))) {
            val s = scene(360) {
                GuestPageScreen(
                    person = ChatPerson(name = "Пётр Громов", phone = "+79990000000"), onBack = {}, inContacts = inContacts, onAddToContacts = { pressed += "контакт" },
                    onCall = { pressed += "звонок" }.takeIf { calls }, onVideoCall = { pressed += "видео" }.takeIf { calls },
                    onGroupCall = { pressed += "группа" }.takeIf { calls }, onWrite = { pressed += "написать" },
                )
            }
            try {
                s.render(0)
                val image = s.render(16_000_000)
                File("build/снимки").mkdirs()
                image.encodeToData()?.bytes?.let { File("build/снимки/person-$name.png").writeBytes(it) }
                assertTrue(image.width == 360)
            } finally {
                s.close()
            }
        }
    }
}
