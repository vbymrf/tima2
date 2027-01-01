package io.tima.feature.chat

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.unit.Density
import io.tima.core.ui.LocalFontFamily
import io.tima.core.ui.TimaColors
import io.tima.core.ui.TimaTheme
import io.tima.domain.chat.PageEntry
import io.tima.testui.ReferenceFont
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** «Сохранить на Стену» у записи человека (ПЛАН-(ОЛ) §4): уходит копией — под пунктом красная строка, ссылкой — нет. */
class WallCopyMenuTest {
    private val entry = PageEntry(postId = 1, level = 1, atMs = 0, authorId = "a", text = "запись")

    /** Сколько на меню точек красного `опасно`. */
    private fun alarmPixels(warning: String?): Int {
        val scene = ImageComposeScene(360, 700, Density(1f)) {
            CompositionLocalProvider(LocalFontFamily provides ReferenceFont.family) {
                TimaTheme(colors = TimaColors.light) {
                    WallRecordMenu(entry, pinned = false, onClose = {}, onSave = {}, saveWarning = warning)
                }
            }
        }
        try {
            var image = scene.render(0)
            repeat(5) { image = scene.render((it + 1) * 16_000_000L) }
            val pixels = image.toComposeImageBitmap().toPixelMap()
            val alarm = TimaColors.light.alarm.toArgb()
            return (0 until pixels.height).sumOf { y -> (0 until pixels.width).count { x -> pixels[x, y].toArgb() == alarm } }
        } finally {
            scene.close()
        }
    }

    /** На чужой Стене событие читалось «Вы создали группу» — тем, кто её открыл. */
    @Test
    fun событие_на_чужой_стене_подписано_именем() {
        val w = io.tima.core.words.RussianWallWords
        val event = entry.copy(text = null, eventKind = "created", eventGroupId = "g")
        assertEquals("Вы создали группу", eventTitle(event, mine = true, w) { "Анна" })
        assertEquals("Анна создал(а) группу", eventTitle(event, mine = false, w) { "Анна" })
        assertEquals("Анна вступил(а) в группу", eventTitle(event.copy(eventKind = "joined"), mine = false, w) { "Анна" })
    }

    @Test
    fun копия_предупреждает_красной_строкой() {
        assertTrue(alarmPixels("копией, как ваша запись — сообщение увидят другие") > 20, "красной строки под пунктом нет")
        assertEquals(0, alarmPixels(null), "ссылкой — предупреждать не о чем")
    }
}
