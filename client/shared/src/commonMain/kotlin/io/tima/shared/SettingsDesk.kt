package io.tima.shared

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import io.tima.feature.chat.LocaleStore

/**
 * **Настройки: то, что живёт дольше их окна** — держатель темы (ПЛАН-(РК) РК3): язык и страна человека,
 * черновик отчёта о проблеме (его подставляют и переписка, и окно звонка) и время начала запуска для
 * строки «сеанс идёт».
 */
@Stable
internal class SettingsDesk(val core: AppCore) : CoreNames by core {
    // Страна, язык письма и два переключателя отбора. Один магазин на приложение: настройка
    // одна, и второй показывал бы то же самое со своим отставанием.
    val locale = LocaleStore(network.locales, environment.settings, scope)
    /** Черновик отчёта о проблеме — подставляется из подокна неотправленного сообщения. */
    var problemDraft by mutableStateOf("")
    // Отчёт из окна 0: о звонках и с кадром собеседника (ПЛАН-(В)-ВИДЕО.md В7, В8).
    var problemPhotos by mutableStateOf(emptyList<io.tima.feature.shell.ProblemPhoto>())
    var problemKind by mutableStateOf(io.tima.feature.shell.ProblemKind.Other)
    // Когда начался этот запуск. В снимке отчёта из него получается строка «сеанс идёт
    // 6 мин» — она говорит, сколько журнала мы вообще застали: журнал живёт в памяти
    // процесса, и после убийства приложения в нём только новое.
    val startedAt = nowMillis()
    val startedWords = { howLongSince(startedAt) }
}

/** Держатель настроек — один на `App`. */
@Composable
internal fun rememberSettingsDesk(core: AppCore): SettingsDesk = remember(core) { SettingsDesk(core) }
