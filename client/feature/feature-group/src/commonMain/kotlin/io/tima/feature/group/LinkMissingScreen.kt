package io.tima.feature.group

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import io.tima.core.ui.Caption
import io.tima.core.ui.ProvidePlace
import io.tima.core.ui.Secondary
import io.tima.core.ui.SubwindowHeader
import io.tima.core.ui.TextPlace
import io.tima.core.ui.Tima
import io.tima.core.ui.TimaSpacing
import io.tima.core.ui.TimaType
import io.tima.core.ui.words

/** Метка окна «Такой ссылки нет» — для сценариев. */
const val LINK_MISSING_TAG = "link:missing"

/**
 * Ссылка TIMA, за которой ничего нет (ПЛАН-(СЦ) §1.21; заказчик 2026-12-09: «если сайт TIMA и есть префикс — выдаём
 * сущность, если нет такой — сообщение ошибку»): своя ссылка не уходит в браузер, а говорит, что её нет. [offline] —
 * не узнали: нет связи.
 */
@Composable
fun LinkMissingScreen(link: String, offline: Boolean, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val w = Tima.words.socium
    ProvidePlace(TextPlace.MENU) {
        Column(modifier.fillMaxSize().background(Tima.colors.surface)) {
            SubwindowHeader(title = w.linkMissingTitle, onBack = onBack)
            Column(Modifier.padding(TimaSpacing.about4), verticalArrangement = Arrangement.spacedBy(TimaSpacing.about3)) {
                Caption(
                    if (offline) w.linkOffline else w.linkMissing,
                    Modifier.testTag(LINK_MISSING_TAG), fontSize = TimaType.sz3, weight = FontWeight.Bold,
                )
                Secondary(link)
                if (!offline) Secondary(w.linkMissingAbout)
            }
        }
    }
}
