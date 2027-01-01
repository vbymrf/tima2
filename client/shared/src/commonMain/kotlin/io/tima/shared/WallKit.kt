package io.tima.shared

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import io.tima.core.diag.Journal
import io.tima.core.diag.LogCode
import io.tima.core.words.CurrentWords
import io.tima.core.words.Words
import io.tima.domain.chat.ChatLine
import io.tima.domain.chat.PageStep
import io.tima.feature.chat.FriendsFeedStore
import io.tima.feature.chat.PageStore
import kotlinx.coroutines.delay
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
    suspend fun saveRefs(kind: String, container: String, lines: List<ChatLine>): String? =
        carry(lines.map { Triple(kind, container, it.serverId) })

    /** Сохранённое другом — к себе: кладётся оригинал, а не его ссылка (§7). */
    suspend fun saveOriginals(entries: List<io.tima.domain.chat.PageEntry>): String? =
        carry(entries.filter { it.refKind.isNotEmpty() }.map { Triple(it.refKind, it.refContainerId, it.refMessageId) })

    private suspend fun carry(what: List<Triple<String, String, Long>>): String? {
        val w = words()
        var saved = 0
        var already = 0
        var failed: String? = null
        for ((kind, container, message) in what) {
            when (val r = network.pages.carry(kind, container, message, 1)) {
                is io.tima.domain.chat.CarryStep.Carried -> saved++
                is io.tima.domain.chat.CarryStep.Refused -> if (r.reason == "already_carried") already++ else failed = r.reason
                io.tima.domain.chat.CarryStep.CannotCarry -> failed = "cannot_carry"
                io.tima.domain.chat.CarryStep.NotFound -> failed = "not_found"
                is io.tima.domain.chat.CarryStep.Offline -> failed = "offline"
            }
        }
        Journal.note(LogCode.NAV, "сохранить на Стену ссылкой", "вид" to what.map { it.first }.distinct().joinToString(), "сохранено" to saved, "уже" to already)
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
 * **Стена и «Друзья»** — держатель темы (ПЛАН-(РК) РК3): хранилище своей страницы, лента друзей, полка лент
 * на устройстве и состояние окна Стены — лист, «Показывать», меню записи, эмоции.
 */
@Stable
internal class WallDesk(val core: AppCore) : CoreNames by core {
    // Окно 5 «Страница»: своя лента — своё и принесённое. Один Store на приложение: одна
    // страница у человека, и второй показывал бы то же самое со своим отставанием.
    // Ленты на устройстве (ПЛАН-(ОЛ) ОЛ20): Стена своя и чужие, «Друзья».
    /** Полка лент на устройстве: Стена и «Друзья» лежат здесь и не качаются заново при открытии. */
    val feedShelf = FeedShelf(environment.socialCache)
    val page = PageStore(
        network.pages, scope, switches = network.commentSwitches,
        // Своя запись — тем же редактором, что сообщение (Решения §10.2).
        writer = io.tima.domain.chat.WriteToPage(network.pagePosts, io.tima.core.encryption.ComposedBodiesOverKodium),
        // Черновик записи — зашифрованным, переживает перезапуск (журнал работ, строка 30).
        drafts = LoggedDrafts(environment.drafts),
        bodies = io.tima.core.encryption.ComposedBodiesOverKodium,
        // Стена (ПЛАН-(ОЛ) ОЛ13): лист, подписчики, закрепление — Стена и есть канал.
        walls = network.walls,
        pinOf = { ch -> network.reactions.channelPin(ch) },
        setPin = { ch, post -> network.reactions.setChannelPin(ch, post) },
        restore = { feedShelf.load(FeedShelf.wall(session.userId)) },
        keep = { list, from, to -> feedShelf.replace(FeedShelf.wall(session.userId), list, from, to) },
        keptBefore = { before -> feedShelf.older(FeedShelf.wall(session.userId), before) },
    )
    // Стена: лист и «Показывать» — состояние окна (ПЛАН-(ОЛ) ОЛ13); поиск, меню записи, выбор, эмоции — [WallPane].
    var wallSheet by mutableStateOf(false)
    var wallShow by mutableStateOf(false)
    val minePane = WallPane()
    val friendsPane = WallPane()
    // «Сохранить на Стену» — WallKit.kt (вынесено из App: предел размера метода JVM).
    val wallKit = WallKit(network, page)
    val wallReactions = androidx.compose.runtime.mutableStateMapOf<Long, io.tima.domain.chat.Reactions>()
    // «Друзья» в «Социуме» — лента Стен друзей и подписок (ПЛАН-(ОЛ) ОЛ16). Полученное не вычищается; число новых —
    // только на вкладке, без уведомлений на телефон и без числа на окне (11а, заказчик 2027-01-01).
    val friendsFeed = FriendsFeedStore(
        network.walls, scope,
        seenLoad = { runCatching { environment.settings.all().first()["friends.seen.${session.userId}"]?.toLongOrNull() }.getOrNull() ?: 0L },
        seenSave = { v -> environment.settings.put("friends.seen.${session.userId}", v.toString()) },
        restore = { feedShelf.load(FeedShelf.FRIENDS) },
        keep = { list -> feedShelf.keep(FeedShelf.FRIENDS, list) },
        keptBefore = { before -> feedShelf.older(FeedShelf.FRIENDS, before) },
    )
    private val friendsStateWarm = Warm(friendsFeed.state)
    val friendsState get() = friendsStateWarm.value
    // Лист своей Стены — ради числа новых подписчиков на «Странице» и на «⚙ Стена» (Р13).
    private val pageNowWarm = Warm(page.state)
    val pageNow get() = pageNowWarm.value

    /** Держать подписки — зовётся при создании держателя. */
    @Composable
    fun hold() {
        friendsStateWarm.hold()
        pageNowWarm.hold()
    }
}

/** Держатель Стены — один на `App`. */
@Composable
internal fun rememberWallDesk(core: AppCore): WallDesk {
    val desk = remember(core) { WallDesk(core) }
    desk.hold()
    return desk
}

/** Уборка полки лент по «Память и трафик» → «Ленты» — раз при входе, как у разделов медиа. */
@Composable
internal fun WallDesk.ShelfJobs() {
    val shelf = feedShelf
    LaunchedEffect(shelf) {
        val saved = runCatching { environment.settings.all().first() }.getOrNull().orEmpty()
        val days = saved[FeedShelf.DAYS_KEY]?.toIntOrNull() ?: FeedShelf.DEFAULT_DAYS
        val mb = saved[FeedShelf.MB_KEY]?.toIntOrNull() ?: FeedShelf.DEFAULT_MB
        val removed = runCatching { shelf.prune(msNow(), days, mb) }.getOrDefault(0)
        if (removed > 0) Journal.note(LogCode.FILE_STORE, "уборка лент", "убрано" to removed)
    }
}

/**
 * Опрос раз в минуту: число новых в «Друзьях» — на вкладке, новых подписчиков своей Стены (Р13) — на окне
 * «Страница».
 */
@Composable
internal fun WallDesk.FeedJobs() {
    val feed = friendsFeed
    LaunchedEffect(feed) {
        while (true) {
            feed.pollCount()
            page.refreshWall()
            kotlinx.coroutines.delay(60_000)
        }
    }
}
