package io.tima.feature.shell

import androidx.compose.foundation.layout.ime
import androidx.compose.ui.unit.dp
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.drawWithContent

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import io.tima.core.ui.TextPlace
import io.tima.core.ui.ProvidePlace
import io.tima.core.ui.InCenter
import io.tima.core.ui.Secondary
import io.tima.core.ui.Name
import io.tima.core.ui.IconButton
import io.tima.core.ui.LayoutLocal
import io.tima.core.ui.ControlRow
import io.tima.core.ui.TimaSpacing
import io.tima.core.ui.words
import io.tima.core.ui.Tima
import io.tima.core.ui.Tab
import io.tima.core.ui.WindowHeader
import io.tima.core.ui.bottomLine

/**
 * Каркас основного окна: шапка, ряд вкладок, содержимое.
 *
 * ── ПОЧЕМУ ОДИН КАРКАС НА ВСЕ ОКНА ──────────────────────────────────────────
 *
 * Пять окон устроены одинаково: плашка с именем, кнопки поиска и настроек справа,
 * ряд вкладок под шапкой, дальше содержимое. Пять копий этой разметки разошлись бы
 * молча — в одном окне вкладки под линией, в другом над ней, — и заметили бы это
 * глазами через полгода.
 *
 * **Правила, которые каркас держит за все окна:**
 *
 * - логотип есть на всех форматах. До 2026-09-02 он зависел от ширины — макет ПК
 *   отдаёт «Т» шапке рейки, — и на настольной сборке буквы не было вовсе. Решение
 *   заказчика: «на ПК он там же должен быть, вставить Т в плашку шапки»;
 * - вся плашка — одна область нажатия, она открывает переключение окон;
 * - «🔍» стоит в шапке **каждого** окна (`§1`), поэтому это не необязательный
 *   параметр, а обязанность вызывающего;
 * - **шапка, вкладки и второй ряд — один серый блок с одной линией снизу.** Линию
 *   рисует каркас, а не составные части: линия у каждой части давала бы их две или
 *   три, смотря сколько рядов сегодня есть у окна;
 * - **ряды переносятся на новую строку, а не прокручиваются.** Прокрутка без видимого
 *   признака прячет: на колонке ПК в 340 точек «Каталог» исчезал за краем и выглядел
 *   несуществующим.
 */
@Composable
fun WindowFrame(
    window: Window,
    tabs: List<WindowTab>,
    selected: WindowTab,
    onTab: (WindowTab) -> Unit,
    onSwitchWindows: () -> Unit,
    /**
     * Нажали «🔍» в шапке. `null` — кнопки нет: на вкладке нечего искать, а кнопка,
     * которая ничего не делает, обещает больше, чем есть (журнала звонков пока нет).
     */
    onSearch: (() -> Unit)?,
    onSettings: () -> Unit,
    modifier: Modifier = Modifier,
    /**
     * Хвост ряда вкладок: переключатель режима **всего окна**.
     *
     * Отличается от [secondRow] тем, к чему относится. «Лента / Слайды» — состояние
     * окна 3: оно переживает смену вкладки, и стоять ему поэтому в одном ряду с
     * вкладками, а не под ними среди фильтров вкладки.
     */
    tabsTrailing: (@Composable () -> Unit)? = null,
    /**
     * Счётчик на вкладке: сколько там непросмотренного. `0` — вкладка без числа.
     *
     * Лямбдой по вкладке, а не полем на каждую: вкладок в окне четыре, а счётчик пока у
     * одной, и заводить три пустых поля ради симметрии незачем.
     */
    countOf: (WindowTab) -> Int = { 0 },
    /** Второй ряд: подвкладки, фильтры, режимы вкладки. Есть не у всех окон. */
    secondRow: (@Composable () -> Unit)? = null,
    /**
     * Строка поиска — последней в блоке управления, вплотную к списку.
     *
     * `null` — поиск закрыт. Он именно появляется по кнопке «🔍», а не стоит всегда
     * (заказчик 2026-09-19): постоянная строка занимала место у списка каждый день ради
     * действия, которое делают изредка. Место — под полосой разделов, чтобы фильтр
     * раздела и поиск читались сверху вниз в том порядке, в каком сужают список.
     */
    searchRow: (@Composable () -> Unit)? = null,
    /**
     * Соседние окна: свайп по средней зоне содержимого.
     *
     * `null` — свайпа нет. Так на широких форматах: там окна меняют рейкой, и
     * горизонталь содержимого принадлежит содержимому целиком.
     */
    onNeighbourWindow: ((InSide) -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val colors = Tima.colors
    // Раскладка (ПЛАН-(ВО) ВО4): что над содержимым, что под ним. Панель перехода — только на телефоне.
    val order = LocalMainLayout.current
    val at = order.indexOf(Area.Content)
    val above = order.take(at)
    val below = order.drop(at + 1)
    val searchBelow = Area.Sections in below
    val nav = LocalWindowNav.current?.takeIf { LayoutLocal.current.phone }
    val area: @Composable (Area) -> Unit = { a ->
        when (a) {
            Area.Tabs -> TabRow(tabs, selected, onTab, trailing = tabsTrailing, countOf = countOf)
            Area.Sections -> secondRow?.invoke()
            Area.Nav -> if (nav != null) {
                // Подсказка — при панели, один раз (ВО8).
                LocalWindowNavTip.current?.let { WindowNavTipBubble(it) }
                WindowNavBar(nav)
            }
            Area.Content -> Unit
        }
    }
    Column(modifier.fillMaxSize().background(colors.surface)) {
        // Один блок управления: шапка, вкладки, второй ряд. Линия у него одна, снизу,
        // независимо от того, есть сегодня второй ряд или нет.
        //
        // **Фон блок НЕ красит**, хотя соблазн был: его красят сами ряды. В тёмной теме
        // `functional` полупрозрачен, и вторая заливка поверх первой давала 0,135
        // вместо 0,07 — шапка выходила заметно светлее вкладок под ней, то есть ровно
        // тем «двумя разными фонами», от которых уходили. Поймал это снимок.
        Column(Modifier.bottomLine(colors.line)) {
            WindowHeader(
                title = Tima.words.windows.short(window),
                logo = WINDOW_LOGO,
                onSwitchWindows = onSwitchWindows,
                right = {
                    ControlRow {
                        // Пузыри «Телефона» и «Социума» — перед «Поиском» (ВО3), на любом окне, и своего тоже
                        // (заказчик 2026-11-10: «и на Телефон окне, и на других два уведомления»).
                        if (LayoutLocal.current.phone) {
                            for (n in LocalHeaderNotices.current) HeaderNoticeBubble(n)
                        }
                        if (onSearch != null) IconButton(glyph = "🔍", onClick = onSearch, modifier = Modifier.testTag(WINDOW_SEARCH_TAG))
                        IconButton(glyph = "⚙", onClick = onSettings, modifier = Modifier.testTag(WINDOW_SETTINGS_TAG))
                    }
                },
            )

            // Над содержимым — области по раскладке (ПЛАН-(ВО) ВО4); поиск — к содержимому, со стороны разделов.
            for (a in above) area(a)
            if (!searchBelow) searchRow?.invoke()
        }

        // Идущий звонок виден из любого окна (ЗВ12) — панелью над шапкой (ПЛАН-(ВО) ВО1, `CallStrip` в `shared`):
        // она стоит над любым окном и подокном, а плашка здесь была только в главных окнах.

        Box(
            modifier = Modifier
                .weight(1f)
                .windowSwipe(
                    onLeft = { onNeighbourWindow?.invoke(InSide.Next) },
                    onRight = { onNeighbourWindow?.invoke(InSide.Previous) },
                    // На широком формате окна меняют рейкой, и горизонталь содержимого
                    // принадлежит содержимому целиком. Правило живёт здесь, а не у
                    // каждого вызывающего: пять копий одного условия разошлись бы.
                    enabled = onNeighbourWindow != null && LayoutLocal.current.phone,
                ),
        ) {
            // Содержимое вкладок — по «Спискам» (заказчик 2026-10-24: «Чаты, Контакты подчиняются Спискам,
            // а Звонки, Каталог, Указатели — нет. Сделай единый»). Здесь, в каркасе, а не в каждой вкладке:
            // новая вкладка получает размер сама; переписка, кнопки окон и подокна задают своё внутри.
            ProvidePlace(TextPlace.LISTS) { content() }
        }

        // Под содержимым — области по раскладке; клавиатура открыта — прячутся (Р9): иначе она подняла бы их над
        // собой и съела место у списка.
        if (below.isNotEmpty() && !imeOpen()) {
            Column(Modifier.drawWithContent {
                drawContent()
                drawLine(colors.line, Offset(0f, 0f), Offset(size.width, 0f), 1.dp.toPx())
            }) {
                if (searchBelow) searchRow?.invoke()
                for (a in below) area(a)
            }
        }
    }
}

/** Открыта ли клавиатура — по отступу снизу, который она занимает. */
@Composable
private fun imeOpen(): Boolean =
    androidx.compose.foundation.layout.WindowInsets.Companion.ime.getBottom(androidx.compose.ui.platform.LocalDensity.current) > 0

/**
 * Куда ведёт свайп.
 *
 * Названо по порядку окон, а не по стороне движения: палец идёт влево, а окно
 * приходит следующее — и путать эти два направления в вызывающем коде дороже, чем
 * завести перечень из двух слов.
 */
enum class InSide { Previous, Next }

/**
 * Ряд вкладок.
 *
 * Вкладку меняют **касанием**, а не свайпом: горизонталь в содержимом отдана окнам
 * (`§1 «Жесты»`), и отдать её заодно вкладкам нельзя — одно движение получило бы два
 * смысла. Размен осознанный: вкладок три и они под рукой, а окон пять.
 *
 * **Все вкладки стоят в одну строку** — решение заказчика 2026-09-03. Держится это не
 * запретом переноса, а зазором и полем вкладки: 6 вместо 8 и 11 вместо 14 ([Tab]).
 * Ряд из четырёх вкладок окна 5 просил 358 точек при 348 доступных, теперь просит 328.
 *
 * **Перенос при этом не запрещён, а оставлен на крайний случай.** [FlowRow] переносит
 * только то, что иначе не влезло бы; запрет вместо переноса означал бы обрезанное слово
 * у края, а это хуже второй строки. Что ряды в неё не уходят — проверяет [RowFitTest]
 * измерением, а не обещанием в комментарии.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TabRow(
    tabs: List<WindowTab>,
    selected: WindowTab,
    onTab: (WindowTab) -> Unit,
    modifier: Modifier = Modifier,
    /** Счётчик на вкладке; `0` — числа нет, и ряд не шевелится. */
    countOf: (WindowTab) -> Int = { 0 },
    /**
     * Хвост ряда: переключатель режима окна.
     *
     * **Последним доводом намеренно** — его передают завершающей лямбдой (`TabRow(…) {
     * ModeSwitch(…) }`). Поставь после него что угодно, и лямбда привяжется к новому
     * доводу: `RowFitTest` поймал это сразу, но на экране такое стоило бы разбора.
     */
    trailing: (@Composable () -> Unit)? = null,
) {
    val colors = Tima.colors
    // По «Вкладкам окон» (заказчик 2026-10-24: «размеры не соответствуют цифрам в настройках»): до этого
    // ряд не был привязан ни к одной группе и стоял на 13 при любом выборе — рос только второй ряд.
    ProvidePlace(TextPlace.TABS) {
    FlowRow(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.functional)
            .padding(horizontal = TimaSpacing.about4, vertical = TimaSpacing.about2),
        horizontalArrangement = Arrangement.spacedBy(ROW_GAP),
        verticalArrangement = Arrangement.spacedBy(TimaSpacing.about2),
    ) {
        for (tab in tabs) {
            // Вкладка, а не чип: невыбранная — слово без заливки (`.таб` макета).
            // Пока она была чипом, ряд вкладок и ряд подвкладок под ним читались как
            // один ряд из шести одинаковых пилюль — заказчик увидел это 2026-09-02.
            Tab(
                label = Tima.words.tabs.label(tab),
                current = tab == selected,
                onClick = { onTab(tab) },
                modifier = Modifier.testTag(tab.tag()),
                count = countOf(tab),
                // «Друзья» уведомлений не шлют: число — сколько нового, не янтарём (заказчик 2027-01-01).
                plainCount = tab == WindowTab.Friends,
            )
        }
        trailing?.invoke()
    }
    }
}

/**
 * Честная заглушка вкладки: что здесь будет и почему этого ещё нет.
 *
 * **Пустой экран без слов — брак**, потому что неотличим от поломки: человек видит
 * белое поле и не знает, ждать ли ему чего-то. Поэтому у заглушки две строки — что
 * тут появится и чем оно держится сейчас.
 *
 * Выдуманных записей здесь не бывает по правилу дорожной карты: нарисованные данные
 * однажды уезжают в сборку и принимаются за работающее.
 */
@Composable
fun TabStub(
    willWhat: String,
    thanHolds: String,
    modifier: Modifier = Modifier,
) = InCenter(modifier.fillMaxSize()) {
    Column(
        horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(TimaSpacing.about2),
        modifier = Modifier.padding(TimaSpacing.about5),
    ) {
        Name(willWhat)
        Secondary(thanHolds)
    }
}

// Кнопки шапки окна — для сценариев на телефонах (ПЛАН-(МС)).
const val WINDOW_SEARCH_TAG: String = "window:search"
const val WINDOW_SETTINGS_TAG: String = "window:settings"

/** Буква логотипа в плашке окна — одна на каркас и образец «Главного окна». */
const val WINDOW_LOGO = "Т"
