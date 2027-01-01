package io.tima.shared

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import io.tima.core.diag.Journal
import io.tima.core.diag.LogCode
import io.tima.core.network.GroupsOverHttp
import io.tima.core.ui.Tima
import io.tima.core.ui.words
import io.tima.core.words.SociumWords
import io.tima.feature.group.SocialStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * **Социум** — держатель темы (ПЛАН-(РК) РК3): свои группы, каналы и сообщества, строки каталога (последнее
 * сообщение, число нового, заглушённость), роль и тип сущности, её раздел, аватары и описания — и то, что
 * открыто поверх: суперсообщение, пересылка, описание, комментарии.
 */
@Stable
internal class SociumDesk(val core: AppCore, sociumWords: SociumWords) : CoreNames by core {
    // Суперсообщение группы из «Описания» (ПЛАН-(ЗО) ЗО5): переписка откроется с редактором, в
    // котором уже стоят подкладки всех сообщений уровня 0.
    var superDraft by mutableStateOf<Pair<String, io.tima.domain.chat.ShowcaseDraft>?>(null)
    // Фото, пересылаемое из просмотра в другую переписку (2026-10-18): номер переписки, файл, вид.
    var forwardItems by mutableStateOf<Pair<String, List<io.tima.feature.chat.Forwarded>>?>(null)
    // Сообщение «Описания», открытое ради комментариев и оценки (ПЛАН-(СЦ) §1.18, 11): верх окна комментариев.
    var showcaseOpen by mutableStateOf<Pair<io.tima.domain.chat.ShowcaseLine, io.tima.domain.chat.ShowcaseExtra?>?>(null)
    /** Вопрос «Вступить в группу?» с «Рассказать на Стене» — JoinAskHost.kt. */
    var joinAsk by mutableStateOf<JoinAsk?>(null)
    // Основное сообщение окна комментариев: плашка с оценками и аватар в шапке (ПЛАН-(КВ), решения 3, 4, 11).
    var commentsTop by mutableStateOf<CommentsTop?>(null)
    // Окно 2 «Социум»: свои группы и карточки, которые открыли контакты. Списки живут
    // здесь, а не в оболочке: рама знает раму, работа с сервером — дело feature-group.
    // Снимок «Каталога» — в настройках устройства под номером личности (заказчик 2026-11-19): при запуске окно
    // сразу показывает прошлые строки, сеть потом обновляет.
    val social = SocialStore(
        GroupsOverHttp(network.groups), scope, network.communities,
        channels = {
            network.channels.mine()?.also { l -> assembled.liveStates?.listed("channel", l.map { it.channelId }.toSet()) }
        },
        restore = {
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                SocialSnapshot.decode(runCatching { environment.settings.all().first()[SocialSnapshot.key(session.userId)] }.getOrNull())
            }
        },
        keep = { s ->
            environment.settings.put(SocialSnapshot.key(session.userId), SocialSnapshot.encode(s))
            assembled.liveStates?.listed("group", s.mine.map { it.groupId }.toSet())
        },
    )
    // Под записью ответили — перечитываем страницу, если она открыта. Счётчик под записью
    // меняется сам, без нажатия (ADR-0024, следствие 5).
    //
    // Полки уведомлений в приложении нет вовсе: ни списка событий, ни значка, ни push.
    // Поэтому «уведомление автору» выполнено настолько, насколько есть куда его показать;
    // остальное заводится вместе с полкой, отдельной работой.
    private val commentPingWarm = Warm(assembled.commentPings)
    val commentPing get() = commentPingWarm.value
    private val socialStateWarm = Warm(social.state)
    val socialState get() = socialStateWarm.value
    private val mutedAllWarm = Warm(assembled.liveStates?.muted ?: kotlinx.coroutines.flow.MutableStateFlow(emptySet<String>()))
    val mutedAll get() = mutedAllWarm.value
    // Строки Социума (ПЛАН-(СЦ) СЦ3): последнее сообщение и его время — из своей базы (личные группы расшифрованы
    // здесь же) и из вершин «зашли, забрали» (открытые группы и каналы — текстом с сервера); что новее, то и в строке.
    private val sociumChatsWarm = Warm(environment.chats.list(io.tima.domain.chat.ObserveChats.MAX_PAGE), emptyList())
    val sociumChats get() = sociumChatsWarm.value
    private val sociumTopsWarm = Warm(assembled.liveStates?.tops ?: kotlinx.coroutines.flow.MutableStateFlow(emptyMap<String, LiveStates.Top>()))
    val sociumTops get() = sociumTopsWarm.value
    val sociumByChat by derivedStateOf { sociumChats.associateBy { it.chatId } }
    /**
     * Словарь Социума — состоянием: композиция кладёт сюда текущий (`rememberSociumDesk`), и строки
     * каталога, которые его читают, перерисовываются при смене языка.
     */
    var wordsNowSocium by mutableStateOf(sociumWords)
    val groupLook: (String) -> io.tima.feature.group.RowLook = { id ->
        val local = sociumByChat[id]
        val top = sociumTops["group:$id"]
        val localAt = local?.atMs ?: 0L
        val topAt = top?.atMs ?: 0L
        val at = maxOf(localAt, topAt).takeIf { it > 0 }
        // Удаление назначено (СЦ14) — строка говорит об этом вместо последнего сообщения.
        val dying = socialState.mine.firstOrNull { it.groupId == id }?.deleteAtMs
        // Текста последнего в строке каталога нет (ПЛАН-(ВС) 9): `preview` несёт только срок удаления (СЦ14).
        // Число — непрочитанное по вершине сервера, по сообщениям (ПЛАН-(СЦ) §1.19, 3): у группы любого вида, серое у
        // заглушённой (сервер считает и её).
        io.tima.feature.group.RowLook(
            preview = dying?.let { wordsNowSocium.willBeDeleted(sociumTime(it, 0L)) },
            atMs = at, time = at?.let(::sociumTime).orEmpty(), muted = "group:$id" in mutedAll,
            fresh = top?.unread ?: 0,
        )
    }
    // Страница сущности (ПЛАН-(СЦ) СЦ4–СЦ6): моя роль, тип, вкладки по роли; галочка «Показывать уровень сообщений»
    // запоминается для сущности на устройстве (§1.7, 2).
    val roleOf: (String, String) -> io.tima.domain.chat.GroupRole? = { kind, id ->
        when (kind) {
            "group" -> socialState.mine.firstOrNull { it.groupId == id }?.myRole
            "community" -> socialState.communities.firstOrNull { it.communityId == id }?.let {
                when {
                    it.owner -> io.tima.domain.chat.GroupRole.Owner
                    it.admin -> io.tima.domain.chat.GroupRole.Admin
                    else -> io.tima.domain.chat.GroupRole.Member
                }
            }
            "channel" -> socialState.channels.firstOrNull { it.channelId == id }?.role
            else -> null
        }
    }
    /** Личные группы и закрытые каналы, где меня нет, — «вид:номер»: из состава папки и со страницы сущности (ADR-0054). */
    val personalElsewhere = androidx.compose.runtime.mutableStateMapOf<String, Boolean>()
    private fun elsewhere(kind: io.tima.domain.chat.EntityKind, id: String) = io.tima.domain.chat.EntityType(
        kind,
        if (personalElsewhere["${kind.wire}:$id"] == true) io.tima.domain.chat.EntityReach.Personal else io.tima.domain.chat.EntityReach.Public,
    )
    val typeOf: (String, String) -> io.tima.domain.chat.EntityType = { kind, id ->
        when (kind) {
            "group" -> socialState.mine.firstOrNull { it.groupId == id }?.type ?: elsewhere(io.tima.domain.chat.EntityKind.Group, id)
            "channel" -> socialState.channels.firstOrNull { it.channelId == id }?.type ?: elsewhere(io.tima.domain.chat.EntityKind.Channel, id)
            else -> io.tima.domain.chat.EntityType(io.tima.domain.chat.EntityKind.Community, io.tima.domain.chat.EntityReach.Public)
        }
    }
    // Внутри ли я: участник группы, подписчик канала; сообщество — есть в моём «Каталоге»: я в любой его сущности.
    val insideOf: (String, String) -> Boolean = { kind, id ->
        when (kind) {
            "group" -> socialState.mine.any { it.groupId == id }
            "community" -> socialState.communities.any { it.communityId == id }
            else -> socialState.channels.any { it.channelId == id }
        }
    }
    // «Показывать участников» (СЦ19) — «вид:номер» → включено; спрашивается при входе на страницу.
    val showMembersOf = androidx.compose.runtime.mutableStateMapOf<String, Boolean>()
    // Запрос «Найти» — «вид:номер» → строка; живёт, пока живо приложение: вернулся из найденного — запрос на месте
    // (живьём 278: поле опустевало).
    val findQueries = androidx.compose.runtime.mutableStateMapOf<String, String>()
    val pageTabBar: @Composable (String, String, String, io.tima.feature.group.PageTab) -> Unit = { kind, id, title, now ->
        LaunchedEffect(kind, id) {
            val k = io.tima.domain.chat.EntityKind.fromWire(kind) ?: io.tima.domain.chat.EntityKind.Group
            if (kind != "community") network.invites.showMembers(k, listOf(id))[id]?.let { showMembersOf["$kind:$id"] = it }
        }
        io.tima.feature.group.EntityTabsBar(
            // «Участники» («Подписчики» у канала и сообщества): команде всегда, участнику — по «Показывать участников»
            // (СЦ19), у сообщества — только команде: людей видно в самих группах и каналах (ADR-0054); «Содержимое» —
            // кто внутри группы или канала (СЦ20).
            tabs = io.tima.feature.group.pageTabs(
                roleOf(kind, id),
                hasMembers = true,
                showMembers = kind != "community" && insideOf(kind, id) && showMembersOf["$kind:$id"] == true,
                content = kind != "community" && insideOf(kind, id),
            ),
            current = now,
            subscribers = kind != "group",
            onTab = { tab ->
                Journal.note(LogCode.NAV, "вкладка страницы", "вкладка" to tab.name)
                navigator.switchTab(
                    when (tab) {
                        io.tima.feature.group.PageTab.About -> Where.Showcase(kind, id, title)
                        io.tima.feature.group.PageTab.Members -> if (kind == "group") Where.Members(id, title) else Where.Subscribers(id, title, kind)
                        io.tima.feature.group.PageTab.Content -> Where.EntityContent(kind, id, title)
                        io.tima.feature.group.PageTab.Manage -> Where.Manage(kind, id, title)
                    },
                )
            },
        )
    }
    val levelsShown = androidx.compose.runtime.mutableStateMapOf<String, Boolean>()
    // Раздел каталога у канала и сообщества (ПЛАН-(ВС) 15) — «вид:номер» → раздел; у группы раздел в базе переписки.
    val entitySections = androidx.compose.runtime.mutableStateMapOf<String, String>()
    val moveEntityTo: (String, String) -> Unit = { key, section ->
        entitySections[key] = section
        scope.launch { runCatching { environment.settings.put(ENTITY_SECTION + key, section) } }
    }
    // Аватары сущностей (СЦ5) — одним запросом на вид при входе в Социум и после смены.
    var avatarsTick by mutableStateOf(0)
    var entityAvatars by mutableStateOf<Map<String, String>>(emptyMap())
    var entityAbouts by mutableStateOf<Map<String, String>>(emptyMap())
    val sociumLookBare: (String, String) -> io.tima.feature.group.RowLook = { kind, id ->
        if (kind == "channel") {
            val top = sociumTops["channel:$id"]
            // Время — последняя запись ленты, и своя тоже (2026-11-30, «2а#»: как у группы); автору вершину сервер не
            // ставит, поэтому — ещё и время из списка своих каналов.
            val last = socialState.channels.firstOrNull { it.channelId == id }?.lastPostAtMs ?: 0L
            val at = maxOf(top?.atMs ?: 0L, last).takeIf { it > 0 }
            io.tima.feature.group.RowLook(
                atMs = at, time = at?.let(::sociumTime).orEmpty(),
                fresh = top?.unread ?: 0, muted = "channel:$id" in mutedAll,
            )
        } else if (kind == "community") {
            // Последнее из любого его элемента, который я вижу (§1.3, 1): строка 2 — элемент, строка 3 — сообщение.
            val latest = socialState.mine.filter { it.communityId == id }
                .map { it to groupLook(it.groupId) }.maxByOrNull { it.second.atMs ?: 0L }
            val look = latest?.second ?: io.tima.feature.group.RowLook()
            // Время — позднейшее и из его каналов (§1.19, 3.5): канал в сообществе тоже его элемент.
            val channelAt = socialState.channels.filter { it.communityId == id }.maxOfOrNull { c ->
                maxOf(sociumTops["channel:${c.channelId}"]?.atMs ?: 0L, c.lastPostAtMs)
            } ?: 0L
            val at = maxOf(look.atMs ?: 0L, channelAt).takeIf { it > 0 }
            look.copy(
                element = latest?.first?.let { io.tima.domain.chat.EntityKind.Group to it.title },
                // Уведомлений у папки нет — отключают их у её групп и каналов (ADR-0054).
                muted = false,
                atMs = at, time = at?.let(::sociumTime).orEmpty(),
            )
        } else {
            groupLook(id)
        }
    }
    val sociumLook: (String, String) -> io.tima.feature.group.RowLook = { kind, id ->
        sociumLookBare(kind, id).let { look ->
            // Срок удаления (СЦ14) — вместо описания: он важнее того, о чём сущность.
            val dying = if (kind == "group") look.preview else null
            look.copy(
                picture = entityAvatars["$kind:$id"]?.let { "tima-media://$it" },
                about = dying ?: entityAbouts["$kind:$id"],
                preview = null,
            )
        }
    }

    /** Держать подписки — зовётся при создании держателя. */
    @Composable
    fun hold() {
        commentPingWarm.hold()
        socialStateWarm.hold()
        mutedAllWarm.hold()
        sociumChatsWarm.hold()
        sociumTopsWarm.hold()
    }
}

/** Держатель Социума — один на `App`. */
@Composable
internal fun rememberSociumDesk(core: AppCore): SociumDesk {
    val sociumWords = Tima.words.socium
    val desk = remember(core) { SociumDesk(core, sociumWords) }
    desk.wordsNowSocium = sociumWords
    desk.hold()
    return desk
}

/** Отклик на новый комментарий, разделы и уровни сущностей из настроек, аватары и описания строк каталога. */
@Composable
internal fun SociumDesk.Effects(wallDesk: WallDesk) {
    LaunchedEffect(assembled) {
        assembled.groupEvents.collect { (groupId, state) -> if (state == JOIN_ANSWERED) social.answered(groupId) }
    }
    LaunchedEffect(commentPing) {
        if (commentPing != 0L) wallDesk.page.refresh()
    }
    LaunchedEffect(environment) {
        environment.settings.all().collect { saved ->
            for ((k, v) in saved) if (k.startsWith(ENTITY_SECTION)) entitySections[k.removePrefix(ENTITY_SECTION)] = v
        }
    }
    LaunchedEffect(environment) {
        val saved = runCatching { environment.settings.all().first() }.getOrDefault(emptyMap())
        for ((k, v) in saved) if (k.startsWith(PAGE_LEVELS)) levelsShown[k.removePrefix(PAGE_LEVELS)] = v == "1"
    }
    LaunchedEffect(socialState.mine.size, socialState.channels.size, socialState.communities.size, avatarsTick) {
        val all = mutableMapOf<String, String>()
        all += network.invites.avatars(io.tima.domain.chat.EntityKind.Group, socialState.mine.map { it.groupId }).mapKeys { "group:${it.key}" }
        all += network.invites.avatars(io.tima.domain.chat.EntityKind.Channel, socialState.channels.map { it.channelId }).mapKeys { "channel:${it.key}" }
        all += network.invites.avatars(io.tima.domain.chat.EntityKind.Community, socialState.communities.map { it.communityId }).mapKeys { "community:${it.key}" }
        entityAvatars = all
        // Описания строк каталога (ПЛАН-(ВС) 8, 10) — тем же проходом: открытые, как названия.
        val abouts = mutableMapOf<String, String>()
        abouts += network.invites.abouts(io.tima.domain.chat.EntityKind.Group, socialState.mine.map { it.groupId }).mapKeys { "group:${it.key}" }
        abouts += network.invites.abouts(io.tima.domain.chat.EntityKind.Channel, socialState.channels.map { it.channelId }).mapKeys { "channel:${it.key}" }
        abouts += network.invites.abouts(io.tima.domain.chat.EntityKind.Community, socialState.communities.map { it.communityId }).mapKeys { "community:${it.key}" }
        entityAbouts = abouts
    }
}
