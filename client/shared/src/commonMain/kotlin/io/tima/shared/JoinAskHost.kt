package io.tima.shared

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import io.tima.core.diag.Journal
import io.tima.core.diag.LogCode
import io.tima.feature.group.JoinAskPlate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Вопрос перед просьбой в группу (ПЛАН-(ОЛ) ОЛ15): из ленты друзей, с чужой Стены, с карточки ссылки в переписке. На
 * «Описании» группы вопроса нет — там выключатель стоит под кнопкой.
 *
 * @param open публичная — «Вступить», личная — «Попроситься»; просьбу в обе принимает админ.
 * @param onSent чем кончилось: `null` — просьба ушла, иначе — почему нет.
 */
internal class JoinAsk(
    val groupId: String,
    val title: String,
    val open: Boolean,
    val onCancel: () -> Unit = {},
    val onSent: (String?) -> Unit,
)

/** Плашка вопроса — поверх окна. */
@Composable
internal fun SociumDesk.JoinAskOverlay() {
    val ask = joinAsk
    BackCloses(ask != null) { joinAsk = null; ask?.onCancel?.invoke() }
    if (ask == null) return
    var tell by remember(ask) { mutableStateOf(true) }
    JoinAskPlate(
        title = ask.title, open = ask.open, tell = tell, onTell = { tell = it },
        onCancel = { joinAsk = null; ask.onCancel() },
        onAct = {
            joinAsk = null
            scope.launch { ask.onSent(askGroup(ask.groupId, tell)) }
        },
    )
}

/** Попроситься и дождаться исхода: `null` — просьба ушла, иначе — почему нет, словами. */
internal suspend fun SociumDesk.askGroup(groupId: String, tell: Boolean): String? {
    social.ask(groupId, tell)
    val s = social.state.first { groupId !in it.asking }
    val sent = groupId in s.asked
    Journal.note(LogCode.NAV, "просьба в группу", "рассказать" to tell, "ушла" to sent)
    return if (sent) null else s.trouble.orEmpty()
}
