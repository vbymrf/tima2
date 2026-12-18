package io.tima.core.ui

import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.layout.IntrinsicMeasurable
import androidx.compose.ui.layout.IntrinsicMeasureScope
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasurePolicy
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.platform.testTag
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.TextStyle
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.text.modifiers.TextAutoSizeLayoutScope
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.TextUnit
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/**
 * Шапка окна.
 *
 * **Главное правило: плашка есть только у основных окон.** Салатовая плашка отвечает
 * на вопрос «в каком я окне»; в подокне — чате, звонке, настройках — этот вопрос не
 * стоит, оттуда выходят кнопкой «назад». Поэтому у подокна шапка остаётся полосой на
 * функциональной подложке, и зелёной плашки там нет.
 *
 * **Вся плашка — одна область нажатия**, от края до края. Нажатие открывает
 * переключение окон: то, что говорит «где я», ведёт туда, где это меняют. Кнопки
 * справа перехватывают своё нажатие сами и наружу его не выпускают.
 *
 * Решения заказчика 2026-09-02, расходящиеся с нарисованным макетом, — записаны в
 * `doc/интерфейс.md §1`:
 *
 * - **разделителя под шапкой нет.** В макете у `.зона-1` стоит `border-bottom`, и
 *   линия отрезала шапку от ряда вкладок, хотя подложка у них одна и та же
 *   функциональная. Шапка, вкладки и ряд фильтров теперь читаются как один серый
 *   блок управления, и линия у него одна — снизу, силами каркаса окна;
 * - **логотип есть на всех форматах.** Прежде он зависел от ширины — на ПК макет
 *   отдаёт «Т» шапке рейки, — и на настольной сборке буквы не было вовсе. Условие
 *   снято: логотип перестал зависеть от раскладки.
 *
 * **Имя стоит слева, сразу за логотипом** — как в макете. Промежуточная редакция того
 * же дня ставила его по центру плашки; заказчик уточнил, что центрирование имелось в
 * виду **по вертикали**, и горизонталь вернули. Вместе с ним ушла и раскладка
 * «слева — по центру — справа»: центру нужен был симметричный проём по широкой
 * стороне, а он съедал место у имени тем сильнее, чем больше кнопок справа.
 */
@Composable
fun WindowHeader(
    title: String,
    modifier: Modifier = Modifier,
    /** Буква логотипа. В подокне логотипа нет. */
    logo: String? = null,
    /** Нажатие на плашку: переключение окон. */
    onSwitchWindows: (() -> Unit)? = null,
    /** Кнопки справа: поиск, настройки. Внутри плашки они белые. */
    right: (@Composable () -> Unit)? = null,
) {
    val colors = Tima.colors
    // Шапка окна — по «Шапкам», как шапка подокна (заказчик 2026-10-24): до этого не была привязана.
    ProvidePlace(TextPlace.HEADERS) {
    Box(
        modifier = modifier
            .headerEdge(window = true)
            .fillMaxWidth()
            .background(colors.functional)
            .padding(horizontal = 12.dp, vertical = TimaSpacing.about2),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.navigation, RoundedCornerShape(TimaShapes.smallSquare))
                .heightIn(min = TimaZones.zone1 - TimaSpacing.about4)
                .then(
                    if (onSwitchWindows != null) {
                        Modifier.testTag(WINDOW_SWITCHER_TAG).clickable(onClick = onSwitchWindows)
                    } else {
                        Modifier
                    },
                )
                .padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(TimaSpacing.about3),
            // Вот это и есть «центрировать текст»: по вертикали, посередине плашки.
            verticalAlignment = Alignment.CenterVertically,
        ) {
            logo?.let {
                // Логотип — белый квадрат внутри салатовой плашки. Квадрат, потому
                // что это «что-то», а не «нажми»; белый, потому что он на зелёном.
                val mark: @Composable () -> Unit = {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .background(colors.inPlate, RoundedCornerShape(TimaShapes.smallSquare)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Caption(it, fontSize = TimaType.sz4, weight = FontWeight.ExtraBold, color = colors.navigation)
                    }
                }
                // Пришло новое, а мы в другом окне — на месте логотипа эмблема с числом (ПЛАН-(ВУ) решение 2).
                val emblem = LocalHeaderEmblem.current
                if (emblem != null) emblem(mark) else mark()
            }
            Caption(
                text = title,
                // Название дальше от логотипа (заказчик 2026-12-18, +70 %): на его месте эмблема уведомлений, она крупнее.
                modifier = Modifier.weight(1f).padding(start = if (logo == null) 0.dp else TITLE_AWAY),
                // Цвет названия — от заливки, а не свой токен. С 2026-09-02 это
                // белый в обеих темах, то есть ровно `.имя-окна` макета.
                fontSize = TimaType.sz3,
                weight = FontWeight.ExtraBold,
                color = colors.onAccent,
                lineOne = true,
            )
            // Внутри плашки круглые кнопки белые: салатовое на салатовом не видно.
            // Признак ставит плашка, а не тот, кто кладёт в неё кнопки, — см. LocalInPlate.
            right?.let { CompositionLocalProvider(LocalInPlate provides true) { it() } }
        }
    }
    }
}

/**
 * Заголовок шапки: переносится, если слов больше одного; иначе ужимается.
 *
 * ── ПОЧЕМУ ТАК, А НЕ ОДНОЙ СТРОКОЙ С МНОГОТОЧИЕМ ────────────────────────────
 *
 * Многоточие в заголовке — это потеря единственного ответа на вопрос «где я».
 * «Секретная фраза и устройст…» ещё читается, «Frase de recuperación y disp…» уже нет,
 * а именно так выглядел испанский заголовок ПРИ ОБЫЧНОМ размере.
 *
 * Перенести можно то, в чём есть пробел. Одно слово перенести некуда — его ужимает
 * сам `BasicText` (`TextAutoSize.StepBased`), подбирая кегль под ширину. Нижняя граница
 * не ниже `sz5`: мельче — уже не заголовок.
 */
@Composable
private fun HeaderTitle(title: String, beside: Dp) {
    val fit = TextAutoSize.StepBased(minFontSize = TimaType.sz5, maxFontSize = TimaType.sz3 * LocalTextScale.current, stepSize = STEP)
    val words = title.trim().contains(' ')
    if (beside == 0.dp) return TitleText(title, words, fit, TextOverflow.Clip)
    val same = remember { SameSize() }
    Layout(
        content = {
            Box(Modifier.clearAndSetSemantics { }) { TitleText(title, words, fit, TextOverflow.Clip) { same.size = it.layoutInput.style.fontSize } }
            TitleText(title, words, same, TextOverflow.Ellipsis)
        },
        measurePolicy = remember(beside, words) { ShorterInPlace(beside, words) },
    )
}

@Composable
private fun TitleText(title: String, words: Boolean, fit: TextAutoSize, overflow: TextOverflow, onLayout: ((TextLayoutResult) -> Unit)? = null) = BasicText(
    text = title,
    style = TextStyle(
        color = Tima.colors.text,
        fontSize = if (words) TimaType.sz3 * LocalTextScale.current else TextUnit.Unspecified,
        fontWeight = FontWeight.ExtraBold,
        fontFamily = LocalFontFamily.current,
    ),
    maxLines = if (words) 2 else 1,
    overflow = overflow,
    autoSize = if (words) null else fit,
    onTextLayout = onLayout,
)

/** Шаг подбора кегля: мельче точки разница не видна, а проб становится втрое больше. */
private val STEP = 1.sp

/**
 * Кегль полного названия — укороченному: рядом с эмблемой слово кончается многоточием, а не мельчает. Полное меряется первым
 * ([ShorterInPlace]), поэтому кегль к этому мигу известен.
 */
private class SameSize : TextAutoSize {
    var size: TextUnit = TimaType.sz3
    override fun TextAutoSizeLayoutScope.getFontSize(constraints: Constraints, text: AnnotatedString): TextUnit = size
    override fun equals(other: Any?) = this === other
    override fun hashCode() = 0
}

/**
 * Укороченное название точно на месте полного: первое — как было бы без эмблемы — только меряется, второе рисуется на его
 * строке. Поэтому от прихода сообщения ни высота шапки, ни строка названия не сдвигаются, сколько бы строк в нём ни было.
 */
private class ShorterInPlace(private val extra: Dp, private val words: Boolean) : MeasurePolicy {
    override fun MeasureScope.measure(measurables: List<Measurable>, constraints: Constraints): MeasureResult {
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val full = measurables[0].measure(if (loose.hasBoundedWidth) loose.copy(maxWidth = loose.maxWidth + extra.roundToPx()) else loose)
        // Не больше строк, чем в полном: лишняя не влезет по высоте и станет многоточием.
        val short = measurables[1].measure(if (words) loose.copy(maxHeight = full.height) else loose)
        return layout(short.width, full.height) { short.place(0, full[FirstBaseline] - short[FirstBaseline]) }
    }

    override fun IntrinsicMeasureScope.minIntrinsicWidth(measurables: List<IntrinsicMeasurable>, height: Int) = measurables[0].minIntrinsicWidth(height)
    override fun IntrinsicMeasureScope.maxIntrinsicWidth(measurables: List<IntrinsicMeasurable>, height: Int) = measurables[0].maxIntrinsicWidth(height)
    override fun IntrinsicMeasureScope.minIntrinsicHeight(measurables: List<IntrinsicMeasurable>, width: Int) = measurables[0].minIntrinsicHeight(width)
    override fun IntrinsicMeasureScope.maxIntrinsicHeight(measurables: List<IntrinsicMeasurable>, width: Int) = measurables[0].maxIntrinsicHeight(width)
}

/**
 * Название подокна и, когда есть что показать, эмблема уведомлений справа от него (заказчик 2026-12-18: «встраивается на место
 * названия, укорачивая сам текст, без изменения размера и сдвига шапки, перед текущими кнопками»).
 *
 * Место эмблемы отнимается у названия и ни у кого больше: наружу блок отвечает размерами одного названия, поэтому ни высота
 * шапки, ни кнопки, ни перенос правого блока на вторую строку от прихода сообщения не меняются.
 */
@Composable
private fun TitleAndEmblem(key: Any, modifier: Modifier, title: @Composable (beside: Dp) -> Unit) {
    val emblem = LocalSubwindowEmblem.current
    val edges = LocalHeaderEdges.current
    val shown by remember(emblem, edges, key) { derivedStateOf { emblem != null && emblem.shown() && edges?.shows(key) != false } }
    Layout(
        content = {
            title(if (shown) EMBLEM + EMBLEM_AWAY else 0.dp)
            if (shown) Box(Modifier.size(EMBLEM), contentAlignment = Alignment.Center) { emblem?.draw?.invoke() }
        },
        modifier = modifier,
        measurePolicy = TitleFirst,
    )
}

private object TitleFirst : MeasurePolicy {
    override fun MeasureScope.measure(measurables: List<Measurable>, constraints: Constraints): MeasureResult {
        val emblem = measurables.getOrNull(1)?.measure(Constraints())
        if (emblem == null) {
            val title = measurables[0].measure(constraints)
            return layout(title.width, title.height) { title.place(0, 0) }
        }
        val width = (constraints.maxWidth - emblem.width - EMBLEM_AWAY.roundToPx()).coerceAtLeast(0)
        val title = measurables[0].measure(constraints.copy(minWidth = width, maxWidth = width))
        return layout(constraints.maxWidth, title.height) {
            title.place(0, 0)
            emblem.place(constraints.maxWidth - emblem.width, (title.height - emblem.height) / 2)
        }
    }

    override fun IntrinsicMeasureScope.minIntrinsicWidth(measurables: List<IntrinsicMeasurable>, height: Int) = measurables[0].minIntrinsicWidth(height)
    override fun IntrinsicMeasureScope.maxIntrinsicWidth(measurables: List<IntrinsicMeasurable>, height: Int) = measurables[0].maxIntrinsicWidth(height)
    override fun IntrinsicMeasureScope.minIntrinsicHeight(measurables: List<IntrinsicMeasurable>, width: Int) = measurables[0].minIntrinsicHeight(width)
    override fun IntrinsicMeasureScope.maxIntrinsicHeight(measurables: List<IntrinsicMeasurable>, width: Int) = measurables[0].maxIntrinsicHeight(width)
}

/** Эмблема ростом с кнопку шапки: выше строки она не станет. */
private val EMBLEM = 36.dp
private val EMBLEM_AWAY = TimaSpacing.about2

/**
 * Шапка подокна: полоса без плашки.
 *
 * «Назад» здесь **салатовая** — это навигация, и она главная кнопка шапки подокна.
 * Название набрано обычным текстом: плашки нет, значит и текста на заливке нет.
 */
@Composable
fun SubwindowHeader(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    /** Подпись под названием: «в сети», «3 участника». */
    caption: String? = null,
    /**
     * Буквы аватара собеседника — между «назад» и именем, как в макете подокна чата.
     *
     * `null` — аватара нет: у настроек, у секретной фразы, у любого подокна, за которым
     * не стоит человек. Аватар там был бы чужой картинкой на месте, где никого нет.
     */
    avatar: String? = null,
    /** Картинка аватара байтами; `null` — буквы. */
    avatarImage: ImageBitmap? = null,
    /** Картинка аватара по номеру файла (`tima-media://…`, ПЛАН-(ЗК) ЗК4) — та же, что в списке и на странице. */
    avatarPicture: String? = null,
    /** Надпись поверх картинки аватара — «ГЗ» у группы звонка. */
    avatarOverlay: String? = null,
    /** Строка между названием и подписью — создатель группы звонка (2026-10-02). */
    subcaption: String? = null,
    right: (@Composable () -> Unit)? = null,
    /**
     * «•••» правее названия — меню подокна (решение заказчика 2026-09-18). Круглая
     * кнопка, как «назад»: в макете `чат.html` они стоят по краям одной шапки и одного
     * рода. `null` — меню нет, кнопки нет.
     */
    onMore: (() -> Unit)? = null,
    /**
     * Нажали на аватар или имя — личная страница собеседника (заказчик 2026-09-19).
     *
     * Нажимается **весь блок**, а не один аватар: в макете `страница-гостя.html` шапка так
     * и устроена — «‹ · аватар · имя» ведут в одно место. Мелкий аватар на телефоне
     * промахивается, имя рядом — нет. `null` — вести некуда: за подокном нет человека.
     */
    onPerson: (() -> Unit)? = null,
) {
    val colors = Tima.colors
    val key = remember { Any() }
    ProvidePlace(TextPlace.HEADERS) {
    // FlowRow, а не Row: если содержимое шапки в строку не влезает, правый блок уходит на
    // ВТОРУЮ строку, а имя занимает первую целиком. Так в макете — у зоны 1 стоит
    // `flex-wrap: wrap`.
    //
    // Поймано 2026-09-16 на телефоне: как только между «назад» и именем встал аватар,
    // групповой переписке с чипами «Доступность» и «Участники» осталось на имя так мало,
    // что «наша» переносилось ПО БУКВАМ — «наш» и «а». Row умеет только ужимать, и ужимал
    // он то, ради чего шапка и нужна.
    FlowRow(
        modifier = modifier
            .headerEdge(key = key)
            .fillMaxWidth()
            .background(colors.functional)
            .bottomLine(colors.line)
            // heightIn(MIN), а не фиксированная высота: шапка РАСТЁТ под перенесённый
            // заголовок — решение заказчика 2026-09-16. До Ш2 заголовок стоял в одну
            // строку и молча обрезался: «Секретная фраза и устройст…» уже при ×1.3, а
            // по-испански — при обычном размере.
            .heightIn(min = TimaZones.zone1)
            .padding(horizontal = TimaSpacing.about4, vertical = TimaSpacing.about2),
        horizontalArrangement = Arrangement.spacedBy(TimaSpacing.about3),
        verticalArrangement = Arrangement.spacedBy(TimaSpacing.about2),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        // «Назад» рисуется, а не набирается глифом: «‹» есть не во всяком шрифте, а
        // пропавший знак навигации — это кнопка без надписи. См. Знаки.kt.
        ButtonCircle(onClick = onBack, live = true, modifier = Modifier.testTag(HEADER_BACK_TAG)) {
            Arrow(Side.Left, color = colors.onAccent)
        }
        // Аватар стоит СРАЗУ за «назад» и до имени — так в макете
        // `doc/Layout-UI-light/телефон/подокна/чат.html`, зона 1. Мелкий: шапка не должна
        // расти от него, она и так растёт от перенесённого заголовка.
        avatar?.let {
            Avatar(
                letters = it,
                image = avatarImage,
                picture = avatarPicture,
                overlay = avatarOverlay,
                size = AvatarSize.Small,
                modifier = if (onPerson != null) Modifier.clickable(onClick = onPerson) else Modifier,
            )
        }
        TitleAndEmblem(key, Modifier.weight(1f).widthIn(min = TITLE_MIN)) { beside ->
            androidx.compose.foundation.layout.Column(
                if (onPerson != null) Modifier.testTag(HEADER_TITLE_TAG).clickable(onClick = onPerson) else Modifier,
            ) {
            // Многословный заголовок переносится, однословный ужимается по ширине:
            // на плашке одно слово перенести некуда, а обрезать его нельзя — от него
            // и зависит, понял ли человек, где он (решение заказчика 2026-09-16).
            HeaderTitle(title, beside)
            subcaption?.let { Secondary(it, lineOne = true) }
            // Подпись шапки — одна строка: шапка не растёт от длинного имени.
            caption?.let { Tertiary(it, lineOne = true) }
            }
        }
        right?.invoke()
        onMore?.let { IconButton(glyph = "•••", onClick = it, modifier = Modifier.testTag(HEADER_MORE_TAG)) }
    }
    }
}

/** Сколько прибавлено к промежутку между логотипом и названием окна: 70 % от общего промежутка плашки. */
private val TITLE_AWAY = TimaSpacing.about3 * 0.7f

/**
 * Нижний предел ширины имени в шапке.
 *
 * Без него правый блок шапки отжимает заголовок до нечитаемого: 2026-09-16 на телефоне
 * групповая переписка с чипами «Доступность» и «Участники» ломала слово «наша» по буквам —
 * «наш» и «а». Предел заставляет правый блок уйти на вторую строку, а не давить имя.
 */
private val TITLE_MIN = 96.dp

/** Шапка окна, открывающая переключатель окон, — для сценариев на телефонах (ПЛАН-(МС)). */
const val WINDOW_SWITCHER_TAG: String = "window:switcher"

/**
 * «•••» шапки подокна — меню переписки и группы. Без метки сценарий жал точку в углу экрана
 * (2026-10-21), а угол у разных телефонов разный.
 */
const val HEADER_MORE_TAG: String = "header:more"

/** Нажимаемый заголовок шапки подокна — страница сущности или человека (ПЛАН-(СЦ) СЦ4). */
const val HEADER_TITLE_TAG: String = "header:title"

/** Стрелка «назад» шапки подокна: у неё нет надписи, а «Назад» телефона при открытой клавиатуре её только прячет (PH-45). */
const val HEADER_BACK_TAG: String = "header:back"
