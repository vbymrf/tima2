package io.tima.feature.shell

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.dp
import io.tima.core.ui.Tima
import io.tima.core.ui.TimaColors
import io.tima.core.ui.TimaShapes
import io.tima.core.ui.TimaSpacing
import io.tima.core.ui.TimaZones
import io.tima.core.ui.layoutFor

/**
 * Каркас окна, пока собирается состав приложения: база, ключи, сеть (беда 2026-12-31, решение заказчика 2027-01-01 —
 * «окно появляется сразу и не ждёт сборку»).
 *
 * **Здесь нечего нажать, и каркас этого не скрывает:** ни «Поиска», ни «Настроек», ни панели перехода. Кнопка,
 * которая три секунды не отвечает, хуже отсутствующей.
 *
 * **Имени окна тоже нет.** Какое окно откроется, ещё не известно — место хранится в базе, которую и открывают. Чужое
 * имя, сменившееся через секунду, читалось бы как сбой.
 *
 * **Один рисунок, а не три десятка элементов.** Каркас живёт ровно тогда, когда телефону не хватает процессора, и
 * каждая миллисекунда на него прибавляется к ожиданию списка. Поэтому ни текста, ни шапки из `core-ui`: размеры
 * взяты у них, а буква логотипа — два прямоугольника.
 *
 * На широком формате — только фон: раскладка из трёх областей встаёт целиком, и полоса шапки поперёк неё прыгнула бы.
 */
@Composable
fun StartFrame(modifier: Modifier = Modifier) {
    val colors = Tima.colors
    Box(
        modifier.fillMaxSize().drawBehind {
            drawRect(colors.surface)
            if (layoutFor(size.width.toDp()).phone) phoneFrame(colors)
        },
    )
}

private fun DrawScope.phoneFrame(colors: TimaColors) {
    val edge = 12.dp.toPx()
    val gap = TimaSpacing.about2.toPx()
    val plate = maxOf(TimaZones.zone1 - TimaSpacing.about4, 42.dp).toPx()
    val corner = CornerRadius(TimaShapes.smallSquare.toPx())
    // Шапка: подложка, плашка, белый квадрат логотипа с буквой, линия снизу — там же, где у `WindowHeader`.
    val header = plate + gap * 2
    drawRect(colors.functional, size = Size(size.width, header))
    drawRoundRect(colors.navigation, Offset(edge, gap), Size(size.width - edge * 2, plate), corner)
    val logo = 30.dp.toPx()
    val logoAt = Offset(edge + 10.dp.toPx(), gap + (plate - logo) / 2)
    drawRoundRect(colors.inPlate, logoAt, Size(logo, logo), corner)
    val stroke = 3.5.dp.toPx()
    val letter = 10.dp.toPx()
    val letterAt = logoAt + Offset((logo - letter) / 2, (logo - letter * 1.15f) / 2)
    drawRect(colors.navigation, letterAt, Size(letter, stroke))
    drawRect(colors.navigation, letterAt + Offset((letter - stroke) / 2, 0f), Size(stroke, letter * 1.15f))
    drawRect(colors.line, Offset(0f, header - 1.dp.toPx()), Size(size.width, 1.dp.toPx()))
    // Строки списка: круг и две полоски разной длины.
    val avatar = 44.dp.toPx()
    val bar = 12.dp.toPx()
    val left = TimaSpacing.about4.toPx()
    val textLeft = left + avatar + TimaSpacing.about3.toPx()
    val room = size.width - textLeft - left
    val round = CornerRadius(bar / 2)
    repeat(ROWS) { at ->
        val top = header + TimaSpacing.about4.toPx() * (at + 1) + avatar * at
        drawCircle(colors.functional, avatar / 2, Offset(left + avatar / 2, top + avatar / 2))
        val lines = top + (avatar - bar * 2 - gap) / 2
        drawRoundRect(colors.functional, Offset(textLeft, lines), Size(room * if (at % 2 == 0) 0.55f else 0.4f, bar), round)
        drawRoundRect(colors.functional, Offset(textLeft, lines + bar + gap), Size(room * if (at % 3 == 0) 0.85f else 0.7f, bar), round)
    }
}

/** Сколько строк обозначить: столько переписок встаёт на экран невысокого телефона. */
private const val ROWS = 7
