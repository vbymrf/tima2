package io.tima.domain.chat

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Вид пришедшего — от него ярлычок: конверт, трубка, пузырь (ПЛАН-(ВУ), ВУ-В1 — 1б), люди — ответ или упоминание в группе. */
enum class InAppKind { Message, Missed, Reply, Group }

/** Куда ведёт нажатие (ПЛАН-(ВУ) §4). */
sealed interface InAppTarget {
    data class Chat(val chatId: String, val messageId: Long) : InAppTarget
    data object Calls : InAppTarget
    data class Comment(val kind: String, val entityId: String, val postId: Long, val commentId: Long, val thread: Long) : InAppTarget
    data class Thread(val kind: String, val entityId: String, val title: String) : InAppTarget

    /** Переписка группы у этого сообщения (ПЛАН-(УО) §5). */
    data class Group(val groupId: String, val messageId: Long, val title: String?) : InAppTarget
}

/**
 * Одно пришедшее — то, что показывает карточка.
 *
 * @param key что именно: переписка и номер, звонок, комментарий. По нему узнаётся повтор и убирается удалённое.
 * @param chat что закрывает «не показывать этот чат».
 * @param who от кого — один ли это человек: тогда на эмблеме его фото.
 * @param place где ответили: «Новости района». У личного — `null`.
 * @param text само сообщение; `null` — текста нет (пропущенный, ответ с зашифрованным телом).
 * @param atMs когда принял сервер: пришедшее, пока окна на экране не было, внутри не показывается.
 * @param seenAt места, где само это открыто: своя переписка, своё обсуждение. Окон здесь нет — строка в списке «Чатов» ещё
 *   не открытое сообщение, и уведомление в «Телефоне» показывается, как везде (заказчик 2026-12-18).
 */
data class InAppNotice(
    val key: String,
    val kind: InAppKind,
    val chat: String,
    val who: String,
    val name: String,
    val atMs: Long,
    val target: InAppTarget,
    val seenAt: Set<String>,
    val text: String? = null,
    val place: String? = null,
    /** Не ответ мне, а новое в ветке комментариев, где я писал (ПЛАН-(КВ), решение 34). */
    val branch: Boolean = false,
)

/** Что делать с новым после того, как уведомление закрыли (решения 10, 11). 10 секунд тишины — всегда. */
enum class InAppAfter(val wire: String) {
    Ten("ten"),
    Chat("chat"),
    App("app"),
    ;

    companion object {
        fun of(wire: String?): InAppAfter = entries.firstOrNull { it.wire == wire } ?: Ten
    }
}

/**
 * Как уведомление выглядит в чатах и комментариях (заказчик 2026-12-18): одним аватаром в шапке или блоком под ней в одну или
 * две строки. Во всех остальных местах — всегда аватаром.
 */
enum class InAppLook(val wire: String) {
    Face("0"),
    One("1"),
    Two("2"),
    ;

    companion object {
        fun of(wire: String?): InAppLook = entries.firstOrNull { it.wire == wire } ?: Two
    }
}

/** Настройки — «Уведомления → Показывать уведомления» (ПЛАН-(ВУ) §5). У каждого устройства свои. */
data class InAppSettings(
    val on: Boolean = true,
    val look: InAppLook = InAppLook.Two,
    val showText: Boolean = true,
    val replies: Boolean = false,
    /** «Группы»: только ответ мне или упоминание, по умолчанию — нет (ПЛАН-(УО) §5). */
    val groups: Boolean = false,
    /** Снимает только крестик или смахивание: ни переход, ни прочтение, ни уход из приложения (заказчик 2026-12-18). */
    val hold: Boolean = false,
    val after: InAppAfter = InAppAfter.Ten,
)

/** Показанное — и когда показали: от этого считаются 2 секунды при переходе. */
data class InAppShown(val notice: InAppNotice, val shownAtMs: Long)

/** Каким был переход: открыли что-то, по нажатию на уведомление, назад, другое окно или вкладка. */
enum class InAppMove { Other, Entry, Back, Switch }

/** Что сделали с пришедшим — слово для журнала. */
enum class InAppOutcome(val word: String) {
    Shown("показано"),
    Waiting("ждёт"),
    Off("выключено в настройках"),
    Away("окно не на экране"),
    Outside("пришло, пока окна не было"),
    Visible("видно и так"),
    Muted("закрыто до следующего открытия"),
    Repeat("повтор"),
}

/**
 * Состояние уведомлений внутри приложения — целиком, чтобы карточка рисовалась из одного значения.
 *
 * @param waiting пришло, пока шли 10 секунд тишины или был занят экран: ещё не показывали.
 */
data class InAppState(
    val shown: List<InAppShown> = emptyList(),
    val waiting: List<InAppNotice> = emptyList(),
    val open: Boolean = false,
    val active: Boolean = false,
    val busy: Boolean = false,
    val banUntilMs: Long = 0,
    val spinUntilMs: Long = 0,
    val visibleSinceMs: Long = 0,
    val mutedAll: Boolean = false,
    val muted: Set<String> = emptySet(),
    val place: Set<String> = emptySet(),
) {
    /**
     * Что показывать на этом месте: без того, что здесь открыто. В [shown] оно остаётся, если в переписку попали свайпом или
     * «назад» либо снимает один крестик: вышли, не прочитав, — её сообщения снова в списке.
     */
    val here: List<InAppShown> get() = shown.filterNot { it.notice.visibleAt(place) }

    /** Всё, что показываем, — от одного человека: на эмблеме его фото (решение 6). */
    val onlyFrom: String? get() = here.map { it.notice.who }.distinct().singleOrNull()
}

internal fun InAppNotice.visibleAt(place: Set<String>) = seenAt.any { it in place }

/**
 * Уведомления внутри приложения — ПЛАН-(ВУ) §3 (заказчик 2026-12-17).
 *
 * **Дополнение, а не замена** (решение 1): журнал уведомлений, шторка, числа и «прочитано» живут своей жизнью в
 * `Notices`. Закрыли карточку — сообщение остаётся непрочитанным.
 *
 * Часы приходят снаружи, экрана здесь нет — правила проверяются тестом построчно. Состояние меняется сравнением с
 * обменом: сообщения приходят из приёмника, нажатия — с экрана, и ждать друг друга им нечего.
 *
 * @param now часы телефона: ими меряется всё своё — секунды показа, запрет, «окно на экране с…».
 * @param skew «сервер минус телефон», поправка на сейчас. Нужна одному сравнению: время сообщения — серверное. Записывать
 *   «окно на экране с…» сразу по серверу нельзя: после запуска поправка ещё неизвестна, и у телефона, который спешит, первые
 *   минуты всё пришедшее считалось бы пришедшим без окна (Samsung спешил на 1 мин 32 с, 2026-12-18).
 */
class InAppNotices(
    private val settings: () -> InAppSettings = { InAppSettings() },
    private val skew: () -> Long = { 0 },
    val now: () -> Long,
) {
    private val _state = MutableStateFlow(InAppState())
    val state: StateFlow<InAppState> = _state.asStateFlow()

    /** Включены ли вообще. */
    val on: Boolean get() = settings().on

    /** Показываются ли ответы и упоминания в группах. */
    val groupsOn: Boolean get() = settings().run { on && groups }

    /** Пришло. Заблокированных, отключённое и «Не беспокоить» отсеивает `Notices` — сюда они не доходят. */
    fun arrive(n: InAppNotice): InAppOutcome = change { s ->
        val at = now()
        val set = settings()
        when {
            !set.on || (n.kind == InAppKind.Reply && !set.replies) || (n.kind == InAppKind.Group && !set.groups) -> s to InAppOutcome.Off
            !s.active -> s to InAppOutcome.Away
            n.atMs in 1 until s.visibleSinceMs + skew() - SKEW_ERROR_MS -> s to InAppOutcome.Outside
            s.shown.any { it.notice.key == n.key } || s.waiting.any { it.key == n.key } -> s to InAppOutcome.Repeat
            n.visibleAt(s.place) -> s to InAppOutcome.Visible
            s.mutedAll || n.chat in s.muted -> s to InAppOutcome.Muted
            s.busy || at < s.banUntilMs -> s.copy(waiting = s.waiting + n) to InAppOutcome.Waiting
            else -> s.show(listOf(n), at) to InAppOutcome.Shown
        }
    }

    /** Кончились 10 секунд или освободился экран — показать то, что ждало. @return сколько показали. */
    fun tick(): Int = change { s ->
        val at = now()
        if (s.waiting.isEmpty() || s.busy || !s.active || at < s.banUntilMs) s to 0
        else s.copy(waiting = emptyList()).show(s.waiting, at) to s.waiting.size
    }

    /**
     * Перешли на новое место. [place] — его ключи: окно `window:phone`, чат `chat:<номер>`, комментарии…
     *
     * **Снимает только вход в переписку или сущность** ([entity], [InAppMove.Other]) — показанное раньше чем за 2 секунды до
     * него; свежее едет с нами, а ждущее не гаснет: его ещё не видели. Другое окно, вкладка, звонок, настройки, «назад» и
     * переход по самому уведомлению не снимают ничего (заказчик 2026-12-18; до него гасил любой переход).
     *
     * Своё уходит, только если переписку открыли сами — выбрали или пришли по уведомлению. Свайп окон и «назад» могут
     * привести в неё мимоходом: тогда своё здесь не показывается ([InAppState.here]), но снимет его прочтение ([read]), а не
     * переход. С [InAppSettings.hold] не уходит ничего.
     */
    fun moved(place: Set<String>, how: InAppMove, entity: Boolean) {
        change { s ->
            if (place == s.place) return@change s to Unit
            val at = now()
            val clears = entity && how == InAppMove.Other
            val chosen = how == InAppMove.Other || how == InAppMove.Entry
            s.copy(
                place = place,
                shown = if (settings().hold) s.shown
                else s.shown.filter { (n, shownAt) -> !(chosen && n.visibleAt(place)) && (!clears || at - shownAt < FRESH_MS) },
                waiting = if (chosen) s.waiting.filterNot { it.visibleAt(place) } else s.waiting,
                open = false,
                // Открыли сам чат — «не показывать этот чат» своё отслужило.
                muted = s.muted - place,
            ) to Unit
        }
    }

    /** Нажали на уведомление: это одно уходит из списка, остальные остаются. */
    fun taken(key: String) = seen { it.key == key }

    /** Эмблема: раскрыть список или свернуть. */
    fun toggle() = change { s -> s.copy(open = !s.open && s.here.isNotEmpty()) to Unit }

    fun fold() = change { s -> s.copy(open = false) to Unit }

    /** Крестик или смахнули (решения 9–11). Сообщения остаются непрочитанными. */
    fun close() = change { s ->
        s.copy(
            shown = emptyList(),
            open = false,
            banUntilMs = now() + BAN_MS,
            mutedAll = s.mutedAll || settings().after == InAppAfter.App,
            muted = if (settings().after == InAppAfter.Chat) s.muted + s.shown.map { it.notice.chat } else s.muted,
        ) to Unit
    }

    /**
     * Окно показалось или ушло (решение 16). Ушло — гаснет всё, и показанное, и ждущее, — кроме [InAppSettings.hold];
     * вернулось — это «следующее открытие приложения», запреты сняты.
     */
    fun visible(on: Boolean) = change { s ->
        when {
            on == s.active -> s
            on -> s.copy(active = true, visibleSinceMs = now(), mutedAll = false, muted = emptySet(), banUntilMs = 0)
            settings().hold -> s.copy(active = false, open = false)
            else -> s.copy(active = false, shown = emptyList(), waiting = emptyList(), open = false)
        } to Unit
    }

    /** Экран занят целиком: звонок, фото, видео, запись голосового, замок, подокно поверх (решение 14). */
    fun busy(on: Boolean) = change { s -> (if (on == s.busy) s else s.copy(busy = on, open = s.open && !on)) to Unit }

    /** Чат прочитан — здесь или на другом устройстве, по нынешнему обмену отметками. */
    fun read(chat: String) = seen { it.chat == chat }

    /** Сообщение удалено автором: показывать больше нечего, настройка «только крестиком» его не держит. */
    fun gone(key: String) = removeIf { it.key == key }

    /** Пропущенные просмотрены: все — открыли «Звонки»; один — на другом устройстве. */
    fun missedSeen(key: String? = null) = seen { it.kind == InAppKind.Missed && (key == null || it.key == key) }

    /** Сообщение поправили: меняется текст, дуга не бежит. */
    fun edited(key: String, text: String?) = change { s ->
        fun InAppNotice.fixed() = if (key == this.key) copy(text = text) else this
        s.copy(shown = s.shown.map { it.copy(notice = it.notice.fixed()) }, waiting = s.waiting.map { it.fixed() }) to Unit
    }

    /** Увидено — снять. [InAppSettings.hold] держит показанное и после этого; ждущее, которое уже увидели, показывать незачем. */
    private fun seen(out: (InAppNotice) -> Boolean) {
        if (settings().hold) change { s -> s.copy(waiting = s.waiting.filterNot(out), open = false) to Unit } else removeIf(out)
    }

    private fun removeIf(out: (InAppNotice) -> Boolean) = change { s ->
        val shown = s.shown.filterNot { out(it.notice) }
        s.copy(shown = shown, waiting = s.waiting.filterNot(out), open = s.open && shown.isNotEmpty()) to Unit
    }

    private fun InAppState.show(list: List<InAppNotice>, at: Long) =
        copy(shown = shown + list.map { InAppShown(it, at) }, spinUntilMs = at + SPIN_MS)

    private inline fun <R> change(step: (InAppState) -> Pair<InAppState, R>): R {
        while (true) {
            val before = _state.value
            val (after, result) = step(before)
            if (_state.compareAndSet(before, after)) return result
        }
    }

    companion object {
        /** Поправка часов считается по заголовку с точностью до секунды — на столько ей и не верим. */
        const val SKEW_ERROR_MS = 2_000L

        /** Моложе этого пришедшее переезжает вместе с переходом. */
        const val FRESH_MS = 2_000L

        /** После закрытия новое не показываем столько. */
        const val BAN_MS = 10_000L

        /** Столько дуга бежит после каждого нового. */
        const val SPIN_MS = 5_000L

        fun chatKey(chatId: String) = "chat:$chatId"
        fun windowKey(code: String) = "window:$code"
        fun messageKey(chatId: String, messageId: Long) = "$chatId/$messageId"
    }
}
