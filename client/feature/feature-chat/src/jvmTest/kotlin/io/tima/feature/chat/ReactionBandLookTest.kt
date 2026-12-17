package io.tima.feature.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.Density
import io.tima.core.ui.LocalFontFamily
import io.tima.core.ui.Tima
import io.tima.core.ui.TimaColors
import io.tima.core.ui.TimaTheme
import io.tima.domain.chat.EmotionCount
import io.tima.domain.chat.Reactions
import io.tima.testui.ReferenceFont
import org.jetbrains.skia.Bitmap
import java.io.File
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Вид плашки откликов (заказчик 2026-12-17): моя оценка — цветом шапки, кружок числа перекрывает рамку квадрата,
 * полоса уже. Плотность 4 — половинки точек ложатся на целые пиксели.
 */
class ReactionBandLookTest {

    private val density = 4
    private val colors = TimaColors.light
    private val counts = listOf("approval", "laughter", "interest").mapIndexed { i, e -> EmotionCount(e, 9 - i) }

    /** Первый квадрат стоит на 24 точках слева и 6,5 сверху (поле 16 и 1,5 плюс выступ кружка 8 и 5). */
    private val left = 24f
    private val top = 6.5f

    private class Shot(val bitmap: Bitmap, val heightPx: Int)

    private fun shoot(name: String, reactions: Reactions, wrap: Boolean = false): Shot {
        var height = 0
        val scene = ImageComposeScene(width = 360 * density, height = 90 * density, density = Density(density.toFloat())) {
            CompositionLocalProvider(LocalFontFamily provides ReferenceFont.family) {
                TimaTheme(colors = colors) {
                    Box(Modifier.fillMaxSize().background(Tima.colors.surface)) {
                        ReactionBand(
                            reactions, onEmotions = {}, modifier = Modifier.onSizeChanged { height = it.height },
                            comments = if (wrap) null else 3, vote = 0, wrap = wrap,
                        )
                    }
                }
            }
        }
        try {
            scene.render(0)
            val image = scene.render(16_000_000)
            File("build/снимки").mkdirs()
            image.encodeToData()?.bytes?.let { File("build/снимки/$name.png").writeBytes(it) }
            return Shot(Bitmap.makeFromImage(image), height)
        } finally {
            scene.close()
        }
    }

    private fun Shot.at(x: Float, y: Float): Int = bitmap.getColor((x * density).toInt(), (y * density).toInt())

    private fun near(c: Int, want: Color): Boolean {
        val d = want.toArgb()
        return listOf(16, 8, 0).all { sh -> abs(((c shr sh) and 0xff) - ((d shr sh) and 0xff)) <= 4 }
    }

    @Test
    fun моя_оценка_обведена_цветом_шапки_а_чужая_серым() {
        val shot = shoot("reaction-band-mine", Reactions(counts, mine = "approval"))
        // Левая рамка квадрата, ниже кружка числа.
        assertTrue(near(shot.at(left + 1f, top + 20f), colors.navigation), "рамка моей оценки — цвет шапки")
        // Кружок числа — той же заливкой: точка слева от цифры.
        assertTrue(near(shot.at(left - 6f, top + 3.5f), colors.navigation), "кружок моего числа — цвет шапки")
        // Соседний квадрат — обычной рамкой.
        assertTrue(near(shot.at(left + 40.5f, top + 20f), colors.border.compositeOver(colors.surface)), "чужая — серая")
    }

    @Test
    fun рамка_квадрата_не_видна_сквозь_кружок_числа() {
        val shot = shoot("reaction-band", Reactions(counts, mine = null))
        // Прямой участок левой рамки начинается в 7 точках от угла; на высоте 8,5 он под кружком, ниже цифры.
        assertTrue(near(shot.at(left + 0.5f, top + 8.5f), colors.surface), "под кружком рамки не видно")
        // Та же рамка ниже кружка — на месте: проверяется то самое место, а не пустота рядом.
        assertTrue(near(shot.at(left + 0.5f, top + 20f), colors.border.compositeOver(colors.surface)), "ниже кружка рамка есть")
    }

    @Test
    fun полоса_уже_чем_была() {
        // Было 56: 13 над квадратами, 30 квадрат, 13 под ними. Стало 6,5 + 30 + 9.
        assertEquals((45.5f * density).toInt(), shoot("reaction-band", Reactions(counts)).heightPx)
        // Окно комментариев: хвостика у пузыря нет — 6,5 + 30 + 5,5.
        assertEquals(42 * density, shoot("reaction-band-wrap", Reactions(counts), wrap = true).heightPx)
    }
}
