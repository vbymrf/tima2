package io.tima.feature.shell

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.unit.Density
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.tima.core.ui.Avatar
import io.tima.core.ui.AvatarSize
import io.tima.core.ui.Caption
import io.tima.core.ui.IconButton
import io.tima.core.ui.LocalHeaderEdges
import io.tima.core.ui.LocalSubwindowEmblem
import io.tima.core.ui.ProvidePlace
import io.tima.core.ui.SubwindowEmblem
import io.tima.core.ui.SubwindowHeader
import io.tima.core.ui.TextPlace
import io.tima.core.ui.Tima
import io.tima.core.ui.TimaColors
import io.tima.core.ui.TimaType
import io.tima.core.ui.words
import kotlin.math.hypot

/** Ярлычок вида (ПЛАН-(ВУ) ВУ-В1, 1б): конверт — сообщение, трубка — пропущенный, пузырь — ответ вам. */
enum class InsideSign(val glyph: String) { Letter("✉️"), Missed("📞"), Reply("💬"), Group("👥") }

/**
 * Одно пришедшее, готовое к показу.
 *
 * @param title от кого; у ответа — с местом: «Аня · Новости района».
 * @param text само сообщение; `null` — не показывать («только имя» или текста нет).
 * @param alarm текст тревожным цветом: «Пропущенный звонок».
 */
class InsideItem(
    val key: String,
    val sign: InsideSign,
    val title: String,
    val text: String?,
    val letters: String,
    val picture: String? = null,
    val time: String = "",
    val alarm: Boolean = false,
)

/**
 * Уведомления внутри приложения — что нарисовать (ПЛАН-(ВУ), макет `пробы-уведомления/внутри-приложения.html`).
 *
 * @param items от старого к новому, не пусто.
 * @param oneFace все от одного человека: на эмблеме его фото, если оно есть.
 * @param spinning дуга бежит — 5 секунд после каждого нового.
 */
class InsideNotice(
    val items: List<InsideItem>,
    val oneFace: Boolean,
    val open: Boolean,
    val look: InsideLook,
    val spinning: Boolean,
    val onToggle: () -> Unit,
    val onClose: () -> Unit,
    val onOpen: (String) -> Unit,
) {
    internal val twoLines: Boolean get() = look != InsideLook.One
}

/** Вид в чатах и комментариях: аватаром в шапке, блоком в одну строку, в две (заказчик 2026-12-18). */
enum class InsideLook { Face, One, Two }

/** Метки для сценариев — учёт `СЦЕНАРИИ-ПО-ОКНАМ.md`. */
object InsideTags {
    const val EMBLEM = "inapp:emblem"
    const val CARD = "inapp:card"
    const val TEXT = "inapp:text"
    const val CLOSE = "inapp:close"
    const val LIST = "inapp:list"
    const val ROW = "inapp:row"
}

/**
 * Эмблема: рамка янтарём бежит по контуру, внутри — ярлычок последнего и сколько всего; всё от одного человека с фото —
 * его фото, а число со второго (решения 3, 5, 6). Нажатие раскрывает список и сворачивает.
 *
 * [thin] — для карточки в одну строку: ярлычок и число рядом, иначе эмблема держала бы высоту двух строк.
 */
@Composable
fun InsideEmblem(n: InsideNotice, modifier: Modifier = Modifier, thin: Boolean = false) {
    val colors = Tima.colors
    val last = n.items.last()
    val count = n.items.size
    val number = if (count > 99) "99+" else count.toString()
    val face = n.oneFace && last.picture != null
    val outer = if (thin) 28.dp else 36.dp
    val inner = outer - RING * 2
    val round = if (thin) 8.dp else 10.dp
    val angle = if (n.spinning) spin() else remember { mutableStateOf(0f) }
    val label = Tima.words.settings2.insideNew(count)
    Box(
        modifier
            .then(if (thin && !face) Modifier.height(outer).widthIn(min = 46.dp) else Modifier.size(outer))
            .ring(colors.activity, colors.activity.copy(alpha = 0.35f).compositeOver(colors.surface), round, angle)
            .clickable(onClick = n.onToggle)
            .semantics { contentDescription = label }
            .testTag(InsideTags.EMBLEM),
        contentAlignment = Alignment.Center,
    ) {
        // Подложка белая в обеих темах — как у логотипа, который эмблема заменяет; число на ней чёрное — как на янтаре.
        val plate = Modifier.clip(RoundedCornerShape(round - RING)).background(colors.inPlate)
        when {
            face -> Box(plate.size(inner), contentAlignment = Alignment.Center) {
                Avatar(letters = last.letters, picture = last.picture, size = AvatarSize.Small)
            }
            thin -> Row(
                plate.height(inner).widthIn(min = 40.dp).padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Caption(last.sign.glyph, fontSize = 11.sp, lineOne = true)
                Caption(number, fontSize = 13.sp, weight = FontWeight.ExtraBold, color = colors.onAmber, lineOne = true)
            }
            else -> Column(plate.size(inner), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                Caption(last.sign.glyph, fontSize = 10.sp, lineOne = true)
                Caption(number, fontSize = 11.sp, weight = FontWeight.ExtraBold, color = colors.onAmber, lineOne = true)
            }
        }
        if (face && count > 1) {
            Box(
                Modifier.align(Alignment.BottomEnd).offset(5.dp, 5.dp).heightIn(min = 16.dp).widthIn(min = 16.dp)
                    .background(colors.activity, CircleShape).padding(horizontal = 4.dp),
                contentAlignment = Alignment.Center,
            ) { Caption(number, fontSize = 10.sp, weight = FontWeight.ExtraBold, color = colors.onAmber, lineOne = true) }
        }
    }
}

/**
 * Эмблема на месте логотипа. Занимает ровно его 30 точек, а рисуется на 36: иначе шапка подросла бы от прихода
 * сообщения, и всё под ней прыгнуло бы.
 */
@Composable
fun InsideHeaderEmblem(n: InsideNotice) {
    Box(Modifier.size(30.dp), contentAlignment = Alignment.Center) { InsideEmblem(n, Modifier.requiredSize(36.dp)) }
}

/** Во сколько образец мельче настоящего. */
private const val SAMPLE = 0.68f

/**
 * Как будет выглядеть в чате — образец к настройке: настоящие шапка, эмблема и карточка, только без нажатий. В дереве экрана
 * его нет: иначе сценарий принял бы его за пришедшее.
 */
@Composable
fun InsideLookSample(look: InsideLook, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = Tima.colors
    val words = Tima.words.settings2
    val n = remember(look, words) {
        InsideNotice(
            items = listOf("a", "b").map { InsideItem(it, InsideSign.Letter, words.insideSampleName, words.insideSampleText, words.insideSampleName.take(1)) },
            oneFace = false, open = false, look = look, spinning = false, onToggle = {}, onClose = {}, onOpen = {},
        )
    }
    val shape = RoundedCornerShape(10.dp)
    val real = LocalDensity.current
    Box(modifier.fillMaxWidth().clip(shape).background(colors.surface).border(1.dp, colors.border, shape)) {
        // Мельче настоящего целиком, вместе с буквами: рядом в строке ещё значок и стрелка (заказчик 2026-12-18).
        CompositionLocalProvider(LocalDensity provides Density(real.density * SAMPLE, real.fontScale)) {
        Column(Modifier.clearAndSetSemantics { }) {
            CompositionLocalProvider(
                LocalHeaderEdges provides null,
                LocalSubwindowEmblem provides if (look == InsideLook.Face) SubwindowEmblem({ true }) { InsideEmblem(n) } else null,
            ) { SubwindowHeader(words.insideSampleChat, onBack = {}, onMore = {}) }
            if (look != InsideLook.Face) InsideCard(n, 120.dp, Modifier.padding(6.dp))
        }
        }
        Box(Modifier.matchParentSize().clickable(onClick = onClick))
    }
}

/**
 * Карточка под шапкой подокна (решения 4, 7–9): эмблема, имя и текст последнего, крестик. Раскрыта — под последним
 * остальные, новые сверху, с прокруткой; крестик по-прежнему один. [maxHeight] — половина экрана.
 *
 * Смахнуть — в любую сторону. Раскрытый список вверх и вниз прокручивается, поэтому его закрывают вправо и влево, а
 * верхней строкой — куда угодно.
 */
@Composable
fun InsideCard(n: InsideNotice, maxHeight: Dp, modifier: Modifier = Modifier) {
    val last = n.items.last()
    val shift = remember { mutableStateOf(Offset.Zero) }
    ProvidePlace(TextPlace.LISTS) {
        Column(modifier.paper(shift, maxHeight).swipeAway(shift, any = false, n.onClose).testTag(InsideTags.CARD)) {
            val pad = if (n.twoLines) 8.dp else 5.dp
            Row(
                Modifier.fillMaxWidth().swipeAway(shift, any = true, n.onClose).padding(start = 12.dp, end = 8.dp, top = pad, bottom = pad),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                InsideEmblem(n, thin = !n.twoLines)
                Box(Modifier.weight(1f).clickable { n.onOpen(last.key) }.testTag(InsideTags.TEXT)) {
                    if (n.twoLines) {
                        Column {
                            Title(last, withSign = n.open)
                            last.text?.let { Words(it, last.alarm, lines = 1) }
                        }
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            // Имя уступает: длинное ужимается, а тексту остаётся не меньше половины строки.
                            Box(if (last.text == null) Modifier else Modifier.widthIn(max = 150.dp)) { Title(last, withSign = n.open) }
                            last.text?.let { Words(it, last.alarm, lines = 1) }
                        }
                    }
                }
                Cross(n.onClose)
            }
            if (n.open && n.items.size > 1) Rows(n, n.items.dropLast(1).asReversed(), crossed = false)
        }
    }
}

/** Список из-под шапки основного окна: там карточки нет, поэтому здесь все строки, и крестик — у верхней. */
@Composable
fun InsideDrop(n: InsideNotice, maxHeight: Dp, modifier: Modifier = Modifier) {
    val shift = remember { mutableStateOf(Offset.Zero) }
    ProvidePlace(TextPlace.LISTS) {
        Column(modifier.paper(shift, maxHeight).swipeAway(shift, any = false, n.onClose).testTag(InsideTags.CARD)) {
            Rows(n, n.items.asReversed(), crossed = true)
        }
    }
}

@Composable
private fun Rows(n: InsideNotice, items: List<InsideItem>, crossed: Boolean) {
    val colors = Tima.colors
    LazyColumn(Modifier.fillMaxWidth().testTag(InsideTags.LIST)) {
        itemsIndexed(items, key = { _, it -> it.key }) { i, item ->
            if (i > 0 || !crossed) Box(Modifier.fillMaxWidth().height(1.dp).background(colors.line))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                Row(
                    Modifier.weight(1f).clickable { n.onOpen(item.key) }.testTag(InsideTags.ROW)
                        .padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Avatar(letters = item.letters, picture = item.picture, size = AvatarSize.Small)
                    Column(Modifier.weight(1f)) {
                        Title(item, withSign = true)
                        item.text?.let { Words(it, item.alarm, lines = 2) }
                    }
                    Caption(item.time, fontSize = TimaType.sz6, weight = FontWeight.Bold, color = colors.text3, lineOne = true, modifier = Modifier.align(Alignment.Top))
                }
                if (crossed && i == 0) Cross(n.onClose, Modifier.padding(top = 6.dp, end = 8.dp))
            }
        }
    }
}

/** Имя; в раскрытом списке перед ним ярлычок вида (решение 8). */
@Composable
private fun Title(item: InsideItem, withSign: Boolean) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        if (withSign) Caption(item.sign.glyph, fontSize = TimaType.sz6, lineOne = true)
        Caption(item.title, fontSize = TimaType.sz5, weight = FontWeight.ExtraBold, lineOne = true)
    }
}

@Composable
private fun Words(text: String, alarm: Boolean, lines: Int) {
    val colors = Tima.colors
    Caption(text, fontSize = TimaType.sz5, color = if (alarm) colors.alarm else colors.text2, lineOne = lines == 1, maxLines = lines)
}

/** Крестик — той же кнопкой, что «•••» в шапке (заказчик 2026-12-18): круг темнее бумаги в светлой теме и светлее в тёмной. */
@Composable
private fun Cross(onClose: () -> Unit, modifier: Modifier = Modifier) {
    val label = Tima.words.settings2.insideClose
    IconButton(glyph = "✕", onClick = onClose, modifier = modifier.semantics { contentDescription = label }.testTag(InsideTags.CLOSE))
}

// ── Рисование ───────────────────────────────────────────────────────────────

private val RING = 3.dp
private val SHAPE = RoundedCornerShape(14.dp)

private val TimaColors.dark: Boolean get() = surface.luminance() < 0.5f

/** Бумага карточки: светлая — цвета фона, с тенью; в тёмной теме — чуть светлее фона, тени на чёрном не видно. */
@Composable
private fun Modifier.paper(shift: State<Offset>, maxHeight: Dp): Modifier {
    val colors = Tima.colors
    val fill = if (colors.dark) colors.text.copy(alpha = 0.14f).compositeOver(colors.surface) else colors.surface
    return fillMaxWidth().heightIn(max = maxHeight)
        .graphicsLayer {
            translationX = shift.value.x
            translationY = shift.value.y
            alpha = (1f - shift.value.getDistance() / 400.dp.toPx()).coerceIn(0.4f, 1f)
        }
        .shadow(8.dp, SHAPE).background(fill, SHAPE).border(1.dp, colors.border, SHAPE).clip(SHAPE)
        // Нажатие мимо текста и кнопок не должно проваливаться в ленту под карточкой.
        .pointerInput(Unit) { detectTapGestures { } }
}

@Composable
private fun Modifier.swipeAway(shift: MutableState<Offset>, any: Boolean, onClose: () -> Unit): Modifier {
    val close by rememberUpdatedState(onClose)
    return pointerInput(any) {
        val far = SWIPE.toPx()
        val end = {
            val gone = shift.value.getDistance() > far
            shift.value = Offset.Zero
            if (gone) close()
        }
        val cancel = { shift.value = Offset.Zero }
        if (any) {
            detectDragGestures(onDragEnd = end, onDragCancel = cancel) { change, by ->
                change.consume()
                shift.value += by
            }
        } else {
            detectHorizontalDragGestures(onDragEnd = end, onDragCancel = cancel) { change, by ->
                change.consume()
                shift.value += Offset(by, 0f)
            }
        }
    }
}

/** Насколько увести карточку, чтобы она закрылась: сверх порога, с которого система вообще считает движение. */
private val SWIPE = 28.dp

@Composable
private fun spin(): State<Float> = rememberInfiniteTransition().animateFloat(0f, 360f, infiniteRepeatable(tween(SPIN_TURN_MS, easing = LinearEasing)))

private const val SPIN_TURN_MS = 1_600

/** Дуга в треть контура; угол читает только слой рисования — экран от него не пересобирается. */
private fun Modifier.ring(arc: Color, track: Color, round: Dp, angle: State<Float>): Modifier = drawWithCache {
    val shape = Path().apply { addRoundRect(RoundRect(size.toRect(), CornerRadius(round.toPx()))) }
    val middle = Offset(size.width / 2, size.height / 2)
    val reach = hypot(size.width, size.height)
    val around = Rect(middle, reach)
    onDrawBehind {
        drawPath(shape, track)
        val wedge = Path().apply {
            moveTo(middle.x, middle.y)
            arcTo(around, angle.value - 150f, 122f, forceMoveTo = false)
            close()
        }
        // Пересечением, а не обрезкой: обрезка по пути на части телефонов без сглаживания, и край дуги — лесенкой.
        drawPath(Path().apply { op(shape, wedge, PathOperation.Intersect) }, arc)
    }
}
