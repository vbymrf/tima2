package io.tima.shared

import io.tima.core.database.TimaDatabase
import io.tima.core.diag.Journal
import io.tima.core.diag.LogCode
import io.tima.core.network.LinkVoice
import io.tima.core.diag.ProcessLock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * То, что живёт, пока жив **процесс**, а не пока живо окно — ПЛАН-(У)-УВЕДОМЛЕНИЙ.md, У2.
 *
 * ── ЧТО БЫЛО ────────────────────────────────────────────────────────────────
 *
 * В `BackgroundLoops` стояло прямо: «живой канал держится, пока живо окно», и держал его
 * `LaunchedEffect`. Для приложения без уведомлений это было верно — приложение без окна
 * никого не слушало и никому ничего не показывало.
 *
 * Уведомление переворачивает это условие: оно нужно ровно тогда, когда окна нет.
 *
 * ── ПОЧЕМУ СБОРКА ПЕРЕЕХАЛА СЮДА ЦЕЛИКОМ ────────────────────────────────────
 *
 * Можно было оставить сборку в композиции и держать здесь только цикл канала. Тогда
 * служба, поднятая после перезагрузки телефона, не нашла бы **ничего**: ни базы, ни
 * сети, ни приёмника — они появлялись бы только с первым открытием окна. То есть
 * «уведомления после перезагрузки» работали бы лишь у того, кто после перезагрузки
 * приложение открыл, а это ровно тот человек, которому они и не нужны.
 *
 * Поэтому здесь и кэш сборок, и её цикл. Окно теперь **берёт готовое**, а не строит.
 *
 * ── ОДИН ВЛАДЕЛЕЦ, И ЭТО НЕ ПЕРЕСТРАХОВКА ───────────────────────────────────
 *
 * Сборка кэшируется по устройству, и второй такой же не появляется. Иначе вышло бы два
 * владельца одной базы, а это ломает сразу три вещи:
 *
 * - SQLDelight оповещает слушателей таблицы **внутри своего экземпляра**: вторая сборка
 *   записала бы сообщение, а списки первой об этом не узнали;
 * - `Inbox.openNext` читает «следующее `RECEIVED`» и обновляет его не одной транзакцией —
 *   две сборки разобрали бы одну запись дважды;
 * - курсор у устройства один, и `ack` от двоих двигал бы его за обоих.
 */
object ChannelHost {

    /**
     * Своя область, не связанная ни с одним экраном.
     *
     * `SupervisorJob`: падение одного цикла не должно уносить остальные — канал и очередь
     * живут своей жизнью, и беда у одного не повод замолчать другому.
     */
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /** Один замок на всё состояние ниже: общий код не умеет `@Synchronized` (iOS). */
    private val lock = ProcessLock()

    /** Сборки по устройству. Ключ — `deviceId`: смена аккаунта это другое устройство. */
    private val assemblies = BuiltOnce<Assembled>()

    /** Кто сейчас держит канал и каким заданием. */
    private var heldDevice: String? = null
    private var job: Job? = null

    /**
     * Готовая сборка для устройства — та же самая при каждом обращении.
     *
     * @param build как собрать, если её ещё нет. Зовётся **не больше одного раза** на
     *   устройство за жизнь процесса.
     */
    fun assembled(deviceId: String, build: () -> Assembled): Assembled = assemblies.get(deviceId, build)

    /** Собранная раньше — сразу; `null` — ещё не собрана. Не ждёт. */
    fun ready(deviceId: String): Assembled? = assemblies[deviceId]

    /**
     * Держать канал этой сборки, пока жив процесс.
     *
     * Повторный вызов с той же сборкой ничего не делает: зовут это и окно при каждой
     * пересборке состава, и служба при каждом запуске, и поднимать второй канал на
     * каждый такой вызов означало бы два `ack` по одному курсору.
     */
    fun hold(assembled: Assembled): Unit = lock.hold {
        val deviceId = assembled.session.deviceId
        if (heldDevice != deviceId || job?.isActive != true) {
            job?.cancel()
            // Окно могло показаться раньше, чем собрался состав: `onStart` приходит до входа. Прежний аккаунт — ушёл.
            heldDevice?.takeIf { it != deviceId }?.let { assemblies[it]?.inside?.visible(false) }
            heldDevice = deviceId
            assembled.inside.visible(windowUp)
            assembled.notices.windowFront = windowInFront
            Journal.note(LogCode.NET_CHANNEL, "канал взят процессом, а не окном")
            job = scope.launch {
                assembled.receiver.hold()
            }
        }
    }

    /**
     * Отпустить канал — выход из аккаунта.
     *
     * Не зовётся при закрытии окна: в том и смысл, что окно закрыли, а канал остался.
     */
    fun release(): Unit = lock.hold {
        job?.cancel()
        job = null
        heldDevice = null
    }

    /** Когда какое соединение слышало сервер — строкой для отчёта о проблеме; `null` — канала никто не держит. */
    fun linksHeard(): String? = lock.hold { heldDevice?.let { assemblies[it]?.network } }?.links?.lastHeard()?.let(::linksLine)

    /** Держится ли канал прямо сейчас. Нужно службе: без сборки ей держать нечего. */
    fun holding(): Boolean = lock.hold { job?.isActive == true }

    /**
     * Уведомления той сборки, чей канал держим; `null` — не держим ничей.
     *
     * Нужно точке входа: показалось окно или ушло, знает платформа, а не композиция —
     * на ПК это трей, на Android `onStart`/`onStop`.
     */
    fun notices(): Notices? = lock.hold { heldDevice?.let { assemblies[it]?.notices } }

    /**
     * Окно на экране или нет — уведомлениям (не звучать в открытой переписке) и «в сети»
     * (ПЛАН-(ОП): «в сети» значит приложение на экране, а не «есть связь»).
     */
    fun windowVisible(visible: Boolean) {
        windowUp = visible
        notices()?.windowVisible(visible)
        lock.hold { heldDevice?.let { assemblies[it]?.liveStates } }?.visible(visible)
        // Отчёт CLLY 2026-12-17: человек открыл приложение посреди входящего, а телефон не зазвонил — о смерти канала он
        // узнал через четверть часа. Теперь возврат на экран канал проверяет сразу, а паузу между подъёмами обрывает.
        if (visible) lock.hold { heldDevice?.let { assemblies[it]?.network } }?.links?.returned()
    }

    /** На экране ли окно прямо сейчас — для состава, который соберётся позже: служба поднимает канал и без окна. */
    @kotlin.concurrent.Volatile
    private var windowUp: Boolean = false

    /** Окно впереди остальных (ПК): подсказку Windows о личном заменяет карточка внутри (ПЛАН-(ВУ) ВУ-В3, 3а). */
    fun windowFront(front: Boolean) {
        windowInFront = front
        notices()?.windowFront = front
    }

    @kotlin.concurrent.Volatile
    private var windowInFront: Boolean = false

    /**
     * Отклонить звонок **без окна** — «Отклонить» в строке уведомления (ВЗ2).
     *
     * Кладёт трубку серверу тем, кто держит канал; окно, если оно открыто, узнает об этом
     * лентой звонков (`declined`) и закроется само.
     */
    fun decline(callId: String) {
        val network = lock.hold { heldDevice?.let { assemblies[it]?.network } } ?: return
        scope.launch { network.calls.end(callId) }
    }
}

/** «сервер слышали: канал 3 с назад, запрос 1 мин назад, файл —» — для отчёта, по-русски всегда: его читает чинящий. */
internal fun linksLine(heard: io.tima.core.network.LinkHeard): String {
    fun ago(ms: Long): String = when {
        ms < 60_000 -> "${ms / 1000} с назад"
        ms < 3_600_000 -> "${ms / 60_000} мин назад"
        else -> "${ms / 3_600_000} ч ${ms / 60_000 % 60} мин назад"
    }
    val others = listOf(LinkVoice.Reply, LinkVoice.File, LinkVoice.Call).map { v -> v.word + " " + (heard.others[v]?.let(::ago) ?: "—") }
    return "сервер слышали: " + (listOf("канал " + (heard.channelMs?.let(::ago) ?: "ЗАКРЫТ")) + others).joinToString(", ")
}

/**
 * Собранное один раз на ключ: собирает первый, остальные ждут его и получают то же самое.
 *
 * **Спросить готовое можно не дожидаясь** — для этого у сборки свой замок (беда 2026-12-31). Сборка состава идёт
 * секунды, и под общим замком всё это время стояло бы окно, которому от канала нужна одна готовая ссылка.
 */
internal class BuiltOnce<T : Any> {
    private val lock = ProcessLock()
    private val building = ProcessLock()
    private val made = mutableMapOf<String, T>()

    /** Готовое; `null` — ещё не собрано. Чужую сборку не ждёт. */
    operator fun get(key: String): T? = lock.hold { made[key] }

    /** Готовое, а нет — собрать. Пока собирает другой — ждёт его, а не собирает второе. */
    fun get(key: String, build: () -> T): T = this[key] ?: building.hold {
        this[key] ?: build().also { fresh -> lock.hold { made[key] = fresh } }
    }
}
