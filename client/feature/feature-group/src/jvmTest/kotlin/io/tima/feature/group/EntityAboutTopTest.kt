package io.tima.feature.group

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import io.tima.core.ui.TimaSpacing
import io.tima.domain.chat.EntityKind
import io.tima.domain.chat.EntityReach
import io.tima.domain.chat.EntityType
import io.tima.domain.chat.GroupRole
import io.tima.testui.capture
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Верх «Описания» (заказчик 2026-12-09, вариант А макета `пробы-социум/описание-сущности.html`): полоса положения и
 * уведомлений во всю ширину, панель кнопок одной плашкой; порядок ячеек всегда один.
 */
class EntityAboutTopTest {
    private fun act(tag: String, main: Boolean = false) = PageAction(tag, PageGlyphs.more, tag, {}, main)

    @Test
    fun порядок_ячеек_всегда_подписаться_поделиться_настройки_ещё() {
        val cells = panelCells(
            join = act(PageTags.JOIN, main = true), leave = null,
            share = act(PageTags.SHARE), settings = act(PageTags.NOTIFY), more = act(PageTags.MORE),
        )
        assertEquals(listOf(PageTags.JOIN, PageTags.SHARE, PageTags.NOTIFY, PageTags.MORE), cells.map { it.tag })
    }

    @Test
    fun внутри_первой_стоит_отписаться_а_чего_нет_то_пропущено() {
        val inside = panelCells(join = null, leave = act(PageTags.LEAVE), share = null, settings = act(PageTags.NOTIFY), more = act(PageTags.MORE))
        assertEquals(listOf(PageTags.LEAVE, PageTags.NOTIFY, PageTags.MORE), inside.map { it.tag })
        // Владелец не уходит — первой ячейки нет, остальные на своих местах.
        val owner = panelCells(join = null, leave = null, share = act(PageTags.SHARE), settings = act(PageTags.NOTIFY), more = act(PageTags.MORE))
        assertEquals(listOf(PageTags.SHARE, PageTags.NOTIFY, PageTags.MORE), owner.map { it.tag })
    }

    /** Сообщество — папка (ADR-0054): подписки и уведомлений у него нет, первой стоит «Открыть». */
    @Test
    fun у_сообщества_ни_подписки_ни_уведомлений_а_роль_видит_команда() {
        val w = io.tima.core.words.RussianSociumWords
        fun states(role: GroupRole?, inside: Boolean, blocked: Boolean = false) =
            pageStates(folder = true, role, inside, group = false, NotifyState.On, blocked, w).map { it.first }
        assertEquals(emptyList(), states(null, inside = false))
        assertEquals(emptyList(), states(GroupRole.Member, inside = true), "читателю сказано «Подписан»")
        assertEquals(listOf(w.pillOwner), states(GroupRole.Owner, inside = true))
        assertEquals(listOf(w.messagesBlockedMark), states(GroupRole.Member, inside = true, blocked = true))
        // У канала — как прежде.
        assertEquals(
            listOf(w.subscribed, w.notifyOn),
            pageStates(folder = false, GroupRole.Member, inside = true, group = false, NotifyState.On, false, w).map { it.first },
        )
        for (dark in listOf(false, true)) {
            capture("описание-верх-сообщество-${if (dark) "тёмная" else "светлая"}", 360, 330, dark = dark) {
                Box(Modifier.padding(TimaSpacing.about4)) {
                    EntityAboutTop(
                        title = "Северный двор", type = EntityType(EntityKind.Community, EntityReach.Public), role = GroupRole.Member,
                        inside = true, group = false, notify = NotifyState.On,
                        onJoin = null, onNotify = null, onLeave = null, onWrite = {}, onShare = {}, onOpen = {},
                        showLevels = null, onShowLevels = {}, count = "подписчиков: 42", about = "Дом, двор и соседи.", onFind = {},
                    )
                }
            }
        }
    }

    @Test
    fun в_личную_группу_просятся_в_публичную_вступают_на_канал_подписываются() {
        val w = io.tima.core.words.RussianWords
        assertEquals("Попроситься", joinWord(EntityType(EntityKind.Group, EntityReach.Personal), w))
        assertEquals("Вступить", joinWord(EntityType(EntityKind.Group, EntityReach.Public), w))
        assertEquals("Подписаться", joinWord(EntityType(EntityKind.Channel, EntityReach.Personal), w))
    }

    @Test
    fun верх_описания_у_гостя_и_у_подписчика_рисуется_по_разному() {
        for (dark in listOf(false, true)) {
            val theme = if (dark) "тёмная" else "светлая"
            val guest = capture("описание-верх-гость-канала-$theme", 360, 330, dark = dark) {
                Box(Modifier.padding(TimaSpacing.about4)) {
                    EntityAboutTop(
                        title = "Городские прогулки", type = EntityType(EntityKind.Channel, EntityReach.Public), role = null,
                        inside = false, group = false, notify = NotifyState.Off,
                        onJoin = {}, onNotify = {}, onLeave = null, onWrite = {}, onShare = {},
                        showLevels = null, onShowLevels = {}, count = "подписчиков: 318",
                        about = "Маршруты выходного дня по старому городу.", onFind = {},
                    )
                }
            }
            val member = capture("описание-верх-подписчик-канала-$theme", 360, 330, dark = dark) {
                Box(Modifier.padding(TimaSpacing.about4)) {
                    EntityAboutTop(
                        title = "Городские прогулки", type = EntityType(EntityKind.Channel, EntityReach.Public), role = GroupRole.Member,
                        inside = true, group = false, notify = NotifyState.On,
                        onJoin = null, onNotify = {}, onLeave = {}, onWrite = {}, onShare = {},
                        showLevels = null, onShowLevels = {}, count = "подписчиков: 318",
                        about = "Маршруты выходного дня по старому городу.", onFind = {},
                    )
                }
            }
            capture("описание-верх-владелец-группы-$theme", 360, 330, dark = dark) {
                Box(Modifier.padding(TimaSpacing.about4)) {
                    EntityAboutTop(
                        title = "Садоводы района", type = EntityType(EntityKind.Group, EntityReach.Public), role = GroupRole.Owner,
                        inside = true, group = true, notify = NotifyState.Off,
                        onJoin = null, onNotify = {}, onLeave = null, onWrite = {}, onShare = {},
                        showLevels = null, onShowLevels = {}, count = "участников: 24",
                        about = "Рассада, семена, обмен урожаем.", onFind = {},
                    )
                }
            }
            assertTrue(guest.difference(member) > 0.0, "$theme: гость и подписчик выглядят одинаково")
            capture("описание-лист-ещё-$theme", 360, 140, dark = dark) {
                Box(Modifier.padding(TimaSpacing.about4)) {
                    MoreList(listOf(PageAction("Написать", PageGlyphs.write, PageTags.WRITE, {}), PageAction("Найти", PageGlyphs.find, PageTags.FIND, {}))) {}
                }
            }
        }
    }
}
