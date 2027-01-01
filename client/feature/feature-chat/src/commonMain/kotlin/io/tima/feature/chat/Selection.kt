package io.tima.feature.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.tima.core.ui.Caption
import io.tima.core.ui.Chip
import io.tima.core.ui.ChipKind
import io.tima.core.ui.IconButton
import io.tima.core.ui.ProvidePlace
import io.tima.core.ui.TextPlace
import io.tima.core.ui.Tima
import io.tima.core.ui.TimaSpacing
import io.tima.core.ui.TimaType
import io.tima.core.ui.TimaZones
import io.tima.core.ui.words
import io.tima.domain.chat.ChatLine

/** Метки выбора сообщений (СЦЕНАРИИ-ПО-ОКНАМ, «Переписка»). */
object SelectTags {
    const val MARK = "msg:select.mark"
    const val BAR = "chat:select.bar"
    const val CLOSE = "chat:select.close"
    fun action(key: String) = "chat:select.$key"
}

/**
 * Выбор нескольких сообщений (заказчик 2026-10-19): долгое нажатие ставит галочку — у своих слева,
 * у чужих справа; пока что-то выбрано, обычное нажатие ставит и снимает галочку вместо меню.
 */
class ChatSelection(val keys: Set<String>, val toggle: (ChatLine) -> Unit) {
    val active: Boolean get() = keys.isNotEmpty()
}

val LocalChatSelection = staticCompositionLocalOf<ChatSelection?> { null }

/** Выбирается ли сообщение: служебное и удалённое — нет. */
internal fun selectable(line: ChatLine): Boolean = !line.deleted && (line.text != null || line.rich != null)

/** Галочка выбора рядом с сообщением. */
@Composable
internal fun SelectMark(on: Boolean, onClick: (() -> Unit)? = null) {
    val colors = Tima.colors
    Box(
        // Галочка нажимается сама (заказчик 2026-10-21): по ней выбор ставят и снимают.
        (if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 6.dp).size(26.dp)
            .background(if (on) colors.navigation else colors.surface, CircleShape)
            .border(2.dp, if (on) colors.navigation else colors.line, CircleShape)
            .testTag(SelectTags.MARK),
        contentAlignment = Alignment.Center,
    ) {
        if (on) Caption("✓", fontSize = 15.sp, weight = FontWeight.Black, color = colors.onAccent)
    }
}

/**
 * Полоса выбора на месте строки ввода: сколько выбрано и что с ними сделать — в Подборку,
 * скопировать, сохранить, переслать, удалить; «✕» — выйти из выбора. «Скопировать» — только когда среди
 * выбранного есть сообщения с текстом, «Сохранить» — когда есть файлы и фото (заказчик 2026-10-22).
 *
 * **Все действия видны сразу, в несколько строк** (заказчик 2026-12-31: «размести их все на нескольких
 * строчках. Размер шрифта как с меню при нажатии одиночном»). До того они стояли одним рядом с прокруткой
 * вбок, и «Переслать» с «Удалить» уходили за край — о них надо было знать. Теперь сверху «✕» и «Выбрано: N»,
 * под ними — действия чипами с переносом, надписью размером пунктов меню сообщения и под тот же ряд
 * настроек «Меню».
 */
@Composable
fun SelectionBar(
    count: Int,
    onPick: (() -> Unit)?,
    onCopy: (() -> Unit)?,
    onSave: (() -> Unit)? = null,
    onForward: (() -> Unit)?,
    /** `null` — «Удалить» нет: подписчик канала (ПЛАН-(СЦ) §1.18, 8). */
    onDelete: (() -> Unit)?,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    /** «На Стену» — каждое выбранное отдельной записью (ПЛАН-(ОЛ) §4); `null` — чипа нет. */
    onToWall: (() -> Unit)? = null,
    /** Слово на удалении: у Стены — «Убрать со Стены» (§3.4); `null` — «Удалить». */
    deleteLabel: String? = null,
) {
    val colors = Tima.colors
    val w = Tima.words.chat
    // Крупный чип: надпись — как пункт меню сообщения, поля — под палец.
    @Composable
    fun Action(label: String, key: String, kind: ChipKind, onClick: () -> Unit) = Chip(
        label,
        kind = kind,
        onClick = onClick,
        labelSize = TimaType.sz4,
        horizontalPadding = 14.dp,
        verticalPadding = 8.dp,
        modifier = Modifier.testTag(SelectTags.action(key)),
    )
    ProvidePlace(TextPlace.MENU) {
        Column(
            modifier.fillMaxWidth().heightIn(min = TimaZones.zone4).background(colors.functional)
                // Полоса закрывает строку ввода целиком: нажатие мимо кнопок не уходит под неё.
                .pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent() } }
                .padding(horizontal = TimaSpacing.about3, vertical = TimaSpacing.about2)
                .testTag(SelectTags.BAR),
            verticalArrangement = Arrangement.spacedBy(TimaSpacing.about2),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(TimaSpacing.about2)) {
                IconButton(glyph = "✕", onClick = onClose, modifier = Modifier.testTag(SelectTags.CLOSE))
                Caption(w.selected(count), fontSize = TimaType.sz4, weight = FontWeight.Bold, lineOne = true)
            }
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(TimaSpacing.about2),
                verticalArrangement = Arrangement.spacedBy(TimaSpacing.about2),
            ) {
                onPick?.let { Action(w.selectPick, "pick", ChipKind.Quiet, it) }
                onToWall?.let { Action(Tima.words.wall.chipToWall, "wall", ChipKind.Quiet, it) }
                onCopy?.let { Action(w.selectCopy, "copy", ChipKind.Quiet, it) }
                onSave?.let { Action(w.fileSaveAs, "save", ChipKind.Quiet, it) }
                onForward?.let { Action(w.selectForward, "forward", ChipKind.Quiet, it) }
                onDelete?.let { Action(deleteLabel ?: w.selectDelete, "delete", ChipKind.Selected, it) }
            }
        }
    }
}
