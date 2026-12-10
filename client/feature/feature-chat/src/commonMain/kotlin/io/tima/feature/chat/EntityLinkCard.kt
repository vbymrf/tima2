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
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.runtime.produceState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.tima.core.ui.Avatar
import io.tima.core.ui.AvatarSize
import io.tima.core.ui.Caption
import io.tima.core.ui.Tima
import io.tima.core.ui.TimaType

/** Глубина треугольника-стрелки у полосы вне пузыря. */
private val ARROW_DEPTH = 22.dp

/**
 * Полоса-стрелка (вариант 1): прямоугольник со скруглением [corner] слева, справа — треугольник. В ленте канала слева
 * скругление; в пузыре полоса упирается в его край — угол прямой.
 */
private class ArrowStripShape(private val corner: androidx.compose.ui.unit.Dp) : androidx.compose.ui.graphics.Shape {
    override fun createOutline(
        size: androidx.compose.ui.geometry.Size,
        layoutDirection: androidx.compose.ui.unit.LayoutDirection,
        density: androidx.compose.ui.unit.Density,
    ): androidx.compose.ui.graphics.Outline {
        val depth = with(density) { ARROW_DEPTH.toPx() }
        val r = with(density) { corner.toPx() }
        val path = androidx.compose.ui.graphics.Path().apply {
            moveTo(r, 0f)
            lineTo(size.width - depth, 0f)
            lineTo(size.width, size.height / 2f)
            lineTo(size.width - depth, size.height)
            lineTo(r, size.height)
            quadraticTo(0f, size.height, 0f, size.height - r)
            lineTo(0f, r)
            quadraticTo(0f, 0f, r, 0f)
            close()
        }
        return androidx.compose.ui.graphics.Outline.Generic(path)
    }
}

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

    /**
     * Кнопка снаружи — подписаться (канал, сообщество) или вступить (группа). `true` — сервер принял; карточка после этого
     * получает новые сведения сама (порт пересоздаётся со списками «Социума»). Внутри кнопка — [open].
     */
    suspend fun join(info: EntityCardInfo): Boolean
}

val LocalEntityCard = staticCompositionLocalOf<EntityCardPort?> { null }

/**
 * Ссылка на сущность, вставленная в текст, — карточкой везде (заказчик 2026-12-09: «по умолчанию — карточкой, если нет
 * выбора, как отобразить»). Выключают там, где карточка не к месту.
 */
val LocalEntityCards = staticCompositionLocalOf { true }

/**
 * Стиль карточки: линией сверху в пузыре (комментарии) или серой полосой-стрелкой — в ленте канала (вариант 1) и в пузыре
 * переписки и группы, там от края пузыря до края (заказчик 2026-12-10: «для групп и чатов… так же, как при отображении в
 * канале — в виде стрелки, область от края пузыря до края»).
 */
enum class EntityCardStyle { InBubble, Strip }

val LocalEntityCardStyle = staticCompositionLocalOf { EntityCardStyle.InBubble }

/** Сведения карточки по ссылке — с [LocalEntityCard]; `null` — не наша ссылка, нет связи или ещё не пришли. */
@Composable
internal fun rememberEntityInfo(url: String): EntityCardInfo? {
    val port = LocalEntityCard.current ?: return null
    if (io.tima.domain.chat.EntityInvites.linkKeyOf(url) == null) return null
    // По порту тоже: подписался — списки «Социума» сменились, порт новый, и карточка перечитывает «внутри ли я» без
    // перезахода в переписку (заказчик 2026-12-10). Прежние сведения видны, пока не пришли новые: значение не сбрасывается.
    val info by produceState<EntityCardInfo?>(null, url, port) { value = port.info(url) }
    return info
}

/**
 * Подпись кнопки ссылки на сущность (заказчик 2026-12-09, 1б а): как «Перейти · сайт», только сайт — название сущности,
 * а «Перейти» — вид, если отправитель не вписал своё слово: «Публичный канал · trupiki», «Заходите · trupiki».
 */
internal fun entityButtonLabel(info: EntityCardInfo, word: String): String {
    val left = word.ifBlank { info.typeLabel }
    return if (info.title.isBlank()) left else "$left · ${info.title}"
}

/** Подпись ссылки текстом: слово отправителя, а нет его — «Публичный канал trupiki» вместо адреса. */
internal fun entityTextLabel(info: EntityCardInfo, word: String): String =
    word.ifBlank { if (info.title.isBlank()) info.typeLabel else "${info.typeLabel} ${info.title}" }

/**
 * Карточка сущности в пузыре — одобренный стиль макета `пробы-социум/карточка-сущности.html` («в пузыре»): без своей
 * рамки, отделена линией сверху. Вся карточка нажимается — сущность; аватар — её «Описание». Пока сведения не пришли
 * (или ссылки нет) — прежняя кнопка «вид + название».
 */
@Composable
internal fun EntityLinkCard(url: String, afterText: Boolean = true, fallback: @Composable () -> Unit) {
    val port = LocalEntityCard.current ?: return fallback()
    val card = rememberEntityInfo(url) ?: return fallback()
    val colors = Tima.colors
    val strip = LocalEntityCardStyle.current == EntityCardStyle.Strip
    // Над карточкой нет текста (сообщение — одна ссылка) — ни отступа, ни черты: отделять не от чего (живая проверка 303).
    val gap = if (afterText) 8.dp else 0.dp
    // В пузыре полоса выходит на его поля — от края до края, внутри рамки (как подкладка ответа); содержимое — по тексту.
    val inset = io.tima.core.ui.LocalBubbleInset.current
    val edge = strip && inset.start > 0.dp
    val outStart = if (edge) (inset.start - 1.dp).coerceAtLeast(0.dp) else 0.dp
    val outEnd = if (edge) (inset.end - 1.dp).coerceAtLeast(0.dp) else 0.dp
    Column(
        // Полоса (канал; переписка и группа): серая, справа — треугольник-стрелка; в комментариях — линия сверху.
        (if (strip) Modifier.fillMaxWidth().padding(top = gap).bleed(outStart, outEnd)
            .clip(ArrowStripShape(if (edge) 0.dp else 12.dp)).background(colors.quiet)
            .clickable { port.open(card) }
            .padding(start = if (edge) outStart + 1.dp else 14.dp, top = 12.dp, bottom = 12.dp, end = ARROW_DEPTH + 12.dp)
        else Modifier.fillMaxWidth().padding(top = gap).clickable { port.open(card) }).testTag(EntityCardTags.CARD),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (!strip && afterText) Box(Modifier.fillMaxWidth().height(1.dp).background(colors.line))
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
            // Нажали «Подписаться» — кнопка сразу серая и не нажимается, пока сервер не ответил (заказчик 2026-12-10);
            // принял — придут новые сведения, и надпись станет «Открыть»; отказ или нет связи — снова зелёная.
            val scope = androidx.compose.runtime.rememberCoroutineScope()
            var pending by androidx.compose.runtime.remember(card.kind, card.id) { androidx.compose.runtime.mutableStateOf(false) }
            androidx.compose.runtime.LaunchedEffect(card.inside) { if (card.inside) pending = false }
            val grey = card.inside || pending
            Caption(
                card.actionLabel,
                Modifier.background(if (grey) colors.quiet else colors.navigation, CircleShape)
                    .clickable(enabled = !pending) {
                        if (card.inside) {
                            port.open(card)
                        } else {
                            pending = true
                            scope.launch { if (!port.join(card)) pending = false }
                        }
                    }
                    .padding(horizontal = 14.dp, vertical = 6.dp)
                    .testTag(EntityCardTags.ACTION),
                fontSize = TimaType.sz5, weight = FontWeight.ExtraBold,
                color = when {
                    card.inside -> colors.text
                    pending -> colors.text2
                    else -> colors.onAccent
                },
                lineOne = true,
            )
        }
    }
}
