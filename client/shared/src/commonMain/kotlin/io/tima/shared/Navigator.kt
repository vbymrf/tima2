package io.tima.shared

import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.setValue
import io.tima.feature.shell.SettingsItem
import io.tima.feature.shell.Window

/**
 * Переходы приложения — куда человек перешёл и в каком он окне (ПЛАН-(РФ) РФ1, ПЛАН-(МП)).
 *
 * До 2026-11-09 это были две переменные внутри `App()` и 79 мест, где их меняли. Здесь — одно место.
 *
 * **Цепочка окна** (МП М1, М16): у каждого окна свой путь подокон — «Чаты → переписка → страница человека». Верх
 * цепочки и есть [where]; окно без подокна — пустая цепочка. Свайп и рейка возвращают окно с его цепочкой, панель
 * перехода и переключатель окон — в начальное положение (М3).
 *
 * **Цепочка «откуда»** (М17): одна на приложение. Переход в другое окно по уведомлению, в звонок — запоминает, где был
 * человек; «Назад» в начале окна возвращает туда (М7).
 *
 * Обе цепочки — не длиннее [LIMIT] звеньев (М18). Та же сущность подряд нового звена не даёт; повтор не подряд —
 * новое звено (М20).
 */
internal class Navigator(
    windowState: MutableState<Window>,
    /** Строка журнала переходов (М15): что, и подробности. Проверки обходятся без журнала. */
    private val note: (what: String, details: List<Pair<String, Any>>) -> Unit = { _, _ -> },
) {

    /** Окно, в котором человек. Состояние общее с [CallKeep]: окно переживает пересоздание экрана. */
    var window: Window by windowState

    private val chains = mutableStateMapOf<Window, List<Where>>()
    private val from = mutableStateListOf<Point>()

    /** Куда ведёт вход в окно каждым способом (М3); настройка «Переходы» (М5) меняет это. */
    var arriveBy: (Via) -> Arrive = { it.arrive }

    /**
     * Каким был последний переход — уведомлениям внутри приложения (ПЛАН-(ВУ) §3): открыли переписку или сущность — показанное
     * снимается; другое окно, вкладка, «назад» и переход по самому уведомлению — нет.
     */
    var lastMove: io.tima.domain.chat.InAppMove = io.tima.domain.chat.InAppMove.Other
        private set

    /**
     * Что открыто поверх окна — верх цепочки; [Where.Nothing] — само окно.
     *
     * Запись — открыть ([open]); запись [Where.Nothing] — закрыть верхнее звено. Так прежние 79 мест `App()`, где
     * писали `where = …`, получили цепочку без правки каждого: «назад» в подокне закрывает одно звено.
     */
    var where: Where
        get() = chains[window]?.lastOrNull() ?: Where.Nothing
        set(value) {
            if (value == Where.Nothing) close() else open(value)
        }

    /** Цепочка окна — для хранения (МП4) и проверок. */
    fun chain(of: Window = window): List<Where> = chains[of].orEmpty()

    /** Цепочка «откуда», от старого к новому. */
    fun origins(): List<Point> = from.toList()

    /** Все цепочки — для хранения (МП4): строкой [NavStore]. Читает состояние — годится для `snapshotFlow`. */
    fun stored(): String = NavStore.encode(chains.toMap(), from.toList())

    /** Пусто ли всё — восстанавливать хранимое можно, только пока человек никуда не перешёл. */
    val untouched: Boolean get() = chains.values.all { it.isEmpty() } && from.isEmpty()

    /** Восстановить из хранения (МП4): цепочки окон и «откуда». Черновые подокна не восстанавливаются. */
    fun restore(windows: Map<Window, List<Where>>, origins: List<Point>) {
        chains.clear()
        windows.forEach { (w, chain) -> chains[w] = chain.filterNot { it.transient }.takeLast(LIMIT) }
        from.clear()
        from.addAll(origins.takeLast(LIMIT))
    }

    /**
     * Открыть поверх окна. Правила звеньев:
     * - та же сущность, что наверху, — звено заменяется (М18: подряд нового нет);
     * - та же, что под верхним, — это возврат: верхнее закрывается («назад» подокна, которое называет родителя); открыли
     *   родителя к сообщению ([jump]: шапка комментариев → лента на записи, заказчик 2026-12-09) — он берёт и сообщение;
     * - наверху черновое подокно (новая переписка, новая группа, привязка) — оно заменяется: в цепочке ему не место;
     * - иначе — новое звено (М20), старые сверх [LIMIT] отбрасываются.
     */
    fun open(target: Where, by: Via = Via.Open) {
        if (target == Where.Nothing) return close()
        lastMove = if (by == Via.InApp) io.tima.domain.chat.InAppMove.Entry else io.tima.domain.chat.InAppMove.Other
        val chain = chain()
        val top = chain.lastOrNull()
        // Окно уже открыто ниже по цепочке — вернуться наверх к нему, отрезав всё после (заказчик 2026-11-23, отчёт QV7K:
        // «нужно выходить наверх, а не входить вглубь»). Иначе круг «переписка → страница → Управление → Сообщения →
        // переписка» наращивал цепочку, и «Назад» ходил по тем же окнам по кругу.
        val earlier = chain.dropLast(1).indexOfLast { it.sameAs(target) }
        val next = when {
            top != null && top.sameAs(target) -> chain.dropLast(1) + target
            chain.size >= 2 && chain[chain.size - 2].sameAs(target) ->
                if (target.jump != null) chain.dropLast(2) + target else chain.dropLast(1)
            earlier >= 0 -> chain.take(earlier) + target
            top != null && top.transient -> chain.dropLast(1) + target
            else -> (chain + target).takeLast(LIMIT)
        }
        chains[window] = next
        note("открыто", listOf("как" to by.code, "что" to whereCode(target), "звеньев" to next.size))
    }

    /**
     * Вкладка страницы сущности (ПЛАН-(ВС) 17, заказчик 2026-11-20): «Описание», «Участники», «Управление» — одно место,
     * а не цепочка. Переход по вкладкам заменяет звенья страницы этой сущности, и «назад» с любой вкладки выходит туда,
     * откуда вошли (каталог, сообщество, переписка), а не листает вкладки обратно.
     */
    fun switchTab(target: Where) {
        val id = target.pageOf ?: return open(target)
        lastMove = io.tima.domain.chat.InAppMove.Switch
        val next = (chain().dropLastWhile { it.pageOf == id } + target).takeLast(LIMIT)
        chains[window] = next
        note("вкладка", listOf("что" to whereCode(target), "звеньев" to next.size))
    }

    /** Закрыть верхнее звено окна. Пустая цепочка — ничего. */
    fun close() {
        val chain = chain()
        if (chain.isEmpty()) return
        lastMove = io.tima.domain.chat.InAppMove.Back
        chains[window] = chain.dropLast(1)
    }

    /**
     * Войти в окно способом [by] (М3). Начальное положение — цепочка окна пустеет; точка — цепочка как была.
     * Вкладку начального положения ставит вызывающий: вкладки живут у окон, а не здесь. Возвращает, куда пришли.
     */
    fun enter(target: Window, by: Via): Arrive {
        // Окно бывает с открытой в нём перепиской — это всё равно смена окна, а не вход в переписку.
        lastMove = if (by == Via.InApp) io.tima.domain.chat.InAppMove.Entry else io.tima.domain.chat.InAppMove.Switch
        val arrive = arriveBy(by)
        val before = window
        // Уведомление внутри приложения ведёт и в то же окно (читаем чат в «Телефоне», пропущенный — на «Звонки»): точку
        // запоминаем до того, как цепочка опустеет, иначе «назад» некуда.
        if (by == Via.InApp && target == before && chain().isNotEmpty()) remember()
        if (arrive == Arrive.Start) chains[target] = emptyList()
        if (by.remembers && target != before) remember()
        window = target
        note("окно", listOf("как" to by.code, "откуда" to before.name, "куда" to target.name, "в" to arrive.code, "звеньев" to chain(target).size))
        return arrive
    }

    /** Звонок — поверх всего; откуда ушли — запоминается, конец звонка возвращает туда (М10). */
    fun toCall() {
        if (window == Window.Call) return
        lastMove = io.tima.domain.chat.InAppMove.Switch
        remember()
        window = Window.Call
        note("окно", listOf("как" to Via.Call.code, "куда" to Window.Call.name))
    }

    /** Звонок кончился — в точку, откуда в него ушли (М10); её нет — на «Телефон». */
    fun leaveCall() {
        if (window != Window.Call) return
        chains[Window.Call] = emptyList()
        val back = from.removeLastOrNull()?.takeIf { it.window != Window.Call }
        window = back?.window ?: Window.Phone
        back?.let { chains[it.window] = it.chain }
        note("окно", listOf("как" to "call.end", "куда" to window.name))
    }

    /**
     * «Назад» по слоям (М7): закрыть верхнее звено окна; окно пустое — в последнее «откуда»; его нет и окно не
     * «Телефон» — на «Телефон»; на «Телефоне» — `false`: выходить из приложения решает платформа.
     */
    fun back(): Boolean {
        lastMove = io.tima.domain.chat.InAppMove.Back
        val chain = chain()
        val done = when {
            chain.isNotEmpty() -> {
                chains[window] = chain.dropLast(1)
                "link"
            }
            from.isNotEmpty() -> {
                val back = from.removeAt(from.lastIndex)
                window = back.window
                chains[back.window] = back.chain
                "origin"
            }
            window != Window.Phone -> {
                window = Window.Phone
                "phone"
            }
            else -> null
        }
        note("назад", listOf("итог" to (done ?: "exit"), "окно" to window.name, "звеньев" to chain().size))
        return done != null
    }

    /** Звено «откуда» — текущая точка, без черновых подокон. */
    private fun remember() {
        from.add(Point(window, chain().filterNot { it.transient }))
        while (from.size > LIMIT) from.removeAt(0)
    }

    companion object {
        /** Звеньев в цепочке — не больше (М18). */
        const val LIMIT = 20
    }
}

/**
 * Настройка «Переходы» (МП М5) — куда ведёт вход каждым способом: `shell.arrive.<код>` = `point` или `start`; нет
 * записи — по умолчанию способа (М3). Настраиваются панель перехода, переключатель окон, свайп и рейка.
 */
internal fun arriveFrom(stored: Map<String, String>): (Via) -> Arrive = { via ->
    when (stored[MainLayoutKeys.ARRIVE + via.code]) {
        Arrive.Point.code -> Arrive.Point
        Arrive.Start.code -> Arrive.Start
        else -> via.arrive
    }
}

/** Способы входа, которые меняет настройка «Переходы» (МП М5). */
internal val ARRIVE_SETTABLE = listOf(Via.Panel, Via.Switcher, Via.Swipe, Via.Rail)

/** Точка: окно и его цепочка подокон (МП М1). */
internal data class Point(val window: Window, val chain: List<Where>)

/** Куда приводит вход в окно: в точку окна или в начальное положение (МП М3). */
internal enum class Arrive(val code: String) { Point("point"), Start("start") }

/**
 * Способ перехода (МП М3, М15) — код латиницей для журнала. [arrive] — куда ведёт по умолчанию; [remembers] — пишет
 * ли переход в другое окно звено «откуда» (М7, М17).
 */
internal enum class Via(val code: String, val arrive: Arrive, val remembers: Boolean) {
    Open("open", Arrive.Point, false),
    Swipe("swipe", Arrive.Point, false),
    Rail("rail", Arrive.Point, false),
    Panel("panel", Arrive.Start, false),
    Switcher("switcher", Arrive.Start, false),
    HeaderNotice("header", Arrive.Start, true),
    SystemNotice("notice", Arrive.Start, true),

    /** По уведомлению внутри приложения (ПЛАН-(ВУ) §4): чат встаёт звеном поверх того, что открыто, — «назад» ведёт сюда же. */
    InApp("inapp", Arrive.Start, true),
    Link("link", Arrive.Point, true),
    Pointer("pointer", Arrive.Start, false),
    Call("call", Arrive.Point, true),

    /** «Свернуть» окна звонка нового вида (ПЛАН-(ЗН) ЗН2): «Телефон» с начала — на «Чатах». */
    Minimize("minimize", Arrive.Start, false),
}

/** Та же сущность — переписка той же, страница того же человека, любые настройки; остальное — по равенству. */
internal fun Where.sameAs(other: Where): Boolean = when (this) {
    is Where.Chat -> other is Where.Chat && other.chatId == chatId
    is Where.Person -> other is Where.Person && other.userId == userId
    is Where.Members -> other is Where.Members && other.groupId == groupId
    is Where.Subscribers -> other is Where.Subscribers && other.channelId == channelId && other.kind == kind
    is Where.NotifySettings -> other is Where.NotifySettings && other.id == id && other.kind == kind
    is Where.Access -> other is Where.Access && other.groupId == groupId
    is Where.Community -> other is Where.Community && other.communityId == communityId
    is Where.Showcase -> other is Where.Showcase && other.id == id && other.kind == kind
    is Where.Comments -> other is Where.Comments && other.channelId == channelId && other.postId == postId
    // Лента того же канала — то же звено, к какой бы записи её ни открыли («Найти», 2026-11-23), как у переписки.
    is Where.ChannelFeed -> other is Where.ChannelFeed && other.channelId == channelId
    is Where.PersonWall -> other is Where.PersonWall && other.userId == userId
    // Настройки — одно звено, что бы в них ни было открыто: пункт заменяет список и обратно, как до цепочек.
    is Where.Settings -> other is Where.Settings
    else -> this == other
}

/**
 * К какому сообщению открыто окно — переписка, лента канала или «Описание»; `null` — без перехода. Возврат к родителю с ним
 * заменяет родителя: иначе прежнее звено открылось бы там, где было, а не на сообщении.
 */
internal val Where.jump: Long?
    get() = when (this) {
        is Where.Chat -> jumpTo
        is Where.ChannelFeed -> jumpTo
        is Where.PersonWall -> jumpTo
        is Where.Showcase -> jumpTo
        else -> null
    }

/**
 * Черновое подокно — форма, а не место: новая переписка, новая группа, новый виртуальный аккаунт, привязка,
 * заверение, передача. В цепочке не держится (открытое поверх него его заменяет) и не хранится (МП М12).
 */
internal val Where.transient: Boolean
    get() = this == Where.New || this == Where.NewGroup || this == Where.NewVirtual ||
        this is Where.Link || this is Where.Certify || this is Where.Transfer || this is Where.LinkMissing

/**
 * Свайп между окнами внутри сущности (ПЛАН-(МП) М21, заказчик 2026-11-20): из открытой переписки, страницы, сообщества
 * палец переводит в соседнее окно, как из списка; цепочка окна остаётся, и свайп назад возвращает ту же сущность на том
 * же месте. Не у форм (управление, приглашение, настройки, черновые): там горизонталь у полей, и уход посреди правки
 * терял бы её.
 */
internal val Where.swipesWindows: Boolean
    get() = this is Where.Chat || this is Where.Thread || this is Where.Comments || this is Where.Person ||
        this is Where.Community || this is Where.ChannelFeed || this is Where.Showcase || this is Where.Voice ||
        this is Where.Members || this is Where.Subscribers || this is Where.EntityContent ||
        // «Ответы на ваши комментарии» (301) — список, как «Участники»; заказчик 2026-12-10: «не работает переключение
        // между окнами свайпом… в списке комментариев Ответы на ваши комментарии».
        this is Where.EntityReplies || this is Where.VoiceRooms

/** Чья это страница сущности (вкладка или подокно управления) — номер сущности; `null` — не страница. */
internal val Where.pageOf: String?
    get() = when (this) {
        is Where.Showcase -> id
        is Where.Members -> groupId
        is Where.Subscribers -> channelId
        is Where.EntityContent -> id
        is Where.ManageMessages -> id
        is Where.Manage -> id
        is Where.ManageMain -> id
        is Where.ManageComposition -> id
        is Where.ManageVoice -> id
        is Where.Roles -> id
        else -> null
    }

/** Что открыто в главной области. Вся навигация верхнего уровня — эти три случая. */
internal sealed interface Where {
    /** Ничего: на телефоне это список, на широком формате — пустая главная область. */
    data object Nothing : Where

    /** Подокно «новая переписка». */
    data object New : Where

    /**
     * Экран профиля: имя и ник (Д8).
     *
     * Отдельный экран, а не модалка: ник требует проверки занятости и показа ошибки,
     * аватар — загрузки картинки, и в модалке для этого тесно. Входа два и оба ведут
     * сюда: «Изменить» в переключении окон и «Профиль» в настройках.
     */
    data object Profile : Where

    /**
     * Своя страница «Я» (заказчик 2026-09-25): что известно о своём аккаунте, в том
     * числе что он временный. Правка профиля — кнопкой на ней, то есть [Profile].
     */
    data object SelfPage : Where

    /**
     * Подокно «новая группа».
     *
     * **Входа в него сейчас нет.** Чип «Группа» внизу списка переписок убран
     * 2026-09-03: в макете его нет, и появился он тогда, когда графического
     * интерфейса ещё не было. Подокно при этом собрано и работает; место входа —
     * каталог окна 2. Числится в `doc_mig/ИНТЕРФЕЙС/02-телефон/ФУНКЦИОНАЛ.md`,
     * раздел «нет входа», — иначе «сделано» неотличимо от «человек может этим
     * пользоваться».
     */
    data object NewGroup : Where

    /**
     * Подокно «участники группы».
     *
     * Открывается из окна переписки, а не из списка: состав — свойство открытой группы, и
     * попасть в него, не открыв её, значит спрашивать «чей состав».
     */
    data class Members(val groupId: String, val name: String?) : Where

    /**
     * Подписчики канала или сообщества (ПЛАН-(ВС) 16, СЦ19, СЦ23): команде — роли, «Исключить», «Забанить»; участнику —
     * только имена, если включено «Показывать участников». `channelId` — номер сущности вида `kind`.
     */
    data class Subscribers(val channelId: String, val title: String, val kind: String = "channel") : Where

    /** Подокно «Уведомления» страницы сущности (СЦ16): новое в сущности и сообщения от сущности мне. */
    data class NotifySettings(val kind: String, val id: String, val title: String) : Where

    /** Вкладка «Содержимое» (СЦ20): фото, видео, музыка, голосовые, файлы, ссылки — с этого устройства. */
    data class EntityContent(val kind: String, val id: String, val title: String) : Where

    /** «Найти» страницы (2026-11-23): по сообщениям сущности, что есть на этом телефоне, и по уровню 0. */
    data class EntitySearch(val kind: String, val id: String, val title: String) : Where

    /** «Управление → Сообщения» (СЦ18): суперсообщение и уровень 0 — написать, править, удалить. */
    data class ManageMessages(val kind: String, val id: String, val title: String) : Where

    /**
     * Переписка. Имя хранится здесь, потому что строка в списке появится позже — потоком. [jumpTo] —
     * открыли, чтобы перейти к этому сообщению (буфер переходов, ПЛАН-(БП)).
     */
    data class Chat(val chatId: String, val name: String?, val jumpTo: Long? = null) : Where

    /** Доступ к закрытым записям: просьбы и выдача. Открывается из состава группы. */
    data class Access(val groupId: String, val name: String?) : Where

    /**
     * Личная страница человека — **заглушка** (заказчик 2026-09-19).
     *
     * Хранится только идентификатор: имя, ник и номер берутся из справочника и книги —
     * там же, где их берут списки. Второе имя здесь разошлось бы с первым.
     *
     * Входа два, и оба — «нажали на человека»: аватар в книге и аватар с именем в шапке
     * переписки. Так в макете `страница-гостя.html`: «у строки две цели».
     */
    data class Person(val userId: String) : Where

    /** Подписчики своей Стены (ПЛАН-(ОЛ) §3.5): новые отмечены, «Убрать» и «Запретить». */
    data object WallFollowers : Where

    /** «Вся Стена» человека (ПЛАН-(ОЛ) §8) — подокно стилем ленты канала. */
    data class PersonWall(val userId: String, val title: String, val jumpTo: Long? = null) : Where

    /**
     * Страница сообщества: состав, описание, подписка (ПЛАН-(СО)-СООБЩЕСТВ С6).
     *
     * Хранится только идентификатор: название приезжает вместе со страницей, и держать
     * его здесь значило бы иметь два источника одного слова.
     */
    data class Community(val communityId: String) : Where

    /** Приглашение в сущность (ПЛАН-(СЦ) СЦ2): карточка в личной переписке → «Принять / Отказаться». */
    data class Invite(val inviteId: String) : Where

    /** Ссылка TIMA, за которой ничего нет, или не узнали — нет связи (ПЛАН-(СЦ) §1.21, 2026-12-09). Не хранится. */
    data class LinkMissing(val link: String, val offline: Boolean) : Where

    /** Передача владения сущностью (ПЛАН-(СЦ) §6.4, СЦ11): владельцу — «Передать», принимающему — «Принять». */
    data class Ownership(val kind: String, val id: String, val title: String) : Where

    /** Вкладка «Управление» страницы сущности (ПЛАН-(СЦ) СЦ5): разделы по роли. */
    data class Manage(val kind: String, val id: String, val title: String) : Where

    /** «Управление → Основное» (СЦ5): название и «секретная». */
    data class ManageMain(val kind: String, val id: String, val title: String) : Where

    /**
     * Лента «сущность — человек» (ПЛАН-(СЦ) §1.9, СЦ15): [userId] пусто — моя лента с сущностью; иначе — лента
     * сущности с этим человеком, глазами команды.
     */
    data class Thread(val kind: String, val id: String, val title: String, val userId: String = "") : Where

    /** «Управление → Обращения» (СЦ15). */
    data class Appeals(val kind: String, val id: String, val title: String) : Where

    /** «Управление → Роли»: журнал ролей (ПЛАН-(СЦ) СЦ6). */
    data class Roles(val kind: String, val id: String, val title: String) : Where

    /** Лента канала (ПЛАН-(СЦ) СЦ3): строка канала в Социуме ведёт сюда. */
    data class ChannelFeed(val channelId: String, val title: String, val jumpTo: Long? = null) : Where

    /** Звуковой чат сообщества (ПЛАН-(СЦ) СЦ7). */
    data class Voice(val roomId: String, val title: String, val communityId: String) : Where

    /**
     * Окно «Описание» — сообщения уровня 0 группы, канала, сообщества (ПЛАН-(ЗО) ЗО4). Открывается
     * аватаром в разделах и текстом шапки; забирается при каждом открытии и нигде не хранится.
     */
    data class Showcase(val kind: String, val id: String, val title: String, val jumpTo: Long? = null) : Where

    /**
     * Разговор под записью (ADR-0024).
     *
     * Адрес — канал и запись в нём: страница человека тоже канал, поэтому одного вида
     * достаточно и для ленты, и для канала.
     */
    /**
     * Комментарии записи канала; [kind] `group` или `community` — комментарии к сообщению уровня 0 («Описание», ПЛАН-(СЦ)
     * §1.18, 11): тогда [channelId] — номер сущности, [postId] — номер сообщения, а сверху — само сообщение и оценка.
     */
    data class Comments(
        val channelId: String,
        val postId: Long,
        val kind: String = "channel",
        val fromShowcase: Boolean = false,
        /** К этому комментарию (2026-12-09, «как по указателю»): раскрыть вложение [focusThread], прокрутить, подсветить. */
        val focus: Long? = null,
        val focusThread: Long = 0,
    ) : Where

    /** Ответы на мои комментарии в одной сущности (2026-12-09): из «Общение → Ответы», строка на сущность. */
    data class EntityReplies(val kind: String, val id: String, val title: String) : Where

    /** Звуковые чаты сообщества списком (2026-12-10, 3а — отдельным окном): нажатие на закрепление папки. */
    data class VoiceRooms(val communityId: String, val title: String) : Where

    /** «Управление → Состав» сообщества (2026-12-10): внести, вынуть, порядок папки. */
    data class ManageComposition(val id: String, val title: String) : Where

    /** «Управление → Звуковые чаты» сообщества (2026-12-10): создать, настройки. */
    data class ManageVoice(val id: String, val title: String) : Where

    /**
     * Подтверждение привязки нового устройства.
     *
     * Приходит **снаружи**: человек навёл штатную камеру на код, та увидела `tima://link/…`
     * и открыла нас. Своего сканера у нас поэтому нет вовсе — и не нужно: чужой уже стоит
     * на каждом телефоне, а свой потребовал бы доступа к камере и объяснений, зачем он.
     */
    data class Link(val code: String) : Where

    /** Заверить устройство по отсканированному коду (Р32). */
    data class Certify(val code: String) : Where

    /**
     * Настройки: подокно с вкладками.
     *
     * Раньше «⚙» вело прямо в список устройств — тогда это было честно, потому что из
     * всех разделов существовал ровно один. Разделов стало три, и дверь снова одна.
     *
     * Вкладка хранится в состоянии, а не внутри подокна: человек, ушедший из настроек в
     * привязку устройства и вернувшийся назад, обязан вернуться на ту же вкладку, а не в
     * начало.
     */
    data class Settings(val item: SettingsItem? = null) : Where

    /**
     * Заведение виртуального аккаунта (ПЛАН-(Д)-КОНТАКТОВ.md, Д11).
     *
     * Открывается из переключения окон — оттуда же, где виден список аккаунтов. Это не
     * настройка: человек заводит второго себя, и место этому там, где он этих себя
     * выбирает.
     */
    data object NewVirtual : Where

    /**
     * Передача виртуального аккаунта (ПЛАН-(Д)-КОНТАКТОВ.md, Д12).
     *
     * @param virtualUserId кого передаём. `null` — мы принимающая сторона: принимающий
     *   не знает идентификатора до предъявления кода, и знать не должен.
     * @param brought код, принесённый снаружи: человек навёл штатную камеру на QR, та
     *   увидела `tima://transfer/…` и открыла нас. Пусто — пришли из настроек и код
     *   впишут руками.
     */
    data class Transfer(val virtualUserId: String?, val brought: String = "") : Where
}

/**
 * Код открытого подокна для журнала — латиницей, один на любом языке (заказчик
 * 2026-09-27). Что значит каждый — `doc_mig/ЖУРНАЛ-И-ОТЛАДКА/РЕЕСТР.md`, «Экраны».
 *
 * До 2026-09-27 здесь стояли русские названия: «настройки: Разрешения», «переписка».
 * Код не меняется от языка и от правки надписи, и отчёт находится поиском всегда.
 *
 * **Без идентификаторов.** `chat`, а не `chat:7f3a…`: читающему нужно знать, что человек
 * открыл переписку, а не какую, — идентификатор чужого разговора в хранилище отчётов не
 * нужен никому. Так же у страницы, группы, комментариев.
 */
internal fun whereCode(where: Where): String = when (where) {
    Where.Nothing -> "list"
    Where.New -> "chat.new"
    Where.Profile -> "profile"
    Where.SelfPage -> "page.self"
    Where.NewGroup -> "group.new"
    Where.NewVirtual -> "virtual.new"
    is Where.Members -> "group.members"
    is Where.Subscribers -> if (where.kind == "community") "community.subscribers" else "channel.subscribers"
    is Where.NotifySettings -> "entity.notify"
    is Where.EntityContent -> "entity.content"
    is Where.EntitySearch -> "entity.search"
    is Where.ManageMessages -> "manage.messages"
    is Where.Chat -> "chat"
    is Where.Person -> "page.person"
    Where.WallFollowers -> "wall.followers"
    is Where.PersonWall -> "page.person.wall"
    is Where.Access -> "group.access"
    is Where.Comments -> "comments"
    is Where.Community -> "community"
    is Where.Invite -> "invite"
    is Where.LinkMissing -> "link.missing"
    is Where.EntityReplies -> "answers.entity"
    is Where.VoiceRooms -> "community.voice"
    is Where.ManageComposition -> "manage.composition"
    is Where.ManageVoice -> "manage.voice"
    is Where.Ownership -> "ownership"
    is Where.Manage -> "manage"
    is Where.ManageMain -> "manage.main"
    is Where.Thread -> "thread"
    is Where.Appeals -> "appeals"
    is Where.Roles -> "manage.roles"
    is Where.ChannelFeed -> "channel.feed"
    is Where.Voice -> "voice"
    is Where.Showcase -> "showcase"
    is Where.Link -> "link.confirm"
    is Where.Certify -> "device.certify"
    is Where.Transfer -> if (where.virtualUserId == null) "account.take" else "account.give"
    // Пункт настроек — именем перечня: оно и есть ключ навигации, и латиницей.
    is Where.Settings -> "settings" + (where.item?.let { "." + it.name.lowercase() } ?: "")
}

/**
 * Хранение цепочек (ПЛАН-(МП) М6, М19): цепочки окон и «откуда» строкой в настройках аккаунта. Черновые подокна и
 * подокна со вложенным кодом (привязка, заверение, передача) не хранятся; неизвестное при чтении пропускается.
 * Поля — через знак 0x1F, звенья — через 0x1E, строки — переводом строки: в именах их не бывает.
 */
internal object NavStore {
    private const val FIELD = '\u001F'
    private const val LINK = '\u001E'

    fun encode(chains: Map<Window, List<Where>>, origins: List<Point>): String = buildString {
        for ((w, chain) in chains) {
            val links = chain.mapNotNull(::code)
            if (links.isNotEmpty()) append("w").append(FIELD).append(w.name).append(FIELD).append(links.joinToString(LINK.toString())).append('\n')
        }
        for (p in origins) {
            append("o").append(FIELD).append(p.window.name).append(FIELD).append(p.chain.mapNotNull(::code).joinToString(LINK.toString())).append('\n')
        }
    }

    fun decode(text: String): Pair<Map<Window, List<Where>>, List<Point>> {
        val chains = mutableMapOf<Window, List<Where>>()
        val origins = mutableListOf<Point>()
        for (line in text.lineSequence()) {
            val parts = line.split(FIELD, limit = 3)
            if (parts.size < 2) continue
            val window = Window.entries.firstOrNull { it.name == parts[1] } ?: continue
            val chain = parts.getOrNull(2).orEmpty().split(LINK).filter { it.isNotEmpty() }.mapNotNull(::where)
            when (parts[0]) {
                "w" -> chains[window] = chain
                "o" -> origins += Point(window, chain)
            }
        }
        return chains to origins
    }

    private fun code(w: Where): String? {
        val f = FIELD.toString()
        return when (w) {
            is Where.Chat -> listOf("chat", w.chatId, w.name.orEmpty()).joinToString(f)
            is Where.Person -> listOf("person", w.userId).joinToString(f)
            is Where.Community -> listOf("community", w.communityId).joinToString(f)
            is Where.Invite -> listOf("invite", w.inviteId).joinToString(f)
            is Where.Ownership -> listOf("ownership", w.kind, w.id, w.title).joinToString(f)
            is Where.Manage -> listOf("manage", w.kind, w.id, w.title).joinToString(f)
            is Where.ManageMain -> listOf("manage.main", w.kind, w.id, w.title).joinToString(f)
            is Where.ManageComposition -> listOf("manage.composition", w.id, w.title).joinToString(f)
            is Where.ManageVoice -> listOf("manage.voice", w.id, w.title).joinToString(f)
            is Where.VoiceRooms -> listOf("community.voice", w.communityId, w.title).joinToString(f)
            is Where.Thread -> listOf("thread", w.kind, w.id, w.title, w.userId).joinToString(f)
            is Where.Appeals -> listOf("appeals", w.kind, w.id, w.title).joinToString(f)
            is Where.Roles -> listOf("manage.roles", w.kind, w.id, w.title).joinToString(f)
            is Where.ChannelFeed -> listOf("channel.feed", w.channelId, w.title).joinToString(f)
            is Where.Voice -> listOf("voice", w.roomId, w.title, w.communityId).joinToString(f)
            is Where.Members -> listOf("members", w.groupId, w.name.orEmpty()).joinToString(f)
            is Where.Subscribers -> listOf("subscribers", w.channelId, w.title, w.kind).joinToString(f)
            is Where.NotifySettings -> listOf("entity.notify", w.kind, w.id, w.title).joinToString(f)
            is Where.EntityContent -> listOf("entity.content", w.kind, w.id, w.title).joinToString(f)
            is Where.EntitySearch -> listOf("entity.search", w.kind, w.id, w.title).joinToString(f)
            is Where.ManageMessages -> listOf("manage.messages", w.kind, w.id, w.title).joinToString(f)
            is Where.Access -> listOf("access", w.groupId, w.name.orEmpty()).joinToString(f)
            is Where.Showcase -> listOf("showcase", w.kind, w.id, w.title).joinToString(f)
            is Where.Comments -> listOf("comments", w.channelId, w.postId.toString()).joinToString(f)
            is Where.Settings -> listOf("settings", w.item?.name.orEmpty()).joinToString(f)
            Where.Profile -> "profile"
            Where.SelfPage -> "self"
            else -> null
        }
    }

    private fun where(code: String): Where? {
        val p = code.split(FIELD)
        fun at(i: Int) = p.getOrNull(i).orEmpty()
        return when (p[0]) {
            "chat" -> Where.Chat(at(1), at(2).ifEmpty { null })
            "person" -> Where.Person(at(1))
            "community" -> Where.Community(at(1))
            "invite" -> Where.Invite(at(1))
            "ownership" -> Where.Ownership(at(1), at(2), at(3))
            "manage" -> Where.Manage(at(1), at(2), at(3))
            "manage.main" -> Where.ManageMain(at(1), at(2), at(3))
            "manage.composition" -> Where.ManageComposition(at(1), at(2))
            "manage.voice" -> Where.ManageVoice(at(1), at(2))
            "community.voice" -> Where.VoiceRooms(at(1), at(2))
            "thread" -> Where.Thread(at(1), at(2), at(3), at(4))
            "appeals" -> Where.Appeals(at(1), at(2), at(3))
            "manage.roles" -> Where.Roles(at(1), at(2), at(3))
            "channel.feed" -> Where.ChannelFeed(at(1), at(2))
            "voice" -> Where.Voice(at(1), at(2), at(3))
            "members" -> Where.Members(at(1), at(2).ifEmpty { null })
            "subscribers" -> Where.Subscribers(at(1), at(2), at(3).ifEmpty { "channel" })
            "entity.notify" -> Where.NotifySettings(at(1), at(2), at(3))
            "entity.content" -> Where.EntityContent(at(1), at(2), at(3))
            "entity.search" -> Where.EntitySearch(at(1), at(2), at(3))
            "manage.messages" -> Where.ManageMessages(at(1), at(2), at(3))
            "access" -> Where.Access(at(1), at(2).ifEmpty { null })
            "showcase" -> Where.Showcase(at(1), at(2), at(3))
            "comments" -> at(2).toLongOrNull()?.let { Where.Comments(at(1), it) }
            "settings" -> Where.Settings(SettingsItem.entries.firstOrNull { it.name == at(1) })
            "profile" -> Where.Profile
            "self" -> Where.SelfPage
            else -> null
        }
    }
}

/**
 * Звонка нет, а открыто его окно — уйти туда, откуда пришли. Следит за состоянием, а не за перерисовкой: спрятанное в трей окно
 * ПК не перерисовывается, а звонки в нём начинаются и кончаются.
 */
internal suspend fun leaveEndedCall(navigator: Navigator, active: () -> Boolean) {
    androidx.compose.runtime.snapshotFlow { !active() && navigator.window == Window.Call }.collect { if (it) navigator.leaveCall() }
}
