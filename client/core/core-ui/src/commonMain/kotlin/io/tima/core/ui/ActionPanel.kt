package io.tima.core.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Значок линией — контуры пути (24×24), как в макете (lucide). */
class LineIcon(vararg val paths: String)

/** Значки действий с человеком. */
object LineIcons {
    private const val PERSON = "M9 3a4 4 0 1 0 0 8a4 4 0 1 0 0-8Z"
    private const val SHOULDERS = "M16 21v-2a4 4 0 0 0-4-4H6a4 4 0 0 0-4 4v2"

    val call = LineIcon(
        "M22 16.92v3a2 2 0 0 1-2.18 2a19.79 19.79 0 0 1-8.63-3.07a19.5 19.5 0 0 1-6-6a19.79 19.79 0 0 1-3.07-8.67A2 2 0 0 1 4.11 2h3" +
            "a2 2 0 0 1 2 1.72a12.84 12.84 0 0 0 0.7 2.81a2 2 0 0 1-0.45 2.11L8.09 9.91a16 16 0 0 0 6 6l1.27-1.27a2 2 0 0 1 2.11-0.45" +
            "a12.84 12.84 0 0 0 2.81 0.7A2 2 0 0 1 22 16.92Z",
    )
    val video = LineIcon("M4 6h10a2 2 0 0 1 2 2v8a2 2 0 0 1-2 2H4a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2Z", "M16 10.5L22 7v10l-6-3.5")
    val people = LineIcon(SHOULDERS, PERSON, "M22 21v-2a4 4 0 0 0-3-3.87", "M16 3.13a4 4 0 0 1 0 7.75")
    val addPerson = LineIcon(SHOULDERS, PERSON, "M19 8v6", "M22 11h-6")
    val write = LineIcon("M4 5h16v11H9l-5 4z")
}

/** Ячейка панели действий. [main] — зелёная: вступить, подписаться, добавить в контакты. */
class PanelCell(val label: String, val glyph: LineIcon, val tag: String, val onClick: () -> Unit, val main: Boolean = false)

/**
 * Панель действий страницы — одна скруглённая плашка: значок над подписью, между ячейками черта. Стиль страницы группы (вариант
 * А, заказчик 2026-12-09), с 2026-12-18 и у страницы человека.
 *
 * **Строки — резиновые**: по [perRow] ячеек, сколько действий есть, столько строк и выйдет; неполная последняя растягивается на
 * всю ширину. Чего у страницы нет — того нет и здесь: ни пустой ячейки, ни пустой строки.
 */
@Composable
fun ActionPanel(cells: List<PanelCell>, modifier: Modifier = Modifier, perRow: Int = cells.size) {
    if (cells.isEmpty()) return
    val colors = Tima.colors
    Column(modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(colors.quiet)) {
        cells.chunked(perRow.coerceAtLeast(1)).forEachIndexed { r, row ->
            if (r > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(colors.line))
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                row.forEachIndexed { i, cell ->
                    if (i > 0) Box(Modifier.width(1.dp).fillMaxHeight().background(colors.line))
                    Cell(cell, Modifier.weight(1f).fillMaxHeight())
                }
            }
        }
    }
}

@Composable
private fun Cell(cell: PanelCell, modifier: Modifier) {
    val ink = if (cell.main) Tima.colors.confirmed else Tima.colors.text
    Column(
        modifier.clickable(onClick = cell.onClick).padding(start = 2.dp, end = 2.dp, top = 9.dp, bottom = 8.dp).testTag(cell.tag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        LineGlyph(cell.glyph, ink, 22.dp)
        // Одной строкой: не поместилось — обрезается многоточием, ячейка не растёт (заказчик 2026-12-09).
        Caption(cell.label, fontSize = TimaType.sz6, weight = FontWeight.Bold, color = ink, lineOne = true, textAlign = TextAlign.Center)
    }
}

/** Значок [icon] линией цветом [color]: вектор строится этим цветом, а не перекрашивается. */
@Composable
fun LineGlyph(icon: LineIcon, color: Color, size: Dp) {
    val vector = remember(icon, color) {
        val b = ImageVector.Builder(defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
        for (d in icon.paths) {
            b.addPath(
                pathData = addPathNodes(d),
                stroke = SolidColor(color),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
        }
        b.build()
    }
    Image(painter = rememberVectorPainter(vector), contentDescription = null, modifier = Modifier.size(size))
}
