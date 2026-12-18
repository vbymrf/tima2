package io.tima.core.database

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList
import io.tima.core.outbox.FieldCipher
import io.tima.core.outbox.Inbox
import io.tima.core.outbox.IncomingState
import io.tima.domain.chat.ChatKind
import io.tima.domain.chat.GroupKind
import io.tima.domain.chat.KIND_SYSTEM
import io.tima.domain.chat.ChatBook
import io.tima.domain.chat.ChatFacts
import io.tima.domain.chat.ChatSummary
import io.tima.domain.chat.ChatsFeed
import io.tima.domain.chat.ReadMarks
import io.tima.domain.chat.MessageBodyCodec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map

/**
 * Список переписок из базы — переходник к порту `domain-chat`.
 *
 * **Список выводится из сообщений.** Строка `chats` только добавляет переписке имя, и
 * поэтому список не может её потерять: есть сообщение — есть строка в списке. Превью,
 * время, состояние и число непрочитанных считает один запрос, а не отдельные записанные
 * поля: в v1 список чатов лежал одновременно в SQLite и в `chats.json`, и они молча
 * расходились.
 *
 * **Что здесь расшифровывается.** Дважды одно и то же: превью — тело последнего
 * сообщения, имя — строка `chats`. И то и другое лежит под ключом покоя, потому что и то
 * и другое — содержимое переписки, а не метаданные. Не открылось — значит нет: строка
 * остаётся, текста нет.
 *
 * **Пустые переписки показываются тоже.** Группу создают заранее, и до первого сообщения в
 * ней ничего нет; не показать её значит потерять то, что человек только что сделал своими
 * руками. Правило «превью и непрочитанное выводятся из сообщений» при этом не тронуто: у
 * пустой переписки их просто нет. Пустые идут первыми — времени у них нет, а появились они
 * только что.
 */
class SqlChatsFeed(
    private val db: TimaDatabase,
    private val codec: MessageBodyCodec,
    private val cipher: FieldCipher,
    /** Кто я: последнее сообщение может быть своим, пришедшим со второго устройства. */
    private val myUserId: String,
    /** Прежние личности аккаунта (М6): последнее сообщение прежней — тоже своё. */
    private val priorIds: () -> Set<String> = { emptySet() },
) : ChatsFeed {

    override fun list(limit: Int): Flow<List<ChatSummary>> {
        val withMessages = db.chatsQueries.chatList(
            readState = IncomingState.READ.ordinal.toLong(),
            limit = limit.toLong(),
        )
            // asFlow + mapToList: обновление приходит от самой базы. Пришло сообщение —
            // список переехал сам, без опроса по таймеру.
            .asFlow()
            .mapToList(Dispatchers.Default)

        val empty = db.chatsQueries.emptyChats().asFlow().mapToList(Dispatchers.Default)

        return withMessages.combine(empty) { lines, stubs ->
            // Пустая **личная** переписка в список не идёт (беда 2026-10-08): её строка
            // заводится от одного нажатия на человека в «Контактах» или «Звонках», и
            // переписка без единого сообщения вставала первой с ложным «новое сообщение».
            // Строка остаётся — она нужна отправке и странице; в списке переписка появится
            // с первым сообщением, на своём месте по времени. Пустая группа — видна: её
            // создают заранее, и человек ждёт её в списке сразу.
            stubs.filter { it.kind == GROUP }.map { it.toSummary() } + lines.map { it.toSummary() }
        }
            // Расшифровка имён и превью — не на главном потоке: собирает список тот, кто
            // его слушает, а слушает экран. На Redmi A3 (2026-10-08) каждое изменение списка
            // расшифровывало все строки посреди кадра.
            .flowOn(Dispatchers.Default)
    }

    private fun ChatList.toSummary() = ChatSummary(
        chatId = chat_id,
        // Имени может не быть вовсе: профиль не приезжал. Это не причина прятать
        // переписку — сообщение есть, значит есть и строка.
        title = title_enc?.let { cipher.open(it) }?.decodeToString(),
        // Нет строки имени — считаем переписку личной: группа без имени не заводится, а
        // личная появляется от одного сообщения.
        kind = if (kind == GROUP) ChatKind.Group else ChatKind.Personal,
        peerId = peer_id,
        sectionId = section_id ?: "",
        groupKind = group_kind?.let(GroupKind::fromWire),
        // Осталось одно удалённое (2026-12-18): показывать из него нечего — ни текста, ни «нового», ни галочки.
        preview = if (last_deleted != 0L) "" else preview(last_direction, last_state, last_body),
        // То же правило, что в переписке: входящее от себя же — своё.
        lastOutgoing = last_deleted == 0L && (last_direction == OUTGOING ||
            (last_sender.isNotEmpty() && (last_sender == myUserId || last_sender in priorIds()))),
        lastDisplay = if (last_deleted != 0L) null else displayOf(last_direction, last_state),
        atMs = last_at ?: 0,
        unread = unread.toInt(),
    )

    /**
     * Пустая переписка: имя есть, сообщений нет.
     *
     * Превью `null`, время нулевое, непрочитанных нет — и это не заглушки, а правда о ней.
     * Придумывать здесь «нет сообщений» текстом нельзя: текст сообщения и подпись «сообщений
     * нет» человек различает по виду, а не по содержанию, и решает это экран.
     */
    private fun Chats.toSummary() = ChatSummary(
        chatId = chat_id,
        title = title_enc?.let { cipher.open(it) }?.decodeToString(),
        kind = if (kind == GROUP) ChatKind.Group else ChatKind.Personal,
        peerId = peer_id,
        sectionId = section_id,
        groupKind = group_kind?.let(GroupKind::fromWire),
        preview = null,
        lastOutgoing = false,
        lastDisplay = null,
        atMs = null,
        unread = 0,
    )

    /**
     * Превью — первая строка последнего сообщения.
     *
     * Те же два шага и в том же порядке, что в самом чате: открыть поле ключом покоя,
     * потом разобрать тело кодеком. У входящего до разбора в столбце лежит конверт, а не
     * тело, и превью у такой строки нет — показывать байты конверта было бы хуже пустоты.
     */
    private fun preview(direction: Long, state: Long, field: ByteArray): String? {
        if (direction != OUTGOING && !incomingParsed(state)) return null
        val open = cipher.open(field) ?: return null
        return codec.decodeText(open)
    }

    private companion object {
        /** `kind` из схемы: 0 — личная, 1 — группа. */
        const val GROUP = 1L
    }
}

/**
 * Запись имени переписки — переходник к порту `domain-chat`.
 *
 * «Запомнить», а не «создать»: список переписок выводится из сообщений, и строка здесь
 * необязательна — она добавляет переписке имя и собеседника. Имя ложится **под шифром
 * покоя**, тем же, что тело сообщения: имя собеседника — это содержимое переписки, а не
 * метаданные.
 */
class SqlChatBook(
    private val db: TimaDatabase,
    private val cipher: FieldCipher,
) : ChatBook {

    override fun remember(chatId: String, kind: ChatKind, title: String?, peerId: String?) {
        db.chatsQueries.upsertChat(
            chatId = chatId,
            kind = if (kind == ChatKind.Group) 1L else 0L,
            titleEnc = title?.let { cipher.seal(it.encodeToByteArray()) },
            peerId = peerId,
        )
    }

    override fun rememberGroupKind(chatId: String, kind: GroupKind) {
        db.chatsQueries.setGroupKind(kind.wire, chatId)
    }

    /**
     * Стереть переписку целиком — сообщения, строку списка и ключи группы. Для временной
     * группы звонка, которую удалил сервер (ПЛАН-(ГЗ)-ГРУППОВЫХ-ЗВОНКОВ, решение 1): «удаляется
     * вместе с перепиской» относится и к копии на устройстве.
     */
    fun wipe(chatId: String) {
        db.transaction {
            db.messagesQueries.deleteChat(chatId)
            db.chatsQueries.deleteChatRow(chatId)
            db.groupKeysQueries.deleteGroupKeys(chatId)
        }
    }
}

/**
 * Отметки прочтения — переходник к порту `domain-chat`.
 *
 * Переход делает машина входящих: предусловие «прочитанным становится разобранное»
 * принадлежит ей, и обходить её запросом напрямую значило бы держать правило в двух местах.
 */
class SqlReadMarks(private val inbox: Inbox) : ReadMarks {
    override fun markChatRead(chatId: String): Int = inbox.markChatRead(chatId)
}

/**
 * Чтение фактов о переписке — переходник к порту `domain-chat`.
 *
 * Один запрос на все три вопроса: строка либо есть, либо нет, и брать её трижды
 * значило бы три похода в базу там, где хватает одного.
 */
/** Название переписки по номеру; `null` — строки нет или названия у неё нет (личная). */
class SqlChatTitles(private val db: TimaDatabase, private val cipher: FieldCipher) {
    fun of(chatId: String): String? =
        db.chatsQueries.chatTitle(chatId).executeAsOneOrNull()?.title_enc?.let { cipher.open(it) }?.decodeToString()?.ifBlank { null }
}

class SqlChatFacts(private val db: TimaDatabase) : ChatFacts {


    override fun kindOf(chatId: String): ChatKind? = line(chatId)?.let {
        if (it.kind.toInt() == ChatKind.Group.ordinal) ChatKind.Group else ChatKind.Personal
    }

    override fun peerOf(chatId: String): String? = line(chatId)?.peer_id

    override fun knows(chatId: String): Boolean = line(chatId) != null

    override fun lastSystemOutMs(chatId: String): Long =
        db.messagesQueries.lastSystemOut(chatId, KIND_SYSTEM.toLong()).executeAsOne()

    private fun line(chatId: String) = db.chatsQueries.chatById(chatId).executeAsOneOrNull()
}
