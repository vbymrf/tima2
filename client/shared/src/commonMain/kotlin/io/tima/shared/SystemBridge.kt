package io.tima.shared

import io.tima.domain.chat.NoticeTab
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * Нажатие на строку уведомления (ПЛАН-(МП) М8): платформа кладёт сюда «что открыть», корень забирает, когда может
 * (после замка). Код — вкладка журнала и, если сущность одна, она.
 */
object NoticeTaps {
    private const val FIELD = '\u001F'

    /** Ждущее открытие; забрал — `null`. */
    val pending = MutableStateFlow<String?>(null)

    fun open(code: String) {
        pending.value = code
    }

    internal fun code(tab: NoticeTab, entity: String?): String = tab.wire + (entity?.let { FIELD + it } ?: "")

    /** Вкладка и сущность из кода; не разобрали — `null`. */
    internal fun parse(code: String): Pair<NoticeTab, String?>? {
        val tab = NoticeTab.of(code.substringBefore(FIELD)) ?: return null
        return tab to code.substringAfter(FIELD, "").ifEmpty { null }
    }
}

/**
 * Ссылка на сущность снаружи (ПЛАН-(СЦ) §1.21): система отдала приложению `https://tim-a.ru/e/<код>` или
 * `tima://e/<код>` — корень открывает её тем же путём, что нажатие ссылки внутри.
 */
object LinkTaps {
    /** Ждущая ссылка; забрал — `null`. */
    val pending = MutableStateFlow<String?>(null)

    fun open(url: String) {
        pending.value = url
    }

    /** Ссылка на сущность с кодом и приглашение на tim-a.ru — наши; остальное платформа сюда не отдаёт. */
    fun accepts(url: String): Boolean =
        io.tima.domain.chat.EntityInvites.linkKeyOf(url) != null || io.tima.domain.chat.EntityInvites.inviteIdOf(url) != null
}

/**
 * Системная «Назад» (ПЛАН-(МП) М7, МП5): платформа зовёт [handle]; `false` — приложение в начале «Телефона», выходить
 * решает платформа. Ставит корень, пока жив.
 */
object SystemBack {
    @Volatile
    var handle: (() -> Boolean)? = null

    /**
     * Перехват поверх цепочки: открытое внутри окна (редактор в «Написать», ленте канала, «Управление → Сообщения»)
     * закрывается само, окно остаётся (живьём на realme, 274, 2026-11-23: «Назад» из редактора закрывал переписку).
     */
    @Volatile
    var inner: (() -> Boolean)? = null
}

/**
 * Пока [open], системная «Назад» зовёт [close], а не уводит из окна. Прежний перехват возвращается: под плашкой вопроса
 * могут быть открыты поиск или выбор нескольких.
 */
@androidx.compose.runtime.Composable
internal fun BackCloses(open: Boolean, close: () -> Unit) {
    val now = androidx.compose.runtime.rememberUpdatedState(close)
    androidx.compose.runtime.DisposableEffect(open) {
        if (!open) return@DisposableEffect onDispose {}
        val before = SystemBack.inner
        val mine: () -> Boolean = { now.value(); true }
        SystemBack.inner = mine
        onDispose { if (SystemBack.inner === mine) SystemBack.inner = before }
    }
}
