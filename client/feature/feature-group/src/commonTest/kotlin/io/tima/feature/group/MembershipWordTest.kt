package io.tima.feature.group

import io.tima.core.words.RussianSociumWords
import io.tima.domain.chat.GroupRole
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Плашка членства в «Описании» сущности (заказчик 2026-11-30: «там владелец — Подписан… нужно писать модератор и т. д.
 * вместо Подписан»): команда видит свою роль, участник и подписчик — как прежде.
 */
class MembershipWordTest {
    private val w = RussianSociumWords

    @Test
    fun владелец_админ_и_модератор_видят_роль_а_не_подписан() {
        assertEquals("Владелец", membershipWord(GroupRole.Owner, inside = true, group = false, w))
        assertEquals("Админ", membershipWord(GroupRole.Admin, inside = true, group = false, w))
        assertEquals("Модератор", membershipWord(GroupRole.Moderator, inside = true, group = true, w))
    }

    @Test
    fun подписчик_и_участник_как_прежде() {
        assertEquals("Подписан", membershipWord(GroupRole.Member, inside = true, group = false, w))
        assertEquals("Не подписан", membershipWord(null, inside = false, group = false, w))
        assertEquals("Участник", membershipWord(GroupRole.Member, inside = true, group = true, w))
    }
}
