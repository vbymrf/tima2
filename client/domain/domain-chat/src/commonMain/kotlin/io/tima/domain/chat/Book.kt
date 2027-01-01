package io.tima.domain.chat

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/**
 * Книга контактов — ПЛАН-(Д)-КОНТАКТОВ.md, Д2.
 *
 * **Своя, а не зеркало телефонной.** Приложение читает книгу устройства, но держит
 * собственный список: иначе не выполняются два обещания — удалённый не возвращается при
 * следующей синхронизации, а заведённый вручную не исчезает оттого, что в телефоне его
 * нет.
 *
 * **Отсюда же отменяется прежнее решение** «адресную книгу телефона мы не читаем»
 * (см. [ObserveContacts]): оно принималось, когда чтения не было вовсе. Заказчик отменил
 * его 2026-09-05, и вместе с чтением появилось обещание «сверяем, не читая» — на сервер
 * уходит слепой индекс номера, а не номер.
 */
class ObserveBook(private val book: Book) {

    /** Контакты: книга без убранных и заблокированных. Порядок и разделы — дело экрана. */
    fun list(): Flow<List<BookEntry>> = book.list()

    /**
     * Вся книга, включая оба списка — Л5.
     *
     * Отдельным потоком, а не фильтром поверх [list]: тот уже отобран в базе, и убранных
     * в нём нет вовсе. Подокну списков нужны именно они.
     */
    fun everyone(): Flow<List<BookEntry>> = book.everyone()

    /**
     * Кого человек заблокировал — по `user_id` (Л8, Л9, Л17).
     *
     * Одним местом на всё приложение: скрывает переписки, не даёт открывать конверты и
     * глушит звонок. Три раза вывести «кто заблокирован» из книги значит однажды вывести
     * это по-разному.
     *
     * Строки без `user_id` отбрасываются: блокировка — про человека в TIMa, а у
     * непроверенного номера ни переписки, ни звонка внутри приложения нет.
     */
    fun blocked(): Flow<Set<String>> = book.everyone().map { rows ->
        rows.filter { it.list == BookList.Blocked }.mapNotNull { it.userId }.toSet()
    }

    /** Разделы, включая пустые: раздел существует до того, как в него кого-то положили. */
    fun sections(): Flow<List<Section>> = book.sections()
}

/**
 * Строка книги.
 *
 * **Два имени, а не одно** (решение заказчика 2026-09-05). Одно поле означало бы, что
 * правка ложится поверх прочитанного из телефона, и следующая синхронизация обязана
 * выбрать: затереть правку или навсегда перестать замечать, что имя в телефоне
 * изменилось. Оба ответа плохие.
 *
 * @param phone номер в E.164; пусто у заведённого по нику. Ключом он быть перестал —
 *   им стал [BookEntry.id], см. `BookKey` (Л0).
 * @param namePhone имя из телефонной книги; перезаписывается синхронизацией.
 * @param nameOwn имя, записанное человеком; не затирается никем.
 * @param userId заполняется после сверки; `null` — в TIMa его нет либо ещё не сверяли.
 * @param manual заведён вручную: такой не пропадает, когда его нет в телефоне.
 */
data class BookEntry(
    /**
     * Ключ строки: `tel:<номер>` либо `tima:<user_id>` — см. [BookKey].
     *
     * Вычислимый, а не случайный: книга сливается между устройствами, и случайный
     * идентификатор телефон и планшет выдумали бы разный — получились бы **две Ани**.
     */
    val id: String,
    /** Пусто у контакта по нику: номера у него нет и не будет. */
    val phone: String = "",
    val namePhone: String? = null,
    val nameOwn: String? = null,
    /**
     * Идентификатор раздела ([Section.id]). Пустая строка — «Общий»: он существует без
     * своей строки в разделах. До 2026-09-18 здесь было ИМЯ раздела — см. миграцию 8 → 9,
     * почему это не пережило бы синхронизацию.
     */
    val sectionId: String = "",
    val userId: String? = null,
    val manual: Boolean = false,
    /** В каком из четырёх списков — [BookList]. */
    val list: BookList = BookList.Usual,
    /** Был в контактах до блокировки: только ему уходит автоответ (Л13). */
    val known: Boolean = false,
) {
    /**
     * Имя для показа: своё перебивает книжное.
     *
     * Возвращает `null`, когда имени нет вовсе, — тогда строку называет номер. Пустой
     * строки здесь не бывает: пустое имя и отсутствующее для экрана одно и то же, и
     * различать их значило бы показывать пустоту там, где ждут имя.
     */
    val name: String? get() = nameOwn?.ifBlank { null } ?: namePhone?.ifBlank { null }

    /** Есть в TIMa: можно написать и позвонить внутри приложения. */
    val inTima: Boolean get() = !userId.isNullOrBlank()

    /** В контактах: «Книга ∪ TIMa», то есть не убран и не заблокирован. */
    val inContacts: Boolean get() = list == BookList.Usual

    /** Номера нет — контакт заведён по нику. Вторая строка тогда показывает ник. */
    val byNickname: Boolean get() = phone.isBlank()
}

/**
 * В каком из четырёх списков человек — Л3.
 *
 * Списков четыре, а признаков два, и один уже был: `manual` говорит, **откуда** контакт
 * взялся, а это — **что с ним сделали**.
 *
 *     Книга           = manual 0, Usual        Убранные        = Removed
 *     TIMa            = manual 1, Usual        Заблокированные = Blocked
 *
 * `manual` не заменён этим полем и не станет лишним: у него своя работа, старше этой —
 * заведённый руками не исчезает оттого, что в телефонной книге его нет. Он же отвечает,
 * куда возвращать вынутого из «Убранных».
 */
enum class BookList(val wire: Int) {
    Usual(0),

    /**
     * Убран человеком.
     *
     * Заменило `hidden`, и это не переименование: «убрать из контактов» и «занести в
     * Убранные» оказались одним действием. Совпадало всё, включая надгробие — убранный
     * не воскресает при сверке с телефоном.
     */
    Removed(1),

    /** Заблокирован: убран из контактов, и переписка с ним скрыта в окне «Телефон». */
    Blocked(2),
    ;

    companion object {
        fun of(wire: Int): BookList = entries.firstOrNull { it.wire == wire } ?: Usual
    }
}

/**
 * Как из номера или `user_id` получается ключ книги.
 *
 * **Одно место на всё приложение.** «Номер, если есть, иначе `user_id`» — правило,
 * которое можно исполнить по-разному в трёх местах, и тогда одна и та же Аня окажется
 * двумя строками.
 */
object BookKey {
    private const val TEL = "tel:"
    private const val TIMA = "tima:"

    /** Контакт из телефонной книги. */
    fun ofPhone(phone: String): String = TEL + phone

    /** Контакт, заведённый по нику: номера у него нет. */
    fun ofUser(userId: String): String = TIMA + userId

    /** Номер из ключа; пусто — ключ не телефонный. */
    fun phoneOf(id: String): String = if (id.startsWith(TEL)) id.removePrefix(TEL) else ""
}

/** Порт книги. Реализуется `core-database`. */
interface Book {
    fun list(): Flow<List<BookEntry>>
    fun sections(): Flow<List<Section>>

    /**
     * Положить прочитанное из телефонной книги.
     *
     * Своего имени не трогает, раздела не трогает и **убранного не воскрешает**: без
     * последнего удаление выглядело бы неработающим — человек убрал, а синхронизация
     * вернула.
     */
    suspend fun fromPhoneBook(entries: List<PhoneBookEntry>)

    /** Вся книга, включая убранных и заблокированных: её показывает «Вид» (Л5). */
    fun everyone(): Flow<List<BookEntry>>

    /** Завести руками по номеру. Раздел — идентификатором. */
    suspend fun addManually(phone: String, name: String?, sectionId: String)

    /**
     * Завести руками **по нику** — человека, у которого номера нет вовсе (Л0, Л11).
     *
     * Второй строкой у него показывается ник: довод «номер читают и набирают, ему нужен
     * кегль» переносится на ник целиком — его тоже читают и называют вслух.
     *
     * Ничего не делает, если строка про этого человека уже есть: иначе одного и того же
     * заведут дважды — раз по номеру из телефонной книги, раз по нику.
     */
    suspend fun addByUser(userId: String, name: String?, sectionId: String)

    suspend fun rename(id: String, name: String?)
    suspend fun moveTo(id: String, sectionId: String)

    /**
     * Переложить в список — Л3, Л13.
     *
     * @param known был ли человек в контактах **до** этого. Ставится только вверх и
     *   только здесь: проверять потом поздно — строка книги к тому времени есть в любом
     *   случае, блокировка её и заводит.
     */
    suspend fun setList(id: String, list: BookList, known: Boolean = false)

    /** Итог сверки: чей номер нашёлся в TIMa. Не найденные приходят с `null`. */
    suspend fun matched(found: Map<String, String?>)

    /**
     * Завести раздел.
     *
     * @return идентификатор — новый либо уже существующего раздела с тем же именем: имён-
     *   двойников не заводим, два раздела «Работа» различимы только по порядку, а это не
     *   различие. Сравнение без учёта регистра.
     */
    suspend fun addSection(name: String, icon: Int = SectionIcon.NONE.index): String

    /** Переименовать и/или сменить значок. Ссылки контактов не трогаются — они по `id`. */
    suspend fun renameSection(id: String, name: String, icon: Int)

    /** Переставить: меньше [place] — выше в списке. */
    suspend fun placeSection(id: String, place: Int)

    /** Убрать раздел. Люди из него возвращаются в общий, а не исчезают вместе с ним. */
    suspend fun removeSection(id: String)

    /**
     * Имя и значок «Общего». Строка заводится при первой правке — до неё «Общий»
     * называется словом из словаря. Убрать его нельзя: сюда попадают все, кому раздел не
     * выбран.
     */
    suspend fun setCommon(name: String, icon: Int)
}

/** Что прочитано с телефона: только имя и номер, больше ничего нам не нужно. */
data class PhoneBookEntry(val phone: String, val name: String?)

/**
 * Телефонная книга устройства. Реализуется `core-contacts` по платформам.
 *
 * Порт объявлен здесь, а не в модуле-реализации: сценарий синхронизации живёт в домене,
 * и он не должен знать, что на Android это `ContactsContract`, а на ПК — ничего.
 */
fun interface PhoneBookSource {

    /**
     * Прочитать книгу целиком.
     *
     * Целиком, а не порциями: чтение идёт редко, а частичное потребовало бы курсора,
     * живущего между вызовами, — и первый же поворот экрана оставил бы книгу
     * прочитанной наполовину.
     */
    suspend fun read(): PhoneBookRead
}

/** Чем кончилось чтение книги устройства. */
sealed interface PhoneBookRead {

    /** Прочитано; номера уже приведены к E.164, неразбираемые отброшены. */
    data class Entries(val entries: List<PhoneBookEntry>) : PhoneBookRead

    /**
     * Разрешения нет.
     *
     * Отдельное состояние, а не пустой список: пустая книга и закрытая выглядят
     * одинаково, но говорить о них надо разное — во втором случае человеку есть что
     * нажать.
     */
    data object Denied : PhoneBookRead

    /**
     * Книги у платформы нет вовсе — ПК.
     *
     * Тоже не пустой список: предлагать «разрешить доступ» там, где разрешать нечего,
     * значит обещать несуществующее.
     */
    data object NoBook : PhoneBookRead
}

/**
 * Сверка номеров с сервером: кто из них в TIMa.
 *
 * Реализуется `core-network` поверх `POST /users/discover`. **Уходит не номер, а его
 * слепой индекс** — это сделано на сервере и потому обещание «сверяем, не читая»
 * выполнимо.
 */
fun interface ContactDiscovery {

    /** @return номер → `user_id`, либо `null` для тех, кого в TIMa нет. */
    suspend fun discover(phones: List<String>): Map<String, String?>
}

/**
 * Синхронизация книги — ПЛАН-(Д)-КОНТАКТОВ.md, Д3 и Д4.
 *
 * Три шага, и каждый может кончиться сам по себе: прочитать телефонную книгу, положить
 * прочитанное в свою, сверить с сервером. **Сверка не обязана удаться**: без сети список
 * остаётся тем, что был, а не пустеет и не теряет отметки.
 */
class SyncBook(
    private val phones: PhoneBookSource,
    private val book: Book,
    private val discovery: ContactDiscovery,
) {

    /**
     * @param batch сколько номеров уходит за раз. Предел сервера — 2000; берём меньше,
     *   потому что ответ ждёт человек, а не фон.
     */
    suspend fun run(batch: Int = 500): SyncStep {
        val read = phones.read()
        val entries = when (read) {
            is PhoneBookRead.Entries -> read.entries
            PhoneBookRead.Denied -> return SyncStep.NeedPermission
            PhoneBookRead.NoBook -> return SyncStep.NoBook
        }
        book.fromPhoneBook(entries)

        // Сверяются номера всей книги, а не только что прочитанного: заведённые вручную
        // тоже могли появиться в TIMa, и не спросить о них значит навсегда оставить их
        // «только в телефоне».
        val all = book.list().first().map { it.phone }
        var found = 0
        for (part in all.chunked(batch)) {
            val matched = try {
                discovery.discover(part)
            } catch (_: Exception) {
                // Сеть отказала — то, что уже прочитано, остаётся. Молчаливое падение
                // здесь хуже частичного результата: человек видел бы пустую вкладку.
                return SyncStep.Offline(read = entries.size, matched = found)
            }
            book.matched(matched)
            found += matched.values.count { !it.isNullOrBlank() }
        }
        return SyncStep.Done(read = entries.size, matched = found)
    }
}

/**
 * Настройки экранов — пары «имя → значение».
 *
 * Порт здесь, а не в модуле-реализации: выбор вида принадлежит сценарию, а не базе.
 * Реализуется `core-database`.
 */
interface Settings {

    /** Всё разом и потоком: настроек единицы, и читать их по одной незачем. */
    fun all(): Flow<Map<String, String>>

    /**
     * То же — сразу, без ожидания: первому кадру окна нужно знать, где человек был, а поток отвечает уже после него.
     * Читает базу на вызвавшем потоке, поэтому не для частого обращения.
     */
    fun now(): Map<String, String>

    suspend fun put(name: String, value: String)
}

/** Чем кончилась синхронизация. */
sealed interface SyncStep {
    data class Done(val read: Int, val matched: Int) : SyncStep
    data class Offline(val read: Int, val matched: Int) : SyncStep
    data object NeedPermission : SyncStep
    data object NoBook : SyncStep
}

/**
 * Нормализация номера в E.164 — до всего остального.
 *
 * «8 916 …», «+7 (916) …» и «916…» — один человек. Разошедшиеся написания дали бы дубли
 * в книге и промахи сверки: сервер сравнивает слепые индексы, а они у разных написаний
 * разные.
 *
 * **Страна по умолчанию — параметр, а не константа.** Приложение работает не только в
 * России, и зашитая «+7» превратила бы чужой местный номер в чужой российский.
 *
 * @return номер вида `+79160001122` или `null`, если из строки номера не выходит.
 */
fun normalizePhone(raw: String, defaultCode: String = "+7"): String? {
    val digits = raw.filter { it.isDigit() }
    if (digits.isEmpty()) return null
    val plus = raw.trimStart().startsWith('+')
    return when {
        // Уже международный: как записан, так и берём.
        plus && digits.length in 8..15 -> "+$digits"
        // Российское «8 916…» — та же длина, что «+7 916…», но первая цифра своя.
        !plus && digits.length == 11 && digits.startsWith("8") -> "${defaultCode}${digits.drop(1)}"
        !plus && digits.length == 11 && digits.startsWith(defaultCode.drop(1)) -> "+$digits"
        // Местный без кода страны.
        !plus && digits.length == 10 -> "$defaultCode$digits"
        else -> null
    }
}

/**
 * Длина номера после кода страны — там, где она одна на всю страну.
 *
 * Нужна, чтобы не спрашивать сервер о недонабранном (заказчик 2026-09-26): «+7 916 00» —
 * уже номер для [normalizePhone] (8 цифр с плюсом), но ещё не чей-то. Страны с плавающей
 * длиной (Германия, Австрия…) сюда не входят намеренно: для них ответ «не знаем», и
 * сверка ждёт ухода из поля.
 */
private val NATIONAL_LENGTH = mapOf(
    "7" to 10, "1" to 10, "44" to 10, "380" to 9, "375" to 9, "998" to 9, "992" to 9,
    "994" to 9, "995" to 9, "996" to 9, "993" to 8, "374" to 8, "373" to 8, "371" to 8,
    "370" to 8, "372" to 8, "86" to 11, "90" to 10, "972" to 9,
)

/**
 * Набран ли номер целиком.
 *
 * @param e164 номер вида `+79160001122`, как его вернул [normalizePhone].
 * @return `true` — длина совпала с принятой для страны; `false` — короче или длиннее;
 *   `null` — длину для этой страны мы не знаем, решать по ней нельзя.
 */
fun phoneComplete(e164: String): Boolean? {
    val digits = e164.removePrefix("+")
    // Самый длинный подходящий код: «1» не должен съесть «380», а «7» — ничего чужого.
    val code = NATIONAL_LENGTH.keys.filter { digits.startsWith(it) }.maxByOrNull { it.length } ?: return null
    return digits.length - code.length == NATIONAL_LENGTH.getValue(code)
}
