package io.tima.feature.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.toArgb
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
import kotlin.test.assertEquals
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
            // Шар — цветом «↳ N ответов» (заказчик 2026-11-30): серая заливка поверх фона окна. Пара «полоса и шар» сдвинута
            // на половину поля: шар 30 стоит с 8 по 38, ответы — с 46. Заливка ищется в колонке 12 — внутри шара, мимо
            // полосы и стрелки; в колонке 42 её быть не должно — там шар стоял до сдвига (16…46), теперь там пусто.
            val fill = TimaColors.light.text.copy(alpha = 0.06f).compositeOver(TimaColors.light.surface).toArgb()
            fun near(c: Int, d: Int) = listOf(16, 8, 0).all { sh -> kotlin.math.abs(((c shr sh) and 0xff) - ((d shr sh) and 0xff)) <= 3 }
            fun filled(x: Int) = (350 until 690).count { y -> near(bitmap.getColor(x, y), fill) }
            assertTrue(filled(12) >= 10, "круглая кнопка на полосе внизу экрана: точек заливки ${filled(12)}")
            assertEquals(0, filled(42), "шар сдвинут влево: на прежнем месте его нет")
        } finally {
            scene.close()
        }
    }

    /**
     * Ветка одним блоком (решение 34, заказчик 2026-12-18, 1а): «Ветка · 4 сообщения», строка из первого, последнее
     * целиком; раскрытая — теми же строками, что вложение. Снимок — для глаз, а проверяется, что полоса идёт через весь
     * блок: от «Ветка · N» до последнего сообщения.
     */
    @Test
    fun ветка_одним_блоком_с_полосой_через_весь() {
        fun say(id: Long, who: String, text: String, replyTo: Long = 0) =
            CommentEntry(id, who, text, id, 5, threadCommentId = if (replyTo == 0L) 0 else 1, replyTo = replyTo)
        val replies = listOf(say(2, "u2", "Ровный, но после дождя скользко", 1), say(3, "u1", "А где скользко?", 2), say(5, "u3", "У моста, там глина. Лучше обойти справа, по верхней тропе", 3))
        val first = say(1, "u1", "Обход ровный? Хотим пойти с коляской").copy(replies = 3, last = replies.last())
        val state = CommentsState(entries = listOf(say(4, "u4", "Спасибо за схему"), first), loaded = true, total = 5)
        val names = mapOf("u1" to "Аня", "u2" to "Борис", "u3" to "Вера", "u4" to "Глеб")
        fun shot(name: String, state: CommentsState, me: String): Bitmap {
            val scene = ImageComposeScene(width = 360, height = 560, density = Density(1f)) {
                CompositionLocalProvider(LocalFontFamily provides ReferenceFont.family) {
                    TimaTheme(colors = TimaColors.light) {
                        Box(Modifier.fillMaxSize().background(Tima.colors.surface)) {
                            CommentsScreen(state = state, nameOf = names::getValue, onBack = {}, onDraft = {}, onSend = {}, onReply = {}, myId = me)
                        }
                    }
                }
            }
            try {
                scene.render(0)
                scene.render(16_000_000)
                val image = scene.render(32_000_000)
                File("build/снимки").mkdirs()
                image.encodeToData()?.bytes?.let { File("build/снимки/$name.png").writeBytes(it) }
                return Bitmap.makeFromImage(image)
            } finally {
                scene.close()
            }
        }
        val folded = shot("comments-branch", state, me = "u1")
        shot("comments-branch-open", state.copy(open = setOf(1L), replies = mapOf(1L to replies)), me = "u1")
        val line = TimaColors.light.text.copy(alpha = 0.35f).compositeOver(TimaColors.light.surface).toArgb()
        fun near(c: Int, d: Int) = listOf(16, 8, 0).all { sh -> kotlin.math.abs(((c shr sh) and 0xff) - ((d shr sh) and 0xff)) <= 3 }
        // Полоса — в колонке 23: поле ленты 16 и половина колонки полосы 15 минус сдвиг пары 8.
        val column = (21..25).maxOf { x -> (0 until 560).count { y -> near(folded.getColor(x, y), line) } }
        assertTrue(column >= 90, "полоса связывает строку первого сообщения и последнее: точек $column")
    }

    /**
     * Заказчик 2026-12-10: «сделать пузырь для „N ответов“ и „скрыть ответы“ цветом полосы… рамку пузыря, а не поменять
     * цвет его». У закрытого вложения «↳ N ответов» прежде был просто текст — теперь пузырь с рамкой цвета полосы; у
     * раскрытого и у «скрыть ответы» — та же рамка поверх прежней заливки.
     */
    @Test
    fun ответы_и_скрыть_пузырём_с_рамкой_цвета_полосы() {
        val closed = CommentEntry(1, "u2", "zakrytoe-vlozhenie", 0, 5, replies = 3)
        val open = CommentEntry(5, "u2", "raskrytoe-vlozhenie", 1, 5, replies = 1)
        val reply = CommentEntry(6, "u2", "otvet", 2, 5, threadCommentId = 5, replyTo = 5)
        val state = CommentsState(entries = listOf(closed, open), open = setOf(5L), replies = mapOf(5L to listOf(reply)), loaded = true, total = 5)
        val scene = ImageComposeScene(width = 360, height = 700, density = Density(1f)) {
            CompositionLocalProvider(LocalFontFamily provides ReferenceFont.family) {
                TimaTheme(colors = TimaColors.light) {
                    Box(Modifier.fillMaxSize().background(Tima.colors.surface)) {
                        CommentsScreen(state = state, nameOf = { "Аня" }, onBack = {}, onDraft = {}, onSend = {},
                            onReply = {}, myId = "u1")
                    }
                }
            }
        }
        try {
            scene.render(0)
            scene.render(16_000_000)
            val image = scene.render(32_000_000)
            File("build/снимки").mkdirs()
            image.encodeToData()?.bytes?.let { File("build/снимки/comments-pills.png").writeBytes(it) }
            val bitmap = Bitmap.makeFromImage(image)
            val frame = TimaColors.light.text.copy(alpha = 0.35f).compositeOver(TimaColors.light.surface).toArgb()
            fun near(c: Int, d: Int) = listOf(16, 8, 0).all { sh -> kotlin.math.abs(((c shr sh) and 0xff) - ((d shr sh) and 0xff)) <= 3 }
            // Мимо полосы (её колонка — у левого края): верх и низ рамок трёх пузырей дают полторы сотни точек, буквы — единицы.
            val dots = (30 until 110).sumOf { x -> (0 until 700).count { y -> near(bitmap.getColor(x, y), frame) } }
            assertTrue(dots >= 120, "рамки цвета полосы у «N ответов» и «скрыть ответы»: точек $dots")
        } finally {
            scene.close()
        }
    }
}
