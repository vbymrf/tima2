package io.tima.feature.group

import io.tima.core.ui.TextPlace
import io.tima.core.ui.ProvidePlace
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import io.tima.core.ui.Avatar
import io.tima.core.ui.Button
import io.tima.core.ui.ButtonKind
import io.tima.core.ui.Caption
import io.tima.core.ui.ListLine
import io.tima.core.ui.Name
import io.tima.core.ui.Secondary
import io.tima.core.ui.SubwindowHeader
import io.tima.core.ui.Tertiary
import io.tima.core.ui.Tima
import io.tima.core.ui.words
import io.tima.core.ui.TimaSpacing
import io.tima.core.ui.TimaType
import io.tima.core.ui.Trouble
import io.tima.domain.chat.CommunityItem
import io.tima.domain.chat.CommunityKinds

/**
 * Страница сообщества (ПЛАН-(СО)-СООБЩЕСТВ С6).
 *
 * **Состав, а не содержимое.** На странице перечислено, что связано с сообществом, — и
 * ничего из того, что лежит внутри элементов: ни сообщений, ни участников. Показать здесь
 * переписку значило бы сказать, что сообщество ею распоряжается, а оно не распоряжается.
 *
 * **Личные группы в списке не показываются никому, кроме тех, кто распоряжается** — то же
 * правило, что и в поиске: личная группа не ищется никогда (ADR-0018 п. 5). Отсев делает
 * сервер; экран не знает даже, что скрывать.
 *
 * **Описание — сообщения уровня 0** (ADR-0019 §4), а не поле сообщества: то же решение,
 * что у группы.
 */
@Composable
fun CommunityScreen(
    state: CommunityState,
    onBack: () -> Unit,
    onSubscribe: (Boolean) -> Unit,
    onOpenItem: (CommunityItem) -> Unit,
    /** Число новых у элемента и серое ли оно (ПЛАН-(СЦ) §1.19, 3.4б–3.5). */
    countOf: (CommunityItem) -> Pair<Int, Boolean> = { 0 to false },
    modifier: Modifier = Modifier,
    /** Внести своё в это сообщество (С7). `null` — мы не владелец: вносить нечем. */
    onLink: ((CommunityItem) -> Unit)? = null,
    /** Вынуть обратно: элемент снова становится отдельным. */
    onUnlink: ((CommunityItem) -> Unit)? = null,
    /**
     * «Описание» сообщества — страница с вкладками (ПЛАН-(СЦ) СЦ4): звуковые чаты, «Управление», роли. С 2026-12-10 —
     * нажатием на шапку, как у любой сущности (заказчик: «в сообществах нужно убрать кнопку из шапки „О сообществе“ —
     * шапка заменит её»); прежде — кнопкой «О сообществе» справа в шапке.
     */
    onAbout: (() -> Unit)? = null,
    /** Картинка аватара сообщества в шапке (`tima-media://…`); `null` — буквы. */
    avatarPicture: String? = null,
    /** Аудиочаты сообщества — внизу списка, после каналов и групп (ПЛАН-(ВС) 14); `null` — их нет. */
    voice: (@Composable () -> Unit)? = null,
    /** «⋮» сообщества — раздел каталога и уведомления (ПЛАН-(ВС) 15); `null` — кнопки нет. */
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
            right = onMenu?.let { menu -> { io.tima.core.ui.IconButton(glyph = "⋮", onClick = menu, modifier = Modifier.testTag("community:menu")) } },
        )

        // Внутри сообщества — по типу, а не по времени (ПЛАН-(ВС) 14, заказчик 2026-11-20): каналы, группы, внизу
        // аудиочаты; внутри типа — как отдал сервер.
        val ordered = state.items.sortedBy { if (it.kind == io.tima.domain.chat.CommunityKinds.CHANNEL) 0 else 1 }
        // Всё окно — одним списком (заказчик 2026-12-10, «все меню в сущностях — чтобы была прокрутка»): описание и
        // «Подписаться» стояли над списком без прокрутки, и длинное описание выдавливало состав за край.
        LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
            item(key = "head") {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(TimaSpacing.about4),
                    verticalArrangement = Arrangement.spacedBy(TimaSpacing.about3),
                ) {
                    state.trouble?.let { Trouble(it) }
                    if (!state.loaded) {
                        Secondary(words.communities.opening)
                    } else {
                        // Описание идёт первым и целиком: это то, ради чего страницу открывают
                        // впервые. Пусто — так и говорим, а не оставляем молчание.
                        if (state.description.isEmpty()) {
                            Tertiary(words.communities.noDescription, lineOne = true)
                        } else {
                            for (line in state.description) Caption(line, fontSize = TimaType.sz4)
                        }
                        // Подписка — одно действие на весь контейнер: подписался на сообщество,
                        // читаешь его каналы. Членства в личных группах она не даёт (ADR-0018).
                        if (!state.owner) {
                            Button(
                                label = if (state.subscribed) words.communities.unsubscribe else words.communities.subscribe,
                                onClick = { onSubscribe(!state.subscribed) },
                                kind = if (state.subscribed) ButtonKind.Quiet else ButtonKind.Action,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }
            if (!state.loaded) return@LazyColumn
            if (state.items.isEmpty() && voice == null) {
                item(key = "empty") {
                    Secondary(words.communities.emptyInside, modifier = Modifier.padding(horizontal = TimaSpacing.about4))
                }
                return@LazyColumn
            }
            items(ordered, key = { it.kind + it.id }) { item ->
                ListLine(
                    onClick = { onOpenItem(item) },
                    left = { Avatar(letters = item.title.take(2).uppercase()) },
                    middle = {
                        Column {
                            Name(item.title)
                            Secondary(kindWord(item), lineOne = true)
                        }
                    },
                    right = if (onUnlink != null) {
                        { Button(label = words.communities.takeOut, onClick = { onUnlink(item) }, kind = ButtonKind.Quiet) }
                    } else {
                        countOf(item).takeIf { it.first > 0 }?.let { (n, grey) -> { Fresh(n, on = !grey) } }
                    },
                )
            }

            voice?.let { slot -> item(key = "voice") { androidx.compose.foundation.layout.Box(Modifier.padding(TimaSpacing.about4)) { slot() } } }

            // «Внести своё» — только у владельца и в конце списка: сначала то, что уже
            // связано, потом то, что можно связать. Строкой сказано главное: переписка и
            // участники не меняются.
            if (onLink != null && state.linkable.isNotEmpty()) {
                item {
                    Column(Modifier.padding(TimaSpacing.about4)) {
                        Name(words.communities.bringOwn)
                        Tertiary(words.communities.bringingKeepsEverything)
                    }
                }
                items(state.linkable, key = { "free:" + it.kind + it.id }) { item ->
                    ListLine(
                        left = { Avatar(letters = item.title.take(2).uppercase()) },
                        middle = {
                            Column {
                                Name(item.title)
                                Secondary(kindWord(item), lineOne = true)
                            }
                        },
                        right = { Button(label = words.communities.bring, onClick = { onLink(item) }) },
                    )
                }
            }
        }
    }
    }
}

/** Как назвать элемент состава одним словом. */
@Composable
private fun kindWord(item: CommunityItem): String = when {
    item.kind == CommunityKinds.CHANNEL -> Tima.words.communities.channel
    item.personal -> Tima.words.communities.personalGroup
    else -> Tima.words.communities.group
}

/** Подпись под названием: сколько внутри и чем человек здесь является. */
@Composable
private fun caption(state: CommunityState): String {
    if (!state.loaded) return ""
    val words = Tima.words.communities
    val role = when {
        state.owner -> words.youOwner
        state.admin -> words.youAdmin
        state.subscribed -> words.youSubscribed
        else -> words.youNotSubscribed
    }
    return words.inside(state.items.size, role)
}
