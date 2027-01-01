package io.tima.feature.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import io.tima.core.ui.Field
import io.tima.core.ui.IconButton
import io.tima.core.ui.ProvidePlace
import io.tima.core.ui.TextPlace
import io.tima.core.ui.Tima
import io.tima.core.ui.TimaSpacing

/** Метки поиска по ленте — для сценариев. */
object WallSearchTags {
    const val FIELD = "wall:search.field"
    const val CLOSE = "wall:search.close"
}

/**
 * Строка поиска над лентой (ПЛАН-(ОЛ) Р27): открывает её кнопка поиска шапки, закрывает — она же, «✕» или системная
 * «Назад». Найденное показывает сама лента, тем же видом.
 */
@Composable
fun WallSearchField(query: String, hint: String, onQuery: (String) -> Unit, onClose: () -> Unit) = ProvidePlace(TextPlace.TABS) {
    Row(
        Modifier.fillMaxWidth().background(Tima.colors.functional).padding(horizontal = TimaSpacing.about4, vertical = TimaSpacing.about2),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(TimaSpacing.about2),
    ) {
        Field(value = query, onChange = onQuery, modifier = Modifier.weight(1f).testTag(WallSearchTags.FIELD), hint = hint, lineOne = true, autoFocus = true, narrow = true)
        IconButton(glyph = "✕", onClick = onClose, modifier = Modifier.testTag(WallSearchTags.CLOSE))
    }
}
