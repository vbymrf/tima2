package io.tima.domain.chat

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * Переписка открытого окна ([openedChat]): у личной без сообщений строки в списке нет, а шапке нужен собеседник —
 * иначе у контакта по нику в шапке «Без имени», и позвонить ему нечем (2027-01-01).
 */
class OpenedChatTest {

    @Test
    fun строка_списка_важнее_базы() {
        val line = summary("c1", ChatKind.Personal, "u1")
        assertEquals(line, openedChat(listOf(line), "c1", Facts(ChatKind.Personal, "u2")))
    }

    @Test
    fun у_пустой_личной_собеседник_из_базы() {
        val got = openedChat(listOf(summary("c1", ChatKind.Personal, "u1")), "c2", Facts(ChatKind.Personal, "u2"))
        assertEquals("u2", got?.peerId)
        assertEquals(ChatKind.Personal, got?.kind)
        assertEquals("c2", got?.chatId)
        assertEquals(0, got?.unread)
        assertNull(got?.title)
        assertNull(got?.atMs)
    }

    @Test
    fun группа_не_в_списке_личной_не_становится() {
        assertNull(openedChat(emptyList(), "g1", Facts(ChatKind.Group, null)))
        assertNull(openedChat(emptyList(), "g1", Facts(ChatKind.Group, "u1")))
    }

    @Test
    fun о_неизвестной_переписке_сказать_нечего() {
        assertNull(openedChat(emptyList(), "c9", Facts(null, null)))
    }

    private fun summary(id: String, kind: ChatKind, peer: String?) = ChatSummary(
        chatId = id, title = "т", kind = kind, peerId = peer,
        preview = null, lastOutgoing = false, lastDisplay = null, atMs = 5, unread = 0,
    )

    private class Facts(private val kind: ChatKind?, private val peer: String?) : ChatFacts {
        override fun kindOf(chatId: String): ChatKind? = kind
        override fun peerOf(chatId: String): String? = peer
        override fun knows(chatId: String): Boolean = kind != null
    }
}
