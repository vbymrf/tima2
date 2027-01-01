package io.tima.feature.group

import io.tima.core.ui.TextPlace
import io.tima.core.ui.ProvidePlace
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.tima.core.ui.Avatar
import io.tima.core.ui.Caption
import io.tima.core.ui.ListLine
import io.tima.core.ui.Name
import io.tima.core.ui.Secondary
import io.tima.core.ui.SubwindowHeader
import io.tima.core.ui.Tima
import io.tima.core.ui.words
import io.tima.core.ui.TimaSpacing
import io.tima.core.ui.TimaType
import io.tima.core.ui.Trouble
import io.tima.domain.chat.CommunityItem
import io.tima.domain.chat.CommunityKinds

/** Метки папки сообщества — для сценариев. */
object CommunityTags {
    const val LIST = "community:list"
    const val MENU = "community:menu"
    const val VOICE_PIN = "community:voice"
    const val JOIN_HINT = "community:join-hint"
}

/**
 * Закрепление «Звуковые чаты» внизу папки (заказчик 2026-12-10): сколько чатов и сколько в них говорят; сидим в чате этого
 * сообщества — его название и «вы в чате · 4 из 10».
 */
data class VoicePin(
    val rooms: Int,
    val talking: Int,
    /** Название чата этого сообщества, в котором сидим; `null` — ни в каком. */
    val mine: String? = null,
    val mineNow: Int = 0,
    val mineMax: Int = 0,
)

/**
 * Сообщество — папка (заказчик 2026-12-10: «Само сообщество — это папка, в которой сущности лежат автором в порядке, что
 * он их положил. Отображение как в общей ленте Социум Каталог. И только добавится закрепление для аудиочатов и список их.
 * Все настройки вынесем в страницу сообщества Управление»; макет `пробы-социум/сообщество-папка.html`).
 *
 * **Состав, а не содержимое.** Строки — те же, что в «Каталоге» ([itemRow] рисует корень: вид, роль, описание, время, число
 * новых), в порядке автора — как отдал сервер. Описание — в «Описании» (нажатие на шапку); внести, вынуть,
 * порядок и звуковые чаты — в «Управлении» сообщества. Внизу — одна закреплённая область «Звуковые чаты» ([voicePin]),
 * нажатие — их список.
 *
 * **Подписки на сообщество нет** (ADR-0054): вступают в каждую группу и канал отдельно. Личная группа видна всем — с
 * «Попроситься»; секретную видят только те, кто в ней есть, — отсев делает сервер.
 */
@Composable
fun CommunityScreen(
    state: CommunityState,
    onBack: () -> Unit,
    onOpenItem: (CommunityItem) -> Unit,
    modifier: Modifier = Modifier,
    /** Строка элемента — как в «Каталоге»; `null` — простая строка (буквы, название, вид словом). */
    itemRow: (@Composable (CommunityItem) -> Unit)? = null,
    /** «Описание» сообщества — нажатием на шапку, как у любой сущности (2026-12-10). */
    onAbout: (() -> Unit)? = null,
    /** Картинка аватара сообщества в шапке (`tima-media://…`); `null` — буквы. */
    avatarPicture: String? = null,
    /** Закрепление «Звуковые чаты»; `null` — чатов нет, закрепления нет. */
    voicePin: VoicePin? = null,
    onVoicePin: () -> Unit = {},
    /** «⋮» сообщества — раздел каталога (ПЛАН-(ВС) 15); `null` — кнопки нет. */
    onMenu: (() -> Unit)? = null,
) {
    // «Списки» «Шрифтов и размеров» (заказчик 2026-11-23); шапка и вкладки ставят своё.
    ProvidePlace(TextPlace.LISTS) {
    val colors = Tima.colors
    val words = Tima.words
    Column(modifier.fillMaxSize().background(colors.surface)) {
        val title = state.title.ifBlank { words.communities.community }
        // Шапка — как у любой сущности: аватар и название, нажатие — «Описание» (заказчик 2026-12-10).
        SubwindowHeader(
            title = title,
            onBack = onBack,
            caption = caption(state),
            avatar = title.take(2).uppercase(),
            avatarPicture = avatarPicture,
            onPerson = onAbout,
            right = onMenu?.let { menu -> { io.tima.core.ui.IconButton(glyph = "⋮", onClick = menu, modifier = Modifier.testTag(CommunityTags.MENU)) } },
        )
        LazyColumn(Modifier.weight(1f).fillMaxWidth().testTag(CommunityTags.LIST)) {
            item(key = "head") {
                Column(Modifier.fillMaxWidth()) {
                    state.trouble?.let { Box(Modifier.padding(TimaSpacing.about4)) { Trouble(it) } }
                    when {
                        !state.loaded -> Secondary(words.communities.opening, Modifier.padding(TimaSpacing.about4))
                        state.items.isEmpty() -> Secondary(words.communities.emptyInside, Modifier.padding(TimaSpacing.about4))
                        // Пришёл по ссылке или поиску и ни в чём не состоит: подписки на всё разом нет, говорим, куда идти.
                        !state.owner && !state.admin && state.items.none { it.mine } ->
                            Secondary(words.communities.joinAnyInside, Modifier.padding(TimaSpacing.about4).testTag(CommunityTags.JOIN_HINT))
                    }
                }
            }
            items(state.items, key = { it.kind + it.id }) { item ->
                if (itemRow != null) {
                    itemRow(item)
                } else {
                    ListLine(
                        onClick = { onOpenItem(item) },
                        left = { Avatar(letters = item.title.take(2).uppercase()) },
                        middle = {
                            Column {
                                Name(item.title)
                                Secondary(kindWord(item), lineOne = true)
                            }
                        },
                    )
                }
            }
        }
        voicePin?.let { VoicePinBar(it, onVoicePin) }
    }
    }
}

/** Закрепление «Звуковые чаты» внизу папки: серое — не в чате; салатовое, как полоса чата, — сидим в чате сообщества. */
@Composable
fun VoicePinBar(pin: VoicePin, onClick: () -> Unit) {
    val colors = Tima.colors
    val w = Tima.words.socium
    val inChat = pin.mine != null
    val ink = if (inChat) colors.onAccent else colors.text
    Column(Modifier.fillMaxWidth()) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(colors.line))
        Row(
            Modifier.fillMaxWidth().heightIn(min = 60.dp).background(if (inChat) colors.confirmed else colors.quiet)
                .clickable(onClick = onClick).padding(horizontal = TimaSpacing.about4, vertical = TimaSpacing.about2)
                .testTag(CommunityTags.VOICE_PIN),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(TimaSpacing.about3),
        ) {
            Box(
                Modifier.size(40.dp).background(if (inChat) ink.copy(alpha = 0.22f) else colors.surface, RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center,
            ) {
                TypeIcon(io.tima.domain.chat.EntityType(io.tima.domain.chat.EntityKind.Voice, io.tima.domain.chat.EntityReach.Public), 24.dp)
            }
            Column(Modifier.weight(1f)) {
                Caption(pin.mine ?: w.voiceChats, fontSize = TimaType.sz4, weight = FontWeight.ExtraBold, color = ink, lineOne = true)
                Caption(
                    if (inChat) w.voicePinMine(pin.mineNow, pin.mineMax) else w.voicePinRooms(pin.rooms, pin.talking),
                    fontSize = TimaType.sz5, color = ink.copy(alpha = 0.85f), lineOne = true,
                )
            }
            Caption("▴", fontSize = TimaType.sz4, weight = FontWeight.ExtraBold, color = ink.copy(alpha = 0.7f))
        }
    }
}

/** Как назвать элемент состава одним словом. */
@Composable
internal fun kindWord(item: CommunityItem): String = when {
    item.kind == CommunityKinds.CHANNEL -> Tima.words.communities.channel
    item.personal -> Tima.words.communities.personalGroup
    else -> Tima.words.communities.group
}

/** Подпись под названием: сколько внутри и сколько всего людей. */
@Composable
private fun caption(state: CommunityState): String =
    if (!state.loaded) "" else Tima.words.communities.inside(state.items.size, state.people)
