package io.tima.domain.chat

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Свои ссылки приложения (ПЛАН-(СЦ) СЦ2): карточка приглашения и ссылка на сущность. */
class EntityInvitesTest {

    @Test
    fun ссылка_приглашения_туда_и_обратно() {
        val url = EntityInvites.inviteLink("i-1")
        assertEquals("https://tim-a.ru/i/i-1", url, "с 297 — на домене ссылок")
        assertEquals("i-1", EntityInvites.inviteIdOf(url))
        assertNull(EntityInvites.inviteIdOf("tima://invite/i-1"), "прежние ссылки не поддерживаются (2026-12-09)")
        assertEquals("i-1", EntityInvites.inviteIdOf("https://timadd.ru/i/i-1"), "любой сайт TIMA")
        assertEquals("i-1", EntityInvites.inviteIdOf("tima://i/i-1"), "кнопка страницы сайта")
        assertEquals("i-1", EntityInvites.inviteIdOf("http://www.tim-a.ru/i/i-1/?x=1"))
        assertEquals(true, EntityInvites.isOwn(url))
        assertEquals(false, EntityInvites.isOwn("https://tim-a.ru/download"))
        assertNull(EntityInvites.inviteIdOf("https://tima.example/invite/i-1"), "чужая ссылка — не приглашение")
        assertNull(EntityInvites.inviteIdOf("https://tim-a.ru/i/"), "без номера — не приглашение")
    }

    @Test
    fun три_сайта_tima_свои_по_умолчанию_tim_a() {
        // Заказчик 2026-12-09: «три сайта уже timadd.ru, tim-a.ru, пацак.рф… по умолчанию — tim-a.ru».
        assertEquals("Xk3f9QaB", EntityInvites.linkKeyOf("https://timadd.ru/e/Xk3f9QaB"))
        assertEquals("Xk3f9QaB", EntityInvites.linkKeyOf("https://пацак.рф/e/Xk3f9QaB"))
        assertEquals("Xk3f9QaB", EntityInvites.linkKeyOf("https://xn--80aa4ar0b.xn--p1ai/e/Xk3f9QaB"), "кириллический — записью для сети")
        assertEquals("Xk3f9QaB", EntityInvites.linkKeyOf("https://www.timadd.ru/e/Xk3f9QaB"))
        assertNull(EntityInvites.linkKeyOf("https://timadd.ru/install.html"), "страница сайта — не ссылка на сущность")
        assertNull(EntityInvites.linkKeyOf("https://api.xn--80aa4ar0b.xn--p1ai/e/Xk3f9QaB"), "адрес сервера — не сайт")
        assertNull(EntityInvites.linkKeyOf("tima://entity/channel/c-7"), "прежние ссылки не поддерживаются")
        assertEquals("https://tim-a.ru/e/Xk3f9QaB", EntityInvites.webLink("Xk3f9QaB"), "по умолчанию — tim-a.ru")
    }

    @Test
    fun веб_ссылка_с_кодом_или_именем() {
        val url = EntityInvites.webLink("Xk3f9QaB")
        assertEquals("https://tim-a.ru/e/Xk3f9QaB", url)
        assertEquals("Xk3f9QaB", EntityInvites.linkKeyOf(url))
        assertEquals("Xk3f9QaB", EntityInvites.linkKeyOf("http://www.tim-a.ru/e/Xk3f9QaB/?from=tg"), "www, http, хвост")
        assertEquals("Xk3f9QaB", EntityInvites.linkKeyOf("tima://e/Xk3f9QaB"), "кнопка «Открыть в TIMA» сайта")
        assertEquals("gorodskie_progulki", EntityInvites.linkKeyOf("https://tim-a.ru/e/gorodskie_progulki"), "имя")
        // Своя ссылка с чем угодно после /e/ — открывается в приложении, а годится ли ключ — отдельно.
        assertEquals("short", EntityInvites.linkKeyOf("https://tim-a.ru/e/short"))
        assertEquals(false, EntityInvites.validLinkKey("short"), "не код и не имя — «такой ссылки нет»")
        assertEquals(true, EntityInvites.validLinkKey("Xk3f9QaB"))
        assertEquals(true, EntityInvites.validLinkKey("gorodskie_progulki"))
        assertNull(EntityInvites.linkKeyOf("https://tim-a.ru/e/"), "пусто")
        assertNull(EntityInvites.linkKeyOf("https://tima-a.ru/e/Xk3f9QaB"), "чужой домен")
        assertNull(EntityInvites.linkKeyOf("https://tim-a.ru/download"), "страница портала — не ссылка на сущность")
    }

    @Test
    fun имя_сущности_как_ник_от_15_до_32() {
        assertEquals(true, EntityInvites.validName("gorodskie_progulki"))
        assertEquals(false, EntityInvites.validName("progulki"), "короче 15 — в резерве")
        assertEquals(false, EntityInvites.validName("gorodskie-progulki"), "дефис — нет")
        assertEquals(false, EntityInvites.validName("городские_прогулки"), "кириллица — нет")
        assertEquals(false, EntityInvites.validName("a".repeat(33)), "длиннее 32")
    }

    @Test
    fun тип_группы_по_виду_и_признаку() {
        assertEquals(EntityType(EntityKind.Group, EntityReach.Personal, true), EntityType.group(GroupKind.Personal, true))
        assertEquals(EntityType(EntityKind.Group, EntityReach.Public, false), EntityType.group(GroupKind.Public, false))
        assertEquals(EntityReach.Personal, EntityType.group(null, false).reach, "вид неизвестен — как личная: строже")
    }
}
