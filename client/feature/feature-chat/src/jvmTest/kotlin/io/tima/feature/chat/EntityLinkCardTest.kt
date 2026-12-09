package io.tima.feature.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.tima.core.ui.Caption
import io.tima.core.ui.Tima
import io.tima.testui.capture
import kotlin.test.Test
import kotlin.test.assertTrue

/** Карточка сущности в пузыре переписки (заказчик 2026-12-09, стиль «в пузыре»): вид, название, описание, число, кнопка. */
class EntityLinkCardTest {
    private class Port(private val card: EntityCardInfo) : EntityCardPort {
        override suspend fun info(url: String) = card
        override fun page(info: EntityCardInfo) = Unit
        override fun open(info: EntityCardInfo) = Unit
        override fun act(info: EntityCardInfo) = Unit
    }

    @Test
    fun карточка_в_пузыре_чужому_и_своему() {
        val walks = EntityCardInfo(
            kind = "channel", id = "c1", typeLabel = "Публичный канал", title = "Городские прогулки",
            about = "Маршруты выходного дня по старому городу. Сбор — у моста, по субботам в десять.",
            count = "подписчиков: 318", inside = false, actionLabel = "Подписаться",
        )
        for (dark in listOf(false, true)) {
            val theme = if (dark) "тёмная" else "светлая"
            val guest = capture("карточка-сущности-чужому-$theme", 340, 300, dark = dark) {
                Bubble(walks, "Смотри, что нашла")
            }
            val mine = capture("карточка-сущности-своему-$theme", 340, 300, dark = dark) {
                Bubble(walks.copy(inside = true, actionLabel = "Открыть"), "")
            }
            assertTrue(guest.difference(mine) > 0.0, "$theme: кнопка своему и чужому одинаковая")
        }
    }

    @androidx.compose.runtime.Composable
    private fun Bubble(card: EntityCardInfo, text: String) {
        CompositionLocalProvider(LocalEntityCard provides Port(card)) {
            Box(Modifier.padding(12.dp)) {
                Column(
                    Modifier.width(290.dp).background(Tima.colors.author, RoundedCornerShape(14.dp))
                        .border(1.dp, Tima.colors.border, RoundedCornerShape(14.dp)).padding(12.dp),
                ) {
                    if (text.isNotEmpty()) Caption(text)
                    EntityLinkCard("https://tim-a.ru/e/Xk3f9QaB") { Caption("—") }
                }
            }
        }
    }
}
