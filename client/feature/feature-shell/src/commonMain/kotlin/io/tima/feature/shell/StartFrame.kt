package io.tima.feature.shell

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.tima.core.ui.Tima
import io.tima.core.ui.TimaSpacing
import io.tima.core.ui.WindowHeader
import io.tima.core.ui.bottomLine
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
 * На широком формате — только фон: раскладка из трёх областей встаёт целиком, и полоса шапки поперёк неё прыгнула бы.
 */
@Composable
fun StartFrame(modifier: Modifier = Modifier) = BoxWithConstraints(modifier.fillMaxSize().background(Tima.colors.surface)) {
    // Формат — по ширине: `LayoutLocal` раздаёт `Stage`, а каркас стоит на её месте.
    if (layoutFor(maxWidth).phone) PhoneStartFrame()
}

@Composable
private fun PhoneStartFrame() {
    val colors = Tima.colors
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.bottomLine(colors.line)) { WindowHeader(title = "", logo = WINDOW_LOGO) }
        Column(
            Modifier.padding(horizontal = TimaSpacing.about4, vertical = TimaSpacing.about4),
            verticalArrangement = Arrangement.spacedBy(TimaSpacing.about4),
        ) {
            repeat(ROWS) { at ->
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(TimaSpacing.about3),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(44.dp).background(colors.functional, CircleShape))
                    Column(verticalArrangement = Arrangement.spacedBy(TimaSpacing.about2)) {
                        Bar(if (at % 2 == 0) 0.55f else 0.4f)
                        Bar(if (at % 3 == 0) 0.85f else 0.7f)
                    }
                }
            }
        }
    }
}

/** Полоска на месте строки текста — доля ширины. */
@Composable
private fun Bar(share: Float) =
    Box(Modifier.fillMaxWidth(share).height(12.dp).background(Tima.colors.functional, RoundedCornerShape(6.dp)))

/** Сколько строк обозначить: столько переписок встаёт на экран невысокого телефона. */
private const val ROWS = 7
