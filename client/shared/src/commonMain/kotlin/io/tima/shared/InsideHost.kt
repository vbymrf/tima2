package io.tima.shared

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import io.tima.core.diag.Journal
import io.tima.core.diag.LogCode
import io.tima.core.ui.HeaderEdges
import io.tima.core.ui.SubwindowEmblem
import io.tima.core.ui.Tima
import io.tima.core.ui.words
import io.tima.core.words.Words
import io.tima.domain.chat.InAppKind
import io.tima.domain.chat.InAppMove
import io.tima.domain.chat.InAppNotice
import io.tima.domain.chat.InAppNotices
import io.tima.domain.chat.InAppSettings
import io.tima.domain.chat.MediaSummary
import io.tima.feature.shell.InsideCard
import io.tima.feature.shell.InsideDrop
import io.tima.feature.shell.InsideEmblem
import io.tima.feature.shell.InsideHeaderEmblem
import io.tima.feature.shell.InsideItem
import io.tima.feature.shell.InsideLook
import io.tima.feature.shell.InsideNotice
import io.tima.feature.shell.InsideSign
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlin.math.roundToInt

/**
 * Что показывать прямо сейчас — для эмблемы в шапке: она рисуется далеко от карточки. Читают его только сами эмблема и
 * карточка, **корень — никогда**: состояние меняется на каждом переходе и приходе, и корень пересобирался бы вместе с ним
 * (замер 2026-12-17: лишняя перестройка всего приложения на каждую смену окна).
 */
internal class InsideNow {
    var notice by mutableStateOf<InsideNotice?>(null)
}

/**
 * Эмблема справа в шапке подокна (заказчик 2026-12-18): в настройках, на страницах и во всех прочих подокнах — всегда, в
 * разговорах — когда выбран вид «Только аватар». [where] читается здесь же, а не после перестройки: иначе, войдя в чат, шапка
 * на кадр показала бы эмблему вместо карточки.
 */
@Composable
internal fun rememberInsideSubEmblem(now: InsideNow, where: () -> Where): SubwindowEmblem = remember(now) {
    SubwindowEmblem(
        shown = { now.notice.let { it != null && (it.look == InsideLook.Face || !insideTalk(where())) } },
        draw = { now.notice?.let { InsideEmblem(it) } },
    )
}

/** Эмблема или логотип — решает внутри своей области. Один экземпляр на всё время: иначе шапки пересобирались бы зря. */
@Composable
internal fun rememberInsideEmblem(now: InsideNow): @Composable (@Composable () -> Unit) -> Unit =
    remember(now) { { logo -> now.notice?.let { InsideHeaderEmblem(it) } ?: logo() } }

/**
 * Слой уведомлений внутри приложения: вся их жизнь на экране — здесь, в своей области пересборки. Настройки, карточки людей,
 * занятость экрана читаются тут же, а не в корне, — поэтому [covered] и [picture] приходят функциями.
 *
 * @param cards карточки людей — только ради пересборки, когда приехал аватар; @param want чьи карточки нужны.
 */
@Composable
internal fun InsideLayer(
    inside: InAppNotices,
    now: InsideNow,
    settings: io.tima.domain.chat.Settings,
    place: Set<String>?,
    talk: Boolean,
    move: () -> InAppMove,
    covered: () -> Boolean,
    cards: StateFlow<Map<String, *>>,
    want: (List<String>) -> Unit,
    picture: (InAppNotice) -> String?,
    edges: HeaderEdges,
    sub: Boolean,
    onOpen: (InAppNotice) -> Unit,
) {
    val look by remember(settings) { settings.all().map { InsideKeys.settings(it) }.distinctUntilChanged() }.collectAsState(InAppSettings())
    // Аватар приезжает вместе с карточкой человека — позже сообщения.
    val known by cards.collectAsState()
    val notice = rememberInside(inside, look, place, talk, move, covered(), picture = { n -> known.size.let { picture(n) } }, onOpen = onOpen)
    SideEffect { if (now.notice !== notice) now.notice = notice }
    LaunchedEffect(notice?.items?.size) {
        inside.state.value.shown.map { it.notice.who }.filter { ':' !in it }.distinct().takeIf { it.isNotEmpty() }?.let(want)
    }
    InsideHost(notice, edges, sub, talk, onFold = { inside.fold() })
}

/**
 * Уведомления внутри приложения на экране — ПЛАН-(ВУ) §3, §4: говорит правилам ([InAppNotices]), где человек и занят ли
 * экран, а из их состояния собирает то, что рисуют эмблема и карточка. Зовётся только из [InsideLayer].
 *
 * @param place ключи места ([insidePlace]); `null` — окно звонка, это не переход; @param talk разговор
 *   ([insideTalk]): вход в него снимает показанное; @param move каким был последний переход.
 * @param busy экран занят: новое ждёт, показанное прячется и вернётся.
 * @return что рисовать; `null` — нечего.
 */
@Composable
private fun rememberInside(
    inside: InAppNotices,
    look: InAppSettings,
    place: Set<String>?,
    talk: Boolean,
    move: () -> InAppMove,
    busy: Boolean,
    picture: (InAppNotice) -> String?,
    onOpen: (InAppNotice) -> Unit,
): InsideNotice? {
    val state by inside.state.collectAsState()
    LaunchedEffect(inside, place) { if (place != null) inside.moved(place, move(), talk) }
    LaunchedEffect(inside, busy) { inside.busy(busy) }
    // Ждущее — когда кончатся 10 секунд или освободится экран.
    LaunchedEffect(inside, state.waiting.isNotEmpty(), state.busy, state.banUntilMs) {
        if (state.busy) return@LaunchedEffect
        while (inside.state.value.waiting.isNotEmpty()) {
            delay((state.banUntilMs - inside.now()).coerceIn(0, InAppNotices.BAN_MS))
            val n = inside.tick()
            if (n > 0) Journal.note(LogCode.NOTICE, "внутри приложения", "итог" to "показано то, что ждало", "сколько" to n) else delay(TICK_MS)
        }
    }
    var spinning by remember { mutableStateOf(false) }
    LaunchedEffect(state.spinUntilMs) {
        val left = state.spinUntilMs - inside.now()
        spinning = left > 0
        if (left > 0) {
            delay(left)
            spinning = false
        }
    }
    val here = state.here
    if (!look.on || busy || state.busy || here.isEmpty()) return null
    val words = Tima.words
    return InsideNotice(
        items = here.map { (n, _) ->
            val missed = n.kind == InAppKind.Missed
            InsideItem(
                key = n.key,
                sign = when (n.kind) {
                    InAppKind.Message -> InsideSign.Letter
                    InAppKind.Missed -> InsideSign.Missed
                    InAppKind.Reply -> InsideSign.Reply
                    InAppKind.Group -> InsideSign.Group
                },
                title = listOfNotNull(n.name, n.place?.takeIf { it.isNotBlank() && it != n.name }).joinToString(" · "),
                // Пропущенный назван и в режиме «только имя»: иначе не понять, что случилось.
                // Ответ в группе без текста — ключа нет: сказано хотя бы, что это ответ.
                // Новое в ветке названо всегда: иначе карточка читалась бы как ответ лично мне.
                text = when {
                    missed -> words.call.missedCall
                    n.branch -> listOfNotNull(words.comments.branchNews, insideText(n.text, words)?.takeIf { look.showText }).joinToString(": ")
                    else -> (insideText(n.text, words) ?: words.notices.repliedToYou.takeIf { n.kind == InAppKind.Group }).takeIf { look.showText }
                },
                letters = lettersOf(n.name),
                picture = picture(n),
                time = if (n.atMs > 0) sociumTime(n.atMs) else "",
                alarm = missed,
            )
        },
        oneFace = state.onlyFrom != null,
        open = state.open,
        look = InsideLook.valueOf(look.look.name),
        spinning = spinning,
        onToggle = {
            Journal.note(LogCode.NOTICE, "внутри приложения", "итог" to if (state.open) "свёрнуто" else "раскрыто", "сколько" to here.size)
            inside.toggle()
        },
        onClose = {
            Journal.note(LogCode.NOTICE, "внутри приложения", "итог" to "закрыто", "сколько" to here.size, "дальше" to look.after.wire)
            inside.close()
        },
        onOpen = { key -> here.firstOrNull { it.notice.key == key }?.let { onOpen(it.notice) } },
    )
}

private const val TICK_MS = 200L

/** Текст карточки — одной строкой; без текста — теми же словами, что в списке чатов: «Фото», «Голосовое 0:12». */
internal fun insideText(text: String?, words: Words): String? {
    if (text == null) return null
    if (io.tima.feature.chat.CallInviteLink.groupOf(text) != null) return "🔊 " + words.groupCall.title
    MediaSummary.parse(text)?.let { (kind, count, name) -> return words.chat.mediaSummary(kind.name, count, name) }
    return text.replace('\n', ' ').trim().ifBlank { null }
}

/**
 * Место карточки: в разговоре ([talk]) — под шапкой подокна и закреплённым, поверх содержимого, ленту не двигая; в основном
 * окне, в настройках и прочих подокнах, а с видом «Только аватар» везде — эмблема в шапке и раскрытый список из-под неё. Не выше половины экрана (решение 7). Нажатие мимо раскрытого — свернуть.
 */
@Composable
internal fun InsideHost(n: InsideNotice?, edges: HeaderEdges, sub: Boolean, talk: Boolean, onFold: () -> Unit) {
    var here by remember { mutableStateOf(Rect.Zero) }
    Box(Modifier.fillMaxSize().onGloballyPositioned { here = it.boundsInWindow() }) {
        val card = sub && talk && n?.look != InsideLook.Face
        if (n == null || here.isEmpty || (!card && !n.open)) return@Box
        // Подокно без своей шапки — под верхним краем.
        val rect = (if (sub) edges.sub else edges.window) ?: Rect(here.left, here.top, here.right, here.top)
        if (n.open) Box(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { onFold() } })
        with(LocalDensity.current) {
            val at = Modifier
                .offset { IntOffset((rect.left - here.left).roundToInt() + SIDE.roundToPx(), (rect.bottom - here.top).roundToInt() + GAP.roundToPx()) }
                .width(rect.width.toDp() - SIDE * 2)
            val half = here.height.toDp() / 2
            if (card) InsideCard(n, half, at) else InsideDrop(n, half, at)
        }
    }
}

private val SIDE = 8.dp
private val GAP = 6.dp
