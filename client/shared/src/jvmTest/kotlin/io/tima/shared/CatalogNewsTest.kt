package io.tima.shared

import io.tima.domain.chat.ActiveNotice
import io.tima.domain.chat.ChannelInfo
import io.tima.domain.chat.CommunityPage
import io.tima.domain.chat.GroupInfo
import io.tima.domain.chat.GroupKind
import io.tima.domain.chat.GroupRole
import io.tima.domain.chat.NoticeCounts
import io.tima.domain.chat.NoticeTab
import io.tima.domain.chat.NoticeWhat
import io.tima.feature.group.SocialState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

/** Число раздела — по сущностям (ПЛАН-(ДС) §7.2); опрос — только на экране (§6). */
@OptIn(ExperimentalCoroutinesApi::class)
class CatalogNewsTest {

    private fun group(id: String, folder: String? = null) =
        GroupInfo(groupId = id, title = id, myRole = GroupRole.Member, kind = GroupKind.Public, communityId = folder)

    private fun channel(id: String, folder: String? = null) =
        ChannelInfo(channelId = id, title = id, owner = false, moderator = false, isPublic = true, secret = false, communityId = folder)

    @Test
    fun раздел_считает_группы_каналы_и_лежащее_в_его_папках() {
        val social = SocialState(
            mine = listOf(group("г1"), group("г2", "папка")),
            channels = listOf(channel("к1"), channel("к2", "папка"), channel("к3", "чужая папка")),
            communities = listOf(CommunityPage("папка", "Двор", owner = false, admin = false, subscribed = true)),
        )
        val news = NoticeCounts(
            listOf("г1", "г2").map { ActiveNotice(NoticeTab.Groups, it, NoticeWhat.Message) } +
                listOf("к1", "к2", "к3").map { ActiveNotice(NoticeTab.Channels, it, NoticeWhat.Message) },
        )
        // Группа папки своего раздела не имеет: лежит там, где папка, что бы ни помнила база.
        val sections = mapOf("community:папка" to "дом", "group:г1" to "работа", "group:г2" to "работа")
        fun inSection(section: String?) = catalogNews(social, news, { sections[it].orEmpty() }, section)
        assertEquals(2, inSection("дом"), "группа и канал папки — по одной")
        assertEquals(1, inSection("работа"))
        assertEquals(2, inSection(""), "каналы без раздела — в общем, и чужая папка их не забирает")
        assertEquals(5, inSection(null))
        assertEquals(news.tab(NoticeTab.Groups) + news.tab(NoticeTab.Channels), inSection(null), "сумма разделов — не число окна")
    }

    @Test
    fun опрос_молчит_в_свёрнутом_и_спрашивает_сразу_по_возвращении() = runTest {
        val shown = MutableStateFlow(true)
        var asked = 0
        val job = launch { whileShown(shown, 60_000) { asked++ } }
        runCurrent()
        assertEquals(1, asked, "сразу")
        advanceTimeBy(60_001)
        assertEquals(2, asked, "раз в минуту")
        shown.value = false
        advanceTimeBy(600_000)
        assertEquals(2, asked, "свёрнутое приложение спрашивало")
        shown.value = true
        runCurrent()
        assertEquals(3, asked, "вернулись — сразу")
        job.cancel()
    }
}
