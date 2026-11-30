package io.tima.feature.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Density
import io.tima.core.ui.LocalFontFamily
import io.tima.core.ui.Tima
import io.tima.core.ui.TimaColors
import io.tima.core.ui.TimaTheme
import io.tima.domain.chat.CommentEntry
import io.tima.testui.ReferenceFont
import org.jetbrains.skia.Bitmap
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Круглая «скрыть ответы» на полосе (ПЛАН-(КВ), решение 6): пока конец вложения ниже экрана, кнопка стоит внизу
 * экрана на полосе. Беда живой проверки 289: вложение раскрылось заглушкой, ответы подгрузились и выросли — а кнопка
 * не появилась, пока не прокрутят: в состоянии лежал тот же объект координат, рост высоты ничего не менял.
 */
class CommentsFoldTest {

    @Test
    fun круглая_кнопка_появляется_когда_ответы_подгрузились_без_прокрутки() {
        val top = CommentEntry(39, "u1", "kv289-pervyi-realme", 0, 5, replies = 7)
        val replies = (40L..46L).map {
            CommentEntry(it, "u1", "kv289-otvet-$it-dlinnyi-tekst-chtoby-puzyr-zanyal-neskolko-strok-na-ekrane", it, 5,
                threadCommentId = 39, replyTo = 39)
        }
        // Как на телефоне: сначала вложение раскрыто и грузится, потом ответы пришли.
        val state = mutableStateOf(CommentsState(entries = listOf(top), open = setOf(39L), loaded = true, total = 8))
        val scene = ImageComposeScene(width = 360, height = 700, density = Density(1f)) {
            CompositionLocalProvider(LocalFontFamily provides ReferenceFont.family) {
                TimaTheme(colors = TimaColors.light) {
                    Box(Modifier.fillMaxSize().background(Tima.colors.surface)) {
                        CommentsScreen(state = state.value, nameOf = { "Аня" }, onBack = {}, onDraft = {}, onSend = {},
                            onReply = {}, myId = "u1")
                    }
                }
            }
        }
        try {
            scene.render(0)
            scene.render(16_000_000)
            state.value = state.value.copy(replies = mapOf(39L to replies))
            scene.render(32_000_000)
            scene.render(48_000_000)
            val image = scene.render(64_000_000)
            File("build/снимки").mkdirs()
            image.encodeToData()?.bytes?.let { File("build/снимки/comments-fold.png").writeBytes(it) }
            val bitmap = Bitmap.makeFromImage(image)
            // Колонка полосы: поле 16 + середина колонки 15. Ниже середины экрана тёмное — только кнопка: полоса серая.
            val x = 31
            val dark = (350 until 690).count { y ->
                val c = bitmap.getColor(x, y)
                val r = (c shr 16) and 0xff
                val g = (c shr 8) and 0xff
                val b = c and 0xff
                r < 60 && g < 60 && b < 60
            }
            assertTrue(dark >= 10, "круглая кнопка на полосе внизу экрана: тёмных точек $dark")
        } finally {
            scene.close()
        }
    }
}
