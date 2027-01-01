package io.tima.feature.group

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import io.tima.core.ui.Avatar
import io.tima.core.ui.Caption
import io.tima.core.ui.ListLine
import io.tima.core.ui.ProvidePlace
import io.tima.core.ui.Secondary
import io.tima.core.ui.SubwindowHeader
import io.tima.core.ui.Tertiary
import io.tima.core.ui.TextPlace
import io.tima.core.ui.Tima
import io.tima.core.ui.TimaSpacing
import io.tima.core.ui.TimaType
import io.tima.core.ui.words
import io.tima.domain.chat.CommentReplyRow

/** Метка строки ответа в окне ответов сущности — для сценариев. */
const val ENTITY_REPLY_TAG = "answers:entity-reply"

/**
 * Ответы на мои комментарии в одной сущности (заказчик 2026-12-09: «нужно иметь одну запись на сущность в списке Общение
 * Ответы для комментариев, но при нажатии отобразить всё, что есть… самый верхний — последний»): строка — аватар
 * ответившего, сверху имя, ниже — что вместилось из ответа. Нажатие — к этому комментарию, как по указателю: вложение
 * раскрывается, комментарий подсвечивается.
 */
@Composable
fun EntityRepliesScreen(
    title: String,
    /** Ответы, последний сверху; `null` — ещё не пришли. */
    replies: List<CommentReplyRow>?,
    name: (userId: String) -> String,
    time: (atMs: Long) -> String,
    onOpen: (CommentReplyRow) -> Unit,
    onBack: () -> Unit,
    picture: (userId: String) -> String? = { null },
) {
    val w = Tima.words
    // «Списки» «Шрифтов и размеров»: шапка ставит своё сама.
    ProvidePlace(TextPlace.LISTS) {
    Column(Modifier.fillMaxSize().background(Tima.colors.surface)) {
        // В группе отвечают в самой переписке: «на ваши комментарии» там было бы неправдой (живая проверка УО, 2026-12-17).
        val caption = when {
            replies.orEmpty().any { it.inChat } -> w.socium.groupAnswersCaption
            replies.orEmpty().any { it.wall } -> w.wall.commentsToYours
            replies.orEmpty().any { it.branch } -> w.socium.branchRepliesCaption
            else -> w.socium.entityRepliesCaption
        }
        SubwindowHeader(title = title.ifBlank { w.socium.answersReplies }, onBack = onBack, caption = caption)
        when {
            replies == null -> Box(Modifier.padding(TimaSpacing.about5)) { Secondary("…") }
            replies.isEmpty() -> Box(Modifier.padding(TimaSpacing.about5)) { Secondary(w.socium.answersEmpty) }
            else -> run {
                LazyColumn(Modifier.fillMaxSize()) {
                    items(replies, key = { it.kind + ":" + it.commentId }) { r ->
                        val who = name(r.authorId)
                        ListLine(
                            modifier = Modifier.testTag(ENTITY_REPLY_TAG),
                            onClick = { onOpen(r) },
                            left = {
                                Avatar(
                                    letters = who.take(2).uppercase(),
                                    picture = picture(r.authorId),
                                    size = io.tima.core.ui.LocalListLook.current.avatar,
                                )
                            },
                            right = { Tertiary(time(r.atMs)) },
                        ) {
                            Caption(who, fontSize = TimaType.sz4, weight = FontWeight.Bold, lineOne = true)
                            // Что вместилось из ответа; текста нет (комментарий группы зашифрован) — «Ответ на ваш комментарий».
                            Secondary(r.text.trim().ifEmpty { replyAbout(r, w) }, lineOne = true)
                        }
                    }
                }
            }
        }
    }
    }
}
