package io.tima.app

import android.app.Application
import android.content.Intent
import android.os.Build
import io.tima.core.contacts.AndroidContacts
import io.tima.core.diag.Diary
import io.tima.core.diag.DiaryFiles
import io.tima.core.diag.DiaryPolicy
import io.tima.core.call.AndroidCallNotice
import io.tima.core.call.AndroidPhoneMeter
import io.tima.core.diag.Journal
import io.tima.core.network.NetworkWatches
import io.tima.core.notify.AndroidNotices
import io.tima.core.notify.BackgroundWatch
import io.tima.core.secrets.AndroidSecrets
import io.tima.shared.ReportsStore
import io.tima.shared.CallKeep
import io.tima.core.call.LiveKitCallEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import io.tima.shared.rememberCrash

/**
 * Точка, где Android отдаёт приложению контекст.
 *
 * Нужна ровно для одного: тем частям, что ходят в системные хранилища, контекст
 * необходим, а общие подписи `platformVault(scope)` и `platformPhoneBook()` о нём не
 * знают и знать не должны — на ПК и на Apple контекста нет. Протаскивать его через все
 * слои ради одной платформы значило бы впустить Android в общий код.
 *
 * Больше здесь ничего не заводится. Граф зависимостей (Koin) приезжает в `shared`
 * вместе с экранами — К5; собирать его здесь заранее значило бы делать из точки входа
 * второй композиционный корень.
 */
class TimaApplication : Application() {

    /**
     * Движок звонка — **один на процесс**, а не на окно (заказчик 2026-09-30, 1а). Android
     * пересоздаёт окно сам (Redmi 2026-09-30, смена ресурсов у всех приложений разом); движок
     * в окне уходил вместе с ним, а комната LiveKit с камерой оставалась без хозяина. Создаётся
     * при первом окне: процессу, поднятому ради службы канала, LiveKit не нужен.
     */
    val callEngine: LiveKitCallEngine by lazy { LiveKitCallEngine(this, CallKeep.scope) }

    /**
     * Движок звукового чата сообщества (ПЛАН-(СЦ) СЦ7) — свой: за движком звонков следит окно звонка, и вход в
     * звуковой чат через него оживил бы окно. Во время звонка звуковой чат отключается (§1.5, 4).
     */
    val voiceEngine: LiveKitCallEngine by lazy { LiveKitCallEngine(this, CallKeep.scope) }

    override fun onCreate() {
        super.onCreate()
        // Часы, которые идут и во сне: по ним видно, что телефон спал (ПЛАН-(СВ) СВ4).
        io.tima.core.network.SleepClock.source = android.os.SystemClock::elapsedRealtime
        // Звонок и стенд живут у процесса ([CallKeep]) — на главном потоке, как раньше в окне.
        CallKeep.scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
        // Службе звонка нужен контекст ПРИЛОЖЕНИЯ, а не окна: она переживает окно —
        // человек сворачивает приложение, окно умирает, а разговор продолжается. Ради
        // этого она и заводилась.
        AndroidCallNotice.attach(this)
        // Сеть по словам системы (У17) — раньше всего, что держит канал: служба и окно
        // берут наблюдателя отсюда. Без него канал узнаёт о смене сети только пингом,
        // до 36 секунд, а о возвращении — через паузу отступления, до минуты.
        NetworkWatches.current = AndroidNetworkWatch(this)
        // Папка медиа аккаунта — в каталоге данных приложения рядом с базой (Решения §6): окну и
        // службе одна и та же, поэтому задаётся здесь, у процесса.
        io.tima.shared.DeviceFolders.provider = { name ->
            io.tima.core.media.DiskMediaFolder(
                okio.FileSystem.SYSTEM,
                okio.Path.Companion.run { java.io.File(filesDir, name.removeSuffix(".db") + "-media").absolutePath.toPath() },
                nowMs = { System.currentTimeMillis() },
            )
        }
        // Стенду звонков контекст нужен ровно для одного — заряда батареи; процессор,
        // нагрев и трафик он читает из файлов. Представляемся здесь же: замеры снимаются
        // из общего кода, которому Context недоступен.
        AndroidPhoneMeter.attach(this)
        // Журнал — раньше всего прочего: то, что случится при установке хранилищ, тоже
        // должно быть видно, а прошлые запуски обязаны приехать с диска. На телефоне это
        // важнее, чем на ПК: систему никто не спрашивает, когда она убивает процесс в
        // фоне, и журнал в памяти пропадал бы вместе с ним по нескольку раз в день.
        Journal.replace(
            Diary(
                now = { System.currentTimeMillis() },
                files = androidDiaryFiles(this),
                policy = DiaryPolicy.read(androidDiaryPolicy(this).load()),
            ),
        )

        // До первого обращения к хранилищу — то есть до всего остального.
        AndroidSecrets.install(this)
        // До первого открытия вкладки «Контакты». Разрешение при этом не спрашивается:
        // контекст нужен, чтобы было чем спросить, когда человек туда дойдёт.
        AndroidContacts.install(this)
        // Уведомления и белый список энергосбережения — им тоже нужен контекст
        // приложения: показывает их служба канала, у которой окна нет. Без этой строки
        // `platformNotifier()` отдавал заглушку, и на Android не показывалось НИЧЕГО — ни
        // входящий звонок в фоне, ни сообщение; а «не спать» не спрашивалось вовсе.
        // Найдено 2026-09-26: realme звонок принял, а человек о нём не узнал — канала
        // «Звонки» на телефоне не было ни разу.
        AndroidNotices.install(this) {
            Intent(this, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        // Первое значение фона за жизнь процесса (ВЗ0в): процесс мог подняться ради службы,
        // без окна, — и тогда это единственная строка о том, что система ему позволяет.
        BackgroundWatch.check("запуск процесса")
        // «Отклонить» из строки звонка кладёт трубку тем, кто держит канал, — без окна (ВЗ2).
        AndroidNotices.onDecline = { callId -> io.tima.shared.ChannelHost.decline(callId) }

        // Падения ловятся здесь, а не в Activity: упасть можно и до её создания, и такой
        // отчёт ценнее прочих — человек в этот момент видит только «приложение
        // остановлено» (ПЛАН-(Б)-ОТЛАДКИ.md, Б7).
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching {
                rememberCrash(
                    store = androidReportsStore(this),
                    platform = "android",
                    model = Build.MANUFACTURER + " " + Build.MODEL,
                    os = "Android " + Build.VERSION.RELEASE + " (SDK " + Build.VERSION.SDK_INT + ")",
                    build = BuildConfig.VERSION_NAME + " (" + BuildConfig.VERSION_CODE + ")",
                    stream = BuildConfig.TIMA_STREAM,
                    log = Journal.diary.dump(),
                    error = error,
                )
            }
            // Своего обработчика Android ставит сам, и он делает нужное: показывает
            // системное окно и завершает процесс. Съесть падение значило бы оставить
            // приложение в состоянии, из которого оно уже не выйдет.
            previous?.uncaughtException(thread, error)
        }
    }
}

/**
 * Где телефон держит журнал: каталог в песочнице приложения, **файл на день**.
 *
 * Файлы, а не `SharedPreferences`: там строка на сотни килобайт читается и пишется целиком
 * в основном потоке, и это заметно. Каталог выбирает Android — он же стирает его при
 * удалении приложения, и это правильно: журнал удалённого приложения никому не нужен.
 */
internal fun androidDiaryFiles(application: Application): DiaryFiles {
    val catalog = java.io.File(application.filesDir, "logs")
    fun day(name: String) = java.io.File(catalog, name + ".txt")
    return DiaryFiles(
        days = {
            catalog.listFiles()
                ?.filter { it.isFile && it.name.endsWith(".txt") }
                ?.map { it.name.removeSuffix(".txt") }
                .orEmpty()
        },
        append = { name, text ->
            catalog.mkdirs()
            day(name).appendText(text)
        },
        read = { name -> runCatching { day(name).readText() }.getOrNull() },
        remove = { name -> day(name).delete() },
        size = { name -> day(name).length() },
    )
}

/** Где телефон держит выбранный срок хранения журнала: обычные настройки приложения. */
internal fun androidDiaryPolicy(application: Application): io.tima.shared.AppearanceStore {
    val prefs = application.getSharedPreferences("logs", android.content.Context.MODE_PRIVATE)
    return io.tima.shared.AppearanceStore(
        load = { prefs.getString("policy", null) },
        save = { text -> prefs.edit().putString("policy", text).apply() },
    )
}

/**
 * Где телефон держит неотправленные отчёты.
 *
 * `SharedPreferences`, а не база: отчёт нужен и тогда, когда база не открылась — а это как
 * раз тот случай, ради которого всё и делается. Стираются они вместе с приложением, и это
 * правильно: отчёт от удалённого приложения отправлять некому и незачем.
 */
internal fun androidReportsStore(application: Application): ReportsStore {
    val prefs = application.getSharedPreferences("reports", android.content.Context.MODE_PRIVATE)
    return ReportsStore(
        load = { prefs.getString("queue", null) },
        save = { text -> prefs.edit().putString("queue", text).apply() },
    )
}
