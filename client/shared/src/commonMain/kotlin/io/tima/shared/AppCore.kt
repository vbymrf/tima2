package io.tima.shared

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import io.tima.core.diag.Journal
import io.tima.core.diag.LogCode
import io.tima.domain.account.Session
import io.tima.domain.chat.ChatPerson
import io.tima.feature.shell.Window
import kotlinx.coroutines.CoroutineScope

/**
 * **Имена ядра** — то, чем пользуется почти каждая часть корня (ПЛАН-(РК) §3).
 *
 * ── ЗАЧЕМ ИНТЕРФЕЙС, А НЕ ПРОСТО КЛАСС ──────────────────────────────────────
 *
 * Держатель темы берёт эти имена делегированием — `: CoreNames by core`. Тогда код, перенесённый
 * из `App` в держатель или в его эффекты и листы, читает `network`, `scope`, `where` ровно так
 * же, как читал их там: перенос остаётся переносом, а не переписыванием строка за строкой.
 *
 * ── ЧТО СЮДА НЕ КЛАДЁТСЯ ────────────────────────────────────────────────────
 *
 * Состояние тем. В `App` было 296 имён, видимых всем шестидесяти окнам, подокнам и листам, а
 * четырём и более из них нужны были только тридцать пять (беда
 * `doc_mig/БЕДЫ/2026-12-31-корень-упёрся-в-предел-метода.md`). Ядро — эти немногие. Положить
 * сюда держатель темы — значит снова завести объект, который знает всё.
 */
internal interface CoreNames {
    /** Собранные службы сеанса: сеть, окружение, приёмник, уведомления. */
    val assembled: Assembled
    val platform: Platform

    /** Область корутин корня: живёт, пока жив `App`. */
    val scope: CoroutineScope

    /** Переходы: где человек, цепочки окон, «назад». */
    val navigator: Navigator

    /** Люди за идентификаторами — одно место на книгу, реплики и состав. */
    val people: People

    /** Карточки людей и их цвета в группах; подписку держит ядро, читает тот, кому нужно. */
    val peopleCards: Map<String, ChatPerson>
    val peopleHues: Map<String, Map<String, Int>>

    val environment: Environment
    val network: Network
    val session: Session

    /** Что открыто поверх окна — то же, что `navigator.where`; запись открывает и закрывает звено. */
    var where: Where

    /** Окно, в котором человек, — то же, что `navigator.window`. */
    var window: Window

    /** Показать окно звонка. Откуда ушли — запоминается: конец звонка вернёт туда (ПЛАН-(МП) М1). */
    fun showCall()
}

/**
 * **Общее ядро корня** — один явный объект вместо десятка переменных, которые раньше брало из
 * `App` всё подряд (ПЛАН-(РК) РК1, решение заказчика 2026-12-31 «1б»).
 *
 * Создаётся в `App` один раз и живёт вместе с ней. Держатели тем получают его в конструктор,
 * маршруты подокон — получателем.
 */
@Stable
internal class AppCore(
    override val assembled: Assembled,
    override val platform: Platform,
    override val scope: CoroutineScope,
    override val navigator: Navigator,
    override val people: People,
) : CoreNames {
    override val environment: Environment get() = assembled.environment
    override val network: Network get() = assembled.network
    override val session: Session get() = assembled.session

    /** Настройки, какими они были до первого кадра: вид и место встают сразу, а не кадром позже. */
    val settingsAtStart: Map<String, String> = assembled.environment.firstFrameSettings()

    private val peopleCardsWarm = Warm(people.cards)
    override val peopleCards: Map<String, ChatPerson> get() = peopleCardsWarm.value
    private val peopleHuesWarm = Warm(people.hues)
    override val peopleHues: Map<String, Map<String, Int>> get() = peopleHuesWarm.value

    /** Держать подписки ядра — зовётся в `App` сразу после создания. */
    @Composable
    fun hold() {
        peopleCardsWarm.hold()
        peopleHuesWarm.hold()
    }

    override var where: Where
        get() = navigator.where
        set(value) {
            navigator.where = value
        }

    override var window: Window
        get() = navigator.window
        set(value) {
            navigator.window = value
        }

    override fun showCall() {
        navigator.toCall()
    }
}

/** Загрузчик картинок получает хранилище сеанса; штамп отправителя из событий обновляет карточки людей. */
@Composable
internal fun AppCore.PeopleJobs() {
    // Загрузчику картинок — хранилище этой сессии: аватары по номеру файла (ПЛАН-(ЗК) ЗК3).
    val pictureSource = LocalPictureSource.current
    SideEffect {
        pictureSource?.media = network.media
        pictureSource?.links = network.links
        // Своя папка — первой (Решения §6): фото вне пузыря у почтальона живёт недолго.
        pictureSource?.local = { id -> assembled.receiver.postman.local(id) }
        pictureSource?.keep = { id, sealed -> assembled.receiver.postman.keepSeen(id, sealed) }
    }
    // Штамп отправителя из каждого события о сообщении (сервер 0052/0053): счётчик профиля
    // и цвет в группе. Карточка переспрашивается только при разнице счётчика.
    LaunchedEffect(assembled) {
        assembled.senderStamps.collect { people.stamp(it.userId, it.profileRev, it.groupId, it.hue) }
    }
}

/**
 * Ядро корня: создаётся один раз на собранное окружение и живёт вместе с `App`.
 *
 * Куда человек перешёл и в каком окне — в [Navigator] (ПЛАН-(РФ) РФ1). Окно начинается с «Телефона» и хранится
 * у процесса ([CallKeep]), а не в окне: Android пересоздаёт окно сам (Redmi 2026-09-30), и открытое окно 0 или 6
 * не должно пропадать вместе с ним. Перенесено из начала `App` дословно (ПЛАН-(РК) РК9).
 */
@Composable
internal fun rememberAppCore(assembled: Assembled, platform: Platform): AppCore {
    val environment = assembled.environment
    val network = assembled.network
    val session = assembled.session
    val scope = rememberCoroutineScope()
    // Куда человек перешёл и в каком окне — в [Navigator] (ПЛАН-(РФ) РФ1): здесь только чтение и запись через него.
    // Окно начинается с «Телефона» и хранится у процесса ([CallKeep]), а не в окне: Android пересоздаёт окно сам
    // (Redmi 2026-09-30), и открытое окно 0 или 6 не должно пропадать вместе с ним.
    val windowState = remember(session.deviceId) { CallKeep.window(session.deviceId) }
    val navigator = remember(windowState) {
        Navigator(windowState) { what, details -> Journal.note(LogCode.NAV, what, *details.toTypedArray()) }
    }
    // Люди за идентификаторами — одно место на книгу, реплики и состав (2026-09-18).
    val people = remember(assembled) { People(network.directory, environment.bookStorage, scope, network.media) }
    // Общее ядро (ПЛАН-(РК) РК1): службы, платформа, область корутин, переходы и люди одним объектом. Его
    // получают держатели тем и маршруты подокон — вместо десятка переменных `App` каждому.
    val core = remember(assembled, platform, scope, navigator, people) {
        AppCore(assembled, platform, scope, navigator, people)
    }
    core.hold()
    return core
}
