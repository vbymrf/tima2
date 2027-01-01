package io.tima.feature.group

import io.tima.domain.chat.CommunityItem
import io.tima.domain.chat.CommunityKinds
import io.tima.testui.capture
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Сообщество — папка (заказчик 2026-12-10, макет `пробы-социум/сообщество-папка.html`): строки состава, закрепление
 * «Звуковые чаты» — серое вне чата и салатовое в чате, список чатов, «Управление → Состав».
 */
class CommunityFolderSnapshotTest {
    private val items = listOf(
        CommunityItem(CommunityKinds.CHANNEL, "c1", "Новости района", members = 31),
        CommunityItem(CommunityKinds.GROUP, "g1", "Садоводы района", members = 8),
        CommunityItem(CommunityKinds.GROUP, "g2", "Совет дома", personal = true, members = 3),
    )
    private val state = CommunityState(title = "Северная группа", items = items, owner = true, people = 42, loaded = true,
        linkable = listOf(CommunityItem(CommunityKinds.CHANNEL, "c9", "Прогулки"), CommunityItem(CommunityKinds.GROUP, "g9", "Родня", personal = true)))
    private val rooms = listOf(
        VoiceRoomLine("r1", "Вечерний разговор", now = 4, max = 10, mine = true),
        VoiceRoomLine("r2", "Планёрка совета", now = 2, max = 8),
        VoiceRoomLine("r3", "Дворовый эфир", now = 0, max = 25),
        VoiceRoomLine("r4", "Клуб садоводов", now = 6, max = 6),
    )

    @Test
    fun папка_закрепление_список_и_состав_рисуются() {
        for (dark in listOf(false, true)) {
            val theme = if (dark) "тёмная" else "светлая"
            val out = capture("сообщество-папка-$theme", 360, 520, dark = dark) {
                CommunityScreen(state = state, onBack = {}, onOpenItem = {}, onAbout = {}, onMenu = {},
                    voicePin = VoicePin(rooms = 3, talking = 6))
            }
            val inChat = capture("сообщество-папка-в-чате-$theme", 360, 520, dark = dark) {
                CommunityScreen(state = state, onBack = {}, onOpenItem = {}, onAbout = {}, onMenu = {},
                    voicePin = VoicePin(rooms = 3, talking = 6, mine = "Вечерний разговор", mineNow = 4, mineMax = 10))
            }
            assertTrue(out.difference(inChat) > 0.0, "$theme: закрепление в чате как вне чата")
            val list = capture("звуковые-чаты-список-$theme", 360, 520, dark = dark) {
                VoiceRoomsScreen(title = "Северная группа", rooms = rooms, onEnter = {}, onBack = {})
            }
            val none = capture("звуковые-чаты-пусто-$theme", 360, 520, dark = dark) {
                VoiceRoomsScreen(title = "Северная группа", rooms = emptyList(), onEnter = {}, onBack = {})
            }
            assertTrue(list.difference(none) > 0.0, "$theme: строки чатов не нарисовались")
            val composition = capture("состав-папки-$theme", 360, 560, dark = dark) {
                CompositionScreen(title = "Северная группа", state = state, onMove = { _, _ -> }, onUnlink = {}, onLink = {},
                    onCloseTrouble = {}, onBack = {})
            }
            val manage = capture("звуковые-чаты-управление-$theme", 360, 560, dark = dark) {
                ManageVoiceScreen(title = "Северная группа", rooms = rooms, onCreate = {}, onSettings = { _, _, _, _, _ -> }, onBack = {})
            }
            assertTrue(composition.difference(manage) > 0.0, "$theme: «Состав» как «Звуковые чаты»")
            // Гость: ни в одной сущности не состоит — сказано, куда идти; владельцу — нет.
            val guest = capture("сообщество-папка-гость-$theme", 360, 520, dark = dark) {
                CommunityScreen(state = state.copy(owner = false), onBack = {}, onOpenItem = {}, onAbout = {})
            }
            assertTrue(guest.difference(out) > 0.0, "$theme: гостю не сказано, как вступить")
            val person = SubscriberLine("u1", "Анна Северная", "", excludable = true, about = "Новости района, Садоводы района")
            capture("люди-сообщества-$theme", 360, 520, dark = dark) {
                SubscribersScreen(
                    title = "Северная группа", tabs = {},
                    people = listOf(SubscriberLine("me", "Вы", "владелец", excludable = false, about = "Новости района, Садоводы района, Совет дома"), person),
                    onExclude = {}, onBack = {}, banned = listOf(SubscriberLine("u9", "Борис", "", excludable = false)),
                    about = io.tima.core.words.RussianWords.communities.wholeAtOnce, onInvite = {},
                )
            }
        }
    }
}
