package io.tima.feature.group

import io.tima.domain.chat.CommentReplyRow
import io.tima.domain.chat.EntityKind
import io.tima.domain.chat.ThreadRow
import io.tima.domain.chat.ThreadState
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * «Общение → Ответы» (заказчик 2026-12-09, 1а#): ответы под одним сообщением сущности — одной строкой с числом,
 * новые — после отметки «просмотрено до» на устройстве; «Все» — ответы и переписки вперемешку по времени.
 */
class AnswersMergeTest {
    private fun reply(entity: String, message: Long, comment: Long, at: Long, author: String = "a") =
        CommentReplyRow("channel", entity, message, comment, 0, 1, author, at)

    private fun thread(entity: String, at: Long, unread: Int = 0) =
        ThreadRow(EntityKind.Group, entity, "me", entity, "привет", at, unread, ThreadState.On, false)

    @Test
    fun строка_говорит_комментарий_это_ответ_в_группе_или_упоминание() {
        val inChat = CommentReplyRow("group", "g", 0, 5, 0, 1, "a", 10)
        val words = io.tima.core.words.RussianWords
        assertEquals("Вам ответили", replyAbout(inChat, words))
        assertEquals("Вас упомянули", replyAbout(inChat.copy(mention = true), words))
        assertEquals("Ответ на ваш комментарий", replyAbout(inChat.copy(messageId = 3), words), "«Описание» группы — комментарий")
        assertEquals("Новое в ветке", replyAbout(reply("c", 3, 5, 10).copy(branch = true), words), "ответили не мне, но в моём разговоре")
    }

    @Test
    fun комментарии_к_записям_моей_стены_названы_собой() {
        // ПЛАН-(ОЛ) Р23: это не ответ на мой комментарий — я его там и не писал.
        val words = io.tima.core.words.RussianWords
        val one = reply("w", 7, 1, at = 100).copy(wall = true)
        assertEquals("Комментарий к вашей записи", answersAbout(groupReplies(listOf(one), 0).single(), words))
        val three = groupReplies(listOf(one, one.copy(commentId = 2, atMs = 200), reply("w", 7, 3, at = 300)), 0).single()
        assertEquals("3 комментария", answersAbout(three, words), "ответ на мой комментарий под моей записью — тоже комментарий")
        assertEquals("Ответили 2", answersAbout(groupReplies(listOf(reply("c", 1, 1, 1), reply("c", 1, 2, 2)), 0).single(), words))
    }

    @Test
    fun ответы_в_одной_сущности_сводятся_в_строку_с_последним_наверху() {
        val groups = groupReplies(
            listOf(
                reply("c1", 10, 1, at = 100, author = "Оля"),
                reply("c1", 10, 2, at = 300, author = "Олег"),
                reply("c1", 11, 3, at = 200),
                reply("c2", 10, 4, at = 150),
            ),
            seenMs = 0,
        )
        // 2026-12-09: строка на сущность, а не на сообщение — c1 под двумя сообщениями сводится в одну.
        assertEquals(2, groups.size, "строка на сущность")
        assertEquals(2L, groups.first().last.commentId, "наверху — где ответили позже всех, последним ответом")
        assertEquals("Олег", groups.first().last.authorId)
        assertEquals(3, groups.first().count, "ответили 3")
        assertEquals(listOf(300L, 150L), groups.map { it.last.atMs })
    }

    @Test
    fun новые_только_после_отметки_просмотра() {
        val groups = groupReplies(listOf(reply("c1", 10, 1, at = 100), reply("c1", 10, 2, at = 300), reply("c1", 10, 3, at = 400)), seenMs = 300)
        assertEquals(1, groups.single().fresh, "новый — только тот, что позже отметки")
        assertEquals(3, groups.single().count)
        assertEquals(0, groupReplies(listOf(reply("c1", 10, 1, at = 100)), seenMs = Long.MAX_VALUE).single().fresh, "отметки нет — новых нет")
    }

    @Test
    fun все_вперемешку_по_времени_разделы_по_своему() {
        val groups = groupReplies(listOf(reply("c1", 10, 1, at = 200)), seenMs = 0)
        val rows = listOf(thread("g1", at = 300, unread = 2), thread("g2", at = 100))
        val all = answerItems(AnswersSection.All, groups, rows)
        assertEquals(listOf(300L, 200L, 100L), all.map { it.atMs }, "ответы больше не всегда сверху")
        assertEquals(1, answerItems(AnswersSection.Replies, groups, rows).size)
        assertEquals(listOf("g1", "g2"), answerItems(AnswersSection.Threads, groups, rows).map { (it as AnswerItem.Thread).row.entityId })
    }
}
