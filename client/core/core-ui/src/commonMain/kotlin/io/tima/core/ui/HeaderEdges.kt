package io.tima.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned

/**
 * Где кончаются шапки — для того, что ложится **под них** поверх содержимого (уведомления внутри приложения, ПЛАН-(ВУ) §2).
 *
 * Карточка на приложение одна, а шапок подокон — десятки файлов. Поэтому не карточка ставится в каждый экран, а каждая
 * шапка и полоса закреплённого сообщают сюда свой край.
 */
class HeaderEdges {
    private val windows = mutableStateMapOf<Any, Rect>()
    private val subs = mutableStateMapOf<Any, Rect>()

    /** Шапка основного окна. */
    val window: Rect? get() = windows.values.maxByOrNull { it.bottom }

    /**
     * Шапка подокна вместе с закреплённым под ней: ширина — её, низ — самого нижнего. На ПК шапок может быть две, в
     * колонке и справа от неё, — берётся правая.
     */
    val sub: Rect?
        get() {
            val right = subs.values.maxOfOrNull { it.left } ?: return null
            val mine = subs.values.filter { it.left == right }
            return mine.first().copy(top = mine.minOf { it.top }, bottom = mine.maxOf { it.bottom })
        }

    /** Эта шапка — та, под которой показывают: на ПК из двух правая. Ещё не разложенная — да, иначе эмблема мигала бы. */
    internal fun shows(key: Any): Boolean {
        val left = subs[key]?.left ?: return true
        return subs.values.none { it.left > left }
    }

    internal fun put(key: Any, window: Boolean, rect: Rect) {
        val into = if (window) windows else subs
        if (into[key] != rect) into[key] = rect
    }

    internal fun forget(key: Any) {
        windows.remove(key)
        subs.remove(key)
    }
}

/** `null` — никто не спрашивает: снимки и проверки. */
val LocalHeaderEdges = compositionLocalOf<HeaderEdges?> { null }

/**
 * Что рисовать на месте логотипа в шапке окна (ПЛАН-(ВУ) решение 2): получает сам логотип и решает — он или эмблема.
 *
 * Решает **внутри**, а не тот, кто раздаёт: раздаёт корень, и читай он, есть ли что показать, каждый приход и каждый
 * переход пересобирал бы приложение целиком (2026-12-17).
 */
val LocalHeaderEmblem = compositionLocalOf<(@Composable (logo: @Composable () -> Unit) -> Unit)?> { null }

/**
 * Эмблема уведомлений в шапке подокна — справа от названия, перед кнопками (заказчик 2026-12-18).
 *
 * [shown] читает сама шапка, и только своим куском с названием: ни корень, ни остальная шапка от прихода не пересобираются.
 */
class SubwindowEmblem(val shown: () -> Boolean, val draw: @Composable () -> Unit)

val LocalSubwindowEmblem = compositionLocalOf<SubwindowEmblem?> { null }

/** Сообщить край этой шапки ([window] — основного окна) или полосы закреплённого. */
@Composable
fun Modifier.headerEdge(window: Boolean = false, key: Any = remember { Any() }): Modifier {
    val edges = LocalHeaderEdges.current ?: return this
    DisposableEffect(edges, key) { onDispose { edges.forget(key) } }
    return onGloballyPositioned { edges.put(key, window, it.boundsInWindow()) }
}

/**
 * Экран занят целиком: фото или видео во весь экран, запись голосового. Пока занят, уведомления внутри приложения ждут
 * (ПЛАН-(ВУ) решение 14).
 */
class ScreenHold {
    private var holders by mutableIntStateOf(0)
    val held: Boolean get() = holders > 0

    internal fun take() {
        holders++
    }

    internal fun free() {
        holders--
    }
}

val LocalScreenHold = compositionLocalOf<ScreenHold?> { null }

/** Пока это на экране — экран занят. */
@Composable
fun HoldsScreen() {
    val hold = LocalScreenHold.current ?: return
    DisposableEffect(hold) {
        hold.take()
        onDispose { hold.free() }
    }
}
