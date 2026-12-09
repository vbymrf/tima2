package io.tima.feature.group

import io.tima.domain.chat.ChatBook
import io.tima.domain.chat.ChatKind
import io.tima.domain.chat.CreateGroupChat
import io.tima.domain.chat.GroupCreateStep
import io.tima.domain.chat.GroupKind
import io.tima.domain.chat.GroupRegistry
import io.tima.domain.chat.GroupsStep
import io.tima.domain.chat.MemberStep
import io.tima.domain.chat.MembersStep
import io.tima.domain.chat.UserDirectory
import io.tima.domain.chat.UserLookup
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Создание группы глазами экрана.
 *
 * Проверяется ввод — то, что человек делает руками: набранное не теряется, повтор номера
 * называется словами, а непозванные номера не выдаются за провал.
 */
class NewGroupStoreTest {

    // ── правила мастера ─────────────────────────────────────────────────────

    @Test
    fun личная_группа_всегда_закрытая() = runTest {
        // Не запрет, а следствие: личную группу не находят поиском, значит «вступить
        // самому» некуда — сначала надо найти.
        val store = store(this)
        store.choseKind(GroupKind.Public)
        store.choseJoining(Joining.Open)
        assertEquals(Joining.Open, store.state.value.joining)

        store.choseKind(GroupKind.Personal)
        assertEquals(
            Joining.Closed,
            store.state.value.joining,
            "переключение на личную группу обязано поправить вступление, а не оставить невозможное сочетание",
        )

        store.choseJoining(Joining.Open)
        assertEquals(
            Joining.Closed,
            store.state.value.joining,
            "у личной группы открытое вступление выбирается — значит человек уедет с невозможным сочетанием",
        )
    }

    @Test
    fun недоступные_разделы_не_выбираются() = runTest {
        val store = store(this)
        store.choseSection(Section.Channel)
        assertEquals(
            Section.Group,
            store.state.value.section,
            "серый раздел выбрался: замысел показан, но нажать было нельзя",
        )
    }

    @Test
    fun шаги_идут_вперёд_и_назад_не_выпадая_за_края() = runTest {
        val store = store(this)
        assertEquals(Step.Section, store.state.value.step)
        store.back()
        assertEquals(Step.Section, store.state.value.step, "с первого шага назад некуда")

        repeat(5) { store.forward() }
        assertEquals(Step.Naming, store.state.value.step, "дальше последнего шага мастер не идёт")

        store.back()
        assertEquals(Step.Joining, store.state.value.step)
    }

    @Test
    fun вид_и_описание_уходят_в_создание() = runTest {
        val groups = FakeGroups()
        val store = store(this, groups)
        store.choseKind(GroupKind.Public)
        store.changedTitle("Ядро")
        store.changedDescription("Разбираем релизы по вторникам")
        store.create()
        runCurrent()

        assertEquals(GroupKind.Public, groups.lastKind, "вид группы не доехал до сервера")
        assertEquals("Разбираем релизы по вторникам", groups.lastDescription, "описание не доехало")
    }

    @Test
    fun номера_накапливаются_до_создания() = runTest {
        // Звать по одному после создания — это ротация ключа на каждого приглашённого.
        val store = store(this)
        store.changedNumber("+79990000002")
        store.addNumber()
        store.changedNumber("+79990000003")
        store.addNumber()

        assertEquals(listOf("+79990000002", "+79990000003"), store.state.value.numbers)
        assertEquals("", store.state.value.number)
    }

    @Test
    fun повтор_номера_называется_словами() = runTest {
        // Молча проглоченный повтор заставляет жать снова, думая, что не сработало.
        val store = store(this)
        store.changedNumber("+79990000002")
        store.addNumber()
        store.changedNumber("+79990000002")
        store.addNumber()

        assertEquals(1, store.state.value.numbers.size)
        assertTrue("уже в списке" in (store.state.value.trouble ?: ""))
    }

    @Test
    fun пустое_название_не_доходит_до_сети() = runTest {
        val network = FakeGroups()
        val store = store(this, network)
        store.create()
        runCurrent()

        assertNotNull(store.state.value.trouble)
        assertNull(store.state.value.created)
        assertEquals(0, network.creations, "запрос ушёл впустую")
    }

    @Test
    fun непозванные_показываются_отдельно_от_беды() = runTest {
        // Группа создана. Красный текст про сбой здесь означал бы, что дело не сделано.
        val store = store(this)
        store.changedTitle("Поход")
        store.changedNumber("+70000000000")
        store.addNumber()
        store.create()
        runCurrent()

        val state = store.state.value
        assertNotNull(state.created)
        assertEquals(listOf("+70000000000"), state.notInvited)
        assertNull(state.trouble)
    }

    @Test
    fun второе_нажатие_не_создаёт_вторую_группу() = runTest {
        val network = FakeGroups()
        val store = store(this, network)
        store.changedTitle("Поход")
        store.create()
        store.create()
        runCurrent()

        assertEquals(1, network.creations)
    }

    @Test
    fun сброс_очищает_экран() = runTest {
        val store = store(this)
        store.changedTitle("Поход")
        store.changedNumber("+79990000002")
        store.addNumber()
        store.reset()

        assertEquals(NewGroupState(), store.state.value)
    }

    // ── подделки ────────────────────────────────────────────────────────────

    @Test
    fun секретная_ставится_сразу_после_создания_и_только_если_отмечена() = runTest {
        // ПЛАН-(СЦ) СЦ2: «Секретная» — галочка на шаге имени; сервер получает признак сразу после рождения.
        val asked = mutableListOf<Triple<io.tima.domain.chat.EntityKind, String, Boolean>>()
        val secrecy = io.tima.domain.chat.EntitySecrecy { kind, id, secret -> asked += Triple(kind, id, secret); true }
        val plain = NewGroupStore(CreateGroupChat(FakeGroups(), Directory, EntryMemorable()), scope = this, secrecy = secrecy)
        plain.changedTitle("Явная")
        plain.create()
        runCurrent()
        assertTrue(asked.isEmpty(), "без галочки признак не ставится")

        val secret = NewGroupStore(CreateGroupChat(FakeGroups(), Directory, EntryMemorable()), scope = this, secrecy = secrecy)
        assertTrue(secret.secretAllowed)
        secret.changedTitle("Тайная")
        secret.choseSecret(true)
        secret.create()
        runCurrent()
        assertEquals(listOf(Triple(io.tima.domain.chat.EntityKind.Group, "gggggggg-0000-0000-0000-000000000001", true)), asked)
        assertNotNull(secret.state.value.created, "группа создана")
    }

    @Test
    fun имя_для_ссылки_проверяется_до_создания_и_занимается_после() = runTest {
        // ПЛАН-(СЦ) §1.21, заказчик 2026-12-09: «имя от 15 символов как ник при создании сущности».
        val claimed = mutableListOf<String>()
        var free: Boolean? = false
        val names = object : io.tima.domain.chat.EntityNames {
            override suspend fun free(name: String) = free
            override suspend fun claim(kind: io.tima.domain.chat.EntityKind, id: String, name: String): Boolean {
                claimed += "${kind.wire}:$id:$name"
                return true
            }
        }
        val groups = FakeGroups()
        val store = NewGroupStore(CreateGroupChat(groups, Directory, EntryMemorable()), scope = this, names = names)
        assertTrue(store.namesAllowed)
        store.changedTitle("Прогулки")

        store.changedLinkName("progulki")
        store.create()
        runCurrent()
        assertEquals(0, groups.creations, "короче 15 — не создаём")
        assertNotNull(store.state.value.trouble)

        store.changedLinkName("gorodskie_progulki")
        store.create()
        runCurrent()
        assertEquals(0, groups.creations, "занято — не создаём")
        assertNotNull(store.state.value.trouble)

        free = null
        store.create()
        runCurrent()
        assertEquals(0, groups.creations, "не узнали, свободно ли, — не создаём")

        free = true
        store.create()
        runCurrent()
        assertEquals(1, groups.creations)
        assertEquals(listOf("group:gggggggg-0000-0000-0000-000000000001:gorodskie_progulki"), claimed)
    }

    @Test
    fun без_имени_создаётся_как_прежде() = runTest {
        val claimed = mutableListOf<String>()
        val names = object : io.tima.domain.chat.EntityNames {
            override suspend fun free(name: String): Boolean? = error("без имени не спрашиваем")
            override suspend fun claim(kind: io.tima.domain.chat.EntityKind, id: String, name: String): Boolean { claimed += name; return true }
        }
        val store = NewGroupStore(CreateGroupChat(FakeGroups(), Directory, EntryMemorable()), scope = this, names = names)
        store.changedTitle("Поход")
        store.create()
        runCurrent()
        assertNotNull(store.state.value.created)
        assertTrue(claimed.isEmpty())
    }

    private fun store(scope: TestScope, network: FakeGroups = FakeGroups()) =
        NewGroupStore(CreateGroupChat(network, Directory, EntryMemorable()), scope = scope)

    private class FakeGroups : GroupRegistry {
        var creations = 0

        var lastKind: GroupKind? = null
        var lastDescription: String? = null

        override suspend fun create(title: String, kind: GroupKind, description: String): GroupCreateStep {
            creations++
            lastKind = kind
            lastDescription = description
            return GroupCreateStep.Created("gggggggg-0000-0000-0000-000000000001")
        }

        override suspend fun mine() = GroupsStep.Groups(emptyList())
        override suspend fun members(groupId: String) = MembersStep.Members(emptyList())
        override suspend fun addMember(groupId: String, userId: String) = MemberStep.Done
        override suspend fun removeMember(groupId: String, userId: String) = MemberStep.Done
    }

    private object Directory : UserDirectory {
        override suspend fun byPhone(phone: String): UserLookup =
            if (phone == "+79990000002") UserLookup.Found("u-2") else UserLookup.NotFound
    }

    private class EntryMemorable : ChatBook {
        override fun remember(chatId: String, kind: ChatKind, title: String?, peerId: String?) = Unit
    }
}
