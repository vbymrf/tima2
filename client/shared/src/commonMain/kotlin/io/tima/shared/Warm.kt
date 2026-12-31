package io.tima.shared

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/**
 * **Тёплая подписка держателя темы** (ПЛАН-(РК), правила 7 и 8).
 *
 * ── ЗАЧЕМ ────────────────────────────────────────────────────────────────────
 *
 * В `App` подписки на потоки стояли верхними строками: `val rows by поток.collectAsState(…)`.
 * Подписка жила всё время, пока жив корень, и окно при открытии сразу видело последнее значение.
 * Перенеси её в сам маршрут окна — и окно на кадр покажет начальное значение, то есть пустой
 * список: подписка начнётся только с его открытием.
 *
 * Поэтому подписка остаётся у держателя темы. Держатель создаёт `Warm` полем и знает поток;
 * функция создания держателя зовёт [hold] — там и живёт `collectAsState`. Читает же значение
 * тот, кому оно нужно, и перекомпоновывается только он: тело `App` поток больше не читает.
 *
 * ── ПОЧЕМУ ТИП НЕ ПИШЕТСЯ РУКАМИ ─────────────────────────────────────────────
 *
 * `Warm(поток, начальное)` берёт тип от потока. Поле `State<…>` потребовало бы выписать тип
 * каждой из полусотни подписок, выведенных в `App` компилятором, — и ошибиться в одной из них.
 */
internal class Warm<T>(private val flow: Flow<T>, private val initial: T) {

    /** Поток, у которого значение есть всегда: начальным служит то, что в нём сейчас. */
    constructor(flow: StateFlow<T>) : this(flow, flow.value)

    private var held: State<T>? = null

    /** Держать подписку. Зовётся из функции создания держателя — один раз на композицию корня. */
    @Composable
    fun hold() {
        held = flow.collectAsState(initial)
    }

    /** Последнее значение; чтение подписывает на него того, кто читает. */
    val value: T
        get() {
            val state = held
            return if (state != null) state.value else initial
        }
}
