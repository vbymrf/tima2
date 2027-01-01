package io.tima.feature.group

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import io.tima.core.ui.Button
import io.tima.core.ui.ButtonKind
import io.tima.core.ui.Caption
import io.tima.core.ui.Name
import io.tima.core.ui.Secondary
import io.tima.core.ui.Tima
import io.tima.core.ui.TimaSpacing
import io.tima.core.ui.words

/** Просьба вступить для экрана: кто просит и как его зовут у смотрящего. */
data class JoinAskLine(val userId: String, val name: String)

/**
 * «Заявки» в «Участниках» (ПЛАН-(СЦ) СЦ5): имя — на страницу человека, под ним «Принять» и «Отклонить».
 *
 * Заявок нет — говорится словами: сюда ведёт «Управление» → «Заявки», и без строки человек искал бы их дальше.
 */
@Composable
internal fun JoinAsksBlock(asks: List<JoinAskLine>, onPerson: ((String) -> Unit)?, onAnswer: (String, Boolean) -> Unit) {
    val w = Tima.words.socium
    if (asks.isEmpty()) {
        Secondary(w.joinAsksNone, Modifier.testTag(MembersTags.ASKS_NONE))
        return
    }
    Caption(w.manageRequests, weight = FontWeight.ExtraBold)
    for (ask in asks) {
        Column(Modifier.fillMaxWidth().testTag(MembersTags.ASK), verticalArrangement = Arrangement.spacedBy(TimaSpacing.about2)) {
            val open = onPerson?.let { to -> Modifier.clickable { to(ask.userId) } } ?: Modifier
            Box(Modifier.fillMaxWidth().then(open)) { Name(ask.name) }
            Row(horizontalArrangement = Arrangement.spacedBy(TimaSpacing.about2)) {
                Button(w.inviteAccept, onClick = { onAnswer(ask.userId, true) }, modifier = Modifier.testTag(MembersTags.ASK_ACCEPT))
                Button(
                    w.joinAskDecline,
                    onClick = { onAnswer(ask.userId, false) },
                    modifier = Modifier.testTag(MembersTags.ASK_DECLINE),
                    kind = ButtonKind.Quiet,
                )
            }
        }
    }
}
