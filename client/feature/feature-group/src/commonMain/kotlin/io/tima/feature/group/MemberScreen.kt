package io.tima.feature.group

import androidx.compose.foundation.clickable
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import io.tima.core.ui.Field
import io.tima.core.ui.IconButton
import io.tima.core.ui.ProvidePlace
import io.tima.core.ui.TextPlace
import io.tima.core.ui.TimaZones
import io.tima.domain.chat.ChatPerson
import io.tima.domain.chat.PersonLook
import io.tima.domain.chat.letter
import io.tima.domain.chat.line
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import io.tima.core.ui.Avatar
import io.tima.core.ui.Trouble
import io.tima.core.ui.Secondary
import io.tima.core.ui.Name
import io.tima.core.ui.Button
import io.tima.core.ui.Chip
import io.tima.core.ui.ChipKind
import io.tima.core.ui.PhoneFields
import io.tima.core.ui.EmptyArea
import io.tima.core.ui.ListLine
import io.tima.core.ui.TimaSpacing
import io.tima.core.words.SocialWords
import io.tima.core.ui.Tima
import io.tima.core.ui.words
import io.tima.core.ui.Tertiary
import io.tima.core.ui.SubwindowHeader
import io.tima.domain.chat.GroupMember
import io.tima.domain.chat.GroupRole

/**
 * Состав группы — подокно.
 *
 * **Предупреждение о несменившемся ключе стоит НАД списком и своим цветом.** Оно не про
 * конкретную строку, а про всю группу: исключённый человек уже не в списке, но читает
 * переписку дальше. Спрятать это в строку невозможно — строки уже нет.
 *
 * **Управление составом не показывается тому, кому нельзя.** Кнопка, которая отвечает
 * отказом, — худший вид объяснения: человек узнаёт о запрете, уже нажав.
 *
 * Чистый рендер [СоставState]. Решения — в [СоставStore].
 */
@Composable
fun MemberScreen(
    state: MembersState,
    onNumber: (String) -> Unit,
    onCountryCode: (String) -> Unit = {},
    onInvite: () -> Unit,
    onRemove: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    /**
     * Открыть подокно «Доступ». Кнопка стоит в шапке состава: доступ открывают, глядя на
     * людей, а не на сообщения, — там же, где решают, кто вообще в группе.
     */
    onAccess: (() -> Unit)? = null,
    /** Как называть людей — «Вид» набора сообществ, тот же, что у реплик в группе. */
    look: PersonLook = PersonLook.DEFAULT,
    /** Позвать по нику (заказчик 2026-09-18). `null` — поля нет. */
    onNick: ((String) -> Unit)? = null,
    onInviteNick: () -> Unit = {},
    /** Позвать из книги: кандидаты — кто в TIMa и ещё не в группе. `null` — кнопки нет. */
    contacts: List<InviteCandidate>? = null,
    onContacts: (Boolean) -> Unit = {},
    onInviteUser: (String) -> Unit = {},
    /** Заявки новых личностей (ДУ6, Р9) — только у владельца и модераторов. */
    claims: List<IdentityClaimLine> = emptyList(),
    onConfirmClaim: (String) -> Unit = {},
    /** Просят вступить (ПЛАН-(СЦ) СЦ5) — у владельца и админа; `null` — блока нет: прав нет или ещё не прочитано. */
    asks: List<JoinAskLine>? = null,
    onAnswerAsk: (String, Boolean) -> Unit = { _, _ -> },
    /** Полоса вкладок страницы сущности (ПЛАН-(СЦ) СЦ6): «Участники» — вкладка страницы. */
    tabs: (@Composable () -> Unit)? = null,
    /** Роль участника (СЦ6): `(кто, роль)` — admin, moderator, member; `null` — права нет. */
    onRole: ((String, String) -> Unit)? = null,
    /** Бан на сутки (СЦ6); `null` — права нет. */
    onBan: ((String) -> Unit)? = null,
    /** Участник без роли смотрит состав (СЦ19, «только список имён»): ни ролей, ни действий, ни приглашений. */
    namesOnly: Boolean = false,
    /**
     * Нажатие на участника — его страница, как из переписки (заказчик 2026-11-23): там «Написать», звонки. Роли и бан —
     * кнопкой «⋮» в строке. Себя не открывает.
     */
    onPerson: ((String) -> Unit)? = null,
    me: String = "",
) {
    val colors = Tima.colors
    val words = Tima.words.social
    // Состав — «Списки» «Шрифтов и размеров» (заказчик 2026-11-23); шапка, вкладки и «Из контактов» ставят своё.
    ProvidePlace(TextPlace.LISTS) {
    Box(modifier.fillMaxSize().background(colors.surface)) {
    Column(Modifier.fillMaxSize()) {
        SubwindowHeader(
            title = words.members,
            onBack = onBack,
            right = onAccess?.takeIf { !namesOnly }?.let { open ->
                { Chip(words.access, kind = ChipKind.Selected, onClick = open) }
            },
        )
        tabs?.invoke()

        Column(
            modifier = Modifier.fillMaxSize().padding(TimaSpacing.about4),
            verticalArrangement = Arrangement.spacedBy(TimaSpacing.about3),
        ) {
            state.trouble?.let { Trouble(it, Modifier.testTag(MembersTags.TROUBLE)) }
            state.warning?.let { Trouble(it, Modifier.testTag(MembersTags.TROUBLE)) }

            // Заявки новых личностей — первыми: решение за модератором, и ждать оно не должно.
            if (claims.isNotEmpty() && !namesOnly) {
                io.tima.core.ui.Caption(words.identityClaims, weight = androidx.compose.ui.text.font.FontWeight.ExtraBold, color = colors.alarm)
                for (c in claims) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(TimaSpacing.about2),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        io.tima.core.ui.Secondary(words.identityClaimLine(c.newName, c.oldName), Modifier.weight(1f))
                        Button(label = words.identityClaimConfirm, onClick = { onConfirmClaim(c.userId) })
                    }
                }
            }

            if (asks != null && !namesOnly) JoinAsksBlock(asks, onPerson, onAnswerAsk)

            if (state.memberEdit && !namesOnly) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(TimaSpacing.about2),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.weight(1f)) {
                        PhoneFields(
                            countryCode = state.countryCode,
                            number = state.number,
                            onCountryCode = onCountryCode,
                            onNumber = onNumber,
                            numberModifier = Modifier.testTag(MembersTags.PHONE),
                        )
                    }
                    Button(label = if (state.expect) "…" else words.invite, onClick = onInvite, modifier = Modifier.testTag(MembersTags.INVITE_PHONE))
                }
                // По нику — вторым полем: ник публичен, и звать по нему можно того, чьего
                // номера нет (заказчик 2026-09-18).
                if (onNick != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(TimaSpacing.about2),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.weight(1f)) {
                            Field(value = state.nick, onChange = onNick, modifier = Modifier.testTag(MembersTags.NICK), hint = "@" + words.nickField.lowercase())
                        }
                        Button(label = if (state.expect) "…" else words.invite, onClick = onInviteNick, modifier = Modifier.testTag(MembersTags.INVITE_NICK))
                    }
                }
                if (contacts != null) {
                    Button(label = words.fromContacts, onClick = { onContacts(true) }, modifier = Modifier.testTag(MembersTags.CONTACTS))
                }
            }

            if (state.members.isEmpty()) {
                EmptyArea(
                    glyph = "👥",
                    title = if (state.expect) words.readingMembers else words.nobodyHereYet,
                    explanation = if (state.expect) null else words.inviteByPhone,
                )
            } else {
                for (member in state.members) {
                    MemberLine(
                        member = member,
                        person = state.people[member.userId] ?: ChatPerson.EMPTY,
                        look = look,
                        showRole = !namesOnly,
                        onOpen = onPerson?.takeIf { member.userId != me }?.let { open -> { open(member.userId) } },
                        // Исключить — того, кто ниже меня (модератор — участника, админ — и модератора).
                        removeMay = !namesOnly && state.memberEdit && member.role != GroupRole.Owner && state.myRole.rank() > member.role.rank(),
                        onRemove = { onRemove(member.userId) },
                        // Роли и бан (СЦ6): тому, кто ниже меня; владелец назначает и админов.
                        actions = if (!namesOnly && member.role != GroupRole.Owner && state.myRole.rank() > member.role.rank() && (onRole != null || onBan != null)) {
                            buildList {
                                val w = Tima.words.socium
                                if (onRole != null && state.myRole.rank() >= GroupRole.Admin.rank()) {
                                    if (member.role != GroupRole.Moderator) add(w.makeModerator to { onRole(member.userId, "moderator") })
                                    if (state.myRole == GroupRole.Owner && member.role != GroupRole.Admin) add(w.makeAdmin to { onRole(member.userId, "admin") })
                                    if (member.role != GroupRole.Member) add(w.makeMember to { onRole(member.userId, "member") })
                                }
                                if (onBan != null && state.myRole.bans) add(w.banDay to { onBan(member.userId) })
                            }
                        } else {
                            emptyList()
                        },
                    )
                }
            }
        }
    }
    if (state.contactsOpen && contacts != null) {
        ContactsSheet(
            contacts = contacts,
            members = state.members.map { it.userId }.toSet(),
            look = look,
            busy = state.expect,
            trouble = state.trouble,
            onInvite = onInviteUser,
            onClose = { onContacts(false) },
        )
    }
    }
    }
}

/** Кому можно послать приглашение из книги: человек в TIMa, идентификатор известен. */
data class InviteCandidate(val userId: String, val person: ChatPerson)

/**
 * Подокно «Из контактов»: список тех, кого можно позвать, с «＋» у каждой строки. Не
 * закрывается после нажатия — за один раз зовут нескольких (заказчик 2026-09-18);
 * позванный тут же отмечается «уже в группе».
 */
@Composable
fun ContactsSheet(
    contacts: List<InviteCandidate>,
    members: Set<String>,
    look: PersonLook,
    busy: Boolean,
    trouble: String?,
    onInvite: (String) -> Unit,
    onClose: () -> Unit,
) {
    val colors = Tima.colors
    val words = Tima.words.social
    ProvidePlace(TextPlace.MENU) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.text.copy(alpha = 0.45f))
            .clickable(onClick = onClose),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = TimaZones.zone1)
                .background(colors.surface)
                .clickable(enabled = false) {},
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.functional)
                    .padding(horizontal = TimaSpacing.about4, vertical = TimaSpacing.about3),
                horizontalArrangement = Arrangement.spacedBy(TimaSpacing.about3),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.weight(1f)) { ProvidePlace(TextPlace.HEADERS) { Name(words.fromContacts) } }
                IconButton(glyph = "✕", onClick = onClose)
            }
            trouble?.let { Trouble(it, Modifier.padding(TimaSpacing.about4)) }
            LazyColumn(Modifier.weight(1f, fill = false)) {
                items(contacts, key = { it.userId }) { candidate ->
                    val inside = candidate.userId in members
                    ListLine(
                        left = { Avatar(letters = candidate.person.letter()) },
                        middle = {
                            Column {
                                Name(candidate.person.line(look) ?: Tima.words.book.nameless)
                                candidate.person.phone?.let { Tertiary(it, lineOne = true) }
                            }
                        },
                        right = {
                            if (inside) {
                                Tertiary(words.alreadyMember, lineOne = true)
                            } else {
                                IconButton(
                                    glyph = if (busy) "…" else "＋", onClick = { onInvite(candidate.userId) }, live = !busy,
                                    modifier = Modifier.testTag(MembersTags.CONTACT_ADD),
                                )
                            }
                        },
                    )
                }
            }
        }
    }
    }
}

/**
 * Строка участника.
 *
 * Владельца и админа исключить нельзя, и кнопки у них нет: правило сервера, повторённое
 * здесь, чтобы отказ не пришлось объяснять после нажатия.
 */
@Composable
private fun MemberLine(
    member: GroupMember,
    person: ChatPerson,
    look: PersonLook,
    removeMay: Boolean,
    onRemove: () -> Unit,
    actions: List<Pair<String, () -> Unit>> = emptyList(),
    /** Роль справа; участнику без роли — нет (СЦ19). */
    showRole: Boolean = true,
    /** Нажатие на строку — страница участника (заказчик 2026-11-23); `null` — строка не нажимается (это я). */
    onOpen: (() -> Unit)? = null,
) {
    val words = Tima.words.social
    var open by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    // Справа — только «⋮»; «Исключить», роли и бан — рядом под строкой. «Исключить» сбоку на крупных «Списках» сжимал
    // имя до «re…», а «участник» рвал на «участ / ник» (живьём 278, Списки 22, 2026-11-23).
    val menu = actions.isNotEmpty() || removeMay
    // Метка строки — на строке вместе с рядом действий: сценарий находит «Исключить» внутри строки с именем.
    Column(Modifier.testTag(MembersTags.ROW)) {
    ListLine(
        // Строка — к человеку; действия над ним — «⋮» справа. Прежде строка раскрывала действия, и открыть человека
        // было нечем.
        onClick = onOpen ?: if (menu) ({ open = !open }) else null,
        left = { Avatar(letters = person.letter()) },
        right = {
            if (menu) {
                IconButton(glyph = "⋮", onClick = { open = !open }, modifier = Modifier.testTag(MembersTags.ACTIONS))
            } else if (showRole) {
                Tertiary(roleCaption(member.role, words))
            }
        },
        middle = {
            Column {
                // Как в переписке группы: по «Виду», а не идентификатором. Идентификатор —
                // последнее прибежище, когда о человеке не известно ничего.
                Name(person.line(look) ?: Tima.words.chat.someone)
                // Роль под именем, когда справа «⋮» (живой взгляд 2026-11-19 на realme).
                if (menu && showRole) Tertiary(roleCaption(member.role, words))
                member.bannedUntil?.let { Secondary(words.bannedUntil(it)) }
            }
        },
    )
    // Действия — во всю ширину под строкой: сбоку их сжимала «Исключить» до «модераторо / м».
    if (open) {
        androidx.compose.foundation.layout.FlowRow(
            modifier = Modifier.padding(horizontal = TimaSpacing.about4, vertical = TimaSpacing.about2),
            horizontalArrangement = Arrangement.spacedBy(TimaSpacing.about2),
            verticalArrangement = Arrangement.spacedBy(TimaSpacing.about2),
        ) {
            for ((label, act) in actions) {
                Button(label = label, onClick = { act(); open = false }, kind = io.tima.core.ui.ButtonKind.Quiet, modifier = Modifier.testTag(MembersTags.ROLE))
            }
            if (removeMay) Button(label = words.exclude, onClick = { open = false; onRemove() }, modifier = Modifier.testTag(MembersTags.REMOVE))
        }
    }
    }
}

/** Старшинство роли: владелец 3, админ 2, модератор 1, участник 0. */
private fun GroupRole.rank(): Int = when (this) {
    GroupRole.Owner -> 3
    GroupRole.Admin -> 2
    GroupRole.Moderator -> 1
    else -> 0
}

private fun roleCaption(role: GroupRole, words: SocialWords): String = when (role) {
    GroupRole.Owner -> words.owner
    GroupRole.Admin -> words.admin
    GroupRole.Moderator -> words.moderator
    GroupRole.Member -> words.member
    // Роль, которой этот клиент не знает: сервер новее нас. Показать «участник» значило бы
    // соврать про права, которых мы не понимаем.
    GroupRole.Unknown -> words.roleUnknown
}

/** Заявка новой личности для экрана: кто начал заново и вместо кого (ДУ6). */
data class IdentityClaimLine(val userId: String, val newName: String, val oldName: String)

/**
 * Метки экрана «Участники» — для сценариев состава группы (2026-10-22: «Метки ставь в коде, где нет»).
 *
 * Подсказки полей («999 000 00 00», «@ник») лежат под самими полями и в дерево экрана не попадают,
 * у двух «Позвать» одна надпись — без меток сценарий жал точки и номер по счёту. Строка участника
 * и её «Исключить» помечены одинаково у всех строк: нужная строка выбирается по имени внутри неё.
 */
object MembersTags {
    /** Действие над участником — роль или бан (ПЛАН-(СЦ) СЦ6). */
    const val ROLE = "members:role"
    /** Просьба вступить и ответ на неё (СЦ5); `ASKS_NONE` — строка «Заявок нет». */
    const val ASK = "members:ask"
    const val ASK_ACCEPT = "members:ask.accept"
    const val ASK_DECLINE = "members:ask.decline"
    const val ASKS_NONE = "members:asks.none"
    const val PHONE = "members:phone"
    const val INVITE_PHONE = "members:invite-phone"
    const val NICK = "members:nick"
    const val INVITE_NICK = "members:invite-nick"
    const val CONTACTS = "members:contacts"

    /** «＋» в строке подокна «Из контактов» — у группы и у сообщества. */
    const val CONTACT_ADD = "members:contacts.add"
    const val ROW = "members:row"
    const val REMOVE = "members:remove"

    /** «⋮» в строке участника — роли, бан и «Исключить» под строкой (2026-11-23: нажатие на строку ведёт к человеку). */
    const val ACTIONS = "members:actions"

    /** Беда или предупреждение над полями: «Не получилось…», «Состав изменён, но…». */
    const val TROUBLE = "members:trouble"
}
