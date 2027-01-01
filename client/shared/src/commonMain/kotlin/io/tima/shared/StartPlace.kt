package io.tima.shared

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.tima.core.diag.Journal
import io.tima.core.diag.LogCode
import io.tima.domain.chat.NoticeTab
import io.tima.feature.shell.WindowTabs

/**
 * **Место при запуске — сразу то, где человек был** (заказчик 2027-01-01: «переход должен быть сразу»).
 *
 * ── ЧТО БЫЛО ─────────────────────────────────────────────────────────────────
 *
 * Цепочки переходов хранятся в базе (ПЛАН-(МП) М6, М19) и читались эффектом, то есть после кадра: человек видел
 * главное окно, потом переписку, в которой был. С нажатым уведомлением мест было три. А после обновления, начатого из
 * «Настройки → Обновление», успевало показаться «Обновление встало» — и его тут же закрывали те же настройки. На
 * слабом телефоне каждый такой кадр — секунда.
 *
 * ── КАК СТАЛО ────────────────────────────────────────────────────────────────
 *
 * Настройки прочитаны до первого кадра окна ([Environment.firstFrameSettings]), и место встаёт в самой композиции — до
 * того, как ниже его прочитают каркас и очередь событий. Открыли нажатием уведомления — сразу то, куда оно ведёт.
 *
 * Замок пин-кода — по-прежнему раньше места (М13): переписка не мелькает до пин-кода. Сняли замок — место встаёт в той же
 * композиции, главное окно между ними не показывается.
 */
@Stable
internal class StartPlace(
    private val navigator: Navigator,
    private val tabs: WindowTabs,
    /** Настройки устройства, какими они были до первого кадра. */
    private val saved: Map<String, String>,
) {
    /** Место встало: цепочки можно записывать, нажатия уведомлений и ссылок — исполнять. */
    var done by mutableStateOf(false)
        private set

    /** Уведомление, исполненное вместе с местом: эффект, который ждёт нажатий, второй раз его не исполняет. */
    private var taken: String? = null

    /** Встать на место. Только если человек ещё никуда не перешёл — и один раз. */
    fun open(tap: String?) {
        if (done) return
        done = true
        val text = saved[MainLayoutKeys.CHAINS].orEmpty()
        if (text.isNotEmpty() && navigator.untouched) {
            val (chains, origins) = NavStore.decode(text)
            navigator.restore(chains, origins)
            Journal.note(LogCode.NAV, "восстановлено", "окон" to chains.count { it.value.isNotEmpty() }, "откуда" to origins.size)
        }
        taken = tap?.also(::follow)
    }

    /** Нажатие уведомления (ПЛАН-(МП) М8): одна переписка — в неё, несколько — на вкладку; «откуда» запоминается. */
    fun tapped(code: String) {
        val already = code == taken
        taken = null
        if (!already) follow(code)
    }

    private fun follow(code: String) {
        val (tab, entity) = NoticeTaps.parse(code) ?: return
        val target = noticeWindowOf(tab)
        navigator.enter(target, Via.SystemNotice)
        tabs.choose(target, windowTabOf(tab))
        if (entity != null && (tab == NoticeTab.Chats || tab == NoticeTab.Groups)) {
            navigator.open(Where.Chat(entity, null), Via.SystemNotice)
        }
    }
}

/** Встать на место в композиции, а не эффектом: эффект срабатывает после кадра, и его успевают увидеть. */
@Composable
internal fun StartPlace.Open(locked: Boolean, tap: String?) {
    if (!done && !locked) open(tap)
}
