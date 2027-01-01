package io.tima.shared

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import io.tima.core.diag.Journal
import io.tima.core.diag.LogCode
import io.tima.core.encryption.deviceIdentityFrom
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first

/**
 * **Доверие устройства** — что это устройство знает о себе перед сервером (ДУ6, ДУ8, ЗБ1): аттестован ли
 * ключ телефона, заверено ли устройство, не начал ли номер заново, не заменена ли личность.
 *
 * Держатель темы (ПЛАН-(РК) §3): состояние лежит здесь, читают его окно событий и переписка.
 * Раньше эти переменные стояли верхними строками `App` и были видны всему корню.
 */
@Stable
internal class TrustDesk(val core: AppCore, val deviceSecret: ByteArray) : CoreNames by core {
    // ДУ6: с номера начали заново (событие или проверка при запуске); заявки в группы.
    // Аттестация ключа телефона (ДУ8, Р22): один раз на установку — сервер в режиме «записывать»
    // видит, какие телефоны и прошивки проходят. Выключенный сервер ответит «пусто», и это не беда.
    // Вторая дорога — требование сервера у этого телефона (ПЛАН-(ЗБ)-ЗАЩИТЫ-ОТ-БОТОВ ЗБ1): под ним
    // сервер отказывает во всём, кроме аттестации, и отметка «уже аттестован» тогда не в счёт.
    val attestKey = "trust.attested.v2"
    suspend fun attestNow(at: DeviceAttester, why: String) {
        val token = network.directory.identityChallenge() ?: return
        // Ключ выводится при первом обращении — не на главном потоке, и не второй раз, если сборка его уже держит.
        val signed = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            val identity = assembled.identity ?: deviceIdentityFrom(deviceSecret)
            io.tima.core.encryption.DeviceTrustCheck.deviceCertBytes(identity.encryptionPublic, identity.signingPublic)
        }
        val proof = runCatching { at.attest(token, signed) }
            .onFailure { Journal.trouble(LogCode.DEVICE_TRUST, "аттестация не сделалась", "причина" to (it.message ?: "?"), "зачем" to why) }
            .getOrNull() ?: return
        val state = network.keys.sendAttestation(token, proof.chain, proof.signature)
        Journal.note(LogCode.DEVICE_TRUST, "аттестация отправлена", "итог" to (state ?: "не дошла"), "сертификатов" to proof.chain.size, "зачем" to why)
        // Отметка — только когда сервер её принял: не дошла или не прошла — повторим при запуске.
        if (state == "verified") runCatching { environment.settings.put(attestKey, "1") }
    }
    private val identityReplacedWarm = Warm(assembled.identityReplaced)
    val identityReplaced get() = identityReplacedWarm.value
    private val deviceAddedWarm = Warm(assembled.deviceAdded)
    val deviceAdded get() = deviceAddedWarm.value
    private val reregEventWarm = Warm(assembled.rereg)
    val reregEvent get() = reregEventWarm.value
    // Р54: идёт перерегистрация, а это прежняя личность (С) — собеседники пишут новому ключу,
    // и в личной переписке С предупреждается, что ответ придёт не ей. Узнаём при запуске и на
    // каждом событии перерегистрации.
    var reregOld by mutableStateOf(false)
    // Это устройство не заверено, а сервер в «требовать» (отчёт QMTG, заказчик 2026-10-06):
    // собеседники его не видят, и человек узнаёт об этом событием с кнопкой, как о разрешениях.
    // Узнаём при запуске и по выходе из настроек — там его и заверяют. Сеть не ответила —
    // «не знаю», и событие не показывается.
    var uncertified by mutableStateOf<Boolean?>(null)
    private val identityClaimsWarm = Warm(assembled.identityClaims)
    val identityClaims get() = identityClaimsWarm.value

    /** Держать подписки на события сеанса — зовётся при создании держателя. */
    @Composable
    fun hold() {
        identityReplacedWarm.hold()
        deviceAddedWarm.hold()
        reregEventWarm.hold()
        identityClaimsWarm.hold()
    }
}

/** Держатель доверия устройства — один на `App`. */
@Composable
internal fun rememberTrustDesk(core: AppCore, deviceSecret: ByteArray): TrustDesk {
    val desk = remember(core, deviceSecret) { TrustDesk(core, deviceSecret) }
    desk.hold()
    return desk
}

/** Аттестация ключа телефона: один раз на установку и по требованию сервера. */
@Composable
internal fun TrustDesk.AttestJobs(attester: DeviceAttester?) {
    LaunchedEffect(assembled.session.userId, attester) {
        val at = attester ?: return@LaunchedEffect
        // v2: прежняя отметка ставилась и при неудаче — Honor тогда не прошёл из-за строгого
        // разбора сертификата на сервере, и повторять было некому.
        if (runCatching { environment.settings.all().first()[attestKey] }.getOrNull() != null) return@LaunchedEffect
        attestNow(at, "установка")
    }
    LaunchedEffect(assembled.session.userId, attester) {
        // Требований бывает очередь — на каждый отказанный запрос; проверка одна на пачку и не
        // чаще раза в полминуты: сама она секунды, а повторять её на каждом отказе — петля.
        var last = 0L
        io.tima.core.network.AttestationDemand.raised.collect { count ->
            if (count == 0L) return@collect
            val at = attester
            if (at == null) {
                // ПК: аттестации нет вовсе — требование к нему означает остановку, сказать один раз.
                if (last == 0L) Journal.trouble(LogCode.DEVICE_TRUST, "сервер требует аттестацию, а на этом устройстве её нет")
                last = 1L
                return@collect
            }
            val now = msNow()
            if (now - last < ATTEST_AGAIN_MS) return@collect
            last = now
            Journal.note(LogCode.DEVICE_TRUST, "сервер требует аттестацию телефона — прохожу")
            attestNow(at, "требование сервера")
        }
    }
}

/**
 * **Работа сеанса** — то, что идёт один раз на вход в аккаунт и к экрану отношения не имеет: починки
 * базы, сбор ключей прочитанного, история при первом запуске, сверка личностей.
 *
 * Перенесено из `App` дословно (ПЛАН-(РК) РК4): там эти эффекты стояли между переменными окон и
 * занимали место в функции, упёршейся в предел размера метода.
 */
@Composable
internal fun AppCore.SessionJobs() {
    // Двойники из-за округлённого номера сообщения (сервер до 2026-10-02) — убрать один раз.
    LaunchedEffect(assembled.session.userId) {
        val key = "repair.rounded.v1"
        if (runCatching { environment.settings.all().first()[key] }.getOrNull() != null) return@LaunchedEffect
        val dropped = runCatching { io.tima.core.database.SqlMessageRepair(environment.db).dropRoundedTwins() }.getOrNull() ?: return@LaunchedEffect
        Journal.note(LogCode.DEVICE_TRUST, "двойники из-за округлённого номера убраны", "строк" to dropped)
        runCatching { environment.settings.put(key, "1") }
    }
    // Свои сообщения второй строкой (беда 2026-10-21, открытая группа «зашли, забрали») — убрать один раз.
    LaunchedEffect(assembled.session.userId) {
        val key = "repair.echo.v1"
        if (runCatching { environment.settings.all().first()[key] }.getOrNull() != null) return@LaunchedEffect
        val dropped = runCatching { io.tima.core.database.SqlMessageRepair(environment.db).dropOwnEchoes() }.getOrNull() ?: return@LaunchedEffect
        Journal.note(LogCode.DEVICE_TRUST, "свои двойники убраны", "строк" to dropped)
        runCatching { environment.settings.put(key, "1") }
    }
    // Ключи уже прочитанного — на устройство, один раз после обновления (план КК, КК9): до него ключи
    // сообщений не хранились, и стирание доставленных обёрток (КК10) унесло бы последний их источник.
    LaunchedEffect(assembled.session.userId) {
        val key = "keys.harvested.v1"
        if (runCatching { environment.settings.all().first()[key] }.getOrNull() != null) return@LaunchedEffect
        kotlinx.coroutines.delay(30_000L)
        while (true) {
            if (runCatching { assembled.receiver.harvestMessageKeys() }.getOrNull() != null) break
            kotlinx.coroutines.delay(15 * 60_000L)
        }
        runCatching { environment.settings.put(key, "1") }
    }
    // Недоступное и непроверенное — разобрать заново при запуске (план КК, КК2, КК13). Поводы повтора — ключи
    // группы и «недостающих нет» — у застрявшего до обновления не наступают: просьба о ключах раз в сутки на
    // переписку, и нажатие на «Не расшифровано» в эти сутки ничего не будит (Redmi, «gruppa», 231).
    LaunchedEffect(assembled.session.userId) {
        kotlinx.coroutines.delay(20_000L)
        runCatching { assembled.receiver.reopenUnreadable() }
    }
    // Секрет копии на телефоне стирается (план КК, КК11), когда ключ копии запомнен (КК8) и ключи прочитанного
    // собраны (КК9): копия открывается только фразой, QR-передача — из своих ключей.
    LaunchedEffect(assembled.session.userId) {
        val copy = assembled.keyCopy ?: return@LaunchedEffect
        kotlinx.coroutines.delay(90_000L)
        while (true) {
            val harvested = runCatching { environment.settings.all().first()["keys.harvested.v1"] }.getOrNull() != null
            if (runCatching { copy.dropStoredSecret(harvested) }.getOrDefault(false)) break
            kotlinx.coroutines.delay(15 * 60_000L)
        }
    }
    // Переписки «с собой», заведённые своим сообщением с другого устройства (отчёт X63M,
    // 2026-10-23), — собеседника по списку сервера. Без отметки: нечего чинить — сеть не трогается.
    LaunchedEffect(assembled.session.userId) {
        runCatching { assembled.receiver.repairSelfPeers() }
    }
    // История личных переписок (ИУ1, ИУ3): своё устройство передало — забрать; при первом
    // запуске — строки всех своих переписок и всё, что уже можно прочесть.
    LaunchedEffect(assembled.session.userId) {
        assembled.historyReady.collect { chat -> runCatching { assembled.receiver.pullHistory(chat, null) } }
    }
    LaunchedEffect(assembled.session.userId) {
        val key = "history.swept.v1"
        // История групп (ИУ3) — своей отметкой: устройства, прошедшие личную сверку до неё,
        // свежими уже не считаются и групп не забирают.
        val groupsKey = "history.groups.swept.v1"
        // «Свежее» решается один раз, до первой забранной страницы, и запоминается: после
        // личной истории переписки на устройстве уже есть, и второй раз решить было бы не по
        // чему. Не удалось забрать группы — попытка повторится при следующем запуске.
        val groupsPending = "history.groups.pending.v1"
        // Фраза, введённая при входе или выданная новому аккаунту, — копии ключей: вывести пару,
        // опубликовать открытый ключ, на телефоне сохранить секрет (модель Matrix, М1, Р46).
        KeyCopyPhrase.take()?.let { words -> runCatching { assembled.keyCopy?.onPhrase(words) } }
        // М6 (Р55): новая личность после перерегистрации — копию прежней в свою, прежнюю — в свои.
        PriorCopyPhrase.take()?.let { oldWords ->
            val prior = runCatching { network.directory.reregState() }.getOrNull()
                ?.takeIf { it.active && it.role == "new" }?.oldUserId?.takeIf { it.isNotBlank() }
            if (prior != null) {
                environment.priorIdentities.add(prior)
                val adopted = runCatching { assembled.keyCopy?.adoptPrior(oldWords, prior) }.getOrNull()
                Journal.note(LogCode.DEVICE_TRUST, "перенос копии прежней личности", "исход" to (adopted?.name ?: "сбой"))
            }
        }
        val marks = runCatching { environment.settings.all().first() }.getOrNull() ?: return@LaunchedEffect
        if (marks[key] == null) {
            // Только на свежем устройстве — без единой личной переписки. На работающем сверка
            // вернула бы в переписку то, что человек у себя удалил: сервер этого не знает.
            val fresh = runCatching { io.tima.core.database.SqlChatRehome(environment.db).personalPeers().isEmpty() }.getOrDefault(false)
            if (!fresh) {
                runCatching { environment.settings.put(key, "1") }
                runCatching { environment.settings.put(groupsKey, "1") }
                return@LaunchedEffect
            }
            runCatching { environment.settings.put(groupsPending, "1") }
            // Сначала копия ключей (М3): она даёт всё за срок хранения и ключи групп; передача и
            // обёртки за 90 дней — следом, на случай если копии нет.
            assembled.keyCopy?.copyIdentity()?.let { copy ->
                val fromCopy = runCatching { assembled.receiver.pullFromCopy(copy) }.getOrNull()
                Journal.note(LogCode.DEVICE_TRUST, "история из копии при первом запуске", "новых" to (fromCopy ?: -1))
            }
            val added = runCatching { assembled.receiver.pullAllHistory() }.getOrNull() ?: return@LaunchedEffect
            Journal.note(LogCode.DEVICE_TRUST, "история при первом запуске забрана", "новых" to added)
            runCatching { environment.settings.put(key, "1") }
        } else if (marks[groupsKey] == null && marks[groupsPending] == null) {
            runCatching { environment.settings.put(groupsKey, "1") }
            return@LaunchedEffect
        }
        if (marks[groupsKey] != null) return@LaunchedEffect
        val groupsAdded = runCatching { assembled.receiver.pullAllGroupHistory() }.getOrNull() ?: return@LaunchedEffect
        Journal.note(LogCode.DEVICE_TRUST, "история групп при первом запуске забрана", "новых" to groupsAdded)
        runCatching { environment.settings.put(groupsKey, "1") }
    }
    // Копия ключей заведена (этим устройством раньше или другим) — дозалить в неё то, что здесь
    // уже есть, один раз на эпоху (Р44). Позже сверки истории: свежее устройство сначала
    // поднимает своё из копии. Не вышло — повтор через пятнадцать минут.
    LaunchedEffect(assembled.session.userId) {
        val copy = assembled.keyCopy ?: return@LaunchedEffect
        kotlinx.coroutines.delay(60_000L)
        while (runCatching { copy.backfillOnce() }.getOrDefault(false).not()) kotlinx.coroutines.delay(15 * 60_000L)
    }
    // Один человек — одна переписка (ДУ6, Р26): при запуске и раз в пять минут — пока окно на
    // экране. Свёрнутое приложение не сверяет: композиция живёт и в фоне, и цикл будил телефон
    // каждые пять минут впустую (заказчик 2026-10-06, батарея). Вернулись позже — сверка сразу.
    LaunchedEffect(assembled.session.userId) {
        val chain = IdentityChain(environment, network.directory, assembled.session.userId, ::msNow)
        while (true) {
            assembled.notices.shown.first { it }
            runCatching { chain.refresh() }
            kotlinx.coroutines.delay(5 * 60_000L)
        }
    }
}

/** Что с личностью и заверением этого устройства — узнаётся при запуске и по событиям сервера. */
@Composable
internal fun TrustDesk.IdentityJobs() {
    LaunchedEffect(assembled.session.userId, reregEvent) {
        reregOld = runCatching { network.directory.reregState() }.getOrNull()?.let { it.active && it.role == "old" } == true
    }
    val inSettings = where is Where.Settings
    LaunchedEffect(assembled.session.userId, inSettings) {
        if (inSettings) return@LaunchedEffect
        val answer = runCatching { network.keys.devicesOf(assembled.session.userId) }.getOrNull()
        if (answer is io.tima.core.network.DeviceKeysResult.Devices) {
            // Подписи считаются не на главном потоке (беда 2026-12-31): на Redmi две проверки — около секунды, и
            // всё это время экран стоял. Пока ответа нет — по-прежнему «не знаю».
            uncertified = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                val own = (assembled.identity ?: deviceIdentityFrom(deviceSecret)).signingPublic
                OwnDeviceTrust.needsCertify(answer, own)
            }
        }
    }
    LaunchedEffect(assembled.session.userId) {
        val me = assembled.session.userId
        val status = runCatching { network.directory.identities(listOf(me)) }.getOrNull()?.get(me)
        if (status != null && !status.current && !status.cancelled) assembled.identityReplaced.value = true
    }
}

/** Не чаще раза в полминуты — повторная аттестация по требованию сервера (ЗБ1). */
private const val ATTEST_AGAIN_MS = 30_000L

/** При запуске: уборка папки медиа по пределам из настроек и сверка журнала уведомлений с базой. */
@Composable
internal fun AppCore.StartJobs() {
    // Уборка папки медиа при запуске — по пределам из настроек (Решения §6).
    LaunchedEffect(assembled) {
        val saved = environment.settings.all().first()
        for (kind in listOf(io.tima.core.media.MediaFolder.PHOTO, io.tima.core.media.MediaFolder.FILE, io.tima.core.media.MediaFolder.VOICE)) {
            val d = io.tima.core.media.MediaLimits.defaultsOf(kind)
            val limits = io.tima.core.media.MediaLimits(
                keepDays = saved["media.$kind.days"]?.toIntOrNull() ?: d.keepDays,
                maxMegabytes = saved["media.$kind.mb"]?.toIntOrNull() ?: d.maxMegabytes,
            )
            val removed = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                io.tima.core.media.MediaSweep.sweep(environment.media, kind, limits, msNow())
            }
            if (removed > 0) Journal.note(LogCode.FILE_STORE, "уборка", "раздел" to kind, "убрано" to removed)
        }
    }
    // Числа вкладок, окон и строк — из журнала уведомлений (ПЛАН-(ЖУ)-ЖУРНАЛА-УВЕДОМЛЕНИЙ.md,
    // ЖУ2): по сущностям, а не по сообщениям, и из одного места.
    // Сверка журнала с базой при запуске (ЖУ1): после обновления журнал пуст, а
    // непрочитанное есть; прочитанное могли отметить мимо журнала.
    LaunchedEffect(assembled) {
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            runCatching {
                assembled.notices.reconcile(
                    unread = environment.readState.unreadChats(),
                    missed = environment.readState.missedUnseen(session.userId),
                    // Группы и каналы — по вершинам сервера, а не по базе (ПЛАН-(СЦ) §1.19, 5).
                    tops = assembled.liveStates?.activeTops(),
                    unreadGroups = assembled.liveStates?.unreadGroups().orEmpty(),
                )
            }.onFailure { Journal.trouble(LogCode.NOTICE, "журнал уведомлений не сверен", "почему" to it.message.orEmpty()) }
        }
    }
}

/** Код, принесённый камерой: привязка или заверение устройства, передача аккаунта. */
@Composable
internal fun AppCore.CodeJobs(linkCode: String?, transferCode: String?) {
    // Код снаружи открывает подтверждение поверх всего: человек только что навёл камеру и
    // ждёт ответа именно на это.
    LaunchedEffect(linkCode) {
        // Код заверения уже подключённого устройства (Р32) приходит тем же сканером.
        linkCode?.let { where = if (io.tima.core.network.CertifyQr.isCertify(it)) Where.Certify(it) else Where.Link(it) }
    }
    // Код передачи приходит тем же путём и ведёт на приём: человек навёл камеру на чужой
    // QR, и единственное, чего он ждёт, — поле для фразы. Сторона задаётся здесь, а не
    // переключателем на экране: принёсший код — принимающий, других вариантов нет.
    LaunchedEffect(transferCode) {
        transferCode?.let { where = Where.Transfer(virtualUserId = null, brought = it) }
    }
}
