package io.tima.shared

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import io.tima.core.diag.Journal
import io.tima.core.diag.LogCode
import io.tima.core.words.CurrentWords
import io.tima.core.words.Words
import io.tima.domain.chat.ChatLine
import io.tima.domain.chat.PageStep
import io.tima.feature.chat.FriendsFeedStore
import io.tima.feature.chat.PageStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first

/**
 * Стена и «Друзья» вне `App` (ПЛАН-(ОЛ)): `App` упёрся в предел размера метода JVM (64 КБ), и всё, что Стене нужно
 * в корне, живёт здесь — «Сохранить на Стену», лента друзей с опросом числа новых, уборка лент на устройстве.
 */
internal class WallKit(
    private val network: Network,
    private val page: PageStore,
    /** Словарь ссылкой — как у store: в приостановленной функции словарь не читается напрямую (CurrentWordsTest). */
    private val words: () -> Words = { CurrentWords.value },
) {
    /** «Сохранить на Стену» ссылкой (публичная группа, канал): каждое — отдельной записью; повтор — «Уже на Стене». */
    suspend fun saveRefs(kind: String, container: String, lines: List<ChatLine>): String? {
        val w = words()
        var saved = 0
        var already = 0
        var failed: String? = null
        for (l in lines) {
            when (val r = network.pages.carry(kind, container, l.serverId, 1)) {
                is io.tima.domain.chat.CarryStep.Carried -> saved++
                is io.tima.domain.chat.CarryStep.Refused -> if (r.reason == "already_carried") already++ else failed = r.reason
                io.tima.domain.chat.CarryStep.CannotCarry -> failed = "cannot_carry"
                io.tima.domain.chat.CarryStep.NotFound -> failed = "not_found"
                is io.tima.domain.chat.CarryStep.Offline -> failed = "offline"
            }
        }
        Journal.note(LogCode.NAV, "сохранить на Стену ссылкой", "вид" to kind, "сохранено" to saved, "уже" to already)
        if (saved > 0) page.refresh()
        return when {
            saved > 0 -> w.wall.savedToWall
            already > 0 -> w.wall.alreadyOnWall
            failed == "offline" -> w.trouble.offline
            else -> failed?.let { w.trouble.refused(it) }
        }
    }

    /** «Сохранить на Стену» копией (личная группа, своё личное): своя запись Стены без ссылки на источник. */
    suspend fun saveCopies(lines: List<ChatLine>): String? {
        val w = words()
        val channel = (network.pages.page(io.tima.domain.chat.ReadPage.PAGE_MINE) as? PageStep.Page)?.channelId?.takeIf { it.isNotBlank() }
        var saved = 0
        if (channel != null) {
            for (l in lines) {
                val text = l.text?.takeIf { it.isNotBlank() } ?: continue
                val r = network.pagePosts.publish(channel, io.tima.domain.chat.OpenBody(text, listOf(text), ""), 1)
                if (r is io.tima.domain.chat.PublishStep.Published) saved++
            }
        }
        Journal.note(LogCode.NAV, "сохранить на Стену копией", "сохранено" to saved)
        if (saved > 0) page.refresh()
        return if (saved > 0) w.wall.savedToWall else w.trouble.offline
    }
}

/**
 * Лента друзей (ОЛ16) с лентой на устройстве (ОЛ20) и опросом раз в минуту: число новых в «Друзьях» и новых
 * подписчиков своей Стены (Р13) — на окнах «Социум» и «Страница».
 */
@Composable
internal fun rememberFriendsFeed(
    network: Network,
    environment: Environment,
    userId: String,
    scope: CoroutineScope,
    shelf: FeedShelf,
    page: PageStore,
): FriendsFeedStore {
    val feed = remember(userId) {
        FriendsFeedStore(
            network.walls, scope,
            seenLoad = { runCatching { environment.settings.all().first()["friends.seen.$userId"]?.toLongOrNull() }.getOrNull() ?: 0L },
            seenSave = { v -> environment.settings.put("friends.seen.$userId", v.toString()) },
            askToJoin = { gid -> network.groups.askToJoin(gid) is io.tima.core.network.AskResult.Asked },
            restore = { shelf.load(FeedShelf.FRIENDS) },
            keep = { list -> shelf.keep(FeedShelf.FRIENDS, list, replace = false) },
        )
    }
    LaunchedEffect(feed) {
        while (true) {
            feed.pollCount()
            page.refreshWall()
            kotlinx.coroutines.delay(60_000)
        }
    }
    return feed
}

/** Полка лент на устройстве и её уборка по «Память и трафик» → «Ленты» — раз при входе, как у разделов медиа. */
@Composable
internal fun rememberFeedShelf(environment: Environment): FeedShelf {
    val shelf = remember(environment) { FeedShelf(environment.socialCache) }
    LaunchedEffect(shelf) {
        val saved = runCatching { environment.settings.all().first() }.getOrNull().orEmpty()
        val days = saved[FeedShelf.DAYS_KEY]?.toIntOrNull() ?: FeedShelf.DEFAULT_DAYS
        val mb = saved[FeedShelf.MB_KEY]?.toIntOrNull() ?: FeedShelf.DEFAULT_MB
        val removed = runCatching { shelf.prune(msNow(), days, mb) }.getOrDefault(0)
        if (removed > 0) Journal.note(LogCode.FILE_STORE, "уборка лент", "убрано" to removed)
    }
    return shelf
}
