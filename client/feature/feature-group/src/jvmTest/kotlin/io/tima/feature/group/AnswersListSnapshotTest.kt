package io.tima.feature.group

import io.tima.domain.chat.CommentReplyRow
import io.tima.domain.chat.EntityKind
import io.tima.domain.chat.ThreadRow
import io.tima.domain.chat.ThreadState
import io.tima.testui.capture
import kotlin.test.Test
import kotlin.test.assertTrue

/** «Ответы» (2026-12-09, 1а#): разделы сверху, ответы сведены по сообщению, переписка подписана. */
class AnswersListSnapshotTest {
    @Test
    fun ответы_с_разделами_и_числами_рисуются() {
        val replies = listOf(
            CommentReplyRow("channel", "c1", 10, 1, 0, 5, "u1", 1_000),
            CommentReplyRow("channel", "c1", 10, 2, 0, 5, "u2", 3_000),
            CommentReplyRow("community", "m1", 7, 3, 0, 6, "u1", 2_000),
            CommentReplyRow("group", "g1", 0, 4, 0, 6, "u1", 2_500),
            CommentReplyRow("group", "g2", 0, 5, 0, 0, "u2", 2_200, mention = true),
        )
        val rows = listOf(ThreadRow(EntityKind.Group, "g1", "me", "Садоводы района", "Встреча в субботу", 2_500, 2, ThreadState.On, false))
        val names = mapOf("c1" to "Городские прогулки", "m1" to "Клуб района", "g1" to "Садоводы района", "g2" to "Наш двор")
        val people = mapOf("u1" to "Оля", "u2" to "Олег")
        for (dark in listOf(false, true)) {
            val shot = capture("ответы-разделы-" + if (dark) "тёмная" else "светлая", 360, 520, dark = dark) {
                AnswersList(
                    rows = rows, time = { "12:0${it / 1000}" }, onOpen = {},
                    replies = replies, seenMs = 1_500,
                    replyTitle = { names[it.entityId].orEmpty() }, replyAuthor = { people[it.authorId].orEmpty() },
                )
            }
            val empty = capture("ответы-пусто-" + if (dark) "тёмная" else "светлая", 360, 520, dark = dark) {
                AnswersList(rows = emptyList(), time = { "" }, onOpen = {})
            }
            assertTrue(shot.difference(empty) > 0.0, "строки не нарисовались")
        }
    }
}
