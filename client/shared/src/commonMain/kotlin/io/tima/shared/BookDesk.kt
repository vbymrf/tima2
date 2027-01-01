package io.tima.shared

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import io.tima.core.contacts.platformInvite
import io.tima.core.contacts.platformPhoneBook
import io.tima.core.database.SqlChatBook
import io.tima.core.diag.Journal
import io.tima.core.diag.LogCode
import io.tima.core.encryption.PersonalChatIdsOverKodium
import io.tima.core.media.SoundPick
import io.tima.core.media.SoundUse
import io.tima.core.media.rememberSoundFilePicker
import io.tima.core.media.rememberSystemSoundPicker
import io.tima.core.media.systemSoundsAvailable
import io.tima.core.notify.SoundChoice
import io.tima.core.notify.SoundKeys
import io.tima.core.notify.soundChoiceOf
import io.tima.core.notify.wire
import io.tima.core.ui.Button
import io.tima.core.ui.ButtonKind
import io.tima.core.ui.Name
import io.tima.core.ui.Secondary
import io.tima.core.ui.Tertiary
import io.tima.core.ui.Tima
import io.tima.core.ui.TimaSpacing
import io.tima.core.ui.words
import io.tima.core.words.BookWords
import io.tima.domain.chat.AddContact
import io.tima.domain.chat.BookEntry
import io.tima.domain.chat.ChatKind
import io.tima.domain.chat.ChatPerson
import io.tima.domain.chat.ChatSummary
import io.tima.domain.chat.Contact
import io.tima.domain.chat.RemoveContact
import io.tima.domain.chat.StartPersonalChat
import io.tima.domain.chat.SyncBook
import io.tima.domain.chat.common
import io.tima.domain.chat.line
import io.tima.domain.chat.PersonLook
import io.tima.feature.chat.ALL_SECTION
import io.tima.feature.chat.BookStore
import io.tima.feature.chat.BookViewSheet
import io.tima.feature.chat.COMMON_SECTION
import io.tima.feature.chat.InviteScreen
import io.tima.feature.chat.NewChatStore
import io.tima.feature.chat.NewContactScreen
import io.tima.feature.chat.NewContactStore
import io.tima.feature.chat.PERSON_FIRST_LINE
import io.tima.feature.chat.SectionTab
import io.tima.feature.chat.SectionsScreen
import io.tima.feature.chat.sectionTabs
import io.tima.feature.shell.WindowTab
import io.tima.feature.shell.label
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * **Контакты и книга** — держатель темы (ПЛАН-(РК) РК2): своя книга контактов, поиск и заведение
 * человека, новая переписка, разделы — и единое правило «кто этот человек» для окна «Телефон».
 */
@Stable
internal class BookDesk(val core: AppCore, val chatsDesk: ChatsDesk) : CoreNames by core {
    // Имена списка чатов: перенесённый из `App` код читает их так же, как читал там.
    val listState get() = chatsDesk.listState
    val noticeCounts get() = chatsDesk.noticeCounts

    // Подокно «Вид» вкладки «Контакты»: настроек три группы и они независимы, перебор
    // по кругу не дал бы угадать следующее состояние.
    var bookView by mutableStateOf(false)
    /** Экран управления разделами — из меню «Вид» (ПЛАН-(РЗ)-РАЗДЕЛОВ Р2). */
    var sectionsScreen by mutableStateOf(false)
    // Кого приглашаем. null — подокно закрыто: отдельного флага не заводим, чтобы
    // «открыто, но некого» не стало возможным состоянием.
    var inviting by mutableStateOf<BookEntry?>(null)
    var newContact by mutableStateOf(false)
    // Зачем открыто подокно поиска человека: завести контакт, «Написать», «Позвонить» (заказчик 2026-10-24, 5а#).
    var findPurpose by mutableStateOf(io.tima.feature.chat.FindPurpose.Contact)
    val contacts = NewContactStore(
        add = AddContact(environment.bookStorage, network.friends, network.discovery),
        book = environment.bookStorage,
        discovery = network.discovery,
        scope = scope,
        // Поиск по нику: единственный способ завести того, у кого номера нет вовсе.
        nicknames = network.directory,
        // Карточка найденного — показать, кого добавляют (заказчик 2026-09-26).
        people = { userId -> people.person(userId) },
    )
    private val contactsStateWarm = Warm(contacts.state)
    val contactsState get() = contactsStateWarm.value
    val invite = platformInvite()
    // Контакты: своя книга — прочитанное с телефона плюс заведённое руками (Д2…Д5).
    // Поток из базы: прочитанное и итог сверки появляются сами, без опроса.
    val book = BookStore(
        book = environment.book,
        settings = environment.settings,
        sync = SyncBook(platformPhoneBook(), environment.bookStorage, network.discovery),
        scope = scope,
        edit = environment.bookStorage,
        lists = RemoveContact(environment.bookStorage, network.friends),
    )
    val new = NewChatStore(
        start = StartPersonalChat(
            directory = network.directory,
            chats = SqlChatBook(environment.db, environment.cipher),
            ids = PersonalChatIdsOverKodium,
        ),
        myUserId = session.userId,
        scope = scope,
    )
    // ── Р4: разделы у личных переписок ─────────────────────────────────────────
    // Раздел переписки — раздел собеседника в книге. Считается здесь, где видны и книга,
    // и переписки; своего поля у переписки нет и заводить его незачем.
    var chatSection by mutableStateOf("")
    private val bookStateWarm = Warm(book.state)
    val bookStateForChats get() = bookStateWarm.value
    // ── ЕДИНОЕ ОТОБРАЖЕНИЕ ЧЕЛОВЕКА В ОКНЕ «ТЕЛЕФОН» ──────────────────────────
    //
    // Решение заказчика 2026-09-19: «поправь отображение во вкладке „Чаты“, чтобы
    // отображение встало единым для окна „Телефон“; единый механизм сделай».
    //
    // Собеседник личной переписки — тот же человек, что строка книги: карточка справочника
    // плюс имя из книги поверх неё. Отсюда и имя по «Виду», и аватар, и раздел переписки
    // (Р4). У группы собеседника нет — там остаётся название переписки.
    //
    // **Кто это, спрашивается один раз.** До 2026-09-19 раздел искал человека по `userId`, а
    // имя не искало вовсе — и на одном экране получались два ответа про одного. Ищется
    // по `userId`, а **если не нашлось — по номеру карточки**: то же правило, что в
    // `People.whoIs`. Оно нужно не для красоты — на стенде нашлась переписка, чей
    // `peer_id` не совпал ни с одним `user_id` книги, хотя номер у человека тот же:
    // аккаунт был заведён заново, а книга держит прежний идентификатор.
    //
    // Ищется по индексу, построенному раз на смену книги, а не проходом по книге в каждой
    // строке (ПЛАН-(БС) Э5.3). Совпадение по идентификатору главнее совпадения по номеру.
    private val bookIndexMemo = Keyed<BookIndex>()
    val bookIndex: BookIndex
        get() = bookIndexMemo.get(bookStateForChats.all, bookStateForChats.everyone) {
            BookIndex(bookStateForChats.all, bookStateForChats.everyone)
        }
    val entryOfChat: (ChatSummary) -> BookEntry? = { chat ->
        chat.peerId?.takeIf { chat.kind == ChatKind.Personal }?.let { id ->
            bookIndex.entry(id, peopleCards[id]?.phone)
        }
    }
    val sectionOfChat: (ChatSummary) -> String = { chat -> entryOfChat(chat)?.sectionId ?: "" }
    // ── СТРОКА ПЕРЕПИСКИ ЗАВОДИТСЯ ПРИ ВХОДЕ, А НЕ ПРИ ПЕРВОМ СООБЩЕНИИ ───────
    //
    // Беда 2026-09-19, найдена заказчиком на realme и Samsung: вход в переписку из
    // «Контактов» строку `chats` НЕ заводил — он только считал `chat_id` из пары и
    // переходил. Список переписок выводится из сообщений и потому такую переписку
    // показывал; собеседника у неё при этом не было, и следствий выходило три сразу:
    //
    //   1. в списке она звалась «Без имени» — имени неоткуда взять;
    //   2. личная страница из её шапки не открывалась — некого открывать;
    //   3. **сообщения молча не уходили**: `Sender.prepare` отказывается, не зная, кому
    //      адресовать, и человек видел «ждёт» без объяснения.
    //
    // Redmi работал потому, что там переписку завели «Новой перепиской» по номеру — а
    // там строка пишется (`StartPersonalChat`). То есть беда зависела от того, каким
    // входом человек воспользовался, и потому выглядела как «работает не на всех».
    val chatBook = SqlChatBook(environment.db, environment.cipher)
    fun openPersonalChat(peerId: String, name: String?, phone: String?, from: String): String {
        val chatId = PersonalChatIdsOverKodium.personalChatId(session.userId, peerId)
        if (!environment.chatFacts.knows(chatId)) {
            chatBook.remember(
                chatId = chatId,
                kind = ChatKind.Personal,
                // Имя — то, что знаем сейчас; показывается оно всё равно по «Виду» (Д14),
                // а эта строка нужна отправке и странице, а не экрану.
                title = name?.takeIf { it.isNotBlank() } ?: phone,
                peerId = peerId,
            )
            // Каким входом заведена — иначе пустую переписку в отчёте не объяснить (беда 2026-10-08).
            Journal.note(LogCode.CHAT_PEER, "переписка заведена", "откуда" to from)
        }
        return chatId
    }
    /**
     * Человек за строкой книги: имя пользователя и ник — со справочника, имя — из книги
     * поверх них.
     *
     * Вынесено из места вызова, когда у книги появилась кнопка «позвонить» (ЗВ13): она
     * тоже должна звать человека так же, как зовёт его строка. Второй способ назвать
     * человека — ровно та беда, которую заказчик нашёл 2026-09-19 у «Чатов».
     */
    val personOfBook: (BookEntry) -> ChatPerson = { entry ->
        entry.userId?.let { people.want(listOf(it)) }
        (entry.userId?.let { peopleCards[it] } ?: ChatPerson()).withBookName(entry.name, entry.phone)
    }
    /**
     * Человек за идентификатором — **одним правилом** для вкладки «Звонки» и окна 0
     * (заказчик 2026-10-08): карточка сервера (как назвал себя, ник) и имя из книги поверх —
     * то же, что у «Чатов». До этого окно 0 брало только карточку, а «Звонки» — только книгу,
     * и незнакомый в журнале звался «Без имени».
     */
    // Незнакомый — человека нет в книге; то же правило, что у окна 0 (2026-10-08). Себя
    // незнакомым не называем.
    val strangerId: (String) -> Boolean = { id ->
        id.isNotEmpty() && id != session.userId && !bookIndex.has(id)
    }
    // Кто человек для меня — для цвета и слова имени в «Чатах» и «Звонках» (2026-10-08).
    // Заблокированный лежит в книге, но не в её показываемой части — поэтому первым.
    val blockedId: (String) -> Boolean = { id ->
        bookIndex.blocked(id)
    }
    val kindOfId: (String) -> io.tima.feature.chat.PersonKind = { id ->
        when {
            blockedId(id) -> io.tima.feature.chat.PersonKind.Blocked
            strangerId(id) -> io.tima.feature.chat.PersonKind.Stranger
            else -> io.tima.feature.chat.PersonKind.Known
        }
    }
    val personOfId: (String) -> ChatPerson = { id ->
        people.want(listOf(id))
        val entry = bookIndex.entry(id)
        (peopleCards[id] ?: ChatPerson()).withBookName(entry?.name, entry?.phone)
    }
    /**
     * Имя в лентах «Стены» и «Друзей»: из книги, иначе как назвал себя, иначе ник; `null` — не знаем.
     *
     * До 2027-01-01 лента в книгу не смотрела: человек без имени и ника, записанный в «Контакты», стоял в ней
     * обрывком идентификатора. Карточку не просит: имена лента ищет и в поиске, не на главном потоке.
     */
    val feedNameOf: (String) -> String? = { id ->
        val entry = bookIndex.entry(id, peopleCards[id]?.phone)
        (peopleCards[id] ?: ChatPerson()).withBookName(entry?.name, entry?.phone).line(PersonLook.DEFAULT, PERSON_FIRST_LINE)
    }
    val personOfChat: (ChatSummary) -> ChatPerson? = { chat ->
        chat.peerId?.takeIf { chat.kind == ChatKind.Personal }?.let { id ->
            people.want(listOf(id))
            val entry = entryOfChat(chat)
            (peopleCards[id] ?: ChatPerson()).withBookName(entry?.name, entry?.phone)
        }
    }
    // Имя человека: из книги, иначе из его карточки; ник — только если имени нет вовсе.
    val creatorNameOf: (String) -> String? = { id ->
        people.want(listOf(id))
        val card = peopleCards[id]
        bookStateForChats.all.firstOrNull { it.userId == id }?.name?.takeIf { it.isNotBlank() }
            ?: card?.name?.takeIf { it.isNotBlank() }
            ?: io.tima.domain.chat.selfName(card?.userName)
            ?: card?.nick?.takeIf { it.isNotBlank() }?.let { "@$it" }
    }
    val creatorFaceOf: (String) -> String? = { id -> people.picture(id) }
    // Аватар — номером файла: грузит и подгоняет под место загрузчик (ПЛАН-(ЗК) ЗК4).
    val faceOfChat: (ChatSummary) -> String? = { chat ->
        chat.peerId?.takeIf { chat.kind == ChatKind.Personal }?.let { id -> people.picture(id) }
    }
    // Строка «Чатов».
    // Янтарная цифра раздела — сколько людей раздела написали новое. Считается по личным
    // перепискам с новым **в журнале уведомлений** — том же, что у строк, вкладки и значка
    // приложения (ЖУ2). До 2026-10-05 считалось по `unread` базы, а в нём навсегда оставались
    // не открывшиеся сообщения: у раздела стояло 3, у строк и на значке — ничего (заказчик, Г).
    val newInSection: (String) -> Int = { key ->
        val id = if (key == COMMON_SECTION) "" else key
        val everyone = key.isEmpty() || key == ALL_SECTION
        listState.personal.count { chat -> noticeCounts.chat(chat.chatId, null) > 0 && (everyone || sectionOfChat(chat) == id) }
    }
    private val chatSectionsMemo = Keyed<List<SectionTab>>()

    /**
     * Полоса разделов у личных переписок (Р4) — пересчитывается при смене разделов, списка чатов и словаря.
     *
     * Слова приходят параметром: словарь читает композиция, и смена языка меняет полосу. Глобал здесь
     * однажды уже оставлял полосу на прежнем языке.
     */
    fun chatSections(bookWords: BookWords): List<SectionTab> =
        chatSectionsMemo.get(bookStateForChats.sections, bookStateForChats.common, listState.chats, bookWords) {
            sectionTabs(bookStateForChats.sections, bookStateForChats.common, bookWords)
        }
    val bookState get() = bookStateWarm.value
    private val newStateWarm = Warm(new.state)
    val newState get() = newStateWarm.value

    /** Держать подписки — зовётся при создании держателя. */
    @Composable
    fun hold() {
        contactsStateWarm.hold()
        bookStateWarm.hold()
        newStateWarm.hold()
    }
}

/** Держатель книги — один на `App`. */
@Composable
internal fun rememberBookDesk(core: AppCore, chatsDesk: ChatsDesk): BookDesk {
    val desk = remember(core, chatsDesk) { BookDesk(core, chatsDesk) }
    desk.hold()
    return desk
}

/** Починка переписок без собеседника и открытие только что начатой переписки. */
@Composable
internal fun BookDesk.Effects() {
    // Починка уже заведённых переписок без собеседника: у кого в книге есть
    // идентификатор, тому считается тот же `chat_id`, и если строки о переписке нет —
    // она дописывается. Разовая: после неё `knows` уже правда.
    LaunchedEffect(listState.chats, bookStateForChats.all) {
        val broken = listState.personal.filter { it.peerId == null }.map { it.chatId }.toSet()
        if (broken.isEmpty()) return@LaunchedEffect
        for (entry in bookStateForChats.all) {
            val id = entry.userId ?: continue
            val chatId = PersonalChatIdsOverKodium.personalChatId(session.userId, id)
            if (chatId !in broken) continue
            chatBook.remember(chatId, ChatKind.Personal, entry.name ?: entry.phone, id)
            Journal.note(LogCode.CHAT_PEER, "переписке дописан собеседник", "откуда" to "починка")
        }
    }
    // Переписка начата — открываем её. Один и тот же признак ведёт и к открытию, и к
    // закрытию подокна: иначе они однажды разойдутся.
    LaunchedEffect(newState.started) {
        val chatId = newState.started ?: return@LaunchedEffect
        where = Where.Chat(chatId, newState.number)
        new.reset()
    }
}

/**
 * Приглашение человека из книги: СМС, звонок или «Поделиться».
 *
 * @return `true` — окно на экране, и корень дальше не рисуется.
 */
@Composable
internal fun BookDesk.InviteOverlay(place: String): Boolean {
    // Переключатель окон лежит ПОВЕРХ стана, а не внутри колонки: он перекрывает
    // всё окно, включая главную область, и затемняет то, из чего его открыли.
    inviting?.let { person ->
        InviteScreen(
            person = person,
            // Текст один на все три способа: разница только в том, чем его понесут.
            onSms = { invite.sms(person.phone, INVITE_TEXT); inviting = null },
            onCall = { invite.call(person.phone); inviting = null },
            onShare = { invite.share(INVITE_TEXT); inviting = null },
            onClose = { inviting = null },
        )
        ScreenMarks(place, PopupCode.INVITE)
        return true
    }
    return false
}

/**
 * Поиск и заведение человека: «Новый контакт», «Написать», «Позвонить».
 *
 * @return `true` — окно на экране, и корень дальше не рисуется.
 */
@Composable
internal fun BookDesk.NewContactOverlay(
    callHost: CallHost,
    callPerson: (String, String, Boolean) -> Unit,
    groupDesk: GroupCallDesk,
    place: String,
): Boolean {
    if (newContact) {
        // Лицо найденного качается по требованию, как у страницы человека.
        NewContactScreen(
            state = contactsState,
            onPhone = contacts::changedPhone,
            onPhoneLeft = contacts::leftPhone,
            onCountryCode = contacts::changedCountryCode,
            onName = contacts::changedName,
            onSection = contacts::changedSection,
            // Закрытие — сохранили или ушли — чистит форму: иначе следующее открытие
            // показывало прошлого человека и работало как правка (заказчик 2026-09-26).
            // «В контакты» из «Написать» и «Позвонить» подокно не закрывает: дальше — само действие.
            onSave = {
                if (findPurpose == io.tima.feature.chat.FindPurpose.Contact) contacts.save { contacts.reset(); newContact = false } else contacts.save { }
            },
            onBack = { contacts.reset(); newContact = false },
            purpose = findPurpose,
            // Найденному — переписка: есть — открыть, нет — завести (заказчик 2026-10-24, 5а#). В книгу не кладём.
            onWrite = { userId ->
                val entry = bookState.all.firstOrNull { it.userId == userId }
                val name = (entry?.let(personOfBook) ?: contactsState.foundPerson)?.line(bookState.view.look(), io.tima.feature.chat.PERSON_FIRST_LINE)
                val phone = entry?.phone ?: contactsState.normalized
                contacts.reset()
                newContact = false
                where = Where.Chat(openPersonalChat(userId, name, phone, "написать"), name)
            },
            onCall = if (callHost.possible) ({ userId, way ->
                val entry = bookState.all.firstOrNull { it.userId == userId }
                val name = (entry?.let(personOfBook) ?: contactsState.foundPerson)?.line(bookState.view.look(), io.tima.feature.chat.PERSON_FIRST_LINE).orEmpty()
                contacts.reset()
                newContact = false
                when (way) {
                    io.tima.feature.chat.CallWay.Audio -> callPerson(userId, name, false)
                    io.tima.feature.chat.CallWay.Video -> callPerson(userId, name, true)
                    // Групповой — настройка, где он уже отмечен (ГЗ7), как со страницы человека.
                    io.tima.feature.chat.CallWay.Group -> groupDesk.fromPerson(userId)
                }
            }) else null,
            onOpenPerson = { userId ->
                contacts.reset()
                newContact = false
                where = Where.Person(userId)
            },
            onBy = contacts::chooseBy,
            face = contactsState.foundUserId?.let { people.picture(it) },
            // Завести раздел прямо из подокна контакта: человек уже набрал его имя, и
            // отсылать его за тем же именем в другое место значит набрать дважды.
            onCreateSection = contacts::createTypedSection,
            onNick = contacts::changedNick,
            onFindNick = contacts::searchNick,
            onPickNick = contacts::pickNick,
        )
        ScreenMarks(
            place,
            when (findPurpose) {
                io.tima.feature.chat.FindPurpose.Contact -> PopupCode.CONTACT_NEW
                io.tima.feature.chat.FindPurpose.Write -> PopupCode.FIND_WRITE
                io.tima.feature.chat.FindPurpose.Call -> PopupCode.FIND_CALL
            },
        )
        return true
    }
    return false
}

/**
 * Управление разделами книги.
 *
 * @return `true` — окно на экране, и корень дальше не рисуется.
 */
@Composable
internal fun BookDesk.SectionsOverlay(commonName: String, place: String): Boolean {
    if (sectionsScreen) {
        SectionsScreen(
            sections = bookState.sections,
            countOf = bookState::countIn,
            onAdd = book::addSection,
            onRename = book::renameSection,
            // Имя «Общего» уходит в store: если строки у него ещё нет, её заводят
            // при перестановке — переставить можно только записанное.
            onMove = { id, up -> book.moveSection(id, up, commonName = commonName) },
            onRemove = book::removeSection,
            onBack = { sectionsScreen = false },
            common = bookState.common,
            onRenameCommon = book::renameCommon,
        )
        ScreenMarks(place, PopupCode.SECTIONS)
        return true
    }
    return false
}

/**
 * Подокно «Вид» вкладок «Контакты» и «Звонки» и звук контакта.
 *
 * @return `true` — окно на экране, и корень дальше не рисуется.
 */
@Composable
internal fun BookDesk.BookViewOverlay(phoneTab: WindowTab, place: String): Boolean {
    // Выбор мелодии для выделенных в журнале контактов (ВЗ8) и выбранное сейчас — для
    // строки «♪ мелодия» у каждого.
    var ledgerSound by remember { mutableStateOf<List<BookEntry>?>(null) }
    var soundsNow by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    val silentWord = Tima.words.settings2.soundSilent
    LaunchedEffect(Unit) { environment.settings.all().collect { soundsNow = it } }
    if (bookView) {
        Box(Modifier.fillMaxSize()) {
        BookViewSheet(
            view = bookState.view,
            onChange = book::changedView,
            onClose = { bookView = false },
            onSections = {
                bookView = false
                sectionsScreen = true
            },
            // У журнала звонков разделов нет: предлагать их там значило бы обещать
            // несуществующее.
            withSections = phoneTab != WindowTab.Calls,
            // «Список» — строки и отступы «Чатов» (заказчик 2026-11-20).
            withList = true,
            // Списки — только у контактов: в журнале звонков книги нет, и вход в неё
            // оттуда вёл бы в чужое окно.
            everyone = if (phoneTab == WindowTab.Calls) emptyList() else bookState.everyone,
            onPickList = book::movedTo,
            personOf = personOfBook,
            // Журнал контактов (ВЗ8): раздел, список и своя мелодия — нескольким сразу.
            sections = bookState.sections,
            onPickSection = { ids, sectionId ->
                scope.launch { ids.forEach { environment.bookStorage.moveTo(it, sectionId) } }
            },
            soundTitleOf = { entry ->
                entry.userId?.let { uid -> soundsNow[SoundKeys.ringOf(uid)] }
                    ?.takeIf { it.isNotBlank() }
                    ?.let { soundTitle(soundChoiceOf(it), silentWord) }
            },
            onOpenPerson = { entry ->
                entry.userId?.let {
                    bookView = false
                    where = Where.Person(it)
                }
            },
            onSound = { chosen -> ledgerSound = chosen },
            faceOf = { entry -> entry.userId?.let { people.picture(it) } },
        )
        ledgerSound?.let { targets ->
            ContactSoundSheet(
                settings = environment.settings,
                targets = targets,
                onClose = { ledgerSound = null },
            )
        }
        }
        ScreenMarks(place, if (ledgerSound != null) PopupCode.CONTACT_SOUND else PopupCode.CONTACT_VIEW)
        return true
    }
    return false
}

/**
 * Мелодия звонка для выделенных в журнале контактов — ВЗ8.
 *
 * Своя мелодия есть только у тех, кто в TIMa: остальные не звонят через приложение, и
 * назначать им нечего. Выбор ложится каждому своим ключом; «Как в настройках» снимает
 * свою — звучит общая.
 */
@Composable
private fun ContactSoundSheet(
    settings: io.tima.domain.chat.Settings,
    targets: List<BookEntry>,
    onClose: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val words = Tima.words
    val users = targets.mapNotNull { it.userId }
    var trouble by remember { mutableStateOf<String?>(null) }
    val put: (String) -> Unit = { value ->
        scope.launch { users.forEach { settings.put(SoundKeys.ringOf(it), value) } }
        onClose()
    }
    val onPick: (SoundPick?) -> Unit = { pick ->
        when (pick) {
            null -> Unit
            SoundPick.Default -> put(SoundChoice.Default.wire())
            is SoundPick.System -> put(SoundChoice.System(pick.uri, pick.title).wire())
            is SoundPick.File -> put(SoundChoice.File(pick.path, pick.title).wire())
            SoundPick.TooBig -> trouble = words.settings2.soundTooBig
            SoundPick.BadType -> trouble = words.settings2.soundBadType
        }
    }
    val system = rememberSystemSoundPicker(SoundUse.Ring, onPick)
    // Имя файла у себя — своё на каждый выбор: общий файл нескольких людей не затирается
    // выбором одного из них.
    val file = rememberSoundFilePicker("ring_c" + msNow(), onPick)
    io.tima.core.ui.ProvidePlace(io.tima.core.ui.TextPlace.MENU) {
    Box(
        Modifier.fillMaxSize().background(Tima.colors.text.copy(alpha = 0.45f)).clickable(onClick = onClose),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Column(
            Modifier.fillMaxWidth().background(Tima.colors.surface).clickable(enabled = false) {}
                .padding(TimaSpacing.about4),
            verticalArrangement = Arrangement.spacedBy(TimaSpacing.about2),
        ) {
            Name(words.book.ledgerSoundTitle + " · " + users.size)
            if (users.size < targets.size) Tertiary(words.book.ledgerSoundOnlyTima)
            if (users.isNotEmpty()) {
                if (systemSoundsAvailable) Button(label = words.settings2.soundFromSystem, onClick = system, kind = ButtonKind.Quiet)
                Button(label = words.settings2.soundFromFile, onClick = file, kind = ButtonKind.Quiet)
                Button(label = words.settings2.soundSilent, onClick = { put(SoundChoice.Silent.wire()) }, kind = ButtonKind.Quiet)
                // «Как в настройках» — снять свою: звучит общая мелодия.
                Button(label = words.book.ledgerSoundAsSettings, onClick = { put("") }, kind = ButtonKind.Quiet)
            }
            trouble?.let { Secondary(it) }
        }
    }
    }
}

/** Как назвать выбранный звук в строке: имя мелодии или файла, «Без звука». */
private fun soundTitle(choice: SoundChoice, silent: String): String? = when (choice) {
    SoundChoice.Default -> null
    SoundChoice.Silent -> silent
    is SoundChoice.System -> choice.title
    is SoundChoice.File -> choice.title
}

/**
 * Текст приглашения — один на все три способа.
 *
 * СМС и «поделиться» несут одну и ту же строку: разница только в том, чем её понесут.
 * Ссылки-приглашения с меткой пригласившего здесь нет — она отдельная работа, и без неё
 * нельзя узнать, кто кого привёл (развилка в ПЛАН-(Д)-КОНТАКТОВ.md).
 */
// Последняя фраза — куда идти ставить (заказчик 2026-10-08): адрес сайта, а не «ставится по
// номеру телефона». С `https://` — тогда мессенджеры и СМС делают его ссылкой.
private const val INVITE_TEXT =
    "Пишу из TIMa — это мессенджер, где переписка видна только собеседникам. " +
        "Установить: https://timadd.ru"

