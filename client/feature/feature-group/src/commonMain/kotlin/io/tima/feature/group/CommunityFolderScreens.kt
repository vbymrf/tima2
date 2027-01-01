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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.tima.core.ui.Avatar
import io.tima.core.ui.Button
import io.tima.core.ui.ButtonKind
import io.tima.core.ui.Caption
import io.tima.core.ui.ListLine
import io.tima.core.ui.Name
import io.tima.core.ui.ProvidePlace
import io.tima.core.ui.Secondary
import io.tima.core.ui.SubwindowHeader
import io.tima.core.ui.Tertiary
import io.tima.core.ui.TextPlace
import io.tima.core.ui.Tima
import io.tima.core.ui.TimaSpacing
import io.tima.core.ui.TimaType
import io.tima.core.ui.Trouble
import io.tima.core.ui.words
import io.tima.domain.chat.CommunityItem

/**
 * Звуковой чат сообщества строкой (2026-12-10): сколько сейчас, сколько может, наш ли. Окно не знает сети — корень
 * переводит `VoiceChatInfo` в эту строку.
 */
data class VoiceRoomLine(
    val roomId: String,
    val title: String,
    val now: Int,
    val max: Int,
    /** Мы сидим в этом чате. */
    val mine: Boolean = false,
    val allowMute: Boolean = true,
    val hostAllowed: Boolean = false,
    val hostCanKick: Boolean = false,
) {
    /** Полный: войти нельзя (если мы не внутри). */
    val full: Boolean get() = !mine && max > 0 && now >= max
}

/** Метки окон папки сообщества — для сценариев. */
object FolderTags {
    const val ROOM = "voice:rooms.row"
    const val SETTINGS_ROOM = "manage:voice.room"
    const val ROW = "composition:row"
    const val UP = "composition:up"
    const val DOWN = "composition:down"
    const val OUT = "composition:out"
    const val IN = "composition:in"
}

/**
 * Список звуковых чатов сообщества (заказчик 2026-12-10, 3а — отдельным окном): нажатие на закрепление папки. Стандартная
 * строка — аватар, правее название, ниже состояние «сейчас N · всего может M»; наш — «вы здесь», полный — «заполнен».
 * Нажатие — сам чат.
 */
@Composable
fun VoiceRoomsScreen(
    title: String,
    rooms: List<VoiceRoomLine>?,
    onEnter: (VoiceRoomLine) -> Unit,
    onBack: () -> Unit,
    /** Ответ сервера ещё не пришёл — ни «нет чатов», ни «нет связи». */
    loaded: Boolean = true,
) {
    val w = Tima.words.socium
    ProvidePlace(TextPlace.LISTS) {
    Column(Modifier.fillMaxSize().background(Tima.colors.surface)) {
        SubwindowHeader(
            title = w.voiceChats, onBack = onBack,
            caption = title + rooms?.let { " · " + w.voicePinRooms(it.size, 0) }.orEmpty(),
            avatar = title.take(2).uppercase(),
        )
        when {
            !loaded -> Unit
            rooms == null -> Secondary(Tima.words.trouble.offline, Modifier.padding(TimaSpacing.about5))
            rooms.isEmpty() -> Tertiary(w.voiceNoRooms, Modifier.padding(TimaSpacing.about5))
            else -> LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
                items(rooms, key = { it.roomId }) { room -> VoiceRoomRow(room, onClick = if (room.full) null else ({ onEnter(room) })) }
            }
        }
    }
    }
}

@Composable
private fun VoiceRoomRow(room: VoiceRoomLine, onClick: (() -> Unit)?, tag: String = FolderTags.ROOM) {
    val w = Tima.words.socium
    val colors = Tima.colors
    ListLine(
        modifier = Modifier.testTag(tag),
        onClick = onClick,
        left = { Avatar(letters = room.title.take(2).uppercase()) },
        middle = {
            Name(room.title)
            Caption(
                w.voiceRoomState(room.now, room.max), fontSize = TimaType.sz5,
                color = if (room.now > 0) colors.confirmed else colors.text2, lineOne = true,
            )
        },
        right = when {
            room.mine -> ({
                Caption(
                    w.voiceYouHere, fontSize = TimaType.sz6, weight = FontWeight.ExtraBold, color = colors.onAccent,
                    modifier = Modifier.background(colors.confirmed, CircleShape).padding(horizontal = 9.dp, vertical = 3.dp),
                )
            })
            room.full -> ({ Caption(w.voiceRoomFull, fontSize = TimaType.sz6, weight = FontWeight.ExtraBold, color = colors.text3) })
            else -> null
        },
    )
}

/**
 * «Управление → Звуковые чаты» сообщества (заказчик 2026-12-10: «все настройки вынесем в страницу сообщества
 * Управление»): создать — сверху; чаты строками, нажатие раскрывает настройки чата. Прежде создание стояло на
 * «Описании», настройки — в окне самого чата.
 */
@Composable
fun ManageVoiceScreen(
    title: String,
    rooms: List<VoiceRoomLine>?,
    onCreate: (String) -> Unit,
    onSettings: (VoiceRoomLine, Boolean, Boolean, Boolean, Int) -> Unit,
    onBack: () -> Unit,
    loaded: Boolean = true,
) {
    val w = Tima.words.socium
    var open by remember { mutableStateOf<String?>(null) }
    var name by remember { mutableStateOf("") }
    ProvidePlace(TextPlace.MENU) {
    Column(Modifier.fillMaxSize().background(Tima.colors.surface)) {
        SubwindowHeader(title = w.manageVoice, onBack = onBack, caption = title)
        LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
            item(key = "create") {
                Row(
                    Modifier.fillMaxWidth().padding(TimaSpacing.about4),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(TimaSpacing.about2),
                ) {
                    io.tima.core.ui.Field(name, { name = it }, modifier = Modifier.weight(1f).testTag(VoiceTags.NAME), hint = w.voiceNewHint, sentences = true)
                    Button(
                        w.voiceCreate,
                        onClick = { if (name.isNotBlank()) { onCreate(name.trim()); name = "" } },
                        modifier = Modifier.testTag(VoiceTags.CREATE),
                    )
                }
            }
            when {
                !loaded -> Unit
                rooms == null -> item(key = "offline") { Secondary(Tima.words.trouble.offline, Modifier.padding(TimaSpacing.about5)) }
                rooms.isEmpty() -> item(key = "none") { Tertiary(w.voiceNoRooms, Modifier.padding(TimaSpacing.about5)) }
                else -> items(rooms, key = { it.roomId }) { room ->
                    Column(Modifier.fillMaxWidth()) {
                        VoiceRoomRow(room, onClick = { open = if (open == room.roomId) null else room.roomId }, tag = FolderTags.SETTINGS_ROOM)
                        if (open == room.roomId) {
                            Box(Modifier.padding(start = TimaSpacing.about5, end = TimaSpacing.about4, bottom = TimaSpacing.about3)) {
                                VoiceSettings(room.allowMute, room.hostAllowed, room.hostCanKick, room.max) { m, h, k, max -> onSettings(room, m, h, k, max) }
                            }
                        }
                    }
                }
            }
        }
    }
    }
}

/**
 * «Управление → Состав» сообщества (заказчик 2026-12-10, 4а — стрелками): порядок папки — стрелками вверх и вниз, «Вынуть»;
 * ниже — «Внести своё». Порядок уходит на сервер сразу; новое внесённое встаёт в конец.
 */
@Composable
fun CompositionScreen(
    title: String,
    state: CommunityState,
    onMove: (CommunityItem, Boolean) -> Unit,
    onUnlink: (CommunityItem) -> Unit,
    onLink: (CommunityItem) -> Unit,
    onCloseTrouble: () -> Unit,
    onBack: () -> Unit,
) {
    val w = Tima.words
    val colors = Tima.colors
    ProvidePlace(TextPlace.MENU) {
    Column(Modifier.fillMaxSize().background(colors.surface)) {
        SubwindowHeader(title = w.socium.manageComposition, onBack = onBack, caption = title)
        state.trouble?.let { t ->
            Row(Modifier.fillMaxWidth().padding(TimaSpacing.about4), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(TimaSpacing.about2)) {
                Box(Modifier.weight(1f)) { Trouble(t) }
                io.tima.core.ui.Chip(w.common.hide, kind = io.tima.core.ui.ChipKind.Quiet, onClick = onCloseTrouble)
            }
        }
        LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
            item(key = "in-title") { Section(w.socium.compositionInFolder) }
            if (state.loaded && state.items.isEmpty()) item(key = "empty") { Secondary(w.communities.emptyInside, Modifier.padding(TimaSpacing.about4)) }
            items(state.items, key = { "in:" + it.kind + it.id }) { item ->
                val at = state.items.indexOf(item)
                ListLine(
                    modifier = Modifier.testTag(FolderTags.ROW),
                    left = {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Arrow("▲", enabled = at > 0, tag = FolderTags.UP) { onMove(item, true) }
                                Arrow("▼", enabled = at < state.items.lastIndex, tag = FolderTags.DOWN) { onMove(item, false) }
                            }
                            Avatar(letters = item.title.take(2).uppercase())
                        }
                    },
                    middle = {
                        Name(item.title)
                        Secondary(kindWord(item), lineOne = true)
                    },
                    right = { Button(w.communities.takeOut, onClick = { onUnlink(item) }, kind = ButtonKind.Quiet, modifier = Modifier.testTag(FolderTags.OUT)) },
                )
            }
            if (state.linkable.isNotEmpty()) {
                item(key = "out-title") {
                    Column(Modifier.padding(top = TimaSpacing.about3)) {
                        Section(w.communities.bringOwn)
                        Tertiary(w.communities.bringingKeepsEverything, Modifier.padding(horizontal = TimaSpacing.about4))
                        // Внося личную группу, владелец открывает её название всем (ADR-0054, решение 1а).
                        if (state.linkable.any { it.personal }) {
                            Tertiary(w.communities.personalNameShown, Modifier.padding(start = TimaSpacing.about4, end = TimaSpacing.about4, top = TimaSpacing.about1))
                        }
                    }
                }
                items(state.linkable, key = { "free:" + it.kind + it.id }) { item ->
                    ListLine(
                        left = { Avatar(letters = item.title.take(2).uppercase()) },
                        middle = {
                            Name(item.title)
                            Secondary(kindWord(item), lineOne = true)
                        },
                        right = { Button(w.communities.bring, onClick = { onLink(item) }, modifier = Modifier.testTag(FolderTags.IN)) },
                    )
                }
            }
        }
    }
    }
}

@Composable
private fun Section(text: String) {
    Caption(
        text.uppercase(), fontSize = TimaType.sz6, weight = FontWeight.ExtraBold, color = Tima.colors.text3,
        modifier = Modifier.padding(start = TimaSpacing.about4, end = TimaSpacing.about4, top = TimaSpacing.about3, bottom = 4.dp),
    )
}

@Composable
private fun Arrow(glyph: String, enabled: Boolean, tag: String, onClick: () -> Unit) {
    val colors = Tima.colors
    Box(
        Modifier.size(width = 30.dp, height = 24.dp).background(colors.quiet, RoundedCornerShape(6.dp))
            .clickable(enabled = enabled, onClick = onClick).testTag(tag),
        contentAlignment = Alignment.Center,
    ) {
        Caption(glyph, fontSize = TimaType.sz6, weight = FontWeight.ExtraBold, color = if (enabled) colors.text else colors.text3.copy(alpha = 0.4f))
    }
}
