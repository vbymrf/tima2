package io.tima.shared

import androidx.compose.runtime.Stable
import io.tima.domain.account.Session
import io.tima.feature.shell.Window
import kotlinx.coroutines.CoroutineScope

/**
 * **Имена ядра** — то, чем пользуется почти каждая часть корня (ПЛАН-(РК) §3).
 *
 * ── ЗАЧЕМ ИНТЕРФЕЙС, А НЕ ПРОСТО КЛАСС ──────────────────────────────────────
 *
 * Держатель темы берёт эти имена делегированием — `: CoreNames by core`. Тогда код, перенесённый
 * из `App` в держатель или в его эффекты и листы, читает `network`, `scope`, `where` ровно так
 * же, как читал их там: перенос остаётся переносом, а не переписыванием строка за строкой.
 *
 * ── ЧТО СЮДА НЕ КЛАДЁТСЯ ────────────────────────────────────────────────────
 *
 * Состояние тем. В `App` было 296 имён, видимых всем шестидесяти окнам, подокнам и листам, а
 * четырём и более из них нужны были только тридцать пять (беда
 * `doc_mig/БЕДЫ/2026-12-31-корень-упёрся-в-предел-метода.md`). Ядро — эти немногие. Положить
 * сюда держатель темы — значит снова завести объект, который знает всё.
 */
internal interface CoreNames {
    /** Собранные службы сеанса: сеть, окружение, приёмник, уведомления. */
    val assembled: Assembled
    val platform: Platform

    /** Область корутин корня: живёт, пока жив `App`. */
    val scope: CoroutineScope

    /** Переходы: где человек, цепочки окон, «назад». */
    val navigator: Navigator

    /** Люди за идентификаторами — одно место на книгу, реплики и состав. */
    val people: People

    val environment: Environment
    val network: Network
    val session: Session

    /** Что открыто поверх окна — то же, что `navigator.where`; запись открывает и закрывает звено. */
    var where: Where

    /** Окно, в котором человек, — то же, что `navigator.window`. */
    var window: Window
}

/**
 * **Общее ядро корня** — один явный объект вместо десятка переменных, которые раньше брало из
 * `App` всё подряд (ПЛАН-(РК) РК1, решение заказчика 2026-12-31 «1б»).
 *
 * Создаётся в `App` один раз и живёт вместе с ней. Держатели тем получают его в конструктор,
 * маршруты подокон — получателем.
 */
@Stable
internal class AppCore(
    override val assembled: Assembled,
    override val platform: Platform,
    override val scope: CoroutineScope,
    override val navigator: Navigator,
    override val people: People,
) : CoreNames {
    override val environment: Environment get() = assembled.environment
    override val network: Network get() = assembled.network
    override val session: Session get() = assembled.session

    override var where: Where
        get() = navigator.where
        set(value) {
            navigator.where = value
        }

    override var window: Window
        get() = navigator.window
        set(value) {
            navigator.window = value
        }
}
