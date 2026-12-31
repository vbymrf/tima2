package io.tima.feature.group

import io.tima.core.ui.TextPlace
import io.tima.core.ui.ProvidePlace
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.tima.core.ui.Avatar
import io.tima.core.ui.Button
import io.tima.core.ui.ButtonKind
import io.tima.core.ui.SectionGlyph
import io.tima.core.ui.ChipKind
import io.tima.core.ui.Chip
import io.tima.core.ui.Caption
import io.tima.core.ui.Field
import io.tima.core.ui.PhoneFields
import io.tima.core.ui.ListLine
import io.tima.core.ui.Name
import io.tima.core.ui.Secondary
import io.tima.core.ui.SubwindowHeader
import io.tima.core.ui.Tima
import io.tima.core.ui.words
import io.tima.core.ui.TimaSpacing
import io.tima.core.ui.TimaType
import io.tima.core.ui.Trouble
import io.tima.domain.chat.CommunityItem
import io.tima.domain.chat.CommunityKinds
import io.tima.domain.chat.GroupKind

/**
 * Мастер создания — подокно.
 *
 * Четыре шага: раздел → вид → вступление → значок, название, описание. Макет —
 * `doc/Layout-UI-light/телефон/подокна/создание-группы.html`, описание — `doc_UI/33`.
 *
 * **Круг слева у каждой строки — он же кнопка «что это такое».** Нажатие на строку
 * выбирает, нажатие на круг открывает объяснение. Отдельного значка помощи нет: он
 * добавил бы к каждой строке второй предмет ради того же самого.
 *
 * **Непозванные номера показаны отдельно от беды и после создания.** Группа создана, и
 * красный текст про сбой здесь означал бы, что дело не сделано. Дело сделано — просто не
 * всех удалось позвать, и это разные вещи.
 *
 * Чистый рендер [NewGroupState]. Решения — в [NewGroupStore].
 */
@Composable
fun NewGroupScreen(
    state: NewGroupState,
    onSection: (Section) -> Unit,
    onKind: (GroupKind) -> Unit,
    onJoining: (Joining) -> Unit,
    onForward: () -> Unit,
    onExplain: (String?) -> Unit,
    onTitle: (String) -> Unit,
    onDescription: (String) -> Unit,
    onNumber: (String) -> Unit,
    onCountryCode: (String) -> Unit,
    onAddNumber: () -> Unit,
    onRemoveNumber: (String) -> Unit,
    onCreate: () -> Unit,
    /** Уйти в созданную группу. `null` — переход делает кто-то другой. */
    onOpenCreated: (() -> Unit)? = null,
    /** Выбор раздела на шаге имени (Р5). `null` — шага раздела нет. */
    onShelf: ((String) -> Unit)? = null,
    onNewShelf: (String) -> Unit = {},
    onCreateShelf: () -> Unit = {},
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    /**
     * Готов ли раздел. Спрашивается у состояния, а не берётся из самого раздела: он готов
     * тогда, когда есть чем его выполнить, и знает об этом Store.
     */
    ready: (Section) -> Boolean = { it == Section.Group },
    /** Канал: виден ли в каталоге. */
    onCatalogue: (Boolean) -> Unit = {},
    /** Канал: принимает ли обсуждения. */
    onComments: (Boolean) -> Unit = {},
    /** «Секретная» (ПЛАН-(СЦ) СЦ2); `null` — галочки нет. */
    onSecret: ((Boolean) -> Unit)? = null,
    /** «Рассказать на Стене» у группы (ПЛАН-(ОЛ) ОЛ15): включён по умолчанию; у секретной — нет. `null` — выключателя нет. */
    tellOnWall: Boolean = true,
    onTell: ((Boolean) -> Unit)? = null,
    /** Имя для ссылки (ПЛАН-(СЦ) §1.21); `null` — поля нет. */
    onLinkName: ((String) -> Unit)? = null,
    /** Сообщество: отметить или снять элемент на шаге «что вносим». */
    onItem: (CommunityItem) -> Unit = {},
) {
    // «Меню и настройки» «Шрифтов и размеров» (заказчик 2026-11-23); шапка и вкладки ставят своё.
    ProvidePlace(TextPlace.MENU) {
    val colors = Tima.colors
    val words = Tima.words.wizard
    Column(modifier.fillMaxSize().background(colors.surface)) {
        SubwindowHeader(title = stepTitle(state.step), onBack = onBack)
        StepBar(state.step)

        // Прокрутка: на шаге имени с двумя приглашёнными «Создать» уходила за край экрана, и создать
        // группу было нельзя (найдено 2026-10-21 на Samsung, заказчик: «да» — чинить).
        Box(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(TimaSpacing.about5),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                // Тот же предел ширины, что у остальных подокон: поле во всю ширину ПК
                // читается как поиск, а не как ввод.
                modifier = Modifier.widthIn(max = 420.dp),
                verticalArrangement = Arrangement.spacedBy(TimaSpacing.about4),
            ) {
                when (state.step) {
                    Step.Section -> SectionStep(state, ready, onSection, onExplain)
                    Step.Kind -> KindStep(state, onKind, onExplain)
                    Step.Joining -> JoiningStep(state, onJoining, onExplain)
                    Step.Catalogue -> CatalogueStep(state, onCatalogue, onExplain)
                    Step.Comments -> CommentsStep(state, onComments, onExplain)
                    Step.Naming -> {
                        NamingStep(
                            state, onTitle, onDescription, onNumber, onCountryCode, onAddNumber, onRemoveNumber,
                            onShelf = onShelf, onNewShelf = onNewShelf, onCreateShelf = onCreateShelf,
                            onLinkName = onLinkName,
                        )
                        if (onSecret != null) SecretLine(state.secret, onSecret)
                        if (onTell != null && state.section == Section.Group && !state.secret) TellLine(tellOnWall, onTell)
                    }
                    Step.Bringing -> BringingStep(state, onItem)
                }

                state.trouble?.let { Trouble(it) }

                if (state.step == lastStep(state.section)) {
                    // После создания кнопка МЕНЯЕТСЯ, а не остаётся «Создать». Экран
                    // задерживается здесь намеренно — показать непозванных, — и если бы
                    // кнопка осталась прежней, единственным способом уйти было бы создать
                    // ещё одну группу. Так и выходило.
                    if (state.created != null && onOpenCreated != null) {
                        Button(
                            label = words.goToCreated,
                            onClick = onOpenCreated,
                            modifier = Modifier.fillMaxWidth().testTag(WizardTags.OPEN_CREATED),
                        )
                    } else {
                        Button(
                            label = if (state.expect) words.creating else words.create,
                            onClick = onCreate,
                            modifier = Modifier.fillMaxWidth().testTag(WizardTags.CREATE),
                        )
                    }
                    // Появляется только после создания: до него говорить о непозванных нечего.
                    if (state.notInvited.isNotEmpty()) {
                        Secondary(words.groupCreatedNotInvited)
                        for (number in state.notInvited) Name(number)
                    }
                    // То же самое для сообщества: что не внеслось, названо поимённо.
                    // Молчание означало бы, что человек считает связанным то, чего нет.
                    if (state.notLinked.isNotEmpty()) {
                        Secondary(words.communityCreatedNotLinked)
                        for (title in state.notLinked) Name(title)
                    }
                } else {
                    Button(label = words.next, onClick = onForward, modifier = Modifier.fillMaxWidth().testTag(WizardTags.NEXT))
                }

                state.explaining?.let { Explanation(it, onClose = { onExplain(null) }) }
            }
        }
    }
    }
}

// ── шаги ────────────────────────────────────────────────────────────────────

@Composable
private fun SectionStep(
    state: NewGroupState,
    ready: (Section) -> Boolean,
    onSection: (Section) -> Unit,
    onExplain: (String?) -> Unit,
) {
    val words = Tima.words.wizard
    Caption(words.whatCreate, fontSize = TimaType.sz2, weight = FontWeight.ExtraBold)
    for (section in Section.entries) {
        val available = ready(section)
        val title = sectionTitle(section)
        val about = sectionAbout(section)
        ChoiceLine(
            title = title,
            about = about,
            chosen = state.section == section,
            available = available,
            // «Ждёт реализации» — это не «выключено» и не «скоро»: у звукового чата нет
            // ни сервера, ни решения о хранении, и подпись говорит именно это.
            note = if (available) null else words.waitsImplementation,
            onChoose = { onSection(section) },
            onExplain = { onExplain(title + ". " + about) },
            tag = WizardTags.section(section),
        )
    }
}

@Composable
private fun sectionTitle(section: Section): String = with(Tima.words.wizard) {
    when (section) {
        Section.Group -> sectionGroup
        Section.Channel -> sectionChannel
        Section.Community -> sectionCommunity
        Section.VoiceRoom -> sectionVoice
    }
}

@Composable
private fun sectionAbout(section: Section): String = with(Tima.words.wizard) {
    when (section) {
        Section.Group -> sectionGroupAbout
        Section.Channel -> sectionChannelAbout
        Section.Community -> sectionCommunityAbout
        Section.VoiceRoom -> sectionVoiceAbout
    }
}

/** Последний шаг раздела: там стоит «Создать», а не «Далее». */
private fun lastStep(section: Section): Step =
    if (section == Section.Community) Step.Bringing else Step.Naming

/** Канал: виден ли в каталоге. «По подписке» значит «не в каталоге». */
@Composable
private fun CatalogueStep(
    state: NewGroupState,
    onCatalogue: (Boolean) -> Unit,
    onExplain: (String?) -> Unit,
) {
    val words = Tima.words.wizard
    Caption(words.howFound, fontSize = TimaType.sz2, weight = FontWeight.ExtraBold)
    ChoiceLine(
        title = words.inCatalogue,
        about = words.inCatalogueAbout,
        chosen = state.inCatalogue,
        onChoose = { onCatalogue(true) },
        onExplain = { onExplain(words.inCatalogueExplain) },
        tag = WizardTags.IN_CATALOGUE,
    )
    ChoiceLine(
        title = words.byLink,
        about = words.byLinkAbout,
        chosen = !state.inCatalogue,
        onChoose = { onCatalogue(false) },
        onExplain = { onExplain(words.byLinkExplain) },
        tag = WizardTags.BY_LINK,
    )
}

/** Канал: принимает ли обсуждения (ADR-0024 §6). */
@Composable
private fun CommentsStep(
    state: NewGroupState,
    onComments: (Boolean) -> Unit,
    onExplain: (String?) -> Unit,
) {
    val words = Tima.words.wizard
    Caption(words.discussable, fontSize = TimaType.sz2, weight = FontWeight.ExtraBold)
    ChoiceLine(
        title = words.commentsAllowed,
        about = words.commentsAllowedAbout,
        chosen = state.comments,
        onChoose = { onComments(true) },
        onExplain = { onExplain(words.commentsAllowedExplain) },
        tag = WizardTags.COMMENTS_ON,
    )
    ChoiceLine(
        title = words.commentsForbidden,
        about = words.commentsForbiddenAbout,
        chosen = !state.comments,
        onChoose = { onComments(false) },
        onExplain = { onExplain(words.commentsForbiddenExplain) },
        tag = WizardTags.COMMENTS_OFF,
    )
}

/**
 * Сообщество: что вносим.
 *
 * **Список — из уже существующего.** Сообщество связывает готовое, а не создаёт новое, и
 * шаг обязан это показывать: галочки стоят напротив своих групп и каналов, а строкой ниже
 * сказано, что переписка и участники не меняются.
 */
@Composable
private fun BringingStep(state: NewGroupState, onItem: (CommunityItem) -> Unit) {
    val words = Tima.words
    Caption(words.wizard.bringing, fontSize = TimaType.sz2, weight = FontWeight.ExtraBold)
    Secondary(words.communities.bringingKeepsEverything)
    if (state.linkable.isEmpty()) {
        Secondary(words.wizard.nothingFreeToBring)
        return
    }
    for (item in state.linkable) {
        ChoiceLine(
            title = item.title,
            about = if (item.kind == CommunityKinds.CHANNEL) {
                words.communities.channel
            } else {
                words.communities.group
            },
            chosen = state.bringing.any { it.id == item.id },
            onChoose = { onItem(item) },
            onExplain = {},
            tag = WizardTags.BRING,
        )
    }
}

@Composable
private fun KindStep(
    state: NewGroupState,
    onKind: (GroupKind) -> Unit,
    onExplain: (String?) -> Unit,
) {
    val words = Tima.words.wizard
    Caption(words.whichGroup, fontSize = TimaType.sz2, weight = FontWeight.ExtraBold)
    ChoiceLine(
        title = words.personal,
        about = words.personalAbout,
        chosen = state.kind == GroupKind.Personal,
        available = true,
        note = "E2E",
        onChoose = { onKind(GroupKind.Personal) },
        onExplain = { onExplain(words.personalExplain) },
        tag = WizardTags.PRIVATE,
    )
    ChoiceLine(
        title = words.public,
        about = words.publicAbout,
        chosen = state.kind == GroupKind.Public,
        available = true,
        onChoose = { onKind(GroupKind.Public) },
        onExplain = { onExplain(words.publicExplain) },
        tag = WizardTags.PUBLIC,
    )
    // Говорится до выбора, а не после: перешифровать «на месте» нельзя, и человек
    // должен знать это раньше, чем нажмёт.
    Secondary(words.kindIsFinal)
}

@Composable
private fun JoiningStep(
    state: NewGroupState,
    onJoining: (Joining) -> Unit,
    onExplain: (String?) -> Unit,
) {
    val words = Tima.words.wizard
    Caption(words.howJoin, fontSize = TimaType.sz2, weight = FontWeight.ExtraBold)
    ChoiceLine(
        title = words.openJoining,
        about = words.openJoiningAbout,
        chosen = state.joining == Joining.Open,
        available = state.openJoiningAllowed,
        note = if (state.openJoiningAllowed) null else words.noneForPersonal,
        onChoose = { onJoining(Joining.Open) },
        onExplain = { onExplain(words.openExplain) },
        tag = WizardTags.JOIN_OPEN,
    )
    ChoiceLine(
        title = words.closedJoining,
        about = words.closedJoiningAbout,
        chosen = state.joining == Joining.Closed,
        available = true,
        onChoose = { onJoining(Joining.Closed) },
        onExplain = { onExplain(words.closedExplain) },
        tag = WizardTags.JOIN_CLOSED,
    )
    if (!state.openJoiningAllowed) {
        // Причина, а не запрет: личную группу не находят поиском, поэтому «вступить
        // самому» некуда — сначала надо найти.
        Secondary(words.personalAlwaysClosed)
    }
}

@Composable
private fun NamingStep(
    state: NewGroupState,
    onTitle: (String) -> Unit,
    onDescription: (String) -> Unit,
    onNumber: (String) -> Unit,
    onCountryCode: (String) -> Unit,
    onAddNumber: () -> Unit,
    onRemoveNumber: (String) -> Unit,
    onShelf: ((String) -> Unit)? = null,
    onNewShelf: (String) -> Unit = {},
    onCreateShelf: () -> Unit = {},
    onLinkName: ((String) -> Unit)? = null,
) {
    val words = Tima.words.wizard
    Caption(words.naming, fontSize = TimaType.sz2, weight = FontWeight.ExtraBold)
    Field(value = state.title, onChange = onTitle, modifier = Modifier.testTag(WizardTags.TITLE), hint = words.groupName, sentences = true)
    Field(value = state.description, onChange = onDescription, modifier = Modifier.testTag(WizardTags.DESCRIPTION), hint = words.descriptionAbout, sentences = true)
    // Имя для ссылки (ПЛАН-(СЦ) §1.21, заказчик 2026-12-09: «имя от 15 символов как ник при создании сущности»):
    // необязательно; tim-a.ru/e/имя. Неверное — подсказка красным сразу, занятое — при «Создать».
    onLinkName?.let { change ->
        val socium = Tima.words.socium
        Field(value = state.linkName, onChange = change, modifier = Modifier.testTag(WizardTags.LINK_NAME), hint = socium.linkNameHint)
        val bad = state.linkName.isNotEmpty() && !io.tima.domain.chat.EntityInvites.validName(state.linkName)
        // Пока набирают — строкой, а не блоком беды: «Не получилось» посреди набора читалось бы как отказ.
        if (bad) Caption(socium.linkNameBad, fontSize = TimaType.sz5, color = Tima.colors.alarm) else Secondary(socium.linkNameAbout)
    }

    // Раздел — здесь же, на шаге имени (Р5): человек называет вещь и говорит, куда её
    // положить, одним движением. «Общий» первым; заведённые разделы; поле для нового.
    if (onShelf != null) {
        Caption(words.shelf, fontSize = TimaType.sz5, weight = FontWeight.Bold)
        Secondary(words.shelfAbout)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(TimaSpacing.about2),
            verticalArrangement = Arrangement.spacedBy(TimaSpacing.about2),
        ) {
            Chip(
                label = words.shelfCommon,
                kind = if (state.shelfId.isEmpty()) ChipKind.Selected else ChipKind.Neutral,
                onClick = { onShelf("") },
            )
            for (shelf in state.shelfList) {
                Chip(
                    label = shelf.name,
                    kind = if (state.shelfId == shelf.id) ChipKind.Selected else ChipKind.Neutral,
                    onClick = { onShelf(shelf.id) },
                    leading = if (shelf.icon != 0) {
                        { color -> SectionGlyph(index = shelf.icon, size = 14.dp, color = color) }
                    } else {
                        null
                    },
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(TimaSpacing.about2), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { Field(value = state.newShelf, onChange = onNewShelf, hint = words.newShelfHint, sentences = true) }
            Button(
                label = words.createShelf,
                kind = if (state.newShelf.isNotBlank()) ButtonKind.Action else ButtonKind.Quiet,
                onClick = { if (state.newShelf.isNotBlank()) onCreateShelf() },
            )
        }
    }

    Secondary(words.whomInvite)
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
                numberModifier = Modifier.testTag(WizardTags.NUMBER),
            )
        }
        Button(label = words.add, onClick = onAddNumber, modifier = Modifier.testTag(WizardTags.ADD_NUMBER))
    }
    for (number in state.numbers) {
        ListLine(
            modifier = Modifier.testTag(WizardTags.INVITED),
            left = { Avatar(letters = "№") },
            right = { Secondary(words.remove, Modifier.padding(start = TimaSpacing.about2)) },
            onClick = { onRemoveNumber(number) },
            middle = { Name(number) },
        )
    }
}

// ── части ───────────────────────────────────────────────────────────────────

/**
 * Строка выбора: круг слева, название и объяснение, пометка справа.
 *
 * Круг — и выделение, и кнопка справки. Недоступная строка приглушена, а её круг
 * пунктирный: «не выбирается», а не «выключено».
 */
@Composable
private fun ChoiceLine(
    title: String,
    about: String,
    chosen: Boolean,
    onChoose: () -> Unit,
    // Доступна ли строка. Умолчание «да»: недоступной бывает только строка раздела,
    // и говорить об этом на каждом вызове значило бы повторять очевидное.
    available: Boolean = true,
    onExplain: () -> Unit,
    note: String? = null,
    /** Метка строки для сценариев: строку выбирают по ней, а не по надписи. */
    tag: String,
) {
    val colors = Tima.colors
    ListLine(
        modifier = (if (available) Modifier else Modifier.alphaOfUnavailable()).testTag(tag),
        onClick = if (available) onChoose else null,
        left = {
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .border(
                        width = if (chosen && available) 3.dp else 2.dp,
                        color = if (chosen && available) colors.navigation else colors.line,
                        shape = CircleShape,
                    )
                    .clickable(onClick = onExplain),
                contentAlignment = Alignment.Center,
            ) { Secondary("?") }
        },
        right = note?.let { { Secondary(it) } },
        middle = {
            Column {
                Name(title)
                Secondary(about)
            }
        },
    )
}

/** Полоса шагов: сколько пройдено и где мы сейчас. */
@Composable
private fun StepBar(step: Step) {
    val colors = Tima.colors
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = TimaSpacing.about4, vertical = TimaSpacing.about2),
        horizontalArrangement = Arrangement.spacedBy(TimaSpacing.about1),
    ) {
        for (s in Step.entries) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .size(height = 3.dp, width = 1.dp)
                    .background(
                        when {
                            s == step -> colors.navigation
                            s.ordinal < step.ordinal -> colors.navigation.copy(alpha = 0.45f)
                            else -> colors.line
                        },
                    ),
            )
        }
    }
}

/** Объяснение по кругу с вопросом. */
@Composable
private fun Explanation(text: String, onClose: () -> Unit) {
    val colors = Tima.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.functional)
            .padding(TimaSpacing.about4),
        verticalArrangement = Arrangement.spacedBy(TimaSpacing.about2),
    ) {
        Secondary(text)
        Button(label = Tima.words.wizard.gotIt, onClick = onClose)
    }
}

@Composable
private fun stepTitle(step: Step): String = with(Tima.words.wizard) {
    when (step) {
        Step.Section -> whatCreate
        Step.Kind -> whichGroup
        Step.Joining -> howJoin
        Step.Catalogue -> howFound
        Step.Comments -> discussable
        Step.Naming -> naming
        Step.Bringing -> bringing
    }
}

/** «Секретная» (ПЛАН-(СЦ) СЦ2): галочка с пояснением на шаге имени — у группы, канала и сообщества. */
@Composable
private fun SecretLine(secret: Boolean, onSecret: (Boolean) -> Unit) {
    val words = Tima.words.socium
    Row(
        Modifier.fillMaxWidth().clickable { onSecret(!secret) }.testTag(WizardTags.SECRET),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(TimaSpacing.about3),
    ) {
        io.tima.core.ui.CheckMark(on = secret)
        Column {
            Caption(words.secret, fontSize = TimaType.sz5, weight = FontWeight.Bold)
            Secondary(words.secretAbout)
        }
    }
}

/** «Рассказать на Стене» (ПЛАН-(ОЛ) ОЛ15): друзья увидят «Создал(а) группу». */
@Composable
private fun TellLine(on: Boolean, onTell: (Boolean) -> Unit) {
    val words = Tima.words.wall
    Row(
        Modifier.fillMaxWidth().clickable { onTell(!on) }.testTag(WizardTags.TELL),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(TimaSpacing.about3),
    ) {
        io.tima.core.ui.CheckMark(on = on)
        Column {
            Caption(words.tellOnWall, fontSize = TimaType.sz5, weight = FontWeight.Bold)
            Secondary(words.tellCreateAbout)
        }
    }
}

/** Приглушение недоступной строки. Отдельной функцией, чтобы не плодить магию в разметке. */
private fun Modifier.alphaOfUnavailable(): Modifier = this.background(Color.Transparent)

/**
 * Метки мастера создания — для сценария «создать группу» (2026-10-22: «Метки ставь в коде, где нет»).
 * Строкой, а не из имени перечня: учёт сценариев (`ScenarioTagsTest`) ищет метку в коде дословно.
 */
object WizardTags {
    /** «Рассказать на Стене» (ПЛАН-(ОЛ) ОЛ15). */
    const val TELL = "wizard:tell"
    const val GROUP = "wizard:group"
    const val CHANNEL = "wizard:channel"
    const val COMMUNITY = "wizard:community"
    const val VOICE_ROOM = "wizard:voice-room"
    const val PRIVATE = "wizard:private"
    const val PUBLIC = "wizard:public"
    const val JOIN_OPEN = "wizard:join-open"
    const val JOIN_CLOSED = "wizard:join-closed"
    const val IN_CATALOGUE = "wizard:in-catalogue"
    const val BY_LINK = "wizard:by-link"
    const val COMMENTS_ON = "wizard:comments-on"
    const val COMMENTS_OFF = "wizard:comments-off"

    /** Галочка «Секретная» на шаге имени (ПЛАН-(СЦ) СЦ2). */
    const val SECRET = "wizard:secret"

    /** Строка группы или канала, вносимых в сообщество; нужная — по названию внутри. */
    const val BRING = "wizard:bring"
    const val TITLE = "wizard:title"
    const val DESCRIPTION = "wizard:description"
    /** Имя для ссылки (2026-12-09). */
    const val LINK_NAME = "wizard:link-name"
    const val NUMBER = "wizard:number"
    const val ADD_NUMBER = "wizard:add-number"

    /** Строка позванного номера; нажатие убирает номер. */
    const val INVITED = "wizard:invited"
    const val NEXT = "wizard:next"
    const val CREATE = "wizard:create"
    const val OPEN_CREATED = "wizard:open-created"

    fun section(section: Section): String = when (section) {
        Section.Group -> GROUP
        Section.Channel -> CHANNEL
        Section.Community -> COMMUNITY
        Section.VoiceRoom -> VOICE_ROOM
    }
}
