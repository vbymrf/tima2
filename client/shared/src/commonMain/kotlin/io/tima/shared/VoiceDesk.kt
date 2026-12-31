package io.tima.shared

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import io.tima.core.call.CallEngine
import io.tima.core.diag.Journal
import io.tima.core.diag.LogCode

/**
 * **Голос** — держатель темы (ПЛАН-(РК) РК3): проигрыватель голосовых сообщений, один на всё приложение, и
 * сессия звукового чата сообщества на своём движке.
 */
@Stable
internal class VoiceDesk(val core: AppCore, voiceEngine: CallEngine?) : CoreNames by core {
    // Голосовые — один проигрыватель на всё приложение (ПЛАН-(ВМ) §2.4): новое ставит прежнее на
    // паузу. Файл — из своей папки, иначе у сервера; открывается в памяти, на диск не ложится.
    val voiceHub = io.tima.feature.chat.VoiceHub(scope) { m ->
        when (val got = assembled.receiver.postman.obtain(m)) {
            is PostmanFiles.Obtained.Got -> io.tima.core.encryption.MediaFiles.open(m.key, got.sealed)
            else -> null
        }
    }.also { hub ->
        hub.onEvent = { what, id, seconds -> Journal.note(LogCode.VOICE, voiceWord(what), "файл" to id.take(8), "секунд" to seconds) }
    }
    // Звуковой чат строкой окон папки (2026-12-10): сколько сейчас, сколько может, наш ли.
    val voiceRoomLine: (io.tima.core.network.VoiceChatInfo, String?) -> io.tima.feature.group.VoiceRoomLine = { c, mine ->
        io.tima.feature.group.VoiceRoomLine(
            roomId = c.roomId, title = c.title, now = c.present.size, max = c.maxParticipants, mine = c.roomId == mine,
            allowMute = c.allowMute, hostAllowed = c.hostAllowed, hostCanKick = c.hostCanKick,
        )
    }
    // Звуковой чат (ПЛАН-(СЦ) СЦ7): своя сессия на своём движке; звонок ставит её на паузу (§1.5, 4).
    val voice = voiceEngine?.let { VoiceSession(network.voiceChats, it, scope) }
    private val voiceStateWarm = voice?.let { Warm(it.state) }
    val voiceState get() = voiceStateWarm?.value

    /** Держать подписку на состояние звукового чата — зовётся при создании держателя. */
    @Composable
    fun hold() {
        voiceStateWarm?.hold()
    }
}

/** Держатель голоса — один на `App`. */
@Composable
internal fun rememberVoiceDesk(core: AppCore, voiceEngine: CallEngine?): VoiceDesk {
    val desk = remember(core, voiceEngine) { VoiceDesk(core, voiceEngine) }
    desk.hold()
    return desk
}

/** Проигрыватель голосовых: останавливается с корнем; играет что-то одно — голосовое или «Аудио». */
@Composable
internal fun VoiceDesk.HubJobs() {
    DisposableEffect(voiceHub) { onDispose { voiceHub.stop() } }
    // Играет что-то одно (ПЛАН-(ВМ) §3.7): голосовое ставит «Аудио» на паузу и наоборот.
    val audioHubHere = io.tima.feature.chat.LocalMediaActions.current.audio
    SideEffect {
        voiceHub.onStart = { audioHubHere?.stop() }
        audioHubHere?.onStart = { voiceHub.stop() }
        // Нажали полосу «сейчас играет» — переписка, где запущено, и к сообщению (заказчик 2026-10-24).
        audioHubHere?.onOpenPlace = { place ->
            Journal.note(LogCode.JUMP, "из «сейчас играет»")
            where = Where.Chat(place.chatId, null, jumpTo = place.messageId)
        }
    }
}

/** Звуковой чат: звонок ставит его на паузу; полоса «я в звуковом чате» — над шапкой, пока его окно закрыто. */
@Composable
internal fun VoiceDesk.RoomJobs(callHost: CallHost) {
    LaunchedEffect(voice) {
        if (voice != null) androidx.compose.runtime.snapshotFlow { callHost.active }.collect { voice.onCall(it) }
    }
    // Состояние чата и место читаются в композиции, а не внутри SideEffect: чтение внутри него функцию не
    // подписывает, и полоса не пересчитывалась бы при входе в чат и при открытии его окна. В `App` это
    // сходило с рук — корень перерисовывался по сотне других причин (ПЛАН-(РК), отчёт, решение 15).
    val vst = voiceState
    val here = where
    SideEffect {
        VoiceStripSlot.current = if (voice != null && vst?.inside == true && here !is Where.Voice) {
            {
                // Сколько в чате: собеседники движка и я (ПЛАН-(ВС) ВС5).
                val others by voice.peers.collectAsState()
                io.tima.feature.group.VoiceStrip(
                    title = vst.title, allowMute = vst.chat?.allowMute ?: true, mic = vst.mic,
                    onOpen = { vst.chat?.let { c -> where = Where.Voice(c.roomId, vst.title, c.communityId) } },
                    onMic = voice::mic, onLeave = voice::leave,
                    count = others.size + 1,
                )
            }
        } else {
            null
        }
    }
}
