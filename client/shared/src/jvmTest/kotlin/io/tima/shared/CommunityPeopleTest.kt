package io.tima.shared

import io.tima.domain.chat.CommunityItem
import io.tima.domain.chat.CommunityKinds
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Люди сообщества складывает устройство из его групп и каналов (ADR-0054). */
class CommunityPeopleTest {
    private val news = CommunityItem(CommunityKinds.CHANNEL, "к1", "Новости", members = 2, mine = true)
    private val yard = CommunityItem(CommunityKinds.GROUP, "г1", "Двор", members = 2, mine = true)
    private val council = CommunityItem(CommunityKinds.GROUP, "г2", "Совет дома", personal = true, members = 5)

    @Test
    fun человек_одна_строка_со_всеми_своими_сущностями() = runTest {
        val got = folderPeople(listOf(news, yard, council)) { item ->
            when (item.id) {
                "к1" -> listOf("анна", "борис")
                "г1" -> listOf("борис", "вера")
                // Личная группа, где меня нет: состав мне не открыт — её людей в списке нет, остальные есть.
                else -> emptyList()
            }
        }
        assertEquals(
            listOf(
                FolderPerson("анна", listOf("Новости")),
                FolderPerson("борис", listOf("Новости", "Двор")),
                FolderPerson("вера", listOf("Двор")),
            ),
            got,
        )
    }

    @Test
    fun папка_знает_что_меня_исключили_раньше_списков() {
        val items = listOf(news, yard, council)
        assertEquals(false, folderDisagrees(items) { _, id -> id != "г2" })
        assertEquals(true, folderDisagrees(items) { _, _ -> true }, "исключён из «Совета дома», а списки его ещё держат")
        assertEquals(true, folderDisagrees(items) { _, id -> id == "к1" }, "вошёл во «Двор», а списки о нём не знают")
    }

    @Test
    fun одна_сущность_не_ответила_списка_нет() = runTest {
        // Короткий список читался бы как полный: «исключить» искали бы того, кого в нём не видно.
        assertNull(folderPeople(listOf(news, yard)) { if (it.id == "к1") listOf("анна") else null })
        assertEquals(emptyList(), folderPeople(emptyList()) { error("спрашивать некого") })
    }
}
