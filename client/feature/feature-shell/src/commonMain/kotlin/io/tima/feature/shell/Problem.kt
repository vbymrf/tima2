package io.tima.feature.shell

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import io.tima.core.words.CurrentWords
import io.tima.core.words.ProblemWords
import io.tima.core.ui.words
import io.tima.core.words.Words
import io.tima.core.ui.Tima
import io.tima.core.words.RussianWords
import io.tima.core.ui.Alarm
import io.tima.core.ui.Button
import io.tima.core.ui.ButtonKind
import io.tima.core.ui.Caption
import io.tima.core.ui.Field
import io.tima.core.ui.Secondary
import io.tima.core.ui.Tertiary
import io.tima.core.ui.TimaSpacing
import io.tima.core.ui.TimaType
import io.tima.core.ui.Trouble
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Откуда человек ушёл в настройки (ПЛАН-(Б)-ОТЛАДКИ.md, Б2).
 *
 * **Запоминается в момент перехода, а не в момент отправки.** Пока человек пишет текст, он
 * успевает полистать настройки — и «текущее окно» стало бы «Настройки», то есть
 * бесполезным. Половина жалоб «не работает» — про конкретное место, и место это почти
 * всегда то, откуда человек пошёл жаловаться.
 */
data class Origin(val window: Window, val tab: String = "") {
    /** Человеку — строкой; ему видно, что мы поняли, где он был, и объяснять не надо. */
    fun words(dictionary: Words = RussianWords): String {
        val name = dictionary.windows.short(window)
        return if (tab.isBlank()) {
            dictionary.windows.cameFrom(name)
        } else {
            dictionary.windows.cameFromTab(name, tab)
        }
    }

    /**
     * Отчёту — коротко и без кавычек-ёлочек, чтобы читалось в списке.
     *
     * **По-русски всегда**: тело отчёта читает чинящий, а не тот, кто его прислал
     * (ПЛАН-(Я)-ЯЗЫКА §4). Переведённое место в отчёте пришлось бы переводить обратно.
     */
    fun short(): String {
        val name = RussianWords.windows.short(window)
        return if (tab.isBlank()) name else "$name · $tab"
    }
}

/**
 * Что уйдёт вместе с отчётом, кроме текста человека и журнала.
 *
 * `userId` и `deviceId` здесь для показа человеку — сервер всё равно берёт их из токена и
 * присланному не верит. Номера телефона нет: он есть у сервера по `userId`, и класть его
 * в хранилище отчётов незачем (решение заказчика 2026-09-06).
 */
data class ProblemFacts(
    val platform: String = "",
    val model: String = "",
    val os: String = "",
    val build: String = "",
    val stream: String = "",
    val nickname: String = "",
    val userId: String = "",
    val deviceId: String = "",
    /** Есть ли у приложения токен доступа прямо сейчас. */
    val signedIn: Boolean = false,
) {
    fun lines(): List<String> = buildList {
        if (build.isNotBlank()) add("Версия: $build" + if (stream.isBlank()) "" else " ($stream)")
        if (model.isNotBlank()) add("Устройство: $model")
        if (os.isNotBlank()) add("Система: $os")
        if (platform.isNotBlank()) add("Платформа: $platform")
        if (nickname.isNotBlank()) add("Ник: $nickname")
        if (userId.isNotBlank()) add("Аккаунт: $userId")
        if (deviceId.isNotBlank()) add("Устройство в системе: $deviceId")
        // Поймано первым живым отчётом (ПЛАН-(Б)-ОТЛАДКИ.md §6): отчёт лёг на сервер
        // неопознанным, и по нему нельзя было понять — токена не было вовсе или сервер
        // его отверг. Разница решающая: в первом случае чинить приложение, во втором —
        // разбираться с токеном.
        add(if (signedIn) "Вход: есть токен" else "Вход: токена нет")
    }
}

/** О чём жалоба. Четыре ярлыка — решение заказчика 2026-09-06 вместо макетных. */
enum class ProblemKind {
    Messages,
    Calls,
    Looks,
    Other,
}

/** Журнал — узкий порт: оболочка не знает, кто и как его копит. */
fun interface ProblemLog {
    /**
     * Журнал текстом за столько дней, сколько попросили.
     *
     * Глубина приходит от человека — из ответа «когда это началось», — а не задана
     * жёстко: журнал теперь хранится месяц, и отправлять из него всегда сутки значило бы
     * хранить месяц впустую.
     */
    fun dump(days: Int): String
}

/**
 * Снимок состояния устройства — то, что считается **в момент составления отчёта**.
 *
 * **Зачем отдельно от журнала.** Журнал отвечает «как дошли», снимок — «что сейчас». На
 * вопрос «в чём проблема у устройства» отвечает именно он, и читается за три секунды, а
 * не за минуту разбора хронологии.
 *
 * **Почему в момент составления, а не по расписанию.** Человек жалуется тогда, когда у
 * него не работает; это и есть нужный момент. Состояние на границах сеансов при этом
 * пишется и в журнал (`APP-START`, `AUTH-*`) — чтобы отчёт, отправленный через час после
 * поломки, не показывал только то, что уже починилось само.
 */
data class Snapshot(
    /** Вход: живой токен, истёкший, отсутствующий. */
    val auth: String = "",
    /** Сколько лежит неотправленного. */
    val queued: Int = 0,
    /** Разрешения, которые нам нужны: какие есть, каких нет. */
    val permissions: String = "",
    /** Сколько живёт этот запуск — сколько журнала мы вообще застали. */
    val sessionFor: String = "",
    /**
     * Очередь событий с причинами: что стоит, что закрыто, что спрятано «Позже» и до
     * какого дня (ПЛАН-(СБ)-СОБЫТИЙ). Без этого отчёт QN4N не отличал «не показали» от
     * «показали и спрятали».
     */
    val events: String = "",
    /**
     * Когда какое соединение слышало сервер (ПЛАН-(СВ) §5) — строкой целиком. «Служба канала жива» говорит о службе, а не о связи: 2026-12-17 она
     * была жива 95 часов при канале, мёртвом с ночи.
     */
    val links: String = "",
) {
    fun lines(): List<String> = buildList {
        if (auth.isNotBlank()) add("вход: $auth")
        add("очередь: " + if (queued == 0) "пусто" else "$queued не отправлено")
        if (permissions.isNotBlank()) add("разрешения: $permissions")
        if (links.isNotBlank()) add(links)
        if (sessionFor.isNotBlank()) add("сеанс: $sessionFor")
        if (events.isNotBlank()) add("события: $events")
    }
}

/**
 * Снимок к отчёту (ПЛАН-(В)-ВИДЕО.md В6, В8): фото, приложенное человеком, или кадр
 * собеседника из окна 0. Байты — уже сжатые, в том виде, в каком уйдут.
 *
 * Кадр из звонка убрать нельзя: он прикладывается всегда (решение заказчика 2026-09-29).
 */
class ProblemPhoto(val mime: String, val bytes: ByteArray, val fromCall: Boolean = false) {
    override fun equals(other: Any?): Boolean =
        other is ProblemPhoto && other.mime == mime && other.fromCall == fromCall && other.bytes.contentEquals(bytes)

    override fun hashCode(): Int = bytes.contentHashCode() * 31 + mime.hashCode()
}

/** Сколько снимков можно приложить — столько же берёт сервер. */
const val MAX_PHOTOS = 3

/** Собранный отчёт. Ровно это уходит на сервер и ровно это показывает «Смотреть». */
data class ProblemReport(
    val kind: ProblemKind,
    /** Что человек ответил на вопрос «когда началось» — уходит первой строкой отчёта. */
    val began: Began = Began.Today,
    val text: String,
    val origin: String,
    val facts: ProblemFacts,
    val snapshot: Snapshot,
    val log: String,
    val photos: List<ProblemPhoto> = emptyList(),
)

/** Чем кончилась отправка. */
sealed interface SendOutcome {
    /** Дошло. Номер человек может назвать в разговоре — по нему мы найдём запись. */
    data class Sent(val number: String) : SendOutcome

    /**
     * Связи нет — отчёт лёг в очередь и уйдёт сам.
     *
     * Это не отказ, а обещание: жалоба на обрыв связи отправляется как раз при обрыве, и
     * терять её нельзя (решение заказчика 2026-09-06).
     */
    data object Queued : SendOutcome

    data class Refused(val why: String) : SendOutcome
}

/**
 * Когда началась поломка — и, значит, сколько журнала прикладывать.
 *
 * **Спрашиваем то, что человек знает.** «Отправить журнал за семь дней» — вопрос к
 * инженеру; «когда это началось» знает любой. Срок мы выводим сами (решение заказчика
 * 2026-09-06).
 *
 * Ответ ценен и сам по себе: до этого в отчёте не было ни слова о том, когда всё
 * началось, а при разборе это первое, что хочется знать.
 */
enum class Began(val days: Int) {
    Today(1),
    Week(7),

    /** Всё, что храним. Сколько именно — решает настройка в «Памяти и трафике». */
    Earlier(400),
}

/** Кто отправляет. Реализация живёт в приложении, оболочка про сеть не знает. */
fun interface ProblemSender {
    suspend fun send(report: ProblemReport): SendOutcome
}

/** Что видно на экране «Сообщить о проблеме». */
data class ProblemState(
    val origin: Origin? = null,
    val facts: ProblemFacts = ProblemFacts(),
    val kind: ProblemKind = ProblemKind.Other,
    val text: String = "",
    /** Когда началось — от этого зависит, сколько журнала уйдёт. */
    val began: Began = Began.Today,
    /** Раскрыт ли блок «Что приложится». */
    val showing: Boolean = false,
    /** Журнал, который уйдёт. Берётся при открытии экрана, а не при отправке. */
    val log: String = "",
    /** Состояние устройства на момент составления отчёта. */
    val snapshot: Snapshot = Snapshot(),
    val sending: Boolean = false,
    val outcome: SendOutcome? = null,
    /** Снимки к отчёту — в том порядке, в каком приложены. */
    val photos: List<ProblemPhoto> = emptyList(),
    /**
     * Выбранное не приложилось: не картинка. Признак, а не надпись — надпись берёт экран
     * из словаря (ПЛАН-(Я)-ЯЗЫКА: хранилище глобальный словарь не читает). Снимается следующим
     * выбором.
     */
    val photoRejected: Boolean = false,
) {
    /** Можно ли приложить ещё. */
    val morePhotos: Boolean get() = photos.size < MAX_PHOTOS && !delivered

    val canSend: Boolean get() = text.isNotBlank() && !sending && !delivered

    /**
     * Отчёт уже принят — сервером или очередью. Повторять нечего.
     *
     * **Держится до повторного входа на экран** (решение заказчика 2026-09-06). Пока
     * состояние сбрасывалось на первом же нажатии клавиши, человек не понимал, ушло ли
     * что-нибудь, и жал ещё раз: 2026-09-06 в базу так легли два одинаковых отчёта с
     * одного телефона — `K2PD` и `NAWR`, оба по 78 697 знаков.
     *
     * Сброс — выход и повторный вход: экран пересоздаёт своё состояние, и это ровно то
     * действие, которым человек говорит «хочу написать ещё раз».
     */
    val delivered: Boolean get() = outcome is SendOutcome.Sent || outcome == SendOutcome.Queued

    /** «Уйдёт журнал за неделю — 412 строк, 78 КБ». Человек видит это до нажатия. */
    fun attachment(): String {
        if (log.isBlank()) return "Журнал пуст: приложению нечего рассказать о себе."
        val lines = log.lineSequence().count()
        val kilobytes = (log.length + 512) / 1024
        val depth = when (began) {
            Began.Today -> "за сутки"
            Began.Week -> "за неделю"
            Began.Earlier -> "за всё, что сохранилось"
        }
        return "Уйдёт журнал " + depth + " — " + lines + " строк, " + kilobytes + " КБ."
    }

    /** Чего не хватает для отправки. `null` — всё на месте. */
    val missing: String?
        get() = when {
            delivered -> null
            text.isBlank() -> CurrentWords.value.problem.writeWhatHappened
            else -> null
        }
}

/**
 * Экран «Сообщить о проблеме» — состояние и решения.
 *
 * Журнал снимается **при открытии экрана**: пока человек пишет текст, приложение живёт и
 * дописывает строки, и к моменту отправки начало поломки могло бы вытесниться. Снятый
 * заранее журнал — это то же самое, что человек увидит по кнопке «Смотреть».
 */
class ProblemStore(
    private val log: ProblemLog,
    private val sender: ProblemSender,
    private val scope: CoroutineScope,
    origin: Origin?,
    facts: ProblemFacts,
    /** Снимок состояния — считается здесь же, при открытии экрана. */
    snapshot: Snapshot = Snapshot(),
    /** Текст, с которого начинается отчёт: например, код отказа у неотправленного. */
    draft: String = "",
    /** О чём — из окна 0 это звонки (ПЛАН-(В)-ВИДЕО.md В7). */
    kind: ProblemKind = ProblemKind.Other,
    /** Снимки, приложенные заранее: кадр собеседника из окна 0 (В8). */
    photos: List<ProblemPhoto> = emptyList(),
) {
    private val _state = MutableStateFlow(
        ProblemState(
            origin = origin,
            facts = facts,
            log = log.dump(Began.Today.days),
            snapshot = snapshot,
            text = draft,
            kind = kind,
            photos = photos.take(MAX_PHOTOS),
        ),
    )
    val state: StateFlow<ProblemState> = _state.asStateFlow()

    fun changedText(line: String) {
        // Исход НЕ стирается: отправленный отчёт остаётся отправленным, что бы человек ни
        // печатал дальше. Стирать его здесь значило бы гасить единственный признак того,
        // что отчёт ушёл, — см. [ProblemState.delivered].
        _state.value = _state.value.copy(text = line)
    }

    fun chose(kind: ProblemKind) {
        _state.value = _state.value.copy(kind = kind)
    }

    /**
     * Ответили, когда началось: журнал берётся заново, на нужную глубину.
     *
     * Пересчёт здесь, а не при отправке: человек видит в «Что приложится» ровно то, что
     * уйдёт, и видит это до нажатия. Показывать одно, а отправлять другое нельзя.
     */
    fun chose(began: Began) {
        _state.value = _state.value.copy(began = began, log = log.dump(began.days))
    }

    /**
     * Приложить снимок. `null` — выбранное не картинка: говорим об этом, а не молчим, —
     * нажатая кнопка без последствий читается как поломка.
     */
    fun addPhoto(photo: ProblemPhoto?) {
        val state = _state.value
        if (!state.morePhotos) return
        _state.value = if (photo == null) {
            state.copy(photoRejected = true)
        } else {
            state.copy(photos = state.photos + photo, photoRejected = false)
        }
    }

    /** Убрать снимок. Кадр из звонка не убирается — он уходит всегда. */
    fun removePhoto(index: Int) {
        val state = _state.value
        val photo = state.photos.getOrNull(index) ?: return
        if (photo.fromCall || state.delivered) return
        _state.value = state.copy(photos = state.photos.filterIndexed { i, _ -> i != index })
    }

    /** «Смотреть» — показать целиком то, что уйдёт. */
    fun toggleShowing() {
        _state.value = _state.value.copy(showing = !_state.value.showing)
    }

    fun send() {
        val state = _state.value
        if (!state.canSend) return
        scope.launch {
            _state.value = state.copy(sending = true, outcome = null)
            val report = ProblemReport(
                kind = state.kind,
                began = state.began,
                text = state.text.trim(),
                origin = state.origin?.short().orEmpty(),
                facts = state.facts,
                snapshot = state.snapshot,
                log = state.log,
                photos = state.photos,
            )
            val outcome = try {
                sender.send(report)
            } catch (e: Throwable) {
                SendOutcome.Refused(CurrentWords.value.problem.couldNotSend)
            }
            _state.value = _state.value.copy(sending = false, outcome = outcome)
        }
    }
}

/**
 * Экран «Сообщить о проблеме».
 *
 * **Человек видит то, что отправляет.** Блок «Что приложится» показывает не описание, а
 * сам текст: версию, устройство, ник, журнал целиком. Отчёт, состав которого нельзя
 * посмотреть, — это отправка неизвестно чего, и в мессенджере со сквозным шифрованием
 * такое обещание стоит дороже удобства.
 */
@Composable
fun ProblemScreen(
    state: ProblemState,
    onText: (String) -> Unit,
    onKind: (ProblemKind) -> Unit,
    /** Ответили, когда началось: журнал берётся на другую глубину. */
    onBegan: (Began) -> Unit,
    onShow: () -> Unit,
    onSend: () -> Unit,
    modifier: Modifier = Modifier,
    /** «Приложить фото» — открыть выбор. `null` — платформа выбирать не умеет. */
    onAddPhoto: (() -> Unit)? = null,
    onRemovePhoto: (Int) -> Unit = {},
    /** Показать снимок маленькой картинкой. Раскодирует тот, кто умеет, — оболочка нет. */
    photoPreview: @Composable (ProblemPhoto) -> Unit = {},
) = Column(
    modifier.fillMaxSize().padding(TimaSpacing.about4).verticalScroll(rememberScrollState()),
    verticalArrangement = Arrangement.spacedBy(TimaSpacing.about3),
) {
    val words = Tima.words.problem
    // ── Исход, помеха и кнопка — В САМОМ ВЕРХУ (решение заказчика 2026-09-06) ─
    //
    // Экран вырос: описание, «когда началось», ярлыки, состав отчёта, — и кнопка уехала
    // за нижний край. Человек, который дописал текст, не видит ни её, ни причины, по
    // которой она не работает: чтобы найти их, надо догадаться прокрутить.
    //
    // Порядок здесь: что получилось → что мешает → что нажать. **Выше этого нет ничего**,
    // включая строку «откуда пришли»: она справка, а не то, ради чего человек сюда шёл.
    state.outcome?.let { Result(it) }

    state.missing?.let { Alarm(it) }

    Button(
        label = when {
            state.delivered -> words.reportSent
            state.sending -> words.sending
            else -> words.send
        },
        onClick = onSend,
        // Красная кнопка «Отчёт отправлен» — не кнопка больше, а отметка о сделанном
        // (решение заказчика 2026-09-06). Она держится до повторного входа на экран.
        kind = if (state.delivered) ButtonKind.Done else ButtonKind.Action,
        enabled = state.canSend,
        modifier = Modifier.fillMaxWidth(),
    )
    if (state.delivered) {
        Secondary(words.writeAgainHow)
    }

    // Откуда пришли — под кнопкой, а не над ней: это справка о том, что мы уже поняли,
    // а не то, ради чего человек сюда шёл.
    state.origin?.let { Secondary(it.words(Tima.words)) }

    Caption(words.whatHappened, fontSize = TimaType.sz4, weight = FontWeight.Bold)
    Field(
        value = state.text,
        onChange = onText,
        hint = words.describeHint,
        sentences = true,
    )
    if (state.text.isBlank()) {
        Tertiary(words.onlyYouKnow)
    }

    // ── ФОТО (ПЛАН-(В)-ВИДЕО.md В6, В8) ───────────────────────────────────────────
    //
    // Полосы, рябь, криво нарисованное — в журнале их нет, на снимке они видны сразу.
    // Кадр собеседника из окна 0 стоит здесь же, первым, и убрать его нельзя.
    if (state.photos.isNotEmpty() || onAddPhoto != null) {
        Caption(words.photos, fontSize = TimaType.sz5, weight = FontWeight.Bold)
        Secondary(words.photosAbout)
        state.photos.forEachIndexed { index, photo ->
            photoPreview(photo)
            if (photo.fromCall) {
                Tertiary(words.callFrame)
            } else if (!state.delivered) {
                Button(label = words.removePhoto, onClick = { onRemovePhoto(index) }, kind = ButtonKind.Quiet)
            }
        }
        if (state.photoRejected) Alarm(words.photoNotImage)
        if (onAddPhoto != null && state.morePhotos) {
            Button(label = words.addPhoto, onClick = onAddPhoto, kind = ButtonKind.Quiet)
        }
    }

    // Переключатели — строками с раскрытием, как в «Уведомлениях» (заказчик 2026-10-07): справа
    // выбранное, нажатие раскрывает варианты. Шесть строк с точками занимали пол-экрана, хотя
    // меняют их редко.
    io.tima.core.ui.ChoiceLine(
        glyph = "🕒",
        title = words.whenBegan,
        about = null,
        options = Began.entries,
        chosen = state.began,
        label = { beganLabel(it, words) },
        onChoose = onBegan,
    )
    io.tima.core.ui.ChoiceLine(
        glyph = "🏷",
        title = words.whatAbout,
        about = null,
        options = ProblemKind.entries,
        chosen = state.kind,
        label = { kindLabel(it, words) },
        onChoose = onKind,
    )

    Caption(words.whatGoes, fontSize = TimaType.sz5, weight = FontWeight.Bold)
    Secondary(
        words.whatGoesAbout,
    )
    // Про автоматическую отправку падений человек узнаёт здесь, а не постфактум: решение
    // заказчика 2026-09-06 — отправлять их самим, и молчать об этом было бы нечестно.
    Tertiary(words.crashesSentThemselves)

    // Сколько именно уходит — цифрой, а не на веру. До 2026-09-06 нигде не было сказано
    // даже того, что журнал берётся за сутки.
    Tertiary(state.attachment())
    if (state.photos.isNotEmpty()) Tertiary(words.photosGo(state.photos.size))

    Button(
        label = if (state.showing) Tima.words.common.hide else words.watch,
        onClick = onShow,
        kind = ButtonKind.Quiet,
    )
    if (state.showing) {
        state.facts.lines().forEach { Tertiary(it) }
        // Снимок идёт ПЕРЕД журналом: он отвечает «что сейчас», журнал — «как дошли».
        Caption(words.stateNow, fontSize = TimaType.sz5, weight = FontWeight.Bold)
        state.snapshot.lines().forEach { Tertiary(it) }
        Caption(words.whatHappenedLog, fontSize = TimaType.sz5, weight = FontWeight.Bold)
        Tertiary(if (state.log.isBlank()) words.emptyDiary else state.log)
    }

}

/** Чем кончилось — своими словами: от исхода зависит, что человеку делать дальше. */
@Composable
private fun Result(outcome: SendOutcome) {
    val words = Tima.words.problem
    when (outcome) {
        is SendOutcome.Sent -> {
            Secondary(words.reportNumber)
            // Крупно, потому что это единственное, что человек отсюда унесёт: номер он
            // диктует в разговоре, и мелким его переписывают с ошибкой (решение
            // заказчика 2026-09-06).
            Caption(outcome.number, fontSize = TimaType.sz1, weight = FontWeight.ExtraBold)
            Secondary(words.nameItToSupport)
        }

        SendOutcome.Queued -> {
            Caption(words.willSendWhenOnline, fontSize = TimaType.sz4, weight = FontWeight.Bold)
            Secondary(
                words.willSendWhenOnlineAbout,
            )
        }

        is SendOutcome.Refused -> Trouble(outcome.why)
    }
}

/**
 * Подпись «когда началось»: ключ в перечислении, слово в словаре.
 *
 * Не приватная: тем же словом тело отчёта называет срок, только всегда по-русски.
 */
fun beganLabel(began: Began, words: ProblemWords = RussianWords.problem): String = when (began) {
    Began.Today -> words.today
    Began.Week -> words.thisWeek
    Began.Earlier -> words.earlier
}

/** Подпись «о чём это»: там же и по той же причине. */
private fun kindLabel(kind: ProblemKind, words: ProblemWords): String = when (kind) {
    ProblemKind.Messages -> words.kindMessages
    ProblemKind.Calls -> words.kindCalls
    ProblemKind.Looks -> words.kindLooks
    ProblemKind.Other -> words.kindOther
}
