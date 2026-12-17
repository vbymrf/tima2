package io.tima.domain.chat

import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Кому адресовано сообщение группы (ПЛАН-(УО)): на что ответ и кого упомянули — из готового тела. */
class GroupAddressingTest {

    private var clock = 1_000_000L
    private var asked = 0
    private var members: List<String>? = listOf("u-me", "u-anya", "u-bob", "u-bob2", "u-oleg")
    private val cards = mutableMapOf(
        "u-me" to ChatPerson(nick = "me"),
        "u-anya" to ChatPerson(userName = "Аня", nick = "anya"),
        "u-bob" to ChatPerson(userName = "Боб", nick = "bob_77"),
        "u-bob2" to ChatPerson(userName = "Боб"),
        "u-oleg" to ChatPerson(userName = "Олег"),
    )
    private val addressing = GroupAddressing(
        me = "u-me", now = { clock }, members = { asked++; members }, cards = { ids -> cards.filterKeys { it in ids } },
    )

    private suspend fun of(text: String, reply: RichBlock.Reply? = null) =
        addressing.of("g", DecodedLine(text, reply?.let { RichContent(listOf(it)) }))

    @Test
    fun ответ_называет_номер_только_своей_группы() = runTest {
        assertEquals(Addressed(7), of("да", RichBlock.Reply("u-anya", "g", 7)))
        assertEquals(Addressed(7), of("да", RichBlock.Reply("u-anya", "", 7)), "пустая переписка в теле — эта же")
        assertEquals(Addressed.NOBODY, of("да", RichBlock.Reply("u-anya", "другая", 7)), "номер другой переписки сервер понял бы как наш")
        assertEquals(0, asked, "без ников за составом не ходим")
    }

    @Test
    fun ники_участников_становятся_упоминаниями() = runTest {
        assertEquals(listOf("u-anya", "u-oleg"), of("@Anya и @Олег, гляньте").mentions, "по нику и по имени, регистр не важен")
        assertEquals(listOf("u-bob"), of("@bob_77!").mentions)
        assertTrue(of("@Боб, привет").mentions.isEmpty(), "двое Бобов — имя не выбирает никого")
        assertTrue(of("@me и @незнакомец, почта a@anya.ru").mentions.isEmpty(), "я сам, чужой и адрес почты")
    }

    @Test
    fun кому_ответили_тот_не_упомянут_второй_раз() = runTest {
        assertEquals(Addressed(7, listOf("u-oleg")), of("@anya @Олег", RichBlock.Reply("u-anya", "g", 7)))
    }

    @Test
    fun не_больше_десяти() = runTest {
        members = (1..15).map { "u-$it" }
        members!!.forEach { cards[it] = ChatPerson(nick = "n" + it.drop(2)) }
        assertEquals(GroupAddressing.MAX_MENTIONS, of((1..15).joinToString(" ") { "@n$it" }).mentions.size)
    }

    @Test
    fun без_связи_сообщение_уходит_без_упомянутых_а_состав_спрашивается_не_каждый_раз() = runTest {
        members = null
        assertEquals(Addressed(7), of("@Олег", RichBlock.Reply("u-anya", "g", 7)), "ответ остаётся: для него состав не нужен")
        members = listOf("u-me", "u-anya")
        of("@anya")
        val before = asked
        repeat(5) { of("@anya") }
        assertEquals(before, asked, "запомнено")
        // Новый человек в группе: ник не нашёлся — переспросить, но не чаще раза в минуту.
        members = listOf("u-me", "u-anya", "u-oleg")
        assertTrue(of("@Олег").mentions.isEmpty())
        clock += 61_000
        assertEquals(listOf("u-oleg"), of("@Олег").mentions)
    }

    @Test
    fun свой_ник_в_тексте_узнаётся_словом_а_не_куском() {
        val me = ChatPerson(userName = "Борис", nick = "boris")
        assertTrue(NickReply.names("ну (@Boris), как?", me))
        assertTrue(NickReply.names("@борис", me))
        assertFalse(NickReply.names("@boris2 и boris, почта x@boris", me))
        assertFalse(NickReply.names("@", ChatPerson()), "у кого ни ника, ни имени — того не упомянуть")
    }
}
