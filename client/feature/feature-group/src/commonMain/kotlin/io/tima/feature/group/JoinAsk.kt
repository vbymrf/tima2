package io.tima.feature.group

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import io.tima.core.ui.Caption
import io.tima.core.ui.CheckMark
import io.tima.core.ui.ConfirmPlate
import io.tima.core.ui.ProvidePlace
import io.tima.core.ui.Secondary
import io.tima.core.ui.TextPlace
import io.tima.core.ui.Tima
import io.tima.core.ui.TimaSpacing
import io.tima.core.ui.TimaType
import io.tima.core.ui.words

/** Метки просьбы в группу — для сценариев. */
object JoinTags {
    const val PLATE = "join:plate"
    /** «Рассказать на Стене» — на плашке и на «Описании» группы. */
    const val TELL = "join:tell"
    /** «Просьба ушла» на «Описании». */
    const val ASKED = "join:asked"
}

/** «Рассказать на Стене» (ПЛАН-(ОЛ) ОЛ15) — один вид в мастере, приглашении, просьбе: галочка, название и что увидят друзья. */
@Composable
fun TellOnWallRow(on: Boolean, about: String, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    Row(
        Modifier.fillMaxWidth().clickable { onChange(!on) }.then(modifier),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(TimaSpacing.about3),
    ) {
        CheckMark(on = on)
        Column {
            Caption(Tima.words.wall.tellOnWall, fontSize = TimaType.sz5, weight = FontWeight.Bold)
            Secondary(about)
        }
    }
}

/**
 * Вопрос перед просьбой в группу из ленты и с карточки ссылки: «Вступить» — у публичной, «Попроситься» — у личной, и
 * выключатель «Рассказать на Стене» (заказчик 2026-12-31: там, где человек решает сам).
 */
@Composable
fun JoinAskPlate(title: String, open: Boolean, tell: Boolean, onTell: (Boolean) -> Unit, onCancel: () -> Unit, onAct: () -> Unit) =
    ProvidePlace(TextPlace.MENU) {
        val w = Tima.words.wall
        Box(
            Modifier.fillMaxSize().background(Tima.colors.text.copy(alpha = 0.45f)).clickable(onClick = onCancel).testTag(JoinTags.PLATE),
            contentAlignment = Alignment.Center,
        ) {
            Box(Modifier.padding(TimaSpacing.about4).clickable(enabled = false) {}) {
                ConfirmPlate(
                    title = if (open) w.joinSure else w.askSure, text = title,
                    cancel = Tima.words.common.cancel, action = if (open) w.join else w.ask,
                    danger = false, onCancel = onCancel, onAction = onAct,
                    extra = { TellOnWallRow(tell, w.tellAskAbout, onTell, Modifier.testTag(JoinTags.TELL)) },
                )
            }
        }
    }
