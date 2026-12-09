package io.tima.feature.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.tima.core.ui.Avatar
import io.tima.core.ui.AvatarSize
import io.tima.core.ui.Caption
import io.tima.core.ui.Tima
import io.tima.core.ui.TimaType

/** Метки карточки сущности — для сценариев. */
object EntityCardTags {
    const val CARD = "msg:entity.card"
    const val AVATAR = "msg:entity.avatar"
    const val ACTION = "msg:entity.action"
}

/**
 * Что показать на карточке сущности по ссылке (заказчик 2026-12-09: «аватар на две строки, справа тип, ниже название;
 * ниже две строки описания; ниже функциональная кнопка — подписаться или открыть; левее — количество участников»).
 * Слова готовые: окно переписки не знает словаря «Социума».
 */
data class EntityCardInfo(
    val kind: String,
    val id: String,
    /** «Публичный канал», «Секретная группа». */
    val typeLabel: String,
    /** У секретной чужим — пусто. */
    val title: String,
    val about: String = "",
    /** «подписчиков: 318»; пусто — не знаем. */
    val count: String = "",
    /** Внутри (участник, подписчик, команда): кнопка — «Открыть»; иначе — «Подписаться» или «Вступить». */
    val inside: Boolean = false,
    val actionLabel: String = "",
    val picture: String? = null,
)

/** Сведения и действия карточки: сеть и переходы — у корня приложения. */
interface EntityCardPort {
    suspend fun info(url: String): EntityCardInfo?

    /** Нажатие на аватар — «Описание» сущности. */
    fun page(info: EntityCardInfo)

    /** Нажатие на карточку — сама сущность: переписка группы, лента канала, страница сообщества. */
    fun open(info: EntityCardInfo)

    /** Кнопка: внутри — открыть, снаружи — подписаться или вступить. */
    fun act(info: EntityCardInfo)
}

val LocalEntityCard = staticCompositionLocalOf<EntityCardPort?> { null }

/**
 * Карточкой — только в пузырях переписки (заказчик 2026-12-09: «в пузыре везде… в каналах пузырь будет выглядеть
 * невпопад»): ставит лента переписки. Лента канала и комментарии — пока кнопкой, стиль для них выбирается.
 */
val LocalEntityCards = staticCompositionLocalOf { false }

/**
 * Карточка сущности в пузыре — одобренный стиль макета `пробы-социум/карточка-сущности.html` («в пузыре»): без своей
 * рамки, отделена линией сверху. Вся карточка нажимается — сущность; аватар — её «Описание». Пока сведения не пришли
 * (или ссылки нет) — прежняя кнопка «вид + название».
 */
@Composable
internal fun EntityLinkCard(url: String, fallback: @Composable () -> Unit) {
    val port = LocalEntityCard.current ?: return fallback()
    val info by produceState<EntityCardInfo?>(null, url) { value = port.info(url) }
    val card = info ?: return fallback()
    val colors = Tima.colors
    Column(
        Modifier.fillMaxWidth().padding(top = 8.dp).clickable { port.open(card) }.testTag(EntityCardTags.CARD),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(colors.line))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Avatar(
                letters = card.title.ifBlank { card.typeLabel }.take(2).uppercase(),
                picture = card.picture,
                size = AvatarSize.Normal,
                modifier = Modifier.clickable { port.page(card) }.testTag(EntityCardTags.AVATAR),
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Caption(card.typeLabel, fontSize = TimaType.sz6, weight = FontWeight.Bold, color = colors.text2, lineOne = true)
                if (card.title.isNotBlank()) Caption(card.title, fontSize = TimaType.sz4, weight = FontWeight.ExtraBold, lineOne = true)
            }
        }
        if (card.about.isNotBlank()) {
            Caption(card.about.trim(), fontSize = TimaType.sz5, color = colors.text2, maxLines = 2)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Caption(card.count, Modifier.weight(1f), fontSize = TimaType.sz6, weight = FontWeight.Bold, color = colors.text3, lineOne = true)
            Caption(
                card.actionLabel,
                Modifier.background(if (card.inside) colors.quiet else colors.navigation, CircleShape)
                    .clickable { port.act(card) }
                    .padding(horizontal = 14.dp, vertical = 6.dp)
                    .testTag(EntityCardTags.ACTION),
                fontSize = TimaType.sz5, weight = FontWeight.ExtraBold,
                color = if (card.inside) colors.text else colors.onAccent, lineOne = true,
            )
        }
    }
}
