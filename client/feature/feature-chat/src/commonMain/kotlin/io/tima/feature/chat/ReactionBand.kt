package io.tima.feature.chat

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.tima.core.ui.Caption
import io.tima.core.ui.Tima
import io.tima.core.ui.TimaSpacing
import io.tima.core.ui.TimaType
import io.tima.core.ui.words
import io.tima.domain.chat.Emotion
import io.tima.domain.chat.Reactions

/**
 * Плашка откликов (ПЛАН-(КВ), решения 10, 11, 17–20; макет `пробы-комментарии/плашка-откликов.css`).
 *
 * Под записью во всю ширину экрана, одной ширины в «Ленте» и «Статье»: эмоции — квадратами, как аватары,
 * число каждой — в левом верхнем углу, моя — рамкой и числом цвета шапки (заказчик 2026-12-17; была чёрной);
 * дальше прямоугольный пузырь
 * комментариев; после — палец вверх и палец вниз. Эмоций нет — «😊 0», комментариев нет — «💬 0», и вокруг
 * того же элемента — пунктир. Обсуждение закрыто — пузырь перечёркнут.
 *
 * Эмоции видны все, без «+N»: не помещаются — складываются, как аватары, с малым наездом — правая часть
 * квадрата уходит под следующий, число в углу видно ([overlapStep]). В окне комментариев ([wrap]) — все
 * целиком, лишние переносятся на новую строку, рядом «Оценить»; пузыря нет — число в шапке окна.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReactionBand(
    reactions: Reactions,
    onEmotions: () -> Unit,
    modifier: Modifier = Modifier,
    /** Число комментариев с ответами; `null` — пузыря нет. */
    comments: Int? = null,
    closed: Boolean = false,
    onComments: () -> Unit = {},
    /** Свой палец; `null` — пальцев нет (не канал или команда канала). */
    vote: Int? = null,
    onVote: (Int) -> Unit = {},
    /** Окно комментариев: все эмоции целиком с переносом и «Оценить». */
    wrap: Boolean = false,
    /** Справа, на месте пальцев: корзина «Убрать со Стены» (ПЛАН-(ОЛ), Р2); `null` — ничего. */
    trailing: (@Composable () -> Unit)? = null,
) {
    val colors = Tima.colors
    val shown = reactions.counts.mapNotNull { c -> Emotion.of(c.emotion)?.let { it to c.count } }
        .filter { it.second > 0 }.sortedByDescending { it.second }
    val edge = colors.text.copy(alpha = 0.06f)
    Row(
        modifier.fillMaxWidth().background(colors.functional)
            .drawBehind {
                drawLine(edge, Offset(0f, 0f), Offset(size.width, 0f), 1.dp.toPx())
                drawLine(edge, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx())
            }
            // Полоса уже (заказчик 2026-12-17): над квадратами 6,5 вместо 13 (−50%), под ними 9 вместо 13 (−30%);
            // в окне комментариев хвостика нет — под квадратами 5,5 вместо 8.
            .padding(start = TimaSpacing.about4, end = 12.dp, top = 1.5.dp, bottom = if (wrap) 5.5.dp else 4.dp)
            .testTag(RecordTags.BAND),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val squares: @Composable () -> Unit = {
            if (shown.isEmpty()) EmotionSquare("😊", 0, mine = false)
            else for ((e, n) in shown) EmotionSquare(e.sign, n, mine = e.key == reactions.mine)
        }
        if (wrap) {
            FlowRow(
                Modifier.weight(1f).clickable(onClick = onEmotions).testTag(RecordTags.EMOTIONS),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                val corner = Modifier.padding(start = BADGE_LEFT, top = BADGE_UP)
                if (shown.isEmpty()) Box(corner) { EmotionSquare("😊", 0, mine = false) }
                else for ((e, n) in shown) Box(corner) { EmotionSquare(e.sign, n, mine = e.key == reactions.mine) }
                Box(Modifier.padding(start = 6.dp, top = BADGE_UP).height(30.dp), contentAlignment = Alignment.CenterStart) {
                    Caption(
                        if (reactions.mine != null) Tima.words.comments.rateChange else Tima.words.comments.rate,
                        fontSize = TimaType.sz5, weight = FontWeight.Bold, color = colors.text.copy(alpha = 0.7f),
                    )
                }
            }
        } else {
            Row(Modifier.weight(1f), verticalAlignment = Alignment.Bottom) {
                OverlapRow(
                    Modifier.weight(1f, fill = false).padding(bottom = 5.dp).clickable(onClick = onEmotions)
                        .testTag(RecordTags.EMOTIONS),
                    content = squares,
                )
                if (comments != null) {
                    Spacer(Modifier.width(12.dp))
                    CommentsBubble(comments, closed, onComments)
                }
            }
        }
        if (vote != null) {
            Spacer(Modifier.width(8.dp))
            Thumbs(vote, onVote)
        }
        if (trailing != null) {
            Spacer(Modifier.width(8.dp))
            trailing()
        }
    }
}

/**
 * Квадрат эмоции: знак посередине, число — в левом верхнем углу; моя — цветом шапки; ноль — пунктиром.
 *
 * Рамка квадрата лежит **отдельным слоем под числом**: `Modifier.border` рисует поверх содержимого, и рамка самого
 * квадрата проходила по кружку числа — видны были оба контура, а толстая рамка «моей» резала цифру.
 */
@Composable
private fun EmotionSquare(sign: String, n: Int, mine: Boolean) {
    val colors = Tima.colors
    val zero = n == 0
    val shape = RoundedCornerShape(7.dp)
    val dashedLine = colors.text.copy(alpha = 0.62f)
    Box(Modifier.size(30.dp), contentAlignment = Alignment.Center) {
        Box(
            Modifier.matchParentSize().then(
                if (zero) Modifier.dashed(dashedLine, 7.dp)
                else Modifier.background(colors.surface, shape)
                    .border(if (mine) 2.dp else 1.dp, if (mine) colors.navigation else colors.border, shape),
            ),
        )
        Caption(sign, fontSize = 16.sp, color = if (zero) colors.text.copy(alpha = 0.62f) else colors.text)
        val badge = RoundedCornerShape(9.dp)
        Box(
            Modifier.align(Alignment.TopStart).offset(x = -BADGE_LEFT, y = -BADGE_UP).heightIn(min = 17.dp).widthIn(min = 17.dp)
                .then(
                    when {
                        mine -> Modifier.background(colors.navigation, badge)
                        zero -> Modifier.background(colors.functional, badge).dashed(dashedLine, 9.dp)
                        else -> Modifier.background(colors.surface, badge).border(1.dp, colors.border, badge)
                    },
                )
                .padding(horizontal = 4.dp),
            contentAlignment = Alignment.Center,
        ) {
            Caption("$n", fontSize = 9.5.sp, weight = FontWeight.Bold, color = if (mine) colors.onAccent else colors.text)
        }
    }
}

/** Прямоугольный пузырь комментариев с хвостиком снизу слева; ноль — пунктиром; закрыто — перечёркнут. */
@Composable
private fun CommentsBubble(n: Int, closed: Boolean, onClick: () -> Unit) {
    val colors = Tima.colors
    val zero = n == 0
    val line = if (zero) colors.text.copy(alpha = 0.62f) else colors.border
    val shape = RoundedCornerShape(5.dp)
    val fill = if (zero) colors.functional else colors.surface
    val strike = colors.text
    Box(Modifier.height(35.dp)) {
        Row(
            Modifier.height(30.dp)
                .then(if (zero) Modifier.dashed(line, 5.dp) else Modifier.background(fill, shape).border(1.dp, line, shape))
                .clickable(onClick = onClick)
                .drawWithContent {
                    drawContent()
                    // Обсуждение закрыто — перечёркнуто (решение 20).
                    if (closed) {
                        drawLine(strike, Offset(-4.dp.toPx(), size.height * 0.75f), Offset(size.width + 4.dp.toPx(), size.height * 0.25f), 2.dp.toPx())
                    }
                }
                .padding(horizontal = 11.dp)
                .testTag(RecordTags.COMMENTS)
                .semantics { if (closed) contentDescription = "closed" },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Caption("💬 $n", fontSize = TimaType.sz5, weight = FontWeight.Bold, color = if (zero) colors.text.copy(alpha = 0.7f) else colors.text)
        }
        // Хвостик: заливкой перекрывает кусок нижней рамки, боками продолжает её.
        Canvas(Modifier.offset(x = 7.dp, y = 29.dp).size(9.dp, 6.dp)) {
            val p = Path().apply { moveTo(0f, 0f); lineTo(size.width, 0f); lineTo(2.dp.toPx(), size.height); close() }
            drawPath(p, fill)
            val stroke = Stroke(1.dp.toPx(), pathEffect = if (zero) PathEffect.dashPathEffect(floatArrayOf(3f, 3f)) else null)
            val sides = Path().apply { moveTo(0f, 0f); lineTo(2.dp.toPx(), size.height); lineTo(size.width, 0f) }
            drawPath(sides, line, style = stroke)
        }
    }
}

/**
 * Эмоции рядом, а не помещаются — с наездом: шаг сжимается, но не меньше [MIN_STEP], иначе числа в углах
 * соседних квадратов налезают друг на друга. Слева — место под число первого квадрата.
 */
@Composable
private fun OverlapRow(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Layout(content, modifier) { measurables, constraints ->
        val placeables = measurables.map { it.measure(Constraints()) }
        val pad = BADGE_LEFT.roundToPx()
        val up = BADGE_UP.roundToPx()
        if (placeables.isEmpty()) return@Layout layout(pad, up) {}
        val size = placeables.first().width
        val step = overlapStep(
            count = placeables.size,
            size = size,
            gap = 10.dp.roundToPx(),
            minStep = MIN_STEP.roundToPx(),
            available = if (constraints.hasBoundedWidth) constraints.maxWidth - pad else Int.MAX_VALUE,
        )
        val width = pad + step * (placeables.size - 1) + size
        val height = placeables.maxOf { it.height } + up
        layout(width.coerceIn(constraints.minWidth, maxOf(constraints.minWidth, constraints.maxWidth)), height) {
            // Позже поставленный — сверху: правая часть квадрата уходит под следующий.
            placeables.forEachIndexed { i, p -> p.place(pad + i * step, up) }
        }
    }
}

private val MIN_STEP: Dp = 13.dp

/**
 * Насколько кружок числа выходит за квадрат — влево и вверх. Вверх было 8: полоса сузилась, над квадратом осталось
 * 6,5 точки, и кружок вылезал бы за её край.
 */
private val BADGE_LEFT: Dp = 8.dp
private val BADGE_UP: Dp = 5.dp

/**
 * Шаг между левыми краями квадратов: с зазором, если помещаются; иначе — сколько влезает, но не меньше
 * [minStep]. Чистая функция — проверяется тестом без экрана.
 */
internal fun overlapStep(count: Int, size: Int, gap: Int, minStep: Int, available: Int): Int {
    if (count < 2) return size + gap
    val natural = count * size + (count - 1) * gap
    if (natural <= available) return size + gap
    return maxOf(minStep, (available - size) / (count - 1))
}

/** Пунктирная рамка со скруглением — у пустого: «0» и пунктир вокруг (решение 17). */
private fun Modifier.dashed(color: Color, radius: Dp): Modifier = drawBehind {
    val stroke = Stroke(width = 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx())))
    drawRoundRect(color, cornerRadius = CornerRadius(radius.toPx()), style = stroke)
}
