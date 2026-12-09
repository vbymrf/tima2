package io.tima.feature.group

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.tima.core.ui.Caption
import io.tima.core.ui.Chip
import io.tima.core.ui.ChipKind
import io.tima.core.ui.Field
import io.tima.core.ui.ProvidePlace
import io.tima.core.ui.Secondary
import io.tima.core.ui.TextPlace
import io.tima.core.ui.Tima
import io.tima.core.ui.TimaSpacing
import io.tima.core.ui.TimaType
import io.tima.core.ui.words
import io.tima.domain.chat.EntityKind
import io.tima.domain.chat.EntitySearchHit
import io.tima.domain.chat.SearchKind

/** Метки поиска «Социума» — для сценариев. */
object SocialSearchTags {
    const val FIELD = "social:search:field"
    const val ROW = "social:search:row"
}

/**
 * Поиск сущностей в «Социуме» (ПЛАН-(СЦ) §1.22; заказчик 2026-12-09: «П1 а, П2 а, П3 а, П4 а»): поле над «Каталогом»,
 * под ним — вид (все, группы, каналы, сообщества). Свои находятся сразу и без связи («Мои»), остальное — сервером («В
 * каталоге»): открытые по имени, названию и описанию, закрытые — по точному имени, секретных нет. Нажатие строки —
 * «Описание» сущности; аватар — тоже.
 */
@Composable
fun EntitySearchPanel(
    query: String,
    onQuery: (String) -> Unit,
    kind: SearchKind,
    onKind: (SearchKind) -> Unit,
    mine: List<EntitySearchHit>,
    /** Найденное сервером; `null` — ещё не спрашивали или запрос короче двух знаков. */
    found: List<EntitySearchHit>?,
    /** Сервер не ответил — ищем только среди своих. */
    offline: Boolean,
    onOpen: (EntitySearchHit) -> Unit,
    picture: (kind: String, id: String) -> String? = { _, _ -> null },
) {
    val w = Tima.words.socium
    Column(Modifier.fillMaxSize()) {
        ProvidePlace(TextPlace.TABS) {
            Column(
                Modifier.fillMaxWidth().background(Tima.colors.functional)
                    .padding(horizontal = TimaSpacing.about4, vertical = TimaSpacing.about2),
                verticalArrangement = Arrangement.spacedBy(TimaSpacing.about2),
            ) {
                Field(value = query, onChange = onQuery, modifier = Modifier.fillMaxWidth().testTag(SocialSearchTags.FIELD), hint = w.searchHint)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(TimaSpacing.about2), verticalArrangement = Arrangement.spacedBy(TimaSpacing.about2)) {
                    for (k in SearchKind.entries) {
                        Chip(
                            label = when (k) {
                                SearchKind.All -> w.searchAll
                                SearchKind.Group -> w.searchGroups
                                SearchKind.Channel -> w.searchChannels
                                SearchKind.Community -> w.searchCommunities
                            },
                            kind = if (k == kind) ChipKind.Selected else ChipKind.Neutral,
                            onClick = { onKind(k) },
                            modifier = Modifier.testTag(k.tag),
                        )
                    }
                }
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(Tima.colors.line))
        val short = query.trim().length < 2
        val foundOthers = found.orEmpty().filter { hit -> mine.none { it.id == hit.id } }
        LazyColumn(Modifier.fillMaxSize()) {
            if (short) {
                item { Box(Modifier.padding(TimaSpacing.about4)) { Secondary(w.searchShort) } }
                return@LazyColumn
            }
            if (mine.isNotEmpty()) {
                item { SearchHeading(w.searchMine) }
                items(mine, key = { "mine:" + it.id }) { hit -> SearchRow(hit, onOpen, picture) }
            }
            if (foundOthers.isNotEmpty()) {
                item { SearchHeading(w.searchFound) }
                items(foundOthers, key = { "found:" + it.id }) { hit -> SearchRow(hit, onOpen, picture) }
            }
            if (offline) {
                item { Box(Modifier.padding(TimaSpacing.about4)) { Secondary(w.searchOffline) } }
            } else if (found != null && mine.isEmpty() && foundOthers.isEmpty()) {
                item { Box(Modifier.padding(TimaSpacing.about4)) { Secondary(w.searchNothing) } }
            }
        }
    }
}

@Composable
private fun SearchHeading(text: String) {
    Caption(
        text,
        Modifier.padding(start = TimaSpacing.about4, end = TimaSpacing.about4, top = TimaSpacing.about3, bottom = 4.dp),
        fontSize = TimaType.sz5, weight = FontWeight.Bold, color = Tima.colors.text2,
    )
}

@Composable
private fun SearchRow(hit: EntitySearchHit, onOpen: (EntitySearchHit) -> Unit, picture: (kind: String, id: String) -> String?) {
    val w = Tima.words.socium
    // Вторая строка: число участников или подписчиков, имя для ссылки, описание — что есть.
    val count = when {
        hit.count <= 0 -> ""
        hit.type.kind == EntityKind.Group -> w.membersCount(hit.count)
        else -> w.subscribersCount(hit.count)
    }
    val about = listOf(count, hit.name.takeIf { it.isNotEmpty() }?.let { "@$it" }.orEmpty(), hit.about.trim())
        .filter { it.isNotEmpty() }.joinToString(" · ")
    EntityRow(
        title = hit.title,
        type = hit.type,
        role = null,
        look = RowLook(about = about),
        onClick = { onOpen(hit) },
        modifier = Modifier.testTag(SocialSearchTags.ROW),
        avatar = {
            io.tima.core.ui.Avatar(
                letters = hit.title.take(2).uppercase(),
                picture = picture(hit.type.kind.wire, hit.id),
                size = io.tima.core.ui.LocalListLook.current.avatar,
            )
        },
    )
}
