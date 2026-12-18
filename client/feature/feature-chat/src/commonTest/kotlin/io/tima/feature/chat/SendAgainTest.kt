package io.tima.feature.chat

import io.tima.domain.chat.AttachmentBodies
import io.tima.domain.chat.AttachmentUploads
import io.tima.domain.chat.ChatFeed
import io.tima.domain.chat.DedupKeys
import io.tima.domain.chat.MessageBodyCodec
import io.tima.domain.chat.ObserveChat
import io.tima.domain.chat.OutMedia
import io.tima.domain.chat.OutgoingQueue
import io.tima.domain.chat.SendAttachments
import io.tima.domain.chat.SendMessage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

/** «Не отправлено · Повторить» (заказчик 2026-12-18): выбранное человеком не теряется вместе со связью. */
@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class SendAgainTest {

    private val queued = mutableListOf<String>()
    private var online = false

    private val attach = SendAttachments(
        queue = OutgoingQueue { _, _, body, _, _, _ -> queued += body.decodeToString(); true },
        uploads = object : AttachmentUploads {
            override suspend fun upload(bytes: ByteArray, mime: String, postmanChat: String?, postmanPeer: String?) =
                if (online) "m" to ByteArray(32) else null

            override suspend fun uploadVoice(bytes: ByteArray, chatId: String, peerId: String?, groupId: String?) =
                if (online) "v" to ByteArray(32) else null
        },
        bodies = object : AttachmentBodies {
            override fun album(photos: List<OutMedia>) = "album".encodeToByteArray()
            override fun file(file: OutMedia) = "file:${file.name}/${file.size}".encodeToByteArray()
            override fun voice(voice: OutMedia) = "voice:${voice.durationMs}/${voice.size}".encodeToByteArray()
            override fun inlineImages(images: List<OutMedia>) = "inline".encodeToByteArray()
            override fun contact(name: String, phone: String, userId: String) = ByteArray(0)
            override fun place(lat: Double, lon: Double, label: String) = ByteArray(0)
            override fun link(url: String, title: String, cloudKind: String) = ByteArray(0)
        },
        keys = DedupKeys { "k-${queued.size}" },
    )

    private val codec = object : MessageBodyCodec {
        override fun encodeText(text: String) = text.encodeToByteArray()
        override fun decodeText(body: ByteArray) = body.decodeToString()
    }

    private fun store(scope: kotlinx.coroutines.CoroutineScope) = ChatStore(
        io = Dispatchers.Unconfined,
        chatId = "chat-1",
        observe = ObserveChat(ChatFeed { _, _ -> MutableStateFlow(emptyList()) }),
        send = SendMessage(OutgoingQueue { _, _, _, _, _, _ -> true }, codec, DedupKeys { "d" }),
        scope = scope,
        attach = attach,
        peerId = "peer",
    )

    @Test
    fun файл_и_голосовое_уходят_по_кнопке_те_же() = runTest {
        val s = store(backgroundScope)
        s.sendFile(ByteArray(5), "application/pdf", "a.pdf")
        runCurrent()
        assertIs<ChatNotice.Again>(s.state.value.notice, "связи нет — предложить повтор").again()
        runCurrent()
        val second = assertIs<ChatNotice.Again>(s.state.value.notice, "снова не вышло — кнопка снова есть")
        online = true
        second.again()
        runCurrent()
        assertEquals(listOf("file:a.pdf/5"), queued, "ушло один раз")
        assertEquals(null, s.state.value.notice)

        online = false
        s.sendVoice(ByteArray(9), 7_000, ByteArray(64))
        runCurrent()
        online = true
        assertIs<ChatNotice.Again>(s.state.value.notice).again()
        runCurrent()
        assertEquals("voice:7000/9", queued.last())
    }

    @Test
    fun забралось_само_надписи_не_загрузилось_больше_нет() {
        val noFile = VoiceNow("v", failed = true, noFile = true)
        assertEquals(VoiceLine.NotLoaded, voiceLine(gone = false, failed = true, now = noFile))
        // Связь вернулась, файл на месте, проигрыватель помнит прошлую неудачу (живая проверка 2026-12-18).
        assertEquals(VoiceLine.Time, voiceLine(gone = false, failed = false, now = noFile))
        assertEquals(VoiceLine.NotLoaded, voiceLine(gone = false, failed = null, now = noFile), "за файлами не следят — слово за проигрывателем")
        assertEquals(VoiceLine.NotLoaded, voiceLine(gone = false, failed = true, now = null), "не забралось при получении — видно до нажатия")
        assertEquals(VoiceLine.NoSpeaker, voiceLine(gone = false, failed = false, now = VoiceNow("v", failed = true)))
        assertEquals(VoiceLine.Gone, voiceLine(gone = true, failed = true, now = noFile))
    }
}
