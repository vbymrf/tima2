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
        assertEquals("i-1", EntityInvites.inviteIdOf("tima://invite/i-1"), "прежние карточки открываются")
        assertEquals("i-1", EntityInvites.inviteIdOf("tima://i/i-1"), "кнопка страницы сайта")
        assertEquals("i-1", EntityInvites.inviteIdOf("http://www.tim-a.ru/i/i-1/?x=1"))
        assertEquals(true, EntityInvites.isOwn(url))
        assertEquals(false, EntityInvites.isOwn("https://tim-a.ru/download"))
        assertNull(EntityInvites.inviteIdOf("https://tima.example/invite/i-1"), "чужая ссылка — не приглашение")
        assertNull(EntityInvites.inviteIdOf("tima://invite/"), "без номера — не приглашение")
        assertNull(EntityInvites.inviteIdOf("tima://invite/a/b"), "лишний путь — не приглашение")
    }

    @Test
    fun ссылка_на_сущность_туда_и_обратно() {
        val url = EntityInvites.entityLink(EntityKind.Community, "c-7")
        assertEquals("tima://entity/community/c-7", url)
        assertEquals(EntityKind.Community to "c-7", EntityInvites.entityOf(url))
        assertNull(EntityInvites.entityOf("tima://entity/planet/x"), "неизвестный вид")
        assertNull(EntityInvites.entityOf("tima://entity/group/"), "без номера")
    }

    @Test
    fun веб_ссылка_с_кодом_туда_и_обратно() {
        val url = EntityInvites.webLink("Xk3f9QaB")
        assertEquals("https://tim-a.ru/e/Xk3f9QaB", url)
        assertEquals("Xk3f9QaB", EntityInvites.linkCodeOf(url))
        assertEquals("Xk3f9QaB", EntityInvites.linkCodeOf("http://www.tim-a.ru/e/Xk3f9QaB/?from=tg"), "www, http, хвост")
        assertEquals("Xk3f9QaB", EntityInvites.linkCodeOf("tima://e/Xk3f9QaB"), "кнопка «Открыть в ТИМЕ» сайта")
        assertNull(EntityInvites.linkCodeOf("https://tim-a.ru/e/short"), "короче восьми")
        assertNull(EntityInvites.linkCodeOf("https://tim-a.ru/e/Xk3f9Qa!"), "не латиница и цифры")
        assertNull(EntityInvites.linkCodeOf("https://tima-a.ru/e/Xk3f9QaB"), "чужой домен")
        assertNull(EntityInvites.linkCodeOf("https://tim-a.ru/download"), "страница портала — не ссылка на сущность")
    }

    @Test
    fun тип_группы_по_виду_и_признаку() {
        assertEquals(EntityType(EntityKind.Group, EntityReach.Personal, true), EntityType.group(GroupKind.Personal, true))
        assertEquals(EntityType(EntityKind.Group, EntityReach.Public, false), EntityType.group(GroupKind.Public, false))
        assertEquals(EntityReach.Personal, EntityType.group(null, false).reach, "вид неизвестен — как личная: строже")
    }
}
