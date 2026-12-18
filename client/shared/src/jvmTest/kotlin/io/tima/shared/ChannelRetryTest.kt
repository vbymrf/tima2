package io.tima.shared

import io.tima.core.network.LinkState
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Пауза между подъёмами канала — У11.
 *
 * Проверяется не арифметика, а два решения, которые легко отменить одной строкой и не
 * заметить: основание берётся у **состояния связи** (оно выведено из настоящих журналов
 * испытаний, а не придумано), и потолок **не опускает** того, что состояние сказало.
 *
 * До этого здесь стояли жёсткие две секунды — тридцать попыток в минуту в тоннеле, без
 * конца и края. Пока канал жил вместе с окном, это было безвредно; служба живёт сутками.
 */
class ChannelRetryTest {

    /** Случайная добавка — наименьшая: проверяется сама лестница, разброс — отдельно. */
    private val ноль = object : Random() {
        override fun nextBits(bitCount: Int) = 0
    }

    private fun пауза(состояние: LinkState, подряд: Int) =
        Receiver.retryPause(состояние, подряд, random = ноль)

    @Test
    fun сервер_перезапустился_телефоны_возвращаются_вразброс_а_обрыв_сети_сразу() {
        val паузы = (1..500).map { Receiver.retryPause(LinkState.NO_NETWORK, 0, byServer = true) }
        assertTrue(паузы.all { it in 1_000..10_000 } && паузы.min() < 2_000 && паузы.max() > 9_000, "${паузы.min()}…${паузы.max()}")
        val заСекунду = паузы.groupingBy { it / 1_000 }.eachCount().values.max()
        assertTrue(заСекунду < 120, "в одну секунду пришли $заСекунду из 500")
        assertEquals(1_000, Receiver.retryPause(LinkState.NO_NETWORK, 0), "сеть моргнула у одного — ждать незачем: звонок звонит сорок пять секунд")
        // И дальше врозь: до пятой части сверху.
        val третья = (1..200).map { Receiver.retryPause(LinkState.NO_NETWORK, 3) }
        assertTrue(третья.min() >= пауза(LinkState.NO_NETWORK, 3) && третья.max() <= пауза(LinkState.NO_NETWORK, 3) * 6 / 5 && третья.toSet().size > 50)
    }

    @Test
    fun канал_не_поднимают_чаще_десяти_раз_в_минуту_по_какой_бы_причине() {
        // Отказ по токену сразу после обновления, мигающая сеть, глухой канал: каждый поднимает «сразу», и без общего предела
        // цикл молотил бы сервер со скоростью ответа.
        val темп = RaisePace()
        var часы = 0L
        val подъёмы = mutableListOf<Long>()
        while (часы < 10 * 60_000L) {
            часы += темп.next(часы)
            подъёмы += часы
            часы += 40
        }
        assertTrue(подъёмы.take(10).last() < 1_000, "первые десять — без задержки")
        assertTrue(подъёмы.size in 95..105, "за десять минут ${подъёмы.size}")
        assertEquals(0, темп.next(часы + 120_000), "минута прошла — снова сразу")
    }

    @Test
    fun первая_попытка_идёт_по_состоянию_связи() {
        // Сеть мигает и возвращается быстро; стена у оператора стоит часами. Разные
        // числа здесь — не вкус, а два разных явления.
        assertEquals(LinkState.ONLINE.retryDelayMs, пауза(LinkState.ONLINE, 1))
        assertEquals(LinkState.NO_NETWORK.retryDelayMs, пауза(LinkState.NO_NETWORK, 1))
        assertEquals(LinkState.BLOCKED.retryDelayMs, пауза(LinkState.BLOCKED, 1))
    }

    @Test
    fun канал_который_жил_поднимается_сразу_а_стена_со_второй_попытки() {
        // Беда 2026-12-17: мёртвый канал заметили — и ждали ещё две минуты, потому что «истёк срок»
        // молчащего сокета неотличим от стены у оператора.
        for (состояние in LinkState.entries) assertTrue(пауза(состояние, 0) <= 1_000, "$состояние: ждём после живого канала")
        assertEquals(LinkState.BLOCKED.retryDelayMs, пауза(LinkState.BLOCKED, 1))
    }

    @Test
    fun неудачи_подряд_разводят_паузу() {
        val первая = пауза(LinkState.NO_NETWORK, 1)
        val вторая = пауза(LinkState.NO_NETWORK, 2)
        val третья = пауза(LinkState.NO_NETWORK, 3)
        assertTrue(вторая > первая && третья > вторая, "пауза не растёт: $первая, $вторая, $третья")
    }

    @Test
    fun потолок_держит_даже_на_долгом_отсутствии_сети() {
        // Ночь без сети не должна кончиться паузой в час: вернувшуюся сеть надо
        // заметить, а не дождаться.
        for (подряд in 1..40) {
            assertTrue(
                пауза(LinkState.NO_NETWORK, подряд) <= Receiver.RETRY_CEILING_MS,
                "на $подряд-й попытке пауза выше потолка",
            )
        }
    }

    @Test
    fun потолок_не_опускает_того_что_сказало_состояние() {
        // У `BLOCKED` своя пауза БОЛЬШЕ потолка, и урезать её значило бы вернуться к
        // долблению в стену, которая стоит часами. Потолок здесь не применяется.
        assertTrue(LinkState.BLOCKED.retryDelayMs > Receiver.RETRY_CEILING_MS, "проверка потеряла смысл")
        assertEquals(LinkState.BLOCKED.retryDelayMs, пауза(LinkState.BLOCKED, 10))
    }

    @Test
    fun сторож_не_рвёт_честную_попытку() {
        // Попытку, которая соединяется медленно (тоннель, плохая сеть), рвать нельзя —
        // иначе канал не поднимется никогда. Сторож ждёт дольше самой длинной паузы и
        // смотрит на попытку несколько раз, прежде чем объявить её зависшей.
        assertTrue(Receiver.STUCK_MS > Receiver.RETRY_CEILING_MS, "сторож нетерпеливее паузы")
        assertTrue(Receiver.STUCK_MS >= 3 * Receiver.STUCK_CHECK_MS, "сторож смотрит слишком редко")
    }
}
