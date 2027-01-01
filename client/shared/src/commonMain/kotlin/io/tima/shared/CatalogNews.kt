package io.tima.shared

import io.tima.domain.chat.NoticeCounts
import io.tima.domain.chat.NoticeTab
import io.tima.feature.group.SocialState

/**
 * Число на разделе «Каталога» — по одной за группу и канал с новым (ПЛАН-(ДС) §7.2, решение 3а): те, что стоят в разделе
 * сами, и те, что лежат в его папках. Сама папка не считается: новое в двух её каналах — это 2. Тот же журнал
 * уведомлений, что у строк и у окна «Социум» (ЖУ2), поэтому сумма разделов и есть число окна.
 */
internal fun catalogNews(
    social: SocialState,
    counts: NoticeCounts,
    /** Раздел строки каталога: «group:номер», «channel:номер», «community:номер». */
    sectionOf: (String) -> String,
    /** Раздел; `null` — все. */
    section: String?,
): Int {
    val folders = social.communities.mapTo(HashSet()) { it.communityId }
    fun here(key: String, folder: String?): Boolean =
        section == null || sectionOf(if (folder != null && folder in folders) "community:$folder" else key) == section
    val groups = counts.entities(NoticeTab.Groups)
    val channels = counts.entities(NoticeTab.Channels)
    return social.mine.count { it.groupId in groups && here("group:" + it.groupId, it.communityId) } +
        social.channels.count { it.channelId in channels && here("channel:" + it.channelId, it.communityId) }
}
