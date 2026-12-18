package io.tima.core.network

import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.plugins.api.Send
import io.ktor.client.plugins.api.createClientPlugin
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.util.AttributeKey
import io.tima.core.diag.Journal
import io.tima.core.diag.LogCode
import kotlinx.datetime.Clock
import io.ktor.client.engine.HttpClientEngineFactory
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.HttpTimeoutConfig
import io.ktor.client.plugins.websocket.WebSockets

/**
 * Настройки клиента, которые не зависят от платформы — К3.2.
 *
 * Числа взяты из состояния связи, снятого в живой мобильной сети v1 ([LinkState]), а
 * не из значений по умолчанию Ktor: у него таймаут запроса бесконечный, и в метро
 * отправка висит, пока человек не убьёт приложение.
 */
data class TransportTuning(
    /**
     * Полный срок запроса. Пятнадцать секунд — компромисс: конверт до 4 МиБ по краю
     * сети успевает уйти, а зависшее соединение не держит место в насосе.
     */
    val requestTimeoutMs: Long = 15_000,
    /** Установление соединения. Дольше десяти секунд — это уже нет сети. */
    val connectTimeoutMs: Long = 10_000,
    /** Тишина в открытом соединении: мобильная сеть роняет их молча. */
    val socketTimeoutMs: Long = 15_000,
)

/**
 * Общая настройка клиента: **поведение живёт здесь, а не в платформенных файлах**.
 *
 * Так сделано намеренно. Платформенное — только выбор движка ([httpEngine]); всё,
 * что можно решить неправильно, решается один раз в общем коде. Иначе повторяется
 * история v1, где Android и Desktop разошлись в мелочах, и разошлись молча.
 *
 * Два решения здесь важнее остальных:
 *
 * **Перенаправления не выполняются.** `POST /api/v1/messages` едет с заголовком
 * `Authorization: Bearer <токен устройства>`. Пойдя за `302`, клиент отдал бы токен
 * тому хосту, который назвал ответ, — то есть посреднику, портальному шлюзу или
 * подменённому DNS. Настоящий сервер перенаправлений на эту ручку не отдаёт, значит
 * `302` здесь всегда чужой.
 *
 * **Ошибочный статус не превращается в исключение** (`expectSuccess = false`). Разбор
 * ответа — дело [HttpMessageTransport], и он различает окончательный отказ от
 * временного. Включи `expectSuccess`, и `403` пришёл бы исключением, а транспорт по
 * своему же правилу «исключение → [SendOutcome.Retry]» повторял бы вечно конверт,
 * который сервер уже отверг по сути.
 */
fun HttpClientConfig<*>.timaDefaults(
    tuning: TransportTuning = TransportTuning(),
    /** Чем обновлять токен при `401`. `null` — не обновлять вовсе (проверки, вход). */
    renewal: TokenRenewal? = null,
    /** Кому сказать, что сервер ответил, и что он при этом сказал о канале ([ReplyHeard]). */
    onReply: ReplyHeard? = null,
) {
    followRedirects = false
    expectSuccess = false
    install(HttpTimeout) {
        requestTimeoutMillis = tuning.requestTimeoutMs
        connectTimeoutMillis = tuning.connectTimeoutMs
        socketTimeoutMillis = tuning.socketTimeoutMs
    }
    // ── Просроченный токен обновляется сам (находка 2026-09-06) ────────────────
    //
    // Токен живёт сутки, и до этой правки истёкший означал `401` на каждой ручке под
    // токеном — молча, без единого слова человеку. Здесь единственное место, где это
    // лечится один раз для всех полутора десятков Api: ответ `401` → обновить → повторить.
    //
    // **Повтор ровно один.** Если и он вернул `401`, дело не в сроке: устройство отозвано
    // или ключ не тот, и второй круг ничего не изменит, зато превратит отказ в петлю.
    if (renewal != null) {
        install(createClientPlugin("ОбновлениеТокена") {
            on(Send) { request ->
                val first = proceed(request)
                if (first.response.status != HttpStatusCode.Unauthorized) return@on first
                val path = shortPath(request.url.build().encodedPath)
                // Отказ на само обновление не обновляется снова (2026-09-30). Обновление
                // идёт тем же клиентом, и его `401` запускал новое обновление, а то — ещё
                // одно: на ПК со сбитыми часами 12 231 попытка за 17 минут. Причину отказа
                // разбирает тот, кто обновлял (`DeviceTokens`).
                if (path == RENEW_PATH) return@on first
                // Общий код: сервер отказал по авторизации. Причину назовёт частный —
                // её знает тот, кто владеет токеном, а не транспорт.
                Journal.trouble(LogCode.NET_401, "сервер не принял токен — пробую обновить", "путь" to path)
                val fresh = renewal.renew?.invoke()
                if (fresh == null) {
                    Journal.trouble(
                        LogCode.AUTH_RENEW_FAILED,
                        "обновить не вышло: ручки под токеном будут отказывать",
                        "путь" to path,
                    )
                    return@on first
                }
                Journal.note(LogCode.AUTH_RENEWED, "повторяю запрос", "путь" to path)
                request.headers.remove(HttpHeaders.Authorization)
                request.headers.append(HttpHeaders.Authorization, "Bearer " + fresh)
                val second = proceed(request)
                if (second.response.status == HttpStatusCode.Unauthorized) {
                    // Второй отказ означает не срок: устройство отозвано либо ключ не тот.
                    // Сказать это здесь дешевле, чем оставить читающему два одинаковых 401.
                    Journal.trouble(
                        LogCode.AUTH_REVOKED,
                        "и с новым токеном отказ: дело не в сроке — устройство отозвано или ключ не тот",
                        "путь" to path,
                    )
                }
                second
            }
        })
    }

    // ── Каждый вызов попадает в журнал (ПЛАН-(Б)-ОТЛАДКИ.md, Б1) ───────────────────
    //
    // Здесь, а не в каждом Api по отдельности: сетевых классов у нас полтора десятка, и
    // «забыли записать в новом» — вопрос времени. Пишется путь, код ответа и время;
    // **тело не пишется никогда** — в нём переписка.
    //
    // Путь при этом без строки запроса: в ней бывают коды и идентификаторы сессий.
    install(createClientPlugin("ЖурналВызовов") {
        onRequest { request, _ ->
            request.attributes.put(startedAt, Clock.System.now().toEpochMilliseconds())
        }
        // Не дошли вовсе — это отдельный код, а не «ошибка». Первая развилка любого
        // разбора: сервер отказал или связи не было? `onResponse` на это не отвечает —
        // он не срабатывает, когда ответа нет.
        on(Send) { request ->
            try {
                proceed(request)
            } catch (e: Throwable) {
                Journal.trouble(
                    LogCode.NET_OFFLINE,
                    "до сервера не дошли",
                    "путь" to (request.method.value + " " + shortPath(request.url.build().encodedPath)),
                    "причина" to (e::class.simpleName ?: "неизвестно"),
                )
                throw e
            }
        }
        onResponse { response ->
            // Время сервера — с каждого ответа: по нему подписывается обновление токена,
            // когда часы устройства разошлись с сервером (ServerClock, А2).
            ServerClock.observe(response.headers[HttpHeaders.Date])
            // Требование аттестации у этого телефона (ЗБ1) — тоже с любого ответа.
            if (response.status == HttpStatusCode.Forbidden) AttestationDemand.observe(response.headers[AttestationDemand.HEADER])
            // Ответ пришёл — сеть есть; а сервер заодно говорит, видит ли он наш канал (ПЛАН-(СВ) §3). Рукопожатие самого
            // канала — не в счёт: оно про себя скажет само.
            if (onReply != null && response.call.request.url.encodedPath != WS_PATH) {
                onReply.heard(response.headers[CHANNEL_HEADER] == CHANNEL_NONE, response.headers[CALLS_HEADER]?.toLongOrNull())
            }
            val started = response.call.request.attributes.getOrNull(startedAt)
            val spent = started?.let { Clock.System.now().toEpochMilliseconds() - it } ?: -1
            val path = shortPath(response.call.request.url.encodedPath)
            val method = response.call.request.method.value
            val code = when {
                response.status == HttpStatusCode.Unauthorized -> LogCode.NET_401
                response.status.value >= 400 -> LogCode.NET_ERROR
                else -> LogCode.NET_CALL
            }
            val details = arrayOf<Pair<String, Any?>>(
                "путь" to (method + " " + path),
                "код" to response.status.value,
                "мс" to (if (spent >= 0) spent else null),
            )
            if (response.status.value >= 400) Journal.trouble(code, details = details)
            else Journal.note(code, details = details)
        }
    })
}

/** Сервер ответил на запрос. [none] — канала этого устройства у него нет; [callsTop] — вершина ленты звонков. */
fun interface ReplyHeard {
    fun heard(none: Boolean, callsTop: Long?)
}

/** Заголовки подсказки о канале — `server/internal/api/channel_hint.go`. */
private const val CHANNEL_HEADER = "X-Tima-Channel"
private const val CHANNEL_NONE = "none"
private const val CALLS_HEADER = "X-Tima-Calls"
private const val WS_PATH = "/ws"

/** Путь обновления токена: его `401` не обновляется снова. */
internal const val RENEW_PATH = "/api/v1/auth/device/token"

/** Когда ушёл запрос — чтобы в журнале было время ответа, а не только его код. */
private val startedAt = AttributeKey<Long>("tima-started-at")

/**
 * Кто умеет обновить токен доступа, когда сервер ответил `401`.
 *
 * **Ссылка, заполняемая позже, и это не небрежность.** Клиент создаётся раньше, чем
 * известно устройство: адрес сервера нужен и на экране входа, где сессии ещё нет. Держать
 * ради этого два клиента с разными настройками — верный способ их разойтись.
 *
 * `null` в [renew] означает «обновлять нечем»: человек не вошёл, ключа устройства нет.
 * Тогда `401` остаётся `401` и разбирается вызывающим, как разбирался всегда.
 */
class TokenRenewal {
    /** Возвращает новый токен или `null`, если обновить не удалось. */
    var renew: (suspend () -> String?)? = null
}

/**
 * Путь для журнала: длинные сегменты заменяются на `{id}`.
 *
 * **Поймано первым же настоящим отчётом (ПЛАН-(Б)-ОТЛАДКИ.md §6, 2026-09-06.)** Журнал
 * проходил общую чистку `scrub`, и она честно вырезала идентификатор в пути:
 *
 *     PUT <вырезано 27> → 401
 *
 * Строка бесполезна — непонятно, какая ручка отказала. Идентификатор в пути не секрет:
 * он и так виден серверу и не открывает ничего сам по себе. А вот **какая ручка вернула
 * 401** — это и есть половина разбора.
 */
internal fun shortPath(path: String): String =
    path.split('/').joinToString("/") { segment ->
        if (segment.length > LONG_SEGMENT && segment.any { it.isDigit() }) "{id}" else segment
    }

/**
 * Порог «это идентификатор, а не имя ручки».
 *
 * Шестнадцать знаков: наши ручки называются словами (`messages`, `problem-reports`), а
 * идентификаторы — это UUID и base64url, они длиннее и содержат цифры. Проверка на цифру
 * нужна, чтобы не превратить в `{id}` длинное человеческое имя.
 */
private const val LONG_SEGMENT = 16

/** Клиент для боевого хода: движок по платформе, настройки общие. */
fun timaHttpClient(
    tuning: TransportTuning = TransportTuning(),
    renewal: TokenRenewal? = null,
): HttpClient = HttpClient(httpEngine()) { timaDefaults(tuning, renewal) }

/**
 * Клиент байтов файлов — ПЛАН-(СВ) §4 (заказчик 2026-12-18: «загрузка и отправка файлов отделить нужно»).
 *
 * **Срок — по тишине, а не по общему времени.** Запросу пятнадцати секунд хватает всегда, а файл в 10 МБ укладывался бы в них
 * только на 5,6 Мбит/с: исправно идущая загрузка рвалась на середине. Теперь срок — [idleMs] без единого байта: идёт — ждём
 * сколько нужно, встала — обрываем. Тот же вывод, что в беде 2026-09-19 с загрузкой обновления.
 *
 * Своего соединения просить не надо: файлы лежат на другом адресе. Токена здесь нет и быть не должно — ссылка подписана сама, а
 * чужому адресу наш токен не отдаётся.
 */
fun timaFilesClient(idleMs: Long = FILE_IDLE_MS): HttpClient = HttpClient(filesEngine()) {
    followRedirects = false
    expectSuccess = false
    install(HttpTimeout) {
        requestTimeoutMillis = HttpTimeoutConfig.INFINITE_TIMEOUT_MS
        connectTimeoutMillis = TransportTuning().connectTimeoutMs
        socketTimeoutMillis = idleMs
    }
}

/** Столько файл может не прибавить ни байта (заказчик 2026-12-18, СВ-В3 «а»). */
const val FILE_IDLE_MS: Long = 30_000L

/**
 * Тот же клиент, но с живым каналом.
 *
 * **Websockets ставится сразу, и клиент остаётся один.** Второй клиент означал бы
 * второй набор настроек — таймауты, повторы, движок, — и однажды они разошлись бы:
 * запрос ходил бы по одним правилам, живой канал по другим, а выглядело бы это как
 * «сообщения приходят, а уведомления нет».
 *
 * Живёт здесь, а не в композиции приложения: `HttpClient` не должен подниматься выше
 * этого модуля, иначе смена движка или политики токенов задевает всех потребителей.
 */
fun timaHttpClientWithChannel(
    tuning: TransportTuning = TransportTuning(),
    renewal: TokenRenewal? = null,
    /** Раз во сколько спрашивать сервер, жив ли канал; другое — только в проверках. */
    pingMs: Long = CHANNEL_PING_MS,
    onReply: ReplyHeard? = null,
    /** Страж запросов (ПЛАН-(ЗШ)); `null` — только в проверках. */
    guard: RequestGuard? = null,
    idle: IdleConnections = IdleConnections(),
): HttpClient = HttpClient(channelEngine(tuning, pingMs, idle)) {
    // Первым: ждать очереди — не за счёт срока запроса.
    guard?.let { installGuard(it) }
    timaDefaults(tuning, renewal, onReply)
    install(WebSockets) {
        // ── СВОЙ ПИНГ, И ЭТО ОБРАТНОЕ ПРЕЖНЕМУ РЕШЕНИЮ ──────────────────────
        //
        // В `EventStream` записано: «Ping/pong не наша забота: сервер пингует сам, клиент
        // Ktor отвечает автоматически. Своего пинга не добавляем — два пинга навстречу
        // друг другу только жгут батарею». Довод про батарею верен; неверна посылка, что
        // чужого пинга достаточно.
        //
        // **Достаточно его только при живом сокете.** Телефон ушёл с Wi-Fi на мобильную,
        // NAT забыл отображение — и соединение становится ПОЛУОТКРЫТЫМ: сервер своё
        // давно закрыл по таймауту pong, а клиент сидит в `for (frame in incoming)`
        // вечно. Закрытия не будет, потому что закрывать некому: пакета RST никто не
        // слал.
        //
        // Это измерено, а не предположено: realme 2026-09-23 два дня не получал ни
        // одного события. Последнее подтверждение — 09-21 09:33, канал поднят 09-21
        // 07:44, за двое суток в журнале **ни одной попытки** переподключиться. HTTP при
        // этом работал: звонки заводились, ключи читались. Телефон выглядел живым и был
        // глухим — входящий звонок к нему было не доставить ничем.
        //
        // Ktor закрывает сессию, если на свой пинг не дождался pong. Закрытие и есть то,
        // чего не хватало: `run` возвращает исход, `hold` ждёт две секунды и подключается
        // заново.
        //
        // ── ИНТЕРВАЛ ВЫВЕДЕН ИЗ ВРЕМЕНИ ЗВОНКА, А НЕ ИЗ ЭКОНОМИИ (У13) ──────
        //
        // Движок закрывает сессию не сразу, как pong не пришёл, а когда подошёл срок
        // СЛЕДУЮЩЕГО пинга. Значит слепое окно — до **двух интервалов**, а не одного.
        //
        // А вызов звонит сорок пять секунд (константа продукта, на неё ссылаются восемь
        // мест сервера). Слепое окно длиннее звонка означает, что вызов, пришедший
        // сразу после тихой смерти сокета, пропадает ЦЕЛИКОМ — и в журнале выглядит
        // как `missed`, то есть «не взял трубку», хотя телефон не звонил.
        //
        //     2 × интервал  +  подъём канала  <  45 с
        //     2 × 18 с      +  ~3 с           =  39 с
        //
        // Было 25 с — то есть до 53 с в худшем случае, длиннее звонка. Считать это
        // «запасом по батарее» нельзя: запас был за счёт звонков.
        //
        // **Поднимать обратно нельзя**, и вот чем это отличается от Telegram, у
        // которого пинг раз в 60 с: у него входящий звонок будит телефон ПУШЕМ, а не
        // сокетом. У нас пуша пока нет (ПЛАН-(ПУ)-ПУШ-УВЕДОМЛЕНИЙ), и сокет — единственный
        // звонок в дверь.
        //
        // **Этой строки одной мало** (беда 2026-12-17): движок OkHttp интервал плагина запоминает, а
        // сокету не передаёт, и с 2026-09-23 по 313 клиент не послал ни одного ping. На JVM перекличку
        // ведёт сам сокет — [channelEngine]; здесь она нужна движкам, где пингует Ktor (Darwin).
        pingIntervalMillis = pingMs
    }
}

/**
 * Перекличка живого канала — см. довод о 45 секундах звонка у [timaHttpClientWithChannel]. Одна на всех: «Экономичный режим»
 * с интервалом на выбор был с 2026-10-06 по 2026-12-18 и убран заказчиком — батарею он почти не берёг, сервер всё равно
 * спрашивал молчащий телефон раз в 30 с, а звонок в удлинённое слепое окно пропадал.
 */
const val CHANNEL_PING_MS: Long = 18_000L

/**
 * Движок по платформе — единственное, что здесь платформенное.
 *
 * OkHttp на JVM (Desktop и Android — один и тот же движок, чтобы поведение сети не
 * расходилось между ними), Darwin на Apple: он ходит через системный стек, а значит
 * уважает настройки VPN и доверие к сертификатам, заданные на устройстве.
 */
expect fun httpEngine(): HttpClientEngineFactory<*>

/**
 * Движок живого канала: тот же, но **сокет сам шлёт ping раз в [pingMs]** и закрывается, не
 * дождавшись ответа к следующему. Отдельно от [httpEngine], потому что перекличка у OkHttp —
 * свойство его клиента, а не сеанса, и обычным запросам она не нужна: те же пинги пошли бы по
 * простаивающим соединениям HTTP/2 и будили бы радио зря.
 */
expect fun channelEngine(tuning: TransportTuning, pingMs: Long, idle: IdleConnections): HttpClientEngineFactory<*>

/**
 * Запасные соединения запросов (ПЛАН-(ЗШ), «Д»). Они открыты про запас минут на пять и сами не проверяются: умер канал событий —
 * умерли, скорее всего, и они, а узнал бы об этом только следующий запрос, прождав свои пятнадцать секунд (2026-12-18 это стоило
 * семи секунд звонка). Занятых запросом это не касается.
 */
class IdleConnections {
    @kotlin.concurrent.Volatile
    internal var close: (() -> Unit)? = null

    fun drop() {
        close?.invoke()
    }
}

/**
 * Движок файлов: тот же, но с небольшим буфером отправки. Записанное в буфер системы для приложения уже «отправлено», и ответа
 * оно ждёт, пока буфер ещё уходит в сеть: мегабайты буфера на медленной связи — это минута тишины в самом конце файла, и срок
 * рвал бы почти отправленное.
 */
expect fun filesEngine(): HttpClientEngineFactory<*>

/**
 * Соединение с сервером: адрес и клиент, собранные вместе.
 *
 * Заведено, чтобы **Ktor не поднимался выше этого модуля**. Композиция приложения
 * берёт готовое соединение и передаёт его дальше, ни разу не называя ни `HttpClient`,
 * ни движок: смена того и другого остаётся правкой одного модуля.
 */
class ServerLink(
    val route: ServerRoute,
    val client: HttpClient,
    /** Страж запросов этой связи; у клиента без канала (вход) его нет: там спрашивает человек. */
    val guard: RequestGuard? = null,
    val idle: IdleConnections = IdleConnections(),
) {

    /** Клиент байтов файлов — свои сроки, см. [timaFilesClient]. Не нужен, пока не попросили первый файл. */
    val files: HttpClient by lazy { timaFilesClient() }

    companion object {
        /**
         * @param живойКанал ставить ли WebSockets. Клиент при этом остаётся ОДИН:
         *   второй означал бы второй набор настроек, и они разошлись бы.
         */
        fun open(
            host: String,
            liveChannel: Boolean = false,
            /** Чем обновлять токен при `401`; `null` — не обновлять (вход, проверки). */
            renewal: TokenRenewal? = null,
            onReply: ReplyHeard? = null,
        ): ServerLink {
            val route = ServerRoute.from(RouteConfig(host = host))
            if (!liveChannel) return ServerLink(route, timaHttpClient(renewal = renewal))
            val guard = RequestGuard(SleepClock::now)
            val idle = IdleConnections()
            return ServerLink(route, timaHttpClientWithChannel(renewal = renewal, onReply = onReply, guard = guard, idle = idle), guard, idle)
        }
    }
}
