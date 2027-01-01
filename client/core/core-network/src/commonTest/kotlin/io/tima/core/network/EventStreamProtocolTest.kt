package io.tima.core.network

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

/**
 * Разбор кадров живого канала. Формы — из `internal/api/ws.go` дословно.
 */
class EventStreamProtocolTest {

    private val protocol = EventStreamProtocol()
    private val envelope = byteArrayOf(1, 2, 3, 4)

    private fun messageFrame(
        eventId: Long = 5,
        chatId: String = "chat-1",
        messageId: Long = 77,
    ) = """{"event":"message.new","event_id":$eventId,"chat_id":"$chatId",""" +
        """"message_id":$messageId,"envelope":"${encodeBase64Url(envelope)}"}"""

    @Test
    fun начали_заново_и_заявка_в_группу_разбираются() {
        // ДУ6: прежнее устройство узнаёт «с номера начали заново», модератор — о заявке.
        val replaced = protocol.decide("""{"event":"identity.replaced","event_id":9,"new_user_id":"u-новая"}""")
        assertEquals(EventStreamProtocol.Decision.IdentityReplaced("u-новая", 9), replaced)
        val claim = protocol.decide("""{"event":"group.identity_claim","event_id":10,"group_id":"g-1","user_id":"u-новая"}""")
        assertEquals(EventStreamProtocol.Decision.IdentityClaim("g-1", "u-новая", 10), claim)
        val broken = protocol.decide("""{"event":"group.identity_claim","event_id":11}""")
        assertTrue(broken is EventStreamProtocol.Decision.Skip, "заявка без группы — пропуск с подтверждением")
    }

    @Test
    fun ответ_на_просьбу_вступить_разбирается() {
        val yes = protocol.decide("""{"event":"group.join_answered","event_id":21,"group_id":"g-1","state":"accepted"}""")
        assertEquals(EventStreamProtocol.Decision.JoinAnswered("g-1", accepted = true, eventId = 21), yes)
        val no = protocol.decide("""{"event":"group.join_answered","event_id":22,"group_id":"g-1","state":"declined"}""")
        assertEquals(EventStreamProtocol.Decision.JoinAnswered("g-1", accepted = false, eventId = 22), no)
        val broken = protocol.decide("""{"event":"group.join_answered","event_id":23}""")
        assertTrue(broken is EventStreamProtocol.Decision.Skip, "ответ без группы — пропуск с подтверждением")
    }

    @Test
    fun история_передана_разбирается() {
        // ИУ3: своё доверенное устройство перезавернуло ключи — новое забирает переписку.
        val ready = protocol.decide("""{"event":"recovery.msg_ready","event_id":12,"chat_id":"c-1","count":3}""")
        assertEquals(EventStreamProtocol.Decision.HistoryReady("c-1", 12), ready)
        val broken = protocol.decide("""{"event":"recovery.msg_ready","event_id":13}""")
        assertTrue(broken is EventStreamProtocol.Decision.Skip, "без переписки — пропуск с подтверждением")
    }

    @Test
    fun просьба_о_ключах_переписки_разбирается() {
        val asked = protocol.decide("""{"event":"recovery.msg_request","event_id":13,"chat_id":"c-1","requester_device":"d-2","requester_enc_pub":"AQID","own":false}""")
        assertEquals(EventStreamProtocol.Decision.MsgRequest("c-1", "d-2", byteArrayOf(1, 2, 3), own = false, eventId = 13), asked)
        val broken = protocol.decide("""{"event":"recovery.msg_request","event_id":14,"chat_id":"c-1"}""")
        assertTrue(broken is EventStreamProtocol.Decision.Skip)
    }

    @Test
    fun просьба_называет_недостающие_и_несёт_подпись() {
        // 2026-10-06: сервер называет, каких сообщений нет, и передаёт подпись фразой как есть.
        val asked = protocol.decide("""{"event":"recovery.msg_request","event_id":15,"chat_id":"c-1","requester_device":"d-2","requester_enc_pub":"AQID","own":true,"requester_user":"u-1","signature":"BAU","missing":[9,7,3]}""")
        assertEquals(
            EventStreamProtocol.Decision.MsgRequest(
                "c-1", "d-2", byteArrayOf(1, 2, 3), own = true, eventId = 15,
                requesterUser = "u-1", signature = byteArrayOf(4, 5), missing = listOf(9L, 7L, 3L),
            ),
            asked,
        )
        val unsigned = protocol.decide("""{"event":"recovery.msg_request","event_id":16,"chat_id":"c-1","requester_device":"d-2","requester_enc_pub":"AQID","signature":""}""")
        assertEquals(null, (unsigned as EventStreamProtocol.Decision.MsgRequest).signature, "пустая подпись — просили без фразы")
    }

    @Test
    fun просьба_о_ключах_группы_несёт_подпись() {
        val asked = protocol.decide("""{"event":"recovery.gk_request","event_id":17,"group_id":"g-1","requester_device":"d-2","requester_user":"u-1","requester_enc_pub":"AQID","versions":[2],"signature":"BAU"}""")
        assertEquals(byteArrayOf(4, 5).toList(), (asked as EventStreamProtocol.Decision.ShareKeys).signature?.toList())
        val unsigned = protocol.decide("""{"event":"recovery.gk_request","event_id":18,"group_id":"g-1","requester_device":"d-2","requester_enc_pub":"AQID","versions":[2],"signature":""}""")
        assertEquals(null, (unsigned as EventStreamProtocol.Decision.ShareKeys).signature)
    }

    @Test
    fun новое_своё_устройство_разбирается() {
        // Р48: событие «добавлено новое устройство» — всем устройствам личности.
        val added = protocol.decide("""{"event":"device.added","event_id":14,"device_id":"d-новое","platform":"android"}""")
        assertEquals(EventStreamProtocol.Decision.DeviceAdded("d-новое", "android", 14), added)
        val broken = protocol.decide("""{"event":"device.added","event_id":15}""")
        assertTrue(broken is EventStreamProtocol.Decision.Skip, "без устройства — пропуск с подтверждением")
    }

    // ── кадры, которые мы отправляем ─────────────────────────────────────────

    @Test
    fun first_frame_this_token() {
        // Сервер рвёт соединение с StatusPolicyViolation, если первым пришло что-то
        // другое. Значит порядок — часть протокола, а не вежливость.
        assertEquals("""{"token":"жетон"}""", protocol.authFrame("жетон"))
        assertFailsWith<IllegalArgumentException> { protocol.authFrame("") }
    }

    @Test
    fun отказ_по_токену_узнаётся_по_коду_и_слову() {
        // Слова сервера из ws.go: истёкший токен лечится обновлением, а не паузой.
        assertTrue(protocol.tokenRefused(1008, "токен просрочен или подделан"))
        // Тот же код у «сборка ниже порога» и «первый кадр — auth» — это не про токен.
        assertFalse(protocol.tokenRefused(1008, "сборка ниже порога совместимости"))
        assertFalse(protocol.tokenRefused(1001, "токен просрочен или подделан"))
        assertFalse(protocol.tokenRefused(null, null))
    }

    @Test
    fun лента_состояний_и_свои_кадры() {
        // ПЛАН-(ОП): сигнал ленты состояний — без номера события и без подтверждения.
        assertEquals(EventStreamProtocol.Decision.StatePoke(9), protocol.decide("""{"event":"state.poke","rev":9}"""))
        // ПЛАН-(ДС) §5: новое в канале — кадром, в котором уже всё; `count` могло и не прийти.
        assertEquals(
            EventStreamProtocol.Decision.ChannelPoke("к", 12, 7, 3),
            protocol.decide("""{"event":"channel.poke","channel_id":"к","top_id":12,"at_ms":7,"count":3}"""),
        )
        assertEquals(
            EventStreamProtocol.Decision.ChannelPoke("к", 12, 0, 1),
            protocol.decide("""{"event":"channel.poke","channel_id":"к","top_id":12}"""),
        )
        assertTrue(protocol.decide("""{"event":"channel.poke","top_id":12}""") is EventStreamProtocol.Decision.Skip)
        assertEquals("""{"event":"typing","chat_id":"c","to":"u","on":true}""", protocol.typingFrame("c", "u", true))
        assertEquals("""{"event":"presence","on":false}""", protocol.presenceFrame(false))
        assertEquals("""{"event":"unwatch","user_id":"u"}""", protocol.watchFrame("u", false))
    }

    @Test
    fun курсор_null_означает_серверную_копию() {
        // Так и надо на первом подключении: своя копия может быть старше, и тогда часть
        // событий приедет дважды. Дубли безвредны, но платить трафиком незачем.
        assertEquals("""{"event":"sync.pull","cursor":null,"limit":100}""", protocol.pullFrame(null))
        assertEquals("""{"event":"sync.pull","cursor":42,"limit":10}""", protocol.pullFrame(42, 10))
    }

    @Test
    fun предел_страницы_проверяется_у_нас_а_не_на_сервере() {
        // Сервер молча урежет всё, что вне 1..500, до 100 — и это выглядело бы как
        // «сервер теряет события».
        assertFailsWith<IllegalArgumentException> { protocol.pullFrame(null, 0) }
        assertFailsWith<IllegalArgumentException> {
            protocol.pullFrame(null, EventStreamProtocol.MAX_LIMIT + 1)
        }
    }

    @Test
    fun подтверждение_только_положительного_события() {
        assertEquals("""{"event":"ack","event_id":7}""", protocol.ackFrame(7))
        // Ноль у сервера означает «нет идентификатора», и он такой ack игнорирует:
        // клиент решил бы, что курсор двинулся, а он стоит.
        assertFailsWith<IllegalArgumentException> { protocol.ackFrame(0) }
        assertFailsWith<IllegalArgumentException> { protocol.ackFrame(-1) }
    }

    // ── кадры сервера ────────────────────────────────────────────────────────

    @Test
    fun подтверждение_токена_даёт_готовность() {
        val decision = protocol.decide("""{"event":"ok","device_id":"d-1"}""")
        assertEquals(EventStreamProtocol.Decision.Ready("d-1"), decision)
    }

    @Test
    fun сообщение_разбирается_целиком() {
        val decision = protocol.decide(messageFrame())

        assertIs<EventStreamProtocol.Decision.Deliver>(decision)
        assertEquals(5, decision.event.eventId)
        assertEquals("chat-1", decision.event.chatId)
        assertEquals(77, decision.event.messageId)
        assertContentEquals(envelope, decision.event.envelope)
    }

    @Test
    fun неполное_сообщение_пропускается_но_курсор_двигает() {
        // Записывать нечего, а курсор двигать надо: иначе он застрянет на испорченном
        // событии навсегда, и канал встанет целиком.
        val decision = protocol.decide("""{"event":"message.new","event_id":9,"chat_id":"c"}""")

        assertIs<EventStreamProtocol.Decision.Skip>(decision)
        assertEquals(9, decision.eventId, "курсор обязан двинуться дальше испорченного")
    }

    @Test
    fun конверт_не_base64url_это_пропуск_а_не_падение() {
        val decision = protocol.decide(
            """{"event":"message.new","event_id":9,"chat_id":"c","message_id":1,"envelope":"!!!"}""",
        )
        assertIs<EventStreamProtocol.Decision.Skip>(decision)
    }

    @Test
    fun догон_сообщает_остаток() {
        // more = true означает «есть ещё», и следующую страницу обязан попросить клиент.
        // Не попросит — остаток истории не приедет, а канал будет выглядеть исправным.
        val decision = protocol.decide(
            """{"event":"sync.done","count":100,"next_cursor":250,"more":true}""",
        )
        assertEquals(EventStreamProtocol.Decision.SyncDone(100, 250, true), decision)

        val last = protocol.decide("""{"event":"sync.done","count":7,"next_cursor":257,"more":false}""")
        assertEquals(EventStreamProtocol.Decision.SyncDone(7, 257, false), last)
    }

    @Test
    fun промежуток_требует_догона_историей_а_не_продолжения() {
        // Главное правило приёма. sync.gap означает, что события до next_cursor сервер
        // удалил по сроку хранения: живой канал их не принесёт никогда. Молча продолжить
        // с этого места — значит навсегда потерять переписку за промежуток.
        val decision = protocol.decide("""{"event":"sync.gap","next_cursor":900}""")

        assertIs<EventStreamProtocol.Decision.NeedHistory>(decision)
        assertEquals(900, decision.fromCursor)
    }

    @Test
    fun беда_сервера_отличается_от_испорченного_кадра() {
        // Первое — повторить позже, второе — пропустить. Одно решение на два случая
        // означало бы либо вечный повтор мусора, либо потерю живого канала.
        val trouble = protocol.decide("""{"event":"error","code":"internal"}""")
        assertEquals(EventStreamProtocol.Decision.ServerTrouble("internal"), trouble)

        assertIs<EventStreamProtocol.Decision.Skip>(protocol.decide("не json"))
    }

    @Test
    fun незнакомый_кадр_двигает_курсор() {
        // typing, receipt, presence — сервер обещает их следующими итерациями. Не
        // подтверждать непонятное «чтобы не потерять» значило бы остановить канал
        // целиком из-за кадра, который мы всё равно не умеем прочитать.
        val decision = protocol.decide("""{"event":"typing","event_id":31,"chat_id":"c"}""")

        assertIs<EventStreamProtocol.Decision.Skip>(decision)
        assertEquals(31, decision.eventId)
        assertTrue(decision.reason.contains("typing"), "причина обязана называть кадр: ${decision.reason}")
    }

    @Test
    fun уже_подтверждённый_кадр_не_выходит_наружу() {
        // Доставка «хотя бы один раз» означает, что повторы будут: сервер досылает то,
        // что потеряла шина, и то, чьё подтверждение не доехало. Отличить одно от
        // другого на кадре нельзя — и не нужно, важно лишь не отдать дважды.
        val кадр = """{"event":"message.new","event_id":10,"chat_id":"c","message_id":7,"envelope":"AAAA"}"""

        val первый = protocol.decide(кадр, last = 9)
        assertIs<EventStreamProtocol.Decision.Deliver>(первый, "кадр новее курсора обязан дойти")

        val повтор = protocol.decide(кадр, last = 10)
        assertIs<EventStreamProtocol.Decision.Seen>(повтор)
        assertEquals(10, повтор.eventId)
    }

    @Test
    fun повтор_отбирается_у_любого_кадра_а_не_только_у_сообщения() {
        // Отбор стоит до разбора вида намеренно: кадры разбирают шесть разных мест, и
        // требовать идемпотентности от каждого значит однажды её где-то не потребовать.
        val кадры = listOf(
            """{"event":"call.incoming","event_id":5,"call_id":"c","room":"r","kind":"audio","from":"u"}""",
            """{"event":"key.rotated","event_id":5,"group_id":"g"}""",
            """{"event":"typing","event_id":5,"chat_id":"c"}""",
        )
        for (кадр in кадры) {
            assertIs<EventStreamProtocol.Decision.Seen>(protocol.decide(кадр, last = 5), "кадр «$кадр»")
        }
    }

    @Test
    fun кадры_без_номера_курсором_не_отбираются() {
        // sync.done, sync.gap и ok — не события, а слова о ходе разговора. Отбери их по
        // курсору — и догон встал бы: его окончание просто не дошло бы до вызывающего.
        assertIs<EventStreamProtocol.Decision.SyncDone>(
            protocol.decide("""{"event":"sync.done","count":0,"next_cursor":100,"more":false}""", last = 100),
        )
        assertIs<EventStreamProtocol.Decision.NeedHistory>(
            protocol.decide("""{"event":"sync.gap","next_cursor":100}""", last = 100),
        )
        assertIs<EventStreamProtocol.Decision.Ready>(
            protocol.decide("""{"event":"ok","device_id":"d"}""", last = 100),
        )
    }

    @Test
    fun мусор_не_роняет_канал() {
        for (garbage in listOf("", "{}", "[]", "не json", """{"event":123}""")) {
            val decision = protocol.decide(garbage)
            assertIs<EventStreamProtocol.Decision.Skip>(decision, "вход «$garbage» обязан быть пропуском")
        }
    }
}
