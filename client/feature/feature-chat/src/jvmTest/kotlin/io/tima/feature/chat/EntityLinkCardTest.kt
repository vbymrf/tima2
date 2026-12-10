package io.tima.feature.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.tima.core.ui.Caption
import io.tima.core.ui.Tima
import io.tima.testui.capture
import kotlin.test.Test
import kotlin.test.assertTrue

/** Карточка сущности в пузыре переписки (заказчик 2026-12-09, стиль «в пузыре»): вид, название, описание, число, кнопка. */
class EntityLinkCardTest {
    private class Port(private val card: EntityCardInfo) : EntityCardPort {
        override suspend fun info(url: String) = card
        override fun page(info: EntityCardInfo) = Unit
        override fun open(info: EntityCardInfo) = Unit
        override suspend fun join(info: EntityCardInfo) = true
    }

    @Test
    fun карточка_в_пузыре_чужому_и_своему() {
        val walks = EntityCardInfo(
            kind = "channel", id = "c1", typeLabel = "Публичный канал", title = "Городские прогулки",
            about = "Маршруты выходного дня по старому городу. Сбор — у моста, по субботам в десять.",
            count = "подписчиков: 318", inside = false, actionLabel = "Подписаться",
        )
        for (dark in listOf(false, true)) {
            val theme = if (dark) "тёмная" else "светлая"
            val guest = capture("карточка-сущности-чужому-$theme", 340, 300, dark = dark) {
                Bubble(walks, "Смотри, что нашла")
            }
            val mine = capture("карточка-сущности-своему-$theme", 340, 300, dark = dark) {
                Bubble(walks.copy(inside = true, actionLabel = "Открыть"), "")
            }
            assertTrue(guest.difference(mine) > 0.0, "$theme: кнопка своему и чужому одинаковая")
            // Лента канала — вне пузыря, серой полосой-стрелкой (вариант 1).
            val strip = capture("карточка-сущности-полоса-$theme", 340, 300, dark = dark) {
                CompositionLocalProvider(LocalEntityCard provides Port(walks), LocalEntityCardStyle provides EntityCardStyle.Strip) {
                    Box(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                        Column {
                            Caption("Друзья, рекомендуем соседей.")
                            EntityLinkCard("https://tim-a.ru/e/Xk3f9QaB") { Caption("—") }
                        }
                    }
                }
            }
            assertTrue(strip.difference(guest) > 0.0, "$theme: полоса как пузырь")
            // Переписка и группа (2026-12-10) — та же полоса в пузыре, от края пузыря до края.
            val chat = capture("карточка-сущности-полоса-в-пузыре-$theme", 340, 300, dark = dark) {
                CompositionLocalProvider(LocalEntityCard provides Port(walks), LocalEntityCardStyle provides EntityCardStyle.Strip) {
                    Box(Modifier.padding(12.dp)) {
                        io.tima.core.ui.Bubble(my = false, author = "Аня", avatar = "А") {
                            Column {
                                Caption("Смотри, что нашла")
                                EntityLinkCard("https://tim-a.ru/e/Xk3f9QaB") { Caption("—") }
                            }
                        }
                    }
                }
            }
            assertTrue(chat.difference(strip) > 0.0, "$theme: в пузыре — как в ленте канала")
        }
    }

    @Test
    fun подписи_кнопки_и_текста_слово_отправителя_не_теряется() {
        val info = EntityCardInfo(kind = "channel", id = "c1", typeLabel = "Публичный канал", title = "trupiki")
        kotlin.test.assertEquals("Публичный канал · trupiki", entityButtonLabel(info, ""))
        kotlin.test.assertEquals("Заходите · trupiki", entityButtonLabel(info, "Заходите"))
        kotlin.test.assertEquals("Публичный канал trupiki", entityTextLabel(info, ""))
        kotlin.test.assertEquals("Наш канал", entityTextLabel(info, "Наш канал"))
        val secret = info.copy(typeLabel = "Секретная группа", title = "")
        kotlin.test.assertEquals("Секретная группа", entityButtonLabel(secret, ""))
    }

    @Test
    fun строки_комментариев_вложение_строками_общей_ленты() {
        val top = io.tima.domain.chat.CommentEntry(postId = 1, authorId = "a", text = "первый", atMs = 1, parentPostId = 10, replies = 2)
        val r1 = io.tima.domain.chat.CommentEntry(postId = 2, authorId = "b", text = "ответ", atMs = 2, parentPostId = 10, replyTo = 1, threadCommentId = 1)
        val r2 = io.tima.domain.chat.CommentEntry(postId = 3, authorId = "a", text = "на ответ", atMs = 3, parentPostId = 10, replyTo = 2, threadCommentId = 1)
        val closed = commentRows(CommentsState(entries = listOf(top)))
        kotlin.test.assertEquals(listOf("c:1", "t:1"), closed.map { it.key })
        val open = commentRows(CommentsState(entries = listOf(top), open = setOf(1L), replies = mapOf(1L to listOf(r1, r2)), more = true))
        kotlin.test.assertEquals(listOf("c:1", "t:1", "c:2", "c:3", "h:1", "more"), open.map { it.key })
        // Ответ на ответ — с цитатой того, кому ответили; ответ на сам комментарий — без.
        kotlin.test.assertEquals(null, (open[2] as CommentRow.Reply).quote)
        kotlin.test.assertEquals(2L, (open[3] as CommentRow.Reply).quote?.postId)
    }

    @androidx.compose.runtime.Composable
    private fun Bubble(card: EntityCardInfo, text: String) {
        CompositionLocalProvider(LocalEntityCard provides Port(card)) {
            Box(Modifier.padding(12.dp)) {
                Column(
                    Modifier.width(290.dp).background(Tima.colors.author, RoundedCornerShape(14.dp))
                        .border(1.dp, Tima.colors.border, RoundedCornerShape(14.dp)).padding(12.dp),
                ) {
                    if (text.isNotEmpty()) Caption(text)
                    EntityLinkCard("https://tim-a.ru/e/Xk3f9QaB") { Caption("—") }
                }
            }
        }
    }
}
