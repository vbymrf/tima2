package io.tima.feature.shell

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import io.tima.core.ui.Button
import io.tima.core.ui.ButtonKind
import io.tima.core.ui.Caption
import io.tima.core.ui.Chip
import io.tima.core.ui.ChipKind
import io.tima.core.ui.ListLine
import io.tima.core.ui.Name
import io.tima.core.ui.Secondary
import io.tima.core.ui.Tertiary
import io.tima.core.words.RussianWords
import io.tima.core.words.StorageWords
import io.tima.core.ui.Tima
import io.tima.core.ui.words
import io.tima.core.ui.TimaSpacing
import io.tima.core.ui.TimaType

/**
 * Чем меряется срок хранения (решение заказчика 2026-09-06).
 *
 * Две единицы, а не свободный ввод дней: «месяц» человек называет сам, а «тридцать дней»
 * ему приходится сначала посчитать. Внутри всё равно дни — мусорщик удаляет по дням.
 */
//
// **Надписи и формы числа лежат в словаре** (ПЛАН-(Я)-ЯЗЫКА Я2, Я3): перечисление осталось
// ключом и сроком в днях, а слово приходит из `Words.storage`.
enum class KeepUnit(val days: Int) {
    Weeks(7),
    Months(30),
}

/**
 * Сколько держим журнал: единица и число.
 *
 * **Месяц — ровно 30 дней, а не календарный.** Мусорщик считает днями, и «через месяц»
 * обязано значить одно и то же в феврале и в марте.
 */
data class KeepFor(val unit: KeepUnit = KeepUnit.Months, val count: Int = 1) {
    val days: Int get() = unit.days * count

    /** «1 месяц», «3 недели» — то, что человек читает в строке настройки. */
    fun words(words: StorageWords = RussianWords.storage): String =
        words.keepFor(count, unit == KeepUnit.Weeks)
}

/**
 * Сколько журнала звонков держит **телефон** — Ж5, решение заказчика 2026-09-23.
 *
 * **Это не повторение серверного срока: на сервере его больше нет.** Строка звонка —
 * одни метаданные, а метаданные у нас не удаляются никогда. Здесь решается другое:
 * сколько места отдать копии того, что всегда можно доспросить заново.
 *
 * Два предела, как у дневника, и срабатывает тот, что наступит раньше. Срок защищает от
 * давности, число — от месяца, в котором звонили каждый час.
 */
data class CallLogLimits(
    val keep: KeepFor = KeepFor(KeepUnit.Months, 12),
    val rows: Int = 1000,
)

/**
 * Раздел своей папки медиа на экране (Решения §6): сколько занимает, срок (`null` — «Всегда») и
 * предел в мегабайтах.
 */
data class MediaKindState(val kind: String, val occupied: Long, val keep: KeepFor?, val megabytes: Int)

/** Пределы журнала: срок и объём. Срабатывает тот, что наступит раньше. */
data class DiaryLimits(
    val keep: KeepFor = KeepFor(),
    /** Предел объёма в мегабайтах: 20, 50 или 100 (решение заказчика). */
    val megabytes: Int = 20,
)

/**
 * «Память и трафик» — что занимает место и когда это убирается.
 *
 * **Три раздела в порядке заказчика: файлы, сообщения, журнал.** Порядок по частоте
 * вопроса, а не по опасности: человек приходит сюда за местом, а место занимают файлы.
 *
 * **Первые два пока не нажимаются, и это осознанно** (решение заказчика 2026-09-06):
 * хранения файлов на устройстве ещё нет вовсе, а для сообщений не решено, что значит
 * «удалить» — стереть насовсем или скрыть с возможностью подтянуть заново. Пункты стоят,
 * чтобы был виден порядок; каждый говорит, чего именно ждёт, — пункт, который не
 * нажимается и не объясняет себя, читается как поломка. План — `doc_mig/ПЛАН-(ПМ)-ПАМЯТИ.md`.
 */
@Composable
fun StorageScreen(
    limits: DiaryLimits,
    occupied: Long,
    onLimits: (DiaryLimits) -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
    /** Сколько журнала звонков держит телефон (Ж5). */
    callLog: CallLogLimits = CallLogLimits(),
    /** Сколько строк журнала лежит сейчас. */
    callLogRows: Int = 0,
    onCallLog: (CallLogLimits) -> Unit = {},
    /** Разделы папки медиа: фото и файлы (Решения §6); пусто — папки нет. */
    media: List<MediaKindState> = emptyList(),
    onMediaLimits: (kind: String, keep: KeepFor?, megabytes: Int) -> Unit = { _, _, _ -> },
    onMediaClear: (kind: String) -> Unit = {},
    /** Карточки ссылок (Решения §4); `null` — выключателя нет. */
    linkCards: Boolean? = null,
    onLinkCards: (Boolean) -> Unit = {},
    /** Качать файлы по мобильной сети (заказчик 2026-10-22); `null` — выключателя нет. */
    mobileFiles: Boolean? = null,
    onMobileFiles: (Boolean) -> Unit = {},
    /** «Ленты» (ПЛАН-(ОЛ) ОЛ20): Стена и «Друзья» на устройстве; `null` — раздела нет. */
    feeds: MediaKindState? = null,
    onFeedsLimits: (keep: KeepFor?, megabytes: Int) -> Unit = { _, _ -> },
    onFeedsClear: () -> Unit = {},
) = Column(
    modifier.fillMaxSize().padding(TimaSpacing.about4).verticalScroll(rememberScrollState()),
    verticalArrangement = Arrangement.spacedBy(TimaSpacing.about3),
) {
    val words = Tima.words.storage
    Caption(words.mediaAndFiles, fontSize = TimaType.sz4, weight = FontWeight.Bold)
    Tertiary(
        words.mediaAndFilesAbout,
    )
    mobileFiles?.let { on ->
        ListLine(
            modifier = Modifier.testTag(MOBILE_FILES_TAG),
            onClick = { onMobileFiles(!on) },
            middle = { Column { Name(words.mobileFiles); Tertiary(words.mobileFilesAbout) } },
            right = { Chip(if (on) words.linkCardsOn else words.linkCardsOff, kind = if (on) ChipKind.Selected else ChipKind.Quiet, onClick = { onMobileFiles(!on) }) },
        )
    }
    for (m in media) MediaKindSection(m, words, onMediaLimits, onMediaClear)
    if (media.isNotEmpty()) {
        ListLine(middle = { Name(words.mediaInline) }, right = { Secondary(words.mediaInlineAbout) })
    }
    linkCards?.let { on ->
        ListLine(
            modifier = Modifier.testTag(LINK_CARDS_TAG),
            onClick = { onLinkCards(!on) },
            middle = { Column { Name(words.linkCards); Tertiary(words.linkCardsAbout) } },
            right = { Chip(if (on) words.linkCardsOn else words.linkCardsOff, kind = if (on) ChipKind.Selected else ChipKind.Quiet, onClick = { onLinkCards(!on) }) },
        )
    }

    Caption(words.messages, fontSize = TimaType.sz4, weight = FontWeight.Bold)
    Tertiary(
        words.messagesAbout,
    )
    feeds?.let { f ->
        val wall = Tima.words.wall
        Caption(wall.feedsSection, fontSize = TimaType.sz4, weight = FontWeight.Bold, modifier = Modifier.testTag(FEEDS_TAG))
        Tertiary(wall.feedsAbout)
        MediaKindSection(
            f, words,
            onLimits = { _, keep, mb -> onFeedsLimits(keep, mb) },
            onClear = { onFeedsClear() },
            title = null,
            clearLabel = wall.clearFeedsNow,
        )
    }

    // ── ЖУРНАЛ ЗВОНКОВ ──────────────────────────────────────────────────────
    //
    // Стоит выше дневника и ниже сообщений: порядок по частоте вопроса, а журнал
    // звонков — то, что человек и правда открывает, в отличие от дневника работы.
    val calls = Tima.words.callLog
    Caption(calls.journal, fontSize = TimaType.sz4, weight = FontWeight.Bold)
    Secondary(calls.journalAbout)
    ListLine(
        middle = { Name(words.occupies) },
        right = { Secondary(calls.rows(callLogRows)) },
    )
    Caption(words.keep, fontSize = TimaType.sz5, weight = FontWeight.Bold)
    Choices {
        KeepUnit.entries.forEach { unit ->
            Button(
                label = if (unit == KeepUnit.Weeks) words.weeks else words.months,
                onClick = { onCallLog(callLog.copy(keep = callLog.keep.copy(unit = unit))) },
                kind = if (callLog.keep.unit == unit) ButtonKind.Action else ButtonKind.Quiet,
            )
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(TimaSpacing.about2)) {
        Button(
            label = "\u2212",
            onClick = { onCallLog(callLog.copy(keep = callLog.keep.copy(count = callLog.keep.count - 1))) },
            kind = ButtonKind.Quiet,
            enabled = callLog.keep.count > 1,
        )
        Button(label = callLog.keep.words(words), onClick = {}, enabled = false)
        Button(
            label = "+",
            onClick = { onCallLog(callLog.copy(keep = callLog.keep.copy(count = callLog.keep.count + 1))) },
            kind = ButtonKind.Quiet,
            // Тот же предел, что у дневника: больше года телефону держать незачем —
            // журнал на сервере всё равно глубже и никуда не денется.
            enabled = callLog.keep.count < MAX_COUNT,
        )
    }
    Caption(words.butNoMore, fontSize = TimaType.sz5, weight = FontWeight.Bold)
    Choices {
        CALL_LOG_ROWS.forEach { rows ->
            Button(
                label = calls.rows(rows),
                onClick = { onCallLog(callLog.copy(rows = rows)) },
                kind = if (callLog.rows == rows) ButtonKind.Action else ButtonKind.Quiet,
            )
        }
    }
    Tertiary(words.whicheverFirst)

    Caption(words.diary, fontSize = TimaType.sz4, weight = FontWeight.Bold)
    Secondary(
        words.diaryAbout,
    )
    ListLine(
        middle = { Name(words.occupies) },
        right = { Secondary(megabytes(occupied, words)) },
    )

    Caption(words.keep, fontSize = TimaType.sz5, weight = FontWeight.Bold)
    Choices {
        KeepUnit.entries.forEach { unit ->
            Button(
                label = if (unit == KeepUnit.Weeks) words.weeks else words.months,
                onClick = { onLimits(limits.copy(keep = limits.keep.copy(unit = unit))) },
                kind = if (limits.keep.unit == unit) ButtonKind.Action else ButtonKind.Quiet,
            )
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(TimaSpacing.about2)) {
        Button(
            label = "−",
            onClick = { onLimits(limits.copy(keep = limits.keep.copy(count = limits.keep.count - 1))) },
            kind = ButtonKind.Quiet,
            enabled = limits.keep.count > 1,
        )
        Button(label = limits.keep.words(words), onClick = {}, enabled = false)
        Button(
            label = "+",
            onClick = { onLimits(limits.copy(keep = limits.keep.copy(count = limits.keep.count + 1))) },
            kind = ButtonKind.Quiet,
            // Год — предел не из осторожности, а из смысла: журнал старше года не
            // объясняет сегодняшнюю поломку, а место занимает.
            enabled = limits.keep.count < MAX_COUNT,
        )
    }
    Tertiary(words.olderThan(limits.keep.words(words)))

    Caption(words.butNoMore, fontSize = TimaType.sz5, weight = FontWeight.Bold)
    Choices {
        SIZES.forEach { size ->
            Button(
                label = words.megabytes(size),
                onClick = { onLimits(limits.copy(megabytes = size)) },
                kind = if (limits.megabytes == size) ButtonKind.Action else ButtonKind.Quiet,
            )
        }
    }
    // Два предела нужны оба, и это стоит сказать словами: срок защищает от давности,
    // объём — от одного разговорчивого дня, который сам съест сотню мегабайт.
    Tertiary(words.whicheverFirst)

    Button(label = words.clearDiaryNow, onClick = onClear, kind = ButtonKind.Dangerous)
    Tertiary(
        words.clearDiaryAbout,
    )
}

/**
 * Ряд вариантов: что не поместилось — встаёт на следующую строку. Обычный `Row` отдавал последней кнопке остаток
 * ширины, и на узком realme «5120 МБ» вставало столбиком (замечено 2026-12-31).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Choices(content: @Composable () -> Unit) = FlowRow(
    horizontalArrangement = Arrangement.spacedBy(TimaSpacing.about2),
    verticalArrangement = Arrangement.spacedBy(TimaSpacing.about2),
) { content() }

/** Раздел папки медиа: занимает, держать (недели, месяцы, «Всегда»), не больше, очистить. */
@Composable
private fun MediaKindSection(
    m: MediaKindState,
    words: StorageWords,
    onLimits: (String, KeepFor?, Int) -> Unit,
    onClear: (String) -> Unit,
    /** Подзаголовок раздела; `null` — без него (у «Лент» заголовок свой, выше). */
    title: String? = when (m.kind) { "photo" -> words.mediaPhotos; "voice" -> words.mediaVoices; else -> words.mediaFiles },
    clearLabel: String = words.clearNow,
) {
    title?.let { Caption(it, fontSize = TimaType.sz5, weight = FontWeight.Bold) }
    ListLine(middle = { Name(words.occupies) }, right = { Secondary(megabytes(m.occupied, words)) })
    Choices {
        KeepUnit.entries.forEach { unit ->
            Button(
                label = if (unit == KeepUnit.Weeks) words.weeks else words.months,
                onClick = { onLimits(m.kind, (m.keep ?: KeepFor(unit, 1)).copy(unit = unit), m.megabytes) },
                kind = if (m.keep?.unit == unit) ButtonKind.Action else ButtonKind.Quiet,
            )
        }
        Button(
            label = words.always,
            onClick = { onLimits(m.kind, null, m.megabytes) },
            kind = if (m.keep == null) ButtonKind.Action else ButtonKind.Quiet,
        )
    }
    m.keep?.let { keep ->
        Row(horizontalArrangement = Arrangement.spacedBy(TimaSpacing.about2)) {
            Button(label = "\u2212", onClick = { onLimits(m.kind, keep.copy(count = keep.count - 1), m.megabytes) }, kind = ButtonKind.Quiet, enabled = keep.count > 1)
            Button(label = keep.words(words), onClick = {}, enabled = false)
            Button(label = "+", onClick = { onLimits(m.kind, keep.copy(count = keep.count + 1), m.megabytes) }, kind = ButtonKind.Quiet, enabled = keep.count < MAX_COUNT)
        }
    }
    Caption(words.butNoMore, fontSize = TimaType.sz5, weight = FontWeight.Bold)
    Choices {
        MEDIA_SIZES.forEach { size ->
            Button(
                label = words.megabytes(size),
                onClick = { onLimits(m.kind, m.keep, size) },
                kind = if (m.megabytes == size) ButtonKind.Action else ButtonKind.Quiet,
            )
        }
    }
    Button(label = clearLabel, onClick = { onClear(m.kind) }, kind = ButtonKind.Dangerous)
}

/** Вид раздела «Ленты» в [MediaKindState] (ПЛАН-(ОЛ) ОЛ20). */
const val FEEDS_KIND = "feeds"

/** Метка раздела «Ленты». */
const val FEEDS_TAG = "storage:feeds"

/** Предел папки медиа: 300 МБ … 5 ГБ (Решения §6). */
private val MEDIA_SIZES = listOf(300, 1024, 2048, 5120)

/** Предел числа: больше года не держим — см. пояснение у кнопки. */
private const val MAX_COUNT = 12

/** Значения объёма — решение заказчика 2026-09-06. */
private val SIZES = listOf(20, 50, 100)

/**
 * Сколько строк журнала звонков держим на выбор.
 *
 * Строками, а не мегабайтами: строка звонка это сотня байт, и «20 МБ» здесь означало бы
 * двести тысяч звонков — число, которое ничего не говорит. Строки человек считает.
 */
private val CALL_LOG_ROWS = listOf(200, 1000, 5000)

/** Мегабайты с одним знаком: точные байты человеку не говорят ничего. */
private fun megabytes(bytes: Long, words: StorageWords = RussianWords.storage): String {
    if (bytes < 1024L * 1024) return words.kilobytesOccupied((bytes / 1024).toString())
    val tenths = (bytes * 10 + 524_288) / 1_048_576
    return words.megabytesOccupied((tenths / 10).toString() + "," + (tenths % 10))
}

/** Метка выключателя карточек ссылок (СЦЕНАРИИ-ПО-ОКНАМ.md). */
const val LINK_CARDS_TAG = "storage:link.cards"

/** Выключатель «Качать файлы по мобильной сети» (СЦЕНАРИИ-ПО-ОКНАМ). */
const val MOBILE_FILES_TAG = "storage:mobile-files"
