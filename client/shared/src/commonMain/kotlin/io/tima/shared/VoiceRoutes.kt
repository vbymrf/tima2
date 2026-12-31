package io.tima.shared

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import io.tima.core.diag.Journal
import io.tima.core.diag.LogCode
import io.tima.core.ui.Tima
import io.tima.core.ui.words
import io.tima.domain.chat.PersonLook
import io.tima.domain.chat.line
import io.tima.feature.chat.PERSON_FIRST_LINE
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.map

/*
 * Звуковой чат и список звуковых чатов сообщества.
 *
 * Маршруты подокон (ПЛАН-(РК) §3, §5): получатель — ядро, параметры — держатели тем, которые нужны подокну.
 */

/** Подокно `Where.Voice` — перенесено из `App` дословно (ПЛАН-(РК) РК7). */
@Composable
internal fun AppCore.VoiceRoute(current: Where.Voice, sociumDesk: SociumDesk, voiceDesk: VoiceDesk) {
    val vs = voiceDesk.voice
    if (vs == null) {
        LaunchedEffect(current) { where = Where.Nothing }
    } else {
        val st = vs.state.collectAsState().value
        val peers by vs.peers.collectAsState()
        LaunchedEffect(current) {
            if (st.chat?.roomId != current.roomId) {
                if (st.inside) vs.leave()
                vs.enter(current.roomId, current.title)
            }
        }
        LaunchedEffect(st.chat?.roomId) {
            while (true) { vs.refresh(); kotlinx.coroutines.delay(5_000) }
        }
        val chat = st.chat
        val staff = sociumDesk.roleOf("community", current.communityId).let {
            it == io.tima.domain.chat.GroupRole.Owner || it == io.tima.domain.chat.GroupRole.Admin
        }
        val youWord = Tima.words.socium.you
        val nameOf: (String) -> String = { id ->
            if (id == session.userId) youWord
            else peopleCards[id]?.line(PersonLook.DEFAULT, PERSON_FIRST_LINE)?.takeIf { it.isNotBlank() } ?: id.take(8)
        }
        LaunchedEffect(chat?.present) { chat?.present?.let { people.want(it) } }
        Column(androidx.compose.ui.Modifier.fillMaxSize()) {
            st.trouble?.let { t ->
                io.tima.core.ui.Trouble(
                    when (t) {
                        io.tima.core.network.VoiceEnterStep.Full -> Tima.words.socium.voiceFull
                        io.tima.core.network.VoiceEnterStep.Kicked -> Tima.words.socium.voiceKicked
                        else -> Tima.words.trouble.offline
                    },
                )
            }
            io.tima.feature.group.VoiceChatScreen(
                title = current.title,
                people = chat?.present.orEmpty().map { uid ->
                    io.tima.feature.group.VoicePerson(uid, nameOf(uid), peers.any { it.userId == uid && it.speaking }, chat?.hostId == uid)
                },
                allowMute = chat?.allowMute ?: true,
                mic = st.mic,
                sound = st.sound,
                paused = st.paused,
                canTakeHost = chat != null && chat.hostAllowed && chat.hostId.isEmpty(),
                onKick = if (chat != null && (staff || (chat.hostId == assembled.session.userId && chat.hostCanKick))) {
                    { uid -> if (uid != assembled.session.userId) vs.kick(uid) }
                } else {
                    null
                },
                onTakeHost = { vs.host(assembled.session.userId) },
                onMic = vs::mic,
                onSound = vs::sound,
                onText = chat?.groupId?.takeIf { it.isNotEmpty() }?.let { g -> { where = Where.Chat(g, current.title) } },
                onLeave = { vs.leave(); where = Where.Nothing },
                onBack = { where = Where.Nothing },
            )
            // Настройки чата — в «Управление → Звуковые чаты» сообщества (заказчик 2026-12-10: «все настройки вынесем
            // в страницу сообщества Управление»).
        }
    }
}

/** Подокно `Where.VoiceRooms` — перенесено из `App` дословно (ПЛАН-(РК) РК7). */
@Composable
internal fun AppCore.VoiceRoomsRoute(current: Where.VoiceRooms, voiceDesk: VoiceDesk) {
    // Список звуковых чатов (2026-12-10, 3а): при входе, при входе и выходе из чата и раз в 5 с.
    var rooms by remember(current) { mutableStateOf<List<io.tima.core.network.VoiceChatInfo>?>(null) }
    var loaded by remember(current) { mutableStateOf(false) }
    LaunchedEffect(current, voiceDesk.voiceState?.inside, voiceDesk.voiceState?.chat?.roomId) {
        while (true) {
            val got = network.voiceChats.list(current.communityId)
            if (got != null || !loaded) rooms = got
            loaded = true
            kotlinx.coroutines.delay(5_000)
        }
    }
    val mine = voiceDesk.voiceState?.takeIf { it.inside }?.chat?.roomId
    io.tima.feature.group.VoiceRoomsScreen(
        title = current.title,
        rooms = if (loaded) rooms?.map { voiceDesk.voiceRoomLine(it, mine) } else emptyList(),
        loaded = loaded,
        onEnter = { r ->
            Journal.note(LogCode.NAV, "звуковые чаты: в чат", "наш" to r.mine.toString())
            where = Where.Voice(r.roomId, r.title, current.communityId)
        },
        onBack = { where = Where.Nothing },
    )
}
