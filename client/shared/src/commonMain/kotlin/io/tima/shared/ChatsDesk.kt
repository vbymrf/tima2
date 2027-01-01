package io.tima.shared

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import io.tima.core.network.GroupKeyRecoveryOverHttp
import io.tima.core.words.CurrentWords
import io.tima.core.words.Words
import io.tima.domain.chat.ChatKind
import io.tima.feature.chat.ChatsStore
import kotlinx.coroutines.delay

/**
 * **Список чатов** — держатель темы (ПЛАН-(РК) РК3): хранилище списка, счётчики журнала уведомлений,
 * отметки доставки и «печатает» для вкладки «Чаты».
 *
 * Нужен почти каждому окну, поэтому создаётся сразу за ядром.
 */
@Stable
internal class ChatsDesk(
    val core: AppCore,
    /** Словарь ссылкой — как у store: название неизвестной группы читается в миг вызова, на текущем языке. */
    private val words: () -> Words = { CurrentWords.value },
) : CoreNames by core {
    // Заблокированные не показываются в окне «Телефон» и не считаются (Л8). Потоком,
    // а не разовым списком: разблокировали — переписка возвращается сама.
    val list = ChatsStore(environment.chats, scope, blocked = environment.book.blocked())
    private val listStateWarm = Warm(list.state)
    val listState get() = listStateWarm.value

    /** Переписка открытого окна; пустой личной в списке нет — она по собеседнику из базы. */
    fun opened(chatId: String): io.tima.domain.chat.ChatSummary? =
        io.tima.domain.chat.openedChat(listState.chats, chatId, environment.chatFacts)

    /** Название группы для звонка и приглашения; неизвестной — «Групповой звонок». */
    fun groupTitleOf(groupId: String): String =
        listState.chats.firstOrNull { it.chatId == groupId }?.title?.takeIf { it.isNotBlank() }
            ?: words().groupCall.title

    private val noticeCountsWarm = Warm(
        environment.noticeJournal.active().let { flow -> kotlinx.coroutines.flow.flow { flow.collect { emit(io.tima.domain.chat.NoticeCounts(it)) } } },
        io.tima.domain.chat.NoticeCounts.NONE,
    )
    val noticeCounts get() = noticeCountsWarm.value

    // Отметки и «печатает» для списка «Чаты» (ПЛАН-(ОП)); секунды — чтобы «печатает» гасло само.
    private val liveReceiptsWarm = Warm(assembled.liveStates?.receipts ?: kotlinx.coroutines.flow.MutableStateFlow(emptyMap<String, io.tima.feature.chat.ChatReceipt>()))
    val liveReceipts get() = liveReceiptsWarm.value
    private val liveTypingWarm = Warm(assembled.liveStates?.typing ?: kotlinx.coroutines.flow.MutableStateFlow(emptyMap<String, Long>()))
    val liveTyping get() = liveTypingWarm.value
    var liveTick by mutableStateOf(msNow())

    // Фоновые циклы — в своём файле: это политика времени, а не навигация.
    //
    // Очередь убыла — сообщение ушло, сеть поднята: копия аккаунта уходит в тот же момент,
    // если в ней есть неотданное (ЖУ9). Иначе — в конце сессии.
    var pendingBefore by mutableStateOf(-1)

    /** Держать подписки — зовётся при создании держателя. */
    @Composable
    fun hold() {
        listStateWarm.hold()
        noticeCountsWarm.hold()
        liveReceiptsWarm.hold()
        liveTypingWarm.hold()
    }
}

/** Держатель списка чатов — один на `App`. */
@Composable
internal fun rememberChatsDesk(core: AppCore): ChatsDesk {
    val desk = remember(core) { ChatsDesk(core) }
    desk.hold()
    return desk
}

/** Названия групп для событий звонка и секунды, по которым «печатает» гаснет само. */
@Composable
internal fun ChatsDesk.Effects(groupTitles: MutableMap<String, String>) {
    LaunchedEffect(listState.chats) {
        for (chat in listState.chats) {
            if (chat.kind == ChatKind.Group) chat.title?.takeIf { it.isNotBlank() }?.let { groupTitles[chat.chatId] = it }
        }
    }
    LaunchedEffect(liveTyping) {
        liveTick = msNow()
        while (liveTyping.values.any { it > liveTick }) {
            kotlinx.coroutines.delay(1_000)
            liveTick = msNow()
        }
    }
}

/** Фоновые циклы отправки и приёма; очередь убыла — копия аккаунта уходит в тот же момент. */
@Composable
internal fun ChatsDesk.Loops(readOnly: Boolean, accountCopy: BookCopySync, onPending: (Int) -> Unit) {
    if (!readOnly) BackgroundLoops(assembled, platform, changeSign = listState, onPending = { howMany ->
        if (pendingBefore > howMany) accountCopy.sessionEnded()
        pendingBefore = howMany
        onPending(howMany)
    })
}

/**
 * Копия аккаунта между устройствами (Р2а, ЖУ9): книга и отметки «просмотрено до».
 *
 * Запускается при создании, поэтому стоит в `App` там же, где стояла: поднять её выше значило бы сдвинуть запуск.
 */
@Composable
internal fun AppCore.rememberAccountCopy(): BookCopySync {
    val accountCopy = remember(assembled) {
        BookCopySync(
            environment = environment,
            store = network.accountStore,
            keys = assembled.keyOrchestrator,
            deviceId = session.deviceId,
            scope = scope,
            // Копия аккаунта — одна отправка за сессию, забор по событию (ЖУ9).
            shown = assembled.notices.shown,
            changes = assembled.storeChanges,
            readState = environment.readState,
            onReadElsewhere = { chatId -> assembled.notices.viewed(chatId, "прочитано на другом устройстве") },
            readsStore = network.readsStore,
            // Вошли по фразе — попросить ключ служебной группы, подписав словами (2а).
            keyRequest = io.tima.core.network.GroupKeyRecoveryOverHttp(network.keyRecovery) { gid, words ->
                io.tima.core.encryption.RecoverySignature.sign(words, gid, session.deviceId)
            },
            // Ключ копии из своего источника — запись в книге аккаунта (план КК, КК8).
            anchorStore = network.keyCopyStore,
        ).also {
            it.start()
            assembled.keyCopy?.book = it
        }
    }
    return accountCopy
}
