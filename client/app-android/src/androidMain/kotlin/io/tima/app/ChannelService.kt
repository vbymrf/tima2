package io.tima.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import io.tima.core.database.androidDatabase
import io.tima.core.diag.Journal
import io.tima.core.diag.LogCode
import io.tima.core.notify.BackgroundWatch
import io.tima.shared.ChannelHost
import io.tima.shared.Entry
import io.tima.shared.Platform
import io.tima.shared.buildAssembled

/**
 * Служба, которая держит живой канал, пока жив телефон — ПЛАН-(У)-УВЕДОМЛЕНИЙ.md, У3.
 *
 * ── ПОЧЕМУ `specialUse`, А НЕ `dataSync` ────────────────────────────────────
 *
 * `dataSync` выглядит подходящим по названию и негоден по двум причинам сразу, и обе
 * наступают, как только `targetSdk` дойдёт до 35:
 *
 * | | `dataSync` | `specialUse` |
 * |---|---|---|
 * | Срок жизни | **6 часов в сутки**, дальше `onTimeout()` и падение | не заявлено |
 * | Запуск из `BOOT_COMPLETED` | **запрещён** | не запрещён |
 *
 * Второе убивает ровно то, ради чего служба и заводится: канал после перезагрузки
 * телефона. Первое означает, что три четверти суток канала нет.
 *
 * Проверку Google Play `specialUse` требует — но нас она не связывает: мы раздаём мимо
 * Play своим APK (ADR-0022). Тот редкий случай, когда самораздача даёт преимущество.
 *
 * ── ПОЧЕМУ СЛУЖБА НЕ СТРОИТ СБОРКУ САМА ─────────────────────────────────────
 *
 * Строит — но через [ChannelHost], который отдаёт **ту же самую** сборку и окну. Второй
 * экземпляр означал бы двух владельцев одной базы: потоки из базы перестали бы
 * обновлять экран, входящее разбиралось бы дважды, а курсор двигали бы оба.
 *
 * ── ЧЕГО СЛУЖБА НЕ ДЕЛАЕТ ───────────────────────────────────────────────────
 *
 * Не показывает сообщений. Показ идёт из `Notices` в общем коде — служба лишь даёт
 * процессу право жить. Её собственная строка говорит одно: приложение на связи.
 */
class ChannelService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        BackgroundWatch.serviceStopped()
        super.onDestroy()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // Строка переднего плана ставится ПЕРВОЙ и немедленно: Android даёт на это
        // несколько секунд, и опоздание — не «служба без строки», а падение.
        //
        // ── ОТКАЗ ВЫЙТИ НА ПЕРЕДНИЙ ПЛАН — НЕ ПАДЕНИЕ (отчёт PXDZ, 2026-11-07) ──────
        //
        // С Android 12 служба, которую система подняла заново сама (`START_STICKY`, намерения
        // нет), из фона на передний план выйти не вправе: `startForeground` бросает
        // `ForegroundServiceStartNotAllowedException`, и без перехвата это закрывало
        // приложение («Unable to start service … with null»). Перехват был только у
        // [start] — подъёма из окна. Отказ законен: служба тихо уходит и не просит
        // перезапуска, канал поднимет окно при открытии.
        val raised = runCatching { raise() }.exceptionOrNull()
        if (raised != null) {
            if (raised !is IllegalStateException) throw raised
            Journal.trouble(
                LogCode.NET_CHANNEL,
                "служба не вышла на передний план — система не дала, служба остановлена",
                "запуск" to if (intent == null) "системой заново" else "намерением",
                "почему" to raised.javaClass.simpleName,
            )
            stopSelf()
            return START_NOT_STICKY
        }
        // Без намерения служба приходит только в одном случае: система убила процесс и
        // подняла её заново (`START_STICKY`). Это и отличает смерть от тишины (ВЗ0в).
        BackgroundWatch.serviceStarted(bySystem = intent == null)
        // ── СБОРКА — НЕ НА ГЛАВНОМ ПОТОКЕ ────────────────────────────────────
        //
        // `onStartCommand` идёт на главном потоке, а сборка — база, ключи, сеть — занимает
        // на Redmi около двух секунд: всё это время окно не рисовалось («Skipped 181
        // frames», кадр 4,3 с; разбор 2026-09-26). На медленном телефоне под нагрузкой это
        // растягивалось так, что вызов успевал стать пропущенным. Строка службы уже стоит
        // (выше), поэтому держать поток незачем.
        Thread({
            val holding = runCatching { hold() }.getOrElse {
                Journal.trouble(LogCode.NET_CHANNEL, "служба не взяла канал", "почему" to it.message.orEmpty())
                false
            }
            // Нет аккаунта — держать нечего, и висеть строкой в шторке не за что.
            if (!holding) stopSelf()
        }, "tima-channel-start").start()
        // `START_STICKY`: система убила процесс под нехватку памяти — пусть поднимет
        // службу заново. Нет аккаунта — поток выше сам остановит службу.
        return START_STICKY
    }

    /**
     * Взять канал, если он ещё не взят.
     *
     * @return `false` — аккаунта на устройстве нет, держать нечего.
     */
    @Synchronized
    private fun hold(): Boolean {
        if (ChannelHost.holding()) return true
        val assembled = assembledNow(applicationContext) ?: return false
        ChannelHost.hold(assembled)
        Journal.note(LogCode.NET_CHANNEL, "служба взяла канал")
        return true
    }

    private fun raise() {
        val manager = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && manager?.getNotificationChannel(CHANNEL) == null) {
            manager?.createNotificationChannel(
                // Тихо и без всплытия: эта строка висит всегда, и звенеть ей не о чем.
                NotificationChannel(CHANNEL, "На связи", NotificationManager.IMPORTANCE_MIN).apply {
                    // ── НЕ В ЗНАЧКЕ (ПЛАН-(ЖУ)-ЖУРНАЛА-УВЕДОМЛЕНИЙ.md, ЖУ4) ─────────
                    //
                    // Число на значке приложения — сумма чисел вкладок. Оболочка Xiaomi
                    // считает строки, а не число строки, и эта постоянная строка добавляла
                    // единицу: Redmi 2026-09-30 показывал «2» при одном пропущенном.
                    // Свойство канала после заведения не меняется — поэтому канал новый.
                    setShowBadge(false)
                },
            )
            // Прежний канал — со значком; он больше не нужен.
            runCatching { manager?.deleteNotificationChannel(OLD_CHANNEL) }
        }
        val open = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notice = Notification.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.stat_notify_sync)
            .setContentTitle("TIMA")
            .setContentText("На связи")
            .setContentIntent(open)
            .setOngoing(true)
            .build()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTICE, notice, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTICE, notice)
        }
    }

    companion object {
        private const val CHANNEL = "tima.online.2"

        /** Канал до 2026-09-30 — строка службы шла в число на значке. */
        private const val OLD_CHANNEL = "tima.online"
        private const val NOTICE = 7301

        /**
         * Поднять службу.
         *
         * Зовётся и из окна при запуске, и из приёмника загрузки. Дважды поднятая служба
         * — это одна служба: второй `onStartCommand` увидит, что канал уже взят.
         */
        fun start(context: Context) {
            val intent = Intent(context, ChannelService::class.java)
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            }.onFailure {
                // С Android 12 службу переднего плана нельзя поднять из фона, и отказ
                // здесь законен — например, при попытке поднять её из фонового
                // намерения. Падать из-за этого нельзя: канал поднимется при открытии
                // окна, а запись в журнале объяснит разницу.
                Journal.trouble(LogCode.NET_CHANNEL, "службу не удалось поднять", "почему" to it.message.orEmpty())
            }
        }
    }
}

/**
 * Состав текущего аккаунта — готовый или собранный здесь; `null` — аккаунта на устройстве нет.
 *
 * Зовут двое, и собирает тот, кто успел раньше: служба канала и окно первой своей строкой ([MainActivity]).
 */
internal fun assembledNow(context: Context): io.tima.shared.Assembled? {
    val entry = Entry.create(Platform.Android)
    val device = entry.created() ?: return null
    return ChannelHost.assembled(device.session.deviceId) {
        buildAssembled(
            entry = entry,
            device = device,
            build = io.tima.shared.Build(
                name = "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                code = BuildConfig.VERSION_CODE,
                stream = BuildConfig.TIMA_STREAM,
            ),
            deviceDatabase = { name -> androidDatabase(context, name) },
            firstAccount = entry.accountList().firstOrNull()?.userId,
        )
    }
}
