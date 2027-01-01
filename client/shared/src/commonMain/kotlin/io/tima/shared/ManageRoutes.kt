package io.tima.shared

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import io.tima.core.diag.Journal
import io.tima.core.diag.LogCode
import io.tima.core.encryption.IdentitySignerOverKodium
import io.tima.core.media.decodeImage
import io.tima.core.notify.wire
import io.tima.core.ui.AvatarSize
import io.tima.core.ui.Button
import io.tima.core.ui.ButtonKind
import io.tima.core.ui.Tertiary
import io.tima.core.ui.Tima
import io.tima.core.ui.TimaSpacing
import io.tima.core.ui.words
import io.tima.domain.chat.line
import io.tima.feature.group.CommunityStore
import io.tima.feature.shell.item
import io.tima.feature.shell.notice
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/*
 * Управление сущностью: главная, сообщения, звуковые чаты, состав, роли, владение, уведомления.
 *
 * Маршруты подокон (ПЛАН-(РК) §3, §5): получатель — ядро, параметры — держатели тем, которые нужны подокну.
 */

/** Подокно `Where.Ownership` — перенесено из `App` дословно (ПЛАН-(РК) РК7). */
@Composable
internal fun AppCore.OwnershipRoute(current: Where.Ownership, sociumDesk: SociumDesk, bookDesk: BookDesk) {
    val nameless = Tima.words.chat.nameless
    val kind = io.tima.domain.chat.EntityKind.fromWire(current.kind) ?: io.tima.domain.chat.EntityKind.Group
    val store = remember(current) {
        io.tima.feature.group.OwnershipStore(
            ownership = network.ownership,
            transfer = io.tima.domain.chat.TransferOwnership(
                ownership = network.ownership,
                sign = { words, bytes -> io.tima.core.encryption.IdentitySignerOverKodium.sign(words, bytes) },
                act = { k, id, link, from, to, exp -> io.tima.crypto.EntityTransfer.bytes(k, id, link, from, to, exp) },
                nowUnix = { kotlinx.datetime.Clock.System.now().epochSeconds },
            ),
            scope = scope,
            kind = kind,
            entityId = current.id,
            me = session.userId,
            candidates = { network.ownership.staff(kind, current.id) },
        )
    }
    val ownState by store.state.collectAsState()
    LaunchedEffect(current) { store.refresh() }
    // Удаление с месяцем на отмену (СЦ14) — владельцу, здесь же, в «Опасном».
    var deleteAt by remember(current) { mutableStateOf<String?>(null) }
    var deleteTick by remember(current) { mutableStateOf(0) }
    LaunchedEffect(current, deleteTick) {
        deleteAt = network.invites.deletionAt(kind, current.id)?.takeIf { it.isNotEmpty() }
            ?.let { iso -> runCatching { sociumTime(kotlinx.datetime.Instant.parse(iso).toEpochMilliseconds(), 0L) }.getOrNull() ?: iso }
    }
    val isOwner = sociumDesk.roleOf(current.kind, current.id) == io.tima.domain.chat.GroupRole.Owner
    io.tima.feature.group.OwnershipScreen(
        state = ownState,
        title = current.title,
        nameOf = { id -> bookDesk.feedNameOf(id)?.takeIf { it.isNotBlank() } ?: nameless },
        onChoose = store::choose,
        onPhrase = store::phrase,
        onGive = { Journal.note(LogCode.NAV, "владение", "итог" to "offer"); store.give() },
        onTake = { Journal.note(LogCode.NAV, "владение", "итог" to "accept"); store.take() },
        onDecline = store::decline,
        onBack = { where = Where.Nothing },
        deletion = if (!isOwner) null else io.tima.feature.group.DeletionLook(
            deleteAt = deleteAt,
            onDelete = {
                scope.launch {
                    val ok = network.invites.deleteEntity(kind, current.id, cancel = false)
                    Journal.note(LogCode.NAV, "удалить сущность", "вид" to current.kind, "вышло" to ok)
                    deleteTick++
                    sociumDesk.social.refresh()
                }
            },
            onCancel = {
                scope.launch {
                    val ok = network.invites.deleteEntity(kind, current.id, cancel = true)
                    Journal.note(LogCode.NAV, "отменить удаление", "вид" to current.kind, "вышло" to ok)
                    deleteTick++
                    sociumDesk.social.refresh()
                }
            },
        ),
    )
}

/** Подокно `Where.Roles` — перенесено из `App` дословно (ПЛАН-(РК) РК7). */
@Composable
internal fun AppCore.RolesRoute(current: Where.Roles, sociumDesk: SociumDesk, bookDesk: BookDesk) {
    val nameless = Tima.words.chat.nameless
    // Журнал ролей (СЦ6); у канала и сообщества — ещё модераторы или админы списком.
    val kind = io.tima.domain.chat.EntityKind.fromWire(current.kind) ?: io.tima.domain.chat.EntityKind.Group
    val group = kind == io.tima.domain.chat.EntityKind.Group
    var entries by remember(current) { mutableStateOf<List<io.tima.domain.chat.RoleLogEntry>?>(null) }
    var staff by remember(current) { mutableStateOf<List<String>?>(if (group) null else emptyList()) }
    // Админы канала (СЦ21): подпись в строке, «Назначить админом» — владельцу, админ снимает только модераторов.
    var channelAdmins by remember(current) { mutableStateOf<Set<String>>(emptySet()) }
    val channel = kind == io.tima.domain.chat.EntityKind.Channel
    val myRole = sociumDesk.roleOf(current.kind, current.id)
    var trouble by remember(current) { mutableStateOf<String?>(null) }
    var tick by remember(current) { mutableStateOf(0) }
    val youWord = Tima.words.socium.you
    val offlineWord = Tima.words.trouble.offline
    val noNickWord = Tima.words.social.noSuchNickname
    LaunchedEffect(current, tick) {
        entries = network.invites.roleLog(kind, current.id)
        if (!group) staff = network.ownership.staff(kind, current.id)
        if (channel) channelAdmins = network.invites.channelAdmins(current.id).toSet()
        val ids = entries.orEmpty().flatMap { listOf(it.actorId, it.targetId) } + staff.orEmpty()
        if (ids.isNotEmpty()) people.want(ids.distinct())
    }
    io.tima.feature.group.RoleLogScreen(
        title = current.title,
        entries = entries,
        nameOf = { id ->
            if (id == session.userId) youWord
            else bookDesk.feedNameOf(id)?.takeIf { it.isNotBlank() } ?: nameless
        },
        time = { ms -> if (ms > 0) sociumTime(ms) else "" },
        onMembers = if (group) ({ where = Where.Members(current.id, current.title) }) else null,
        onBack = { where = Where.Nothing },
        staff = staff,
        staffTitle = if (kind == io.tima.domain.chat.EntityKind.Channel) Tima.words.socium.staffModerators else Tima.words.socium.staffAdmins,
        onRemoveStaff = { uid ->
            scope.launch {
                val ok = network.invites.setStaff(kind, current.id, uid, false)
                Journal.note(LogCode.NAV, "снять роль", "вид" to current.kind, "вышло" to ok)
                tick++
            }
        },
        onAddNick = { nick ->
            scope.launch {
                trouble = null
                when (val found = network.directory.byNickname(nick)) {
                    is io.tima.domain.chat.UserLookup.Found -> {
                        val ok = network.invites.setStaff(kind, current.id, found.userId, true)
                        Journal.note(LogCode.NAV, "выдать роль", "вид" to current.kind, "вышло" to ok)
                        if (!ok) trouble = offlineWord
                        tick++
                    }
                    else -> trouble = noNickWord
                }
            }
        },
        trouble = trouble,
        meId = session.userId,
        admins = if (channel) channelAdmins else null,
        onAddAdmin = if (channel && myRole == io.tima.domain.chat.GroupRole.Owner) {
            { nick ->
                scope.launch {
                    trouble = null
                    when (val found = network.directory.byNickname(nick)) {
                        is io.tima.domain.chat.UserLookup.Found -> {
                            val ok = network.invites.setStaff(kind, current.id, found.userId, true, role = "admin")
                            Journal.note(LogCode.NAV, "назначить админом", "вышло" to ok)
                            if (!ok) trouble = offlineWord
                            tick++
                        }
                        else -> trouble = noNickWord
                    }
                }
            }
        } else {
            null
        },
        removable = { uid -> !channel || myRole == io.tima.domain.chat.GroupRole.Owner || uid !in channelAdmins || uid == session.userId },
    )
}

/** Подокно `Where.ManageVoice` — перенесено из `App` дословно (ПЛАН-(РК) РК7). */
@Composable
internal fun AppCore.ManageVoiceRoute(current: Where.ManageVoice, voiceDesk: VoiceDesk) {
    var rooms by remember(current) { mutableStateOf<List<io.tima.core.network.VoiceChatInfo>?>(null) }
    var loaded by remember(current) { mutableStateOf(false) }
    var tick by remember(current) { mutableStateOf(0) }
    LaunchedEffect(current, tick) {
        rooms = network.voiceChats.list(current.id)
        loaded = true
    }
    val mine = voiceDesk.voiceState?.takeIf { it.inside }?.chat?.roomId
    io.tima.feature.group.ManageVoiceScreen(
        title = current.title,
        rooms = if (loaded) rooms?.map { voiceDesk.voiceRoomLine(it, mine) } else emptyList(),
        loaded = loaded,
        onCreate = { name ->
            scope.launch {
                val made = network.voiceChats.create(current.id, name)
                Journal.note(LogCode.NAV, "звуковой чат: создан", "итог" to (made != null).toString())
                tick++
            }
        },
        onSettings = { r, m, h, k, max ->
            scope.launch {
                network.voiceChats.settings(r.roomId, m, h, k, max)
                tick++
                voiceDesk.voice?.refresh()
            }
        },
        onBack = { where = Where.Nothing },
    )
}

/** Подокно `Where.ManageComposition` — перенесено из `App` дословно (ПЛАН-(РК) РК7). */
@Composable
internal fun AppCore.ManageCompositionRoute(current: Where.ManageComposition) {
    val store = remember(current) { CommunityStore(network.communities, scope, current.id) }
    val st by store.state.collectAsState()
    LaunchedEffect(current) { store.refresh() }
    io.tima.feature.group.CompositionScreen(
        title = current.title,
        state = st,
        onMove = { item, up ->
            Journal.note(LogCode.NAV, "состав сообщества: порядок", "вверх" to up.toString())
            store.move(item, up)
        },
        onUnlink = store::unlink,
        onLink = store::link,
        onCloseTrouble = store::closeTrouble,
        onBack = { where = Where.Nothing },
    )
}

/** Подокно `Where.Manage` — перенесено из `App` дословно (ПЛАН-(РК) РК7). */
@Composable
internal fun AppCore.ManageRoute(current: Where.Manage, sociumDesk: SociumDesk) {
    val kind = io.tima.domain.chat.EntityKind.fromWire(current.kind) ?: io.tima.domain.chat.EntityKind.Group
    io.tima.feature.group.ManageScreen(
        title = current.title,
        tabs = { sociumDesk.pageTabBar(current.kind, current.id, current.title, io.tima.feature.group.PageTab.Manage) },
        sections = io.tima.feature.group.manageSections(sociumDesk.roleOf(current.kind, current.id), kind),
        counts = { 0 },
        onSection = { s ->
            Journal.note(LogCode.NAV, "управление", "раздел" to s.name)
            when (s) {
                io.tima.feature.group.ManageSection.Main -> where = Where.ManageMain(current.kind, current.id, current.title)
                io.tima.feature.group.ManageSection.Roles -> where = Where.Roles(current.kind, current.id, current.title)
                io.tima.feature.group.ManageSection.Requests -> if (current.kind == "group") where = Where.Members(current.id, current.title)
                io.tima.feature.group.ManageSection.Access -> where = Where.Access(current.id, current.title)
                io.tima.feature.group.ManageSection.Messages -> where = Where.ManageMessages(current.kind, current.id, current.title)
                io.tima.feature.group.ManageSection.Danger -> where = Where.Ownership(current.kind, current.id, current.title)
                io.tima.feature.group.ManageSection.Appeals -> where = Where.Appeals(current.kind, current.id, current.title)
                io.tima.feature.group.ManageSection.Voice -> where = Where.ManageVoice(current.id, current.title)
                io.tima.feature.group.ManageSection.Composition -> where = Where.ManageComposition(current.id, current.title)
            }
        },
        onBack = { where = Where.Nothing },
    )
}

/** Подокно `Where.ManageMain` — перенесено из `App` дословно (ПЛАН-(РК) РК7). */
@Composable
internal fun AppCore.ManageMainRoute(current: Where.ManageMain, sociumDesk: SociumDesk) {
    val kind = io.tima.domain.chat.EntityKind.fromWire(current.kind) ?: io.tima.domain.chat.EntityKind.Group
    val wasSecret = sociumDesk.typeOf(current.kind, current.id).secret
    var title by remember(current) { mutableStateOf(current.title) }
    var secret by remember(current) { mutableStateOf(wasSecret) }
    // Описание (ПЛАН-(ВС) 10): с сервера при входе; что было — чтобы не слать неизменённое.
    var about by remember(current) { mutableStateOf("") }
    var aboutWas by remember(current) { mutableStateOf("") }
    LaunchedEffect(current) {
        val got = network.invites.abouts(kind, listOf(current.id))[current.id].orEmpty()
        about = got
        aboutWas = got
    }
    var saved by remember(current) { mutableStateOf<Boolean?>(null) }
    // «Показывать участников» (СЦ19): с сервера при входе, меняется сразу.
    var showMembersNow by remember(current) { mutableStateOf<Boolean?>(null) }
    // «Показывать участников» — у группы и канала; своего состава у сообщества нет (ADR-0054).
    LaunchedEffect(current) {
        if (kind != io.tima.domain.chat.EntityKind.Community) showMembersNow = network.invites.showMembers(kind, listOf(current.id))[current.id]
    }
    // Настройки «Описания» (ПЛАН-(СЦ) §1.18, 11) — приходят вместе с «Описанием».
    var showcaseSettingsNow by remember(current) { mutableStateOf<io.tima.domain.chat.ShowcaseSettings?>(null) }
    LaunchedEffect(current) {
        showcaseSettingsNow = network.showcase.page(io.tima.domain.chat.ShowcaseOf(current.kind, current.id))?.settings
    }
    val setShowcase: (Boolean?, Boolean?) -> Unit = { whole, comments ->
        val was = showcaseSettingsNow
        showcaseSettingsNow = was?.copy(whole = whole ?: was.whole, comments = comments ?: was.comments)
        scope.launch {
            val after = network.reactions.showcaseSettings(current.kind, current.id, whole, comments)
            Journal.note(LogCode.NAV, "настройки описания", "целиком" to (after?.whole ?: "?"), "комментарии" to (after?.comments ?: "?"))
            showcaseSettingsNow = after ?: was
        }
    }
    // Аватар (СЦ5): выбор, обрезка квадратом, JPEG через медиа и «PUT …/avatar».
    var cropping by remember(current) { mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null) }
    var picture by remember(current) { mutableStateOf<String?>(null) }
    LaunchedEffect(current) {
        picture = network.invites.avatars(kind, listOf(current.id))[current.id]?.let { "tima-media://$it" }
    }
    val pick = io.tima.core.media.rememberImagePicker { picked ->
        picked?.let { cropping = io.tima.core.media.decodeImage(it.bytes) }
    }
    val croppingNow = cropping
    if (croppingNow != null) {
        io.tima.feature.chat.AvatarCropScreen(
            image = croppingNow,
            onDone = { cut ->
                cropping = null
                scope.launch {
                    val id = network.media.upload(io.tima.core.media.encodeJpeg(cut), "image/jpeg")
                    val ok = id != null && network.invites.setAvatar(kind, current.id, id)
                    Journal.note(LogCode.NAV, "аватар сущности", "вид" to current.kind, "вышло" to ok)
                    if (ok) { picture = "tima-media://$id"; sociumDesk.avatarsTick++ }
                    saved = ok
                }
            },
            onCancel = { cropping = null },
        )
    } else io.tima.feature.group.ManageMainScreen(
        avatar = {
            androidx.compose.foundation.layout.Row(
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(io.tima.core.ui.TimaSpacing.about3),
            ) {
                io.tima.core.ui.Avatar(letters = title.take(2).uppercase(), picture = picture, size = io.tima.core.ui.AvatarSize.Big)
                io.tima.core.ui.Button(Tima.words.chat.avatarChange, onClick = pick, kind = io.tima.core.ui.ButtonKind.Quiet)
                if (picture != null) {
                    io.tima.core.ui.Button(Tima.words.chat.avatarRemove, onClick = {
                        scope.launch { if (network.invites.setAvatar(kind, current.id, "")) { picture = null; sociumDesk.avatarsTick++ } }
                    }, kind = io.tima.core.ui.ButtonKind.Dangerous)
                }
            }
        },
        title = title,
        secret = secret,
        renamable = true,
        saved = saved,
        showMembers = showMembersNow,
        showcaseWhole = showcaseSettingsNow?.whole,
        onShowcaseWhole = { on -> setShowcase(on, null) },
        showcaseComments = showcaseSettingsNow?.comments,
        onShowcaseComments = { on -> setShowcase(null, on) },
        onShowMembers = { on ->
            showMembersNow = on
            scope.launch {
                val ok = network.invites.setShowMembers(kind, current.id, on)
                Journal.note(LogCode.NAV, "показывать участников", "включено" to on, "вышло" to ok)
                if (ok) sociumDesk.showMembersOf["${current.kind}:${current.id}"] = on else showMembersNow = !on
            }
        },
        onTitle = { title = it; saved = null },
        about = about,
        onAbout = { about = it; saved = null },
        onSecret = { secret = it; saved = null },
        onSave = {
            scope.launch {
                var ok = true
                // Название и описание — одной ручкой у всех видов (ПЛАН-(ВС) 10).
                val newTitle = title.trim().takeIf { it.isNotBlank() && it != current.title }
                val newAbout = about.trim().takeIf { it != aboutWas.trim() }
                if (newTitle != null || newAbout != null) {
                    ok = network.invites.setAbout(kind, current.id, newTitle, newAbout)
                    if (ok && newAbout != null) aboutWas = newAbout
                    // Строки каталога берут описания тем же проходом, что аватары, — перезапросить
                    // (живьём на 272: после «Сохранить» строка показывала прежнее описание).
                    if (ok) sociumDesk.avatarsTick++
                }
                if (secret != wasSecret) ok = network.invites.set(kind, current.id, secret) && ok
                Journal.note(LogCode.NAV, "управление: основное", "вышло" to ok)
                saved = ok
                if (ok) sociumDesk.social.refresh()
            }
        },
        onBack = { where = Where.Nothing },
    )
}

/** Подокно `Where.ManageMessages` — перенесено из `App` дословно (ПЛАН-(РК) РК7). */
@Composable
internal fun AppCore.ManageMessagesRoute(current: Where.ManageMessages, sociumDesk: SociumDesk) {
    // «Управление → Сообщения» (СЦ18, СЦ25; §1.13, 2–4): вид переписки и та же панель — сообщение уровня 0
    // пишется здесь же. «Написать суперсообщение» — над панелью; есть суперсообщение — серая и правит его.
    // Правка суперсообщения группы — новым сообщением, прежнее остаётся уровнем 0 (§1.13, 4).
    val of = io.tima.domain.chat.ShowcaseOf(current.kind, current.id)
    val group = current.kind == "group"
    var page by remember(current) { mutableStateOf<io.tima.domain.chat.ShowcasePage?>(null) }
    var tick by remember(current) { mutableStateOf(0) }
    var notice by remember(current) { mutableStateOf<String?>(null) }
    var editor by remember(current) { mutableStateOf<EditorRequest?>(null) }
    var slow by remember(current) { mutableStateOf<Int?>(null) }
    LaunchedEffect(current, tick) { page = runCatching { assembled.receiver.showcase.page(of) }.getOrNull() }
    val role = sociumDesk.roleOf(current.kind, current.id)
    val w = Tima.words.socium
    val failWord = Tima.words.showcase.superFailed
    val uploads = remember(current) { SealedUploads({ network.media }) }
    // Группа — очередью отправки, как из переписки (подпись автора); номер с сервера ждём в фоне.
    val showcaseSend = remember(current) {
        io.tima.domain.chat.SendComposed(
            queue = environment.queue,
            bodies = io.tima.core.encryption.ComposedBodiesOverKodium,
            keys = io.tima.core.outbox.UuidDedupKeys,
            continuations = environment.continuations,
        )
    }
    val numberOf: suspend (String) -> Long = { key ->
        var n = 0L
        val until = msNow() + 90_000
        while (n <= 0 && msNow() < until) {
            n = environment.chatLines(current.id, 300).firstOrNull { it.dedupKey == key }?.serverId ?: 0L
            if (n <= 0) kotlinx.coroutines.delay(1_000)
        }
        n
    }
    val groupSend: (io.tima.domain.chat.ShowcaseDraft) -> Boolean = { d ->
        when (val r = showcaseSend.send(current.id, d.doc.copy(level = 0), 0)) {
            is io.tima.domain.chat.ComposedResult.Queued, is io.tima.domain.chat.ComposedResult.ContinuationFirst -> {
                scope.launch {
                    var key = (r as? io.tima.domain.chat.ComposedResult.Queued)?.dedupKey
                    if (r is io.tima.domain.chat.ComposedResult.ContinuationFirst) {
                        val cont = numberOf(r.dedupKey)
                        key = if (cont > 0) (showcaseSend.sendMain(current.id, r.main, "group", cont, 0) as? io.tima.domain.chat.ComposedResult.Queued)?.dedupKey else null
                    }
                    val n = key?.let { numberOf(it) } ?: 0L
                    if (n > 0 && d.replaces > 0) network.removal.delete(current.id, d.replaces, true)
                    val ok = n > 0 && (!d.asSuper || assembled.receiver.showcase.setSuper(of, n))
                    Journal.note(LogCode.SHOWCASE, "управление: группа", "номер" to (n > 0), "супер" to d.asSuper, "замена" to (d.replaces > 0), "вышло" to ok)
                    tick++
                }
                true
            }
            else -> false
        }
    }
    // Канал и сообщество — открыто, телом документом (0091, 0092): номер сразу.
    val addOpen: suspend (ByteArray?, io.tima.domain.chat.OpenBody) -> Long? = { body, open ->
        val id = if (current.kind == "channel") network.showcase.addChannel(current.id, open, body) else network.showcase.addCommunity(current.id, open, body)
        tick++
        id
    }
    val openOf: (io.tima.domain.chat.ComposedDoc) -> Pair<ByteArray?, io.tima.domain.chat.OpenBody> = { d ->
        val text = io.tima.core.encryption.ComposedBodiesOverKodium.content(d).displayText()
        io.tima.core.encryption.ComposedBodiesOverKodium.encode(d, null) to
            (io.tima.core.encryption.ComposedBodiesOverKodium.open(d) ?: io.tima.domain.chat.OpenBody(text, listOf(text), ""))
    }
    val sink = remember(current) {
        if (group) {
            GroupLevelZeroSink(
                scope, current.id,
                io.tima.domain.chat.SendAttachments(
                    queue = environment.queue,
                    uploads = uploads,
                    bodies = io.tima.core.encryption.AttachmentBodiesOverKodium,
                    keys = io.tima.core.outbox.UuidDedupKeys,
                ),
                { notice = it }, failWord,
            )
        } else {
            BodySink(scope, uploads, current.kind, current.id, w.threadPhoto, w.contentVoice, failWord, { notice = it }) { body, preview ->
                addOpen(body, io.tima.domain.chat.OpenBody(preview, listOf(preview), "")) != null
            }
        }
    }
    val p = page
    val superId = p?.superId ?: 0L
    val superLine = p?.lines?.firstOrNull { it.serverId == superId && superId > 0 }
    val lines = remember(p) {
        // Экран переписки ждёт строки от новых к старым (лента снизу вверх).
        p?.lines.orEmpty().filterNot { it.onlyContinuation }.sortedByDescending { it.atMs }.map {
            entityLine("showcase:" + current.id, it.serverId, it.line.text, it.line.rich, true, it.atMs, it.senderId, level = 0)
        }
    }
    // «Написать суперсообщение»: нет — черновик с подкладками остальных; есть — правка существующего.
    val writeSuper: () -> Unit = {
        val existing = superLine?.doc
        val doc = (existing ?: p?.superDraft(current.kind, current.id) ?: io.tima.domain.chat.ComposedDoc(items = listOf(io.tima.domain.chat.ComposedItem.Text("")))).copy(level = 0)
        editor = EditorRequest(doc, title = if (existing != null) w.editingTitle else null) { d ->
            when {
                group -> groupSend(io.tima.domain.chat.ShowcaseDraft(d, asSuper = true))
                existing != null -> {
                    val (body, open) = openOf(d)
                    network.showcase.editOpen(of, superId, open, body).also { tick++ }
                }
                else -> {
                    val (body, open) = openOf(d)
                    val id = addOpen(body, open)
                    id != null && assembled.receiver.showcase.setSuper(of, id).also { tick++ }
                }
            }
        }
    }
    EntityChat(
        title = w.manageMessages,
        caption = current.title,
        lines = lines,
        environment = environment,
        uploads = uploads,
        scope = scope,
        sink = sink,
        sendText = { text ->
            val doc = io.tima.domain.chat.ComposedDoc(items = listOf(io.tima.domain.chat.ComposedItem.Text(text)), level = 0)
            if (group) groupSend(io.tima.domain.chat.ShowcaseDraft(doc, asSuper = false))
            else addOpen(io.tima.core.encryption.TextBodyCodec.encodeTyped(text), io.tima.domain.chat.OpenBody(text, listOf(text), "")) != null
        },
        sendDoc = { d ->
            if (group) groupSend(io.tima.domain.chat.ShowcaseDraft(d.copy(level = 0), asSuper = false))
            else openOf(d).let { (body, open) -> addOpen(body, open) != null }
        },
        onBack = { where = Where.Nothing },
        filesByLink = group,
        aboveInput = {
            androidx.compose.foundation.layout.Column(
                androidx.compose.ui.Modifier.fillMaxWidth().padding(horizontal = io.tima.core.ui.TimaSpacing.about3, vertical = io.tima.core.ui.TimaSpacing.about2),
                verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(4.dp),
            ) {
                io.tima.core.ui.Button(
                    w.writeSuper,
                    onClick = writeSuper,
                    kind = if (superLine != null) io.tima.core.ui.ButtonKind.Quiet else io.tima.core.ui.ButtonKind.Action,
                    modifier = androidx.compose.ui.Modifier.testTag(io.tima.feature.group.ManageMessagesTags.WRITE_SUPER),
                )
                io.tima.core.ui.Tertiary(w.superHides)
                if (current.kind == "channel" && (role == io.tima.domain.chat.GroupRole.Owner || role == io.tima.domain.chat.GroupRole.Admin)) {
                    io.tima.core.ui.Tertiary(w.slowModeComments)
                    androidx.compose.foundation.layout.FlowRow(horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(6.dp)) {
                        for (sec in io.tima.feature.group.SLOW_STEPS) {
                            io.tima.core.ui.Chip(
                                w.slowLabel(sec),
                                kind = if (sec == slow) io.tima.core.ui.ChipKind.Selected else io.tima.core.ui.ChipKind.Neutral,
                                onClick = {
                                    slow = sec
                                    scope.launch { if (!network.invites.setChannelSlowMode(current.id, sec)) slow = null }
                                },
                                modifier = androidx.compose.ui.Modifier.testTag(io.tima.feature.group.ManageMessagesTags.SLOW),
                            )
                        }
                    }
                }
            }
        },
        menu = { line ->
            val id = line.serverId
            val l = p?.line(id)
            val own = l?.senderId == session.userId
            EntityMenu(
                own = own,
                onEdit = l?.doc?.takeIf { own }?.let { doc ->
                    {
                        editor = EditorRequest(doc.copy(level = 0), title = w.editingTitle) { d ->
                            if (group) {
                                // Суперсообщение — новым, прежнее остаётся (§1.13, 4); обычное — заменой.
                                groupSend(io.tima.domain.chat.ShowcaseDraft(d, asSuper = id == superId, replaces = if (id == superId) 0 else id))
                            } else {
                                val (body, open) = openOf(d)
                                network.showcase.editOpen(of, id, open, body).also { tick++ }
                            }
                        }
                    }
                },
                onDelete = {
                    scope.launch {
                        val ok = if (group) network.removal.delete(current.id, id, true) == io.tima.domain.chat.DeleteStep.Done else network.showcase.deleteOpen(of, id)
                        Journal.note(LogCode.SHOWCASE, "управление: удалить", "вид" to current.kind, "вышло" to ok)
                        tick++
                    }
                },
                onSuper = {
                    scope.launch {
                        val ok = assembled.receiver.showcase.setSuper(of, if (id == superId) 0L else id)
                        Journal.note(LogCode.SHOWCASE, "управление: суперсообщение", "вид" to current.kind, "вышло" to ok)
                        tick++
                    }
                },
                superNow = id == superId,
            )
        },
        editorRequest = editor,
        onEditorClosed = { editor = null },
        notice = notice,
    )
}

/** Подокно `Where.NotifySettings` — перенесено из `App` дословно (ПЛАН-(РК) РК7). */
@Composable
internal fun AppCore.NotifySettingsRoute(current: Where.NotifySettings, sociumDesk: SociumDesk) {
    // Подокно «Уведомления» (СЦ16, §1.10, 1): новое в сущности — отключение уведомлений сущности; сообщения
    // от сущности мне — состояние переписки «сущность — человек» (у элемента сообщества — с сообществом).
    val kind = io.tima.domain.chat.EntityKind.fromWire(current.kind) ?: io.tima.domain.chat.EntityKind.Group
    var page by remember(current) { mutableStateOf<io.tima.domain.chat.ThreadPage?>(null) }
    var state by remember(current) { mutableStateOf<io.tima.domain.chat.ThreadState?>(null) }
    var tick by remember(current) { mutableStateOf(0) }
    LaunchedEffect(current, tick) {
        val got = network.threads.mineWith(kind, current.id)
        page = got
        state = got?.state ?: state ?: io.tima.domain.chat.ThreadState.On
    }
    val inside = sociumDesk.insideOf(current.kind, current.id)
    val muted = "${current.kind}:${current.id}" in sociumDesk.mutedAll
    io.tima.feature.group.NotifySettingsScreen(
        title = current.title,
        entityOn = if (inside) !muted else null,
        onEntity = { on ->
            Journal.note(LogCode.NAV, "уведомления сущности", "включены" to on)
            assembled.liveStates?.mute(current.kind, current.id, !on)
        },
        threadState = state,
        onThread = { st ->
            state = st
            scope.launch {
                val p = page
                val ok = network.threads.setState(p?.kind ?: kind, p?.entityId ?: current.id, st)
                Journal.note(LogCode.NAV, "уведомления переписки", "состояние" to st.wire, "вышло" to ok)
                tick++
            }
        },
        threadOfCommunity = page?.let { it.kind != kind || it.entityId != current.id } ?: false,
        onBack = { where = Where.Nothing },
        // Разделы видом сущности (§1.14, 3).
        entitySection = sociumDesk.typeOf(current.kind, current.id).let { t -> Tima.words.socium.notifyIn(current.kind, t.reach != io.tima.domain.chat.EntityReach.Public, t.secret) },
        threadSection = sociumDesk.typeOf(current.kind, current.id).let { t -> Tima.words.socium.messagesFrom(current.kind, t.reach != io.tima.domain.chat.EntityReach.Public, t.secret) },
        showLevels = if (inside && current.kind == "group") sociumDesk.levelsShown["group:${current.id}"] == true else null,
        onShowLevels = { on ->
            sociumDesk.levelsShown["group:${current.id}"] = on
            scope.launch { runCatching { environment.settings.put(PAGE_LEVELS + "group:${current.id}", if (on) "1" else "0") } }
        },
    )
}
