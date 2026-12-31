package io.tima.shared

import kotlinx.datetime.toLocalDateTime
import androidx.compose.ui.platform.testTag
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import io.tima.core.ui.Name
import io.tima.core.ui.AvatarSize
import io.tima.core.ui.Tertiary
import io.tima.core.ui.Button
import io.tima.core.ui.Secondary
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Composable
import io.tima.core.ui.LocalStripLook
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import kotlinx.coroutines.delay
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import io.tima.core.encryption.AccountIdentitiesOverKodium
import io.tima.core.encryption.DeviceKeyFactoryOverKodium
import io.tima.core.encryption.IdentitySignerOverKodium
import io.tima.core.network.TransferQr
import io.tima.core.encryption.TransferProverOverKodium
import io.tima.core.encryption.PersonalChatIdsOverKodium
import io.tima.core.encryption.deviceIdentityFrom
import io.tima.core.database.SqlChatBook
import io.tima.core.database.SqlGroupKeys
import io.tima.core.network.GroupKeyRecoveryOverHttp
import io.tima.core.network.GroupsOverHttp
import io.tima.domain.chat.MessageCircle
import io.tima.domain.chat.MessageDisplay
import io.tima.domain.chat.NarrowMessageLevel
import io.tima.domain.chat.ChatKind
import io.tima.domain.chat.Section
import io.tima.domain.chat.GroupKeyRotator
import io.tima.domain.chat.GroupKind
import io.tima.domain.chat.HealGroupKey
import io.tima.domain.chat.RotateStep
import io.tima.domain.chat.ChatSummary
import io.tima.domain.chat.Contact
import io.tima.domain.chat.ChatFaces
import io.tima.feature.group.InviteCandidate
import io.tima.domain.chat.PersonLook
import io.tima.domain.chat.PersonField
import io.tima.domain.chat.field
import io.tima.domain.chat.line
import io.tima.domain.chat.CallOutcome
import io.tima.domain.chat.CallRecord
import io.tima.domain.chat.ChatPerson
import io.tima.domain.chat.ChatPeople
import io.tima.domain.chat.CreateGroupChat
import io.tima.domain.chat.ManageGroupMembers
import io.tima.domain.chat.RequestGroupKeys
import io.tima.domain.chat.CommunityKinds
import io.tima.feature.group.CommunityScreen
import io.tima.feature.group.CommunityStore
import io.tima.feature.group.SocialStore
import io.tima.feature.group.CatalogTab
import io.tima.feature.group.FriendsTab
import io.tima.feature.group.NewGroupStore
import io.tima.feature.group.Step
import io.tima.feature.group.AccessScreen
import io.tima.feature.group.AccessStore
import io.tima.feature.group.MembersStore
import io.tima.feature.group.NewGroupScreen
import io.tima.feature.group.MemberScreen
import io.tima.core.database.TimaDatabase
import io.tima.core.words.CurrentWords
import io.tima.feature.shell.SettingsItem
import io.tima.core.ui.Stage
import io.tima.core.ui.StageSizes
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import io.tima.domain.account.Session
import io.tima.domain.chat.StartPersonalChat
import io.tima.feature.auth.AuthState
import io.tima.feature.auth.AuthStore
import io.tima.feature.auth.LinkStore
import io.tima.feature.auth.LinkScreen
import io.tima.feature.auth.DevicesState
import io.tima.feature.auth.DevicesStore
import io.tima.core.network.AppVersionResult
import io.tima.feature.auth.DeviceScreen
import io.tima.feature.auth.EntryScreen
import io.tima.feature.chat.ChatStore
import io.tima.feature.chat.FailedMessageSheet
import io.tima.feature.chat.MessageMenuSheet
import io.tima.domain.chat.DeadMessages
import io.tima.feature.chat.ChatsState
import io.tima.feature.chat.ChatsStore
import io.tima.feature.chat.GroupsScreen
import io.tima.feature.chat.ChatMenuSheet
import io.tima.domain.chat.letter
import io.tima.feature.chat.MyColorSheet
import io.tima.core.network.MembersResult
import io.tima.core.network.MemberResult
import io.tima.feature.chat.SectionTab
import io.tima.feature.chat.sectionTabs
import io.tima.domain.chat.common
import io.tima.feature.chat.ALL_SECTION
import io.tima.feature.chat.COMMON_SECTION
import io.tima.feature.chat.BookView
import io.tima.feature.chat.SectionsRow
import io.tima.feature.chat.SectionsScreen
import io.tima.feature.chat.BookState
import io.tima.core.contacts.ContactsAccessWay
import io.tima.core.contacts.askContactsAccess
import io.tima.core.contacts.contactsAccessWay
import io.tima.core.contacts.platformInvite
import io.tima.core.media.decodeImage
import io.tima.core.secrets.Account
import io.tima.core.contacts.platformPhoneBook
import io.tima.core.notify.NotifyAccessWay
import io.tima.core.notify.askAwake
import io.tima.core.notify.askNotifyAccess
import io.tima.feature.shell.PermissionsScreen
import io.tima.feature.shell.LoginStart
import io.tima.core.contacts.contactsAllowed
import io.tima.core.call.openCallSettings
import io.tima.core.call.askCallAccess
import io.tima.core.call.callAccessState
import io.tima.feature.shell.SoundRow
import io.tima.core.media.systemSoundsAvailable
import io.tima.core.media.systemDefaultSoundTitle
import io.tima.core.media.rememberSoundFilePicker
import io.tima.core.media.rememberSystemSoundPicker
import io.tima.core.media.SoundUse
import io.tima.core.media.SoundPick
import io.tima.core.notify.wire
import io.tima.core.notify.soundChoiceOf
import io.tima.core.notify.SoundKeys
import io.tima.core.notify.SoundChoice
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.stateIn
import io.tima.feature.shell.BackgroundTrouble
import io.tima.core.notify.openCallsChannelSettings
import io.tima.core.notify.openFullScreenSettings
import io.tima.core.notify.backgroundFacts
import io.tima.core.notify.BackgroundWatch
import io.tima.core.notify.awakeAllowed
import io.tima.core.notify.notifyAccessWay
import io.tima.feature.shell.NotifyAccess
import io.tima.feature.shell.NotificationsScreen
import io.tima.core.ui.Tab
import io.tima.core.ui.TabButton
import io.tima.domain.chat.BookEntry
import io.tima.domain.chat.PageStep
import io.tima.domain.chat.AddContact
import io.tima.domain.chat.RemoveContact
import io.tima.domain.chat.SyncBook
import io.tima.feature.chat.CallsScreen
import io.tima.feature.chat.CallsState
import io.tima.feature.chat.CallsStore
import io.tima.feature.chat.BookStore
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Alignment
import io.tima.core.ui.ControlRow
import io.tima.core.ui.Field
import io.tima.core.ui.IconButton
import io.tima.core.ui.TimaSpacing
import io.tima.feature.chat.GuestPageScreen
import io.tima.feature.chat.PERSON_FIRST_LINE
import io.tima.feature.chat.asLine
import io.tima.core.call.CallEngine
import io.tima.core.call.CallStage
import io.tima.feature.call.BenchLine
import io.tima.feature.call.BenchScreen
import io.tima.feature.call.CallBenchSwitch
import io.tima.core.ui.LayoutLocal
import io.tima.feature.call.CallScreen
import io.tima.feature.call.CallVideo
import io.tima.feature.chat.BookViewSheet
import io.tima.feature.chat.matches
import io.tima.feature.chat.orderedSections
import io.tima.feature.chat.InviteScreen
import io.tima.feature.chat.NewContactScreen
import io.tima.feature.chat.NewContactStore
import io.tima.domain.account.CreateVirtual
import io.tima.domain.account.TransferVirtual
import io.tima.domain.account.TransferAcceptStep
import io.tima.domain.account.VirtualStep
import io.tima.feature.auth.NewVirtualScreen
import io.tima.feature.auth.VirtualsState
import io.tima.feature.auth.VirtualsStore
import io.tima.feature.auth.VirtualsScreen
import io.tima.feature.auth.TransferStore
import io.tima.feature.auth.TransferScreen
import io.tima.feature.auth.NewVirtualStep
import io.tima.feature.auth.NewVirtualStore
import io.tima.feature.chat.ProfileScreen
import io.tima.feature.chat.SelfPageScreen
import io.tima.feature.chat.ProfileState
import io.tima.feature.chat.ProfileStore
import io.tima.feature.chat.BookScreen
import io.tima.feature.shell.beganLabel
import io.tima.feature.shell.AccountLeavingSheet
import io.tima.feature.shell.CloseQuestionSheet
import io.tima.feature.shell.CALL_FILTERS
import io.tima.feature.shell.Window
import io.tima.feature.shell.MediaWindow
import io.tima.feature.shell.ActivityWindow
import io.tima.feature.shell.SocialWindow
import io.tima.feature.shell.PageWindow
import io.tima.feature.shell.InSide
import io.tima.feature.shell.ActiveCall
import io.tima.feature.shell.LocalActiveCall
import io.tima.feature.shell.windowSwipe
import io.tima.feature.shell.WindowHourglass
import io.tima.feature.shell.WindowSwitchClock
import io.tima.feature.shell.WindowFrame
import io.tima.feature.shell.Rail
import io.tima.feature.shell.TabStub
import io.tima.feature.shell.FilterRow
import io.tima.feature.shell.WindowSwitchingScreen
import io.tima.core.ui.Appearance
import io.tima.core.ui.merged
import io.tima.core.ui.TimaTheme
import androidx.compose.foundation.isSystemInDarkTheme
import io.tima.feature.shell.AppearanceScreen
import io.tima.core.words.Language
import io.tima.core.ui.Tima
import io.tima.feature.shell.WindowTab
import io.tima.core.ui.words
import io.tima.core.words.RussianWords
import io.tima.feature.shell.LanguageScreen
import io.tima.feature.shell.SettingsScreen
import io.tima.feature.shell.TextLookScreen
import io.tima.core.diag.Diary
import io.tima.core.diag.DiaryPolicy
import io.tima.core.diag.Journal
import io.tima.core.diag.LogCode
import io.tima.core.network.ProblemPost
import io.tima.core.network.ProblemSendResult
import io.tima.feature.shell.Origin
import io.tima.feature.shell.ProblemFacts
import io.tima.feature.shell.ProblemScreen
import io.tima.feature.shell.ProblemStore
import io.tima.feature.shell.Snapshot
import io.tima.feature.shell.SendOutcome
import io.tima.feature.shell.Began
import io.tima.feature.shell.CallLogLimits
import io.tima.feature.shell.DiaryLimits
import io.tima.feature.shell.KeepFor
import io.tima.feature.shell.KeepUnit
import io.tima.feature.shell.StorageScreen
import io.tima.feature.shell.UpdateGate
import io.tima.feature.shell.UpdateMemory
import io.tima.core.ui.ButtonKind
import io.tima.feature.shell.Notice
import io.tima.feature.shell.NoticeAction
import io.tima.feature.shell.NoticeQueueScreen
import io.tima.feature.shell.NoticeEntry
import io.tima.feature.shell.NoticeLine
import io.tima.feature.shell.UpdateNews
import io.tima.feature.shell.notice
import io.tima.feature.shell.UpdateInstaller
import io.tima.feature.shell.UpdateState
import io.tima.feature.shell.UpdateOffer
import io.tima.feature.shell.UpdateSection
import io.tima.feature.shell.UpdateStore
import io.tima.feature.chat.NewChatStore
import io.tima.domain.chat.CreateChannel
import io.tima.domain.chat.CreateCommunity
import io.tima.domain.chat.ChatLine
import io.tima.domain.chat.CommentEntry
import io.tima.domain.chat.WriteComment
import io.tima.feature.chat.CommentsStore
import io.tima.feature.chat.LocaleStore
import io.tima.feature.chat.PageStore
import io.tima.feature.chat.NewChatScreen
import io.tima.feature.chat.CommentsScreen
import io.tima.feature.chat.CommentsState
import io.tima.feature.chat.PageScreen
import io.tima.feature.chat.ChatScreen
import io.tima.feature.chat.ChatsScreen
import io.tima.core.ui.theme
import io.tima.feature.shell.item
import io.tima.feature.shell.label

/**
 * Корень приложения — общий для всех платформ.
 *
 * Платформенному входу остаётся окно (или Activity) и открытая база: **правил поведения
 * платформенных не бывает**, и держать их по копии на платформу — это ровно то, из-за чего
 * в v1 Android и Desktop разошлись молча.
 *
 * @param базаУстройства открыть базу этого устройства. На ПК это файл в каталоге данных, на
 *   Android — `androidDatabase(context, имя)`.
 *
 * Развилка ровно одна, и решает её **заведённое устройство**, а не флаг «вошли»: флаг живёт
 * в памяти и врёт после перезапуска. Заведённое означает сессию, а не только секрет —
 * секрет пишется до вызова сервера, и секрет без сессии это незаконченный вход.
 *
 * **Тема живёт здесь, а не у платформенного входа.** До 2026-09-02 обе точки входа сами
 * звали `TimaTheme(dark = isSystemInDarkTheme())`, и тему решала операционная система.
 * Теперь её решает человек в настройках, а значит выбор — состояние приложения, и держать
 * его надо там, где живёт остальное состояние. Платформе остаётся то, что и было её
 * делом: где хранить строку.
 */
@Composable
fun Root(
    entry: Entry,
    /**
     * Открыть базу по имени файла (Д11).
     *
     * Своя база на каждый аккаунт, а не одна на приложение: у аккаунтов разные ключи
     * покоя, и общая база означала бы, что переписка виртуального открывается ключом
     * основного — то есть «отдельный пользователь» остаётся словами. Имя считает
     * `databaseFor`; приложению остаётся каталог.
     */
    deviceDatabase: (String) -> TimaDatabase,
    /** Где платформа хранит выбранное оформление. */
    appearanceStore: AppearanceStore,
    /**
     * Где платформа хранит выбранный язык (ПЛАН-(Я)-ЯЗЫКА Я1).
     *
     * Отдельно от оформления, хотя хранилище то же по устройству: это разные решения
     * человека, и общая строка означала бы, что смена темы трогает язык.
     *
     * Умолчание — «не хранит»: приложение обязано открыться и там, где места ещё нет.
     * Названо честно, а не подделкой: выбранный при таком хранилище язык живёт до
     * перезапуска.
     */
    languageStore: AppearanceStore = AppearanceStore.Forgetful,
    linkCode: String? = null,
    /**
     * Код передачи аккаунта, принесённый снаружи (Д12).
     *
     * Отдельный параметр, а не одна «принесённая ссылка» на оба случая: привязка и
     * передача ведут на разные экраны и означают разное — одно добавляет устройство к
     * своему аккаунту, другое забирает чужой. Разбирать их по префиксу здесь значило бы
     * повторить разбор, который уже делает платформа, принимая переход.
     */
    transferCode: String? = null,
    /**
     * Кто ставит скачанное обновление (ПЛАН-(О)-ОБНОВЛЕНИЯ.md, О3).
     *
     * `null` — платформа этого не умеет: на iOS обновление приходит из App Store, а на
     * сборке без установщика кнопки просто не будет. Кнопка, которая ничего не делает,
     * хуже её отсутствия — по ней судят, что приложение сломано.
     */
    installer: UpdateInstaller? = null,
    /** Аттестация ключа телефона (ДУ8); `null` — платформа не умеет. */
    attester: DeviceAttester? = null,
    /** Установщик запущен — платформе пора закрыть приложение. */
    onLeaving: () -> Unit = {},
    /** «Закрыть приложение» — кнопка в рейке ПК и в подокне переходов, фон останавливается. `null` — кнопки нет. */
    onExit: (() -> Unit)? = null,
    /** «Выйти» — уйти с экрана, фон работает (заказчик 2026-09-30). `null` — платформа не умеет. */
    onLeave: (() -> Unit)? = null,
    /** Сканер кода подключения — только телефон (заказчик 2026-09-30, 1б). `null` — кнопки нет. */
    onScanCode: (() -> Unit)? = null,
    /** Запуск вместе с системой — «Разрешения → Автозагрузка». `null` — раздела нет (телефон). */
    loginStart: LoginStart? = null,
    /**
     * Что платформа знает о себе для отчёта о проблеме (ПЛАН-(Б)-ОТЛАДКИ.md, Б3).
     *
     * Модель и версия системы — единственное, чего общий код о себе не знает, а в разборе
     * они решают половину дела: «на realme не работает, на Xiaomi работает».
     */
    facts: ProblemFacts = ProblemFacts(),
    /** Где платформа держит неотправленные отчёты. */
    reportsStore: ReportsStore = ReportsStore.Forgetful,
    /** Где платформа помнит начатую установку — чтобы сказать при запуске, чем кончилось. */
    updateMemory: UpdateMemory = UpdateMemory.Forgetful,
    /** Где платформа держит выбранный срок хранения журнала. Та же пара лямбд, что у темы. */
    diaryPolicy: AppearanceStore = AppearanceStore.Forgetful,
    /** Номер сборки от платформы: общий код его знать не может и не должен. */
    build: Build = Build(),
    /**
     * Чем исполнять звонок. `null` — платформа звонить не умеет (ПК, iOS): окна 0 тогда
     * нет вовсе, и кнопки «позвонить» тоже.
     *
     * Приходит снаружи, а не собирается здесь: движку нужен `Context`, а общий код его не
     * видит. Собирает его точка входа платформы — там же, где база и установщик.
     */
    callEngine: CallEngine? = null,
    /** Свой движок звукового чата (ПЛАН-(СЦ) СЦ7) — не тот, что у звонков; `null` — звукового чата нет. */
    voiceEngine: CallEngine? = null,
) {
    // Системная тема спрашивается ровно один раз и только затем, чтобы решить, с чего
    // начать при первом запуске. Дальше решает человек.
    val systemDark = isSystemInDarkTheme()
    var appearance by remember {
        mutableStateOf(Appearance.read(appearanceStore.load(), systemDark))
    }
    // Язык читается один раз при запуске и меняется только человеком. Незнакомый тег —
    // русский: приложение обязано открыться, а не остаться без надписей.
    var language by remember { mutableStateOf(Language.of(languageStore.load().orEmpty())) }

    val words = language.words ?: RussianWords
    // Тем, кто не рисует, словарь нужен ссылкой: store не @Composable и LocalWords не
    // видит (ПЛАН-(Я)-ЯЗЫКА, Я2-беды). Пишется отсюда и только отсюда — из того же значения,
    // что уходит в тему, поэтому разойтись им негде.
    SideEffect { CurrentWords.value = words }

    // Шрифт — отсюда же, что цвета и словарь (ПЛАН-(Ш)-ШРИФТОВ Ш1): одна подмена на всё.
    TimaTheme(
        colors = appearance.colors,
        words = words,
        font = appearance.text.font,
        text = appearance.text,
    ) {
      // Загрузчик картинок — один на приложение (ПЛАН-(ЗК) ЗК2): живёт выше сессии, байты берёт
      // через прослойку, которую сессия наполняет своим медиа-хранилищем.
      val pictureSource = remember { PictureSource() }
      val sketch = rememberTimaSketch(pictureSource)
      // Полосы авторов — из тех же «Цветов»: тип темы и выключатель (заказчик 2026-09-19).
      // «Аудио» и «Поток» — один проигрыватель на приложение (ПЛАН-(ВМ) §3.7): живёт выше сессии и
      // переписки, поэтому играет и после ухода из неё (Р22). Название и картинку видео загружает
      // получатель, когда сообщение видно (Р7, Р16) — те же пределы и запреты, что у карточки ссылки.
      val mediaScope = rememberCoroutineScope()
      val audioEngine = io.tima.core.media.rememberOwnPlayer()
      val audioHub = remember(audioEngine) {
          audioEngine?.let { engine ->
              io.tima.feature.chat.AudioHub(mediaScope, engine).also { hub ->
                  hub.onEvent = { what, host -> Journal.note(LogCode.PLAYER, playerWord(what), "подробно" to "звук $host") }
              }
          }
      }
      val mediaCards = remember { io.tima.core.network.LinkCardsOverHttp() }
      // Окно проигрывания (ПЛАН-(ВМ) §3.3, §3.4): поток Rutube и VK для своего движка; движок, с которым
      // видео пошло, — по сайту, пока работает приложение.
      val mediaResolve = remember { io.tima.core.network.MediaResolveOverHttp() }
      val engineBySite = remember { mutableMapOf<String, io.tima.feature.chat.PlayerEngine>() }
      val playerPorts = remember {
          io.tima.feature.chat.PlayerPorts(
              resolve = { kind, url ->
                  when (kind) {
                      io.tima.domain.chat.MediaLinks.Kind.RUTUBE -> io.tima.domain.chat.MediaLinks.rutubeId(url)?.let { mediaResolve.rutube(it) }
                      io.tima.domain.chat.MediaLinks.Kind.VK_VIDEO -> io.tima.domain.chat.MediaLinks.vkVideo(url)?.let { (oid, id) -> mediaResolve.vk(oid, id, io.tima.domain.chat.MediaLinks.vkHash(url)) }
                      else -> null
                  }
              },
              // Качества потока (8а): список от самого сайта — клиентом потока (VK привязывает ссылку к
              // браузеру), m3u8 из сообщения — безопасным загрузчиком, что карточки ссылок и вставка.
              variants = { kind, url ->
                  val text = when (kind) {
                      io.tima.domain.chat.MediaLinks.Kind.RUTUBE, io.tima.domain.chat.MediaLinks.Kind.VK_VIDEO -> mediaResolve.playlist(url)?.let { url to it }
                      else -> mediaCards.text(url, 256 * 1024)
                  }
                  text?.let { (at, t) -> io.tima.domain.chat.M3u8.variants(t, at) }.orEmpty()
              },
              remembered = { host -> engineBySite[host] },
              remember = { host, engine -> engineBySite[host] = engine },
          )
      }
      val mediaCardMemo = remember { mutableMapOf<String, io.tima.feature.chat.MediaCard?>() }
      // Экран занят целиком — фото, видео, запись голосового: уведомления внутри приложения ждут (ПЛАН-(ВУ) решение 14).
      val screenHold = remember { io.tima.core.ui.ScreenHold() }
      val mediaActions = remember(audioHub) {
          io.tima.feature.chat.MediaActions(
              card = { url ->
                  if (url in mediaCardMemo) mediaCardMemo[url] else {
                      val c = runCatching { mediaCards.card(url) }.getOrNull()?.let { io.tima.feature.chat.MediaCard(it.title, it.image) }
                      mediaCardMemo[url] = c
                      c
                  }
              },
              audio = audioHub,
          )
      }
      CompositionLocalProvider(
          LocalStripLook provides appearance.strips,
          io.tima.core.ui.LocalSketch provides sketch,
          LocalPictureSource provides pictureSource,
          io.tima.core.ui.LocalLinkBack provides pictureSource.back,
          io.tima.feature.chat.LocalMediaActions provides mediaActions,
          io.tima.core.ui.LocalScreenHold provides screenHold,
      ) {
        // Ссылки из сообщений — через окно «Перейти по ссылке?» с доменом (заказчик 2026-10-19): одно на приложение.
        // Окно файла по ссылке «Облака»: начало файла и файл целиком — безопасным загрузчиком карточек (2026-10-24).
        val cloudPorts = remember(mediaCards) {
            io.tima.feature.chat.CloudPorts(
                peek = { url ->
                    mediaCards.peek(url).also { p ->
                        Journal.note(LogCode.CLOUD_FILE, "файл по ссылке", "сайт" to io.tima.domain.chat.MediaLinks.hostOf(url).orEmpty(), "ответил" to (p != null), "вид" to p?.let { io.tima.domain.chat.FileKinds.sniff(it.head) }.orEmpty())
                    }
                },
                download = { url, sink, progress ->
                    mediaCards.download(url, sink, progress).also { n ->
                        Journal.note(LogCode.CLOUD_FILE, "сохранить как", "сайт" to io.tima.domain.chat.MediaLinks.hostOf(url).orEmpty(), "вышло" to (n != null), "байт" to (n ?: 0))
                    }
                },
            )
        }
        io.tima.feature.chat.LinkGate(playerPorts = playerPorts, cloudPorts = cloudPorts, onPlayer = { what, detail ->
            // Окно видео открылось — звук в сообщениях встаёт на паузу: играет что-то одно.
            if (what == io.tima.feature.chat.PlayerEvent.OPENED) audioHub?.stop()
            Journal.note(LogCode.PLAYER, playerWord(what), "подробно" to detail)
        }) {
        // Лишние нажатия «Готово», «Вставить», «Отправить» — в журнал, одной строкой на серию (заказчик 2026-10-24, 2#).
        DisposableEffect(Unit) {
            val off = io.tima.core.ui.OnePressLog.listen { tag, skipped, spanMs ->
                Journal.note(LogCode.TAP_REPEAT, "повтор нажатия", "кнопка" to tag, "лишних" to skipped, "мс" to spanMs)
            }
            onDispose { off() }
        }
        androidx.compose.foundation.layout.Column(androidx.compose.ui.Modifier.fillMaxSize()) {
        // Панель над шапкой (ПЛАН-(ВО) ВО1): идёт звонок — панель звонка, иначе «сейчас играет», пока звучит
        // «Аудио» или «Поток» (ПЛАН-(ВМ) Р22). Звонок важнее звука (Р1). Модель звонка кладёт `App()`.
        val callStrip = remember { mutableStateOf<CallStripModel?>(null) }
        val strip = callStrip.value
        if (strip != null && strip.shown()) CallStrip(strip) else io.tima.feature.chat.NowPlayingBar(audioHub)
        // Полоса звукового чата поверх окон, пока человек в чате (ПЛАН-(СЦ) §1.8, 4).
        VoiceStripSlot.current?.invoke()
        androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.weight(1f)) {
        androidx.compose.runtime.CompositionLocalProvider(LocalCallStrip provides callStrip) {
        Inside(
            entry = entry,
            callEngine = callEngine,
            voiceEngine = voiceEngine,
            deviceDatabase = deviceDatabase,
            linkCode = linkCode,
            transferCode = transferCode,
            installer = installer,
            attester = attester,
            onLeaving = onLeaving,
            onExit = onExit,
            onLeave = onLeave,
            onScanCode = onScanCode,
            loginStart = loginStart,
            facts = facts,
            reportsStore = reportsStore,
            updateMemory = updateMemory,
            diaryPolicy = diaryPolicy,
            build = build,
            appearance = appearance,
            onAppearance = {
                appearance = it
                appearanceStore.save(it.write())
            },
            language = language,
            onLanguage = {
                // Словари без надписей не выбираются экраном; здесь это ещё раз
                // проверяется, потому что вызов может прийти и не от экрана.
                if (it.available) {
                    language = it
                    languageStore.save(it.tag)
                }
            },
        )
        }
        }
        }
        }
      }
    }
}

/**
 * Где платформа хранит оформление.
 *
 * Две лямбды, а не интерфейс с реализацией на платформу: хранить надо одну строку, и
 * заводить ради неё `expect`/`actual` значило бы завести платформенный слой там, где
 * платформенного ровно столько же, сколько у открытия базы, — то есть нисколько, кроме
 * места.
 *
 * Ошибку чтения хранилище гасит само и отдаёт `null`: не открывшееся оформление означает
 * тему по умолчанию, а не отказ пустить человека в переписку.
 */
class AppearanceStore(
    val load: () -> String?,
    val save: (String) -> Unit,
) {
    companion object {
        /**
         * Хранилище, которое не хранит.
         *
         * Для проверок и для платформы, у которой места ещё нет. Названо честно: тема,
         * выбранная при таком хранилище, живёт до перезапуска.
         */
        val Forgetful: AppearanceStore = AppearanceStore(load = { null }, save = {})
    }
}

@Composable
private fun Inside(
    entry: Entry,
    deviceDatabase: (String) -> TimaDatabase,
    /** Чем исполнять звонок; `null` — платформа звонить не умеет. См. [Root]. */
    callEngine: CallEngine?,
    voiceEngine: CallEngine? = null,
    linkCode: String?,
    transferCode: String?,
    installer: UpdateInstaller?,
    attester: DeviceAttester?,
    onLeaving: () -> Unit,
    onExit: (() -> Unit)?,
    onLeave: (() -> Unit)?,
    onScanCode: (() -> Unit)?,
    loginStart: LoginStart?,
    facts: ProblemFacts,
    reportsStore: ReportsStore,
    updateMemory: UpdateMemory,
    diaryPolicy: AppearanceStore,
    build: Build,
    appearance: Appearance,
    onAppearance: (Appearance) -> Unit,
    language: Language,
    onLanguage: (Language) -> Unit,
) {
    var device by remember { mutableStateOf(entry.created()) }

    val current = device
    if (current == null) {
        // Код, пришедший на устройство без аккаунта, ничего не значит: подтверждать
        // привязку нечем — своего ключа у него нет. Показываем обычный вход, а не
        // сообщение о беде: человек, скорее всего, просто отсканировал код не тем
        // приложением.
        Occurrence(
            entry,
            build,
            // Вернуть отложенный выходом аккаунт (ПЛАН-(А)-ВЫХОДА-ИЗ-АККАУНТА.md, А6).
            onReturn = { userId ->
                entry.returnTo(userId)
                device = entry.created()
            },
        ) { device = entry.created() }
        ScreenMarks(PlaceCode.ENTRY, PopupCode.NONE)
        return
    }

    // Неотправленное по аккаунтам: читается один раз при входе, дальше правится тем
    // аккаунтом, который открыт. Чужие числа — снимки, оставленные их же проходами.
    var unsent by remember(current) {
        mutableStateOf(entry.accountList().associate { it.userId to entry.pendingOf(it.userId) })
    }

    // Сборка живёт в Assembly.kt: здесь навигация, а не «кто из чего состоит».
    // Первый аккаунт сохраняет прежнее имя базы: у того, кто уже пользуется
    // приложением, переписка лежит в `tima.db`, и переименование потеряло бы её.
    val assembled = assemble(entry, current, build, deviceDatabase, entry.accountList().firstOrNull()?.userId)

    // Карточка для экрана входа (заказчик 2026-10-06): имя и номер этого аккаунта — пока он
    // открыт. Отложенный потом покажется «Имя · +799 ••• 01 · с 06.10.2026», а не хвостом id.
    LaunchedEffect(current.session.userId) {
        val me = runCatching { assembled.network.profile.me() }.getOrNull() ?: return@LaunchedEffect
        entry.noteCard(current.session.userId, me.name, me.phone, me.nickname)
    }

    // Выход из аккаунта на этом устройстве (ПЛАН-(А)-ВЫХОДА-ИЗ-АККАУНТА.md, А4): канал
    // отпускается, указатель «текущий» снимается, аккаунт откладывается — и приложение
    // возвращается на экран входа, где есть и QR, и «Вернуть прежний аккаунт».
    val signOut: () -> Unit = {
        ChannelHost.release()
        if (entry.signOut()) device = entry.created()
    }

    // Отключённое устройство (А3): вместо вечных `401` — экран «отключено» и вход заново.
    val noRevoke = remember { kotlinx.coroutines.flow.MutableStateFlow(false) }
    val revokedLive by (assembled.network.tokenKeeper?.revoked ?: noRevoke).collectAsState()
    // Вход уже известен как потерянный (отметка с прошлого отказа) — экран сразу, до сети: иначе приложение успевало
    // поднять окна и фоновые циклы чужой базы (realme 2026-11-20: переход на такой аккаунт уронил приложение).
    val knownLost = remember(current.session.userId) { entry.lostOf(current.session.userId) }
    // Сменился аккаунт — store переписок прежнего не нужны никому (реестр, беда 2026-11-20).
    LaunchedEffect(current.session.userId) { io.tima.feature.chat.ChatStores.registry.clearExcept(current.session.userId + "/") }
    val revoked = revokedLive || knownLost != null
    // Вход потерян (заказчик 2026-11-20): запомнить у аккаунта, предложить читать переписки, войти заново или удалить с
    // телефона. «Читать» — приложение как есть, но писать нельзя: вместо строки ввода — «Только чтение — вход потерян».
    var readingLost by remember(current.session.userId) { mutableStateOf(false) }
    val lostWords = Tima.words.auth
    if (revoked) {
        // Канал с отозванным токеном переподнимался раз в 20 с впустую (ПК, 2026-09-30):
        // отпускаем его сразу, не дожидаясь «Войти снова».
        LaunchedEffect(Unit) { ChannelHost.release() }
        val why by (assembled.network.tokenKeeper?.revokedWhy ?: remember { kotlinx.coroutines.flow.MutableStateFlow(null) }).collectAsState()
        LaunchedEffect(why) { why?.let { entry.markLost(current.session.userId, it.reason, it.deleteAt) } }
        val reason = why?.reason ?: knownLost?.reason.orEmpty()
        val deleteAt = why?.deleteAt ?: knownLost?.deleteAt?.takeIf { it > 0 }
        if (!readingLost) {
            RevokedDevice(
                onAgain = signOut,
                reason = reason,
                deleteAt = deleteAt,
                onRead = { readingLost = true },
                others = entry.accountList().filter { it.userId != current.session.userId }.map { other ->
                    val card = entry.cardOf(other.userId)
                    Triple(
                        other.userId,
                        io.tima.domain.account.AccountTitle.of(card?.name.orEmpty(), card?.nickname?.ifBlank { null } ?: other.nickname, other.userId),
                        entry.lostOf(other.userId) != null,
                    )
                },
                onOther = { userId ->
                    ChannelHost.release()
                    Journal.note(LogCode.ACCOUNT_BACK, "с экрана «вход потерян» — на другой аккаунт")
                    entry.switchAccount(userId)
                    device = entry.created()
                },
                onForget = {
                    ChannelHost.release()
                    Journal.note(LogCode.ACCOUNT_OUT, "аккаунт с потерянным входом удалён с телефона")
                    entry.forget(current.session.userId)
                    device = entry.created()
                },
            )
            ScreenMarks(PlaceCode.DEVICE_REVOKED, PopupCode.NONE)
            return
        }
    }
    DisposableEffect(revoked && readingLost) {
        io.tima.feature.chat.ReadOnlyMode.lost.value = if (revoked && readingLost) {
            io.tima.feature.chat.ReadOnlyMode.Lost(lostWords.readOnlyNote, lostWords.signInByPhone, signOut)
        } else {
            null
        }
        onDispose { io.tima.feature.chat.ReadOnlyMode.lost.value = null }
    }

    // Пин-код этого аккаунта (ПЛАН-(ПН)): замок при запуске, после 5 минут в фоне (PinGate) и при
    // переходе на аккаунт с пином. Открытый в этом запуске — без вопроса.
    val pinUser = current.session.userId
    val temporary = entry.accountList().firstOrNull { it.userId == pinUser }?.virtual == true
    val pinHost = remember(pinUser) {
        PinHost(entry.pin(pinUser), temporary) { text ->
            pinPhraseVerdict(assembled.network, pinUser, temporary, text).also { verdict ->
                // Любой ввод фразы заводит копию, если её нет (план КК, КК7 а): здесь — сброс пин-кода.
                if (verdict == io.tima.domain.account.PinPhraseVerdict.Ok && !temporary) {
                    io.tima.domain.account.PhraseWords.parse(text).takeIf { it.isNotEmpty() }?.let { words ->
                        runCatching { assembled.keyCopy?.onPhrase(words) }
                    }
                }
            }
        }
    }
    val relock by PinGate.relock.collectAsState()
    var locked by remember(pinUser, relock) { mutableStateOf(pinHost.lock.isOn() && !PinGate.isOpen(pinUser)) }
    LaunchedEffect(locked) { if (locked) Journal.note(LogCode.PIN_LOCK, "замок поставлен", "переход" to (PinGate.returnTo != null)) }
    val lockWho = remember(pinUser) {
        val card = entry.cardOf(pinUser)
        io.tima.feature.auth.PinWho(
            name = io.tima.domain.account.AccountTitle.of(
                card?.name.orEmpty(),
                card?.nickname?.ifBlank { null } ?: entry.accountList().firstOrNull { it.userId == pinUser }?.nickname.orEmpty(),
                pinUser,
            ),
            detail = card?.phone?.ifBlank { null }?.let { io.tima.feature.auth.maskPhone(it) }.orEmpty(),
            temporary = temporary,
        )
    }

    App(
        assembled = assembled,
        platform = entry.platform,
        callEngine = callEngine,
        voiceEngine = voiceEngine,
        deviceSecret = current.secret,
        askSecrets = remember(current.session.userId) { entry.signingKeys(current.session.userId) },
        linkCode = linkCode,
        transferCode = transferCode,
        installer = installer,
        attester = attester,
        onLeaving = onLeaving,
        onExit = onExit,
        onLeave = onLeave,
        onScanCode = onScanCode,
        loginStart = loginStart,
        facts = facts,
        reportsStore = reportsStore,
        updateMemory = updateMemory,
        diaryPolicy = diaryPolicy,
        build = build,
        appearance = appearance,
        onAppearance = onAppearance,
        language = language,
        onLanguage = onLanguage,
        accounts = entry.accountList(),
        cardOf = entry::cardOf,
        newsOf = entry::newsOf,
        lostOf = { entry.lostOf(it) != null },
        // Только чтение (вход потерян): фоновых циклов нет — отправлять нечем, а очередь может быть нечитаемой.
        readOnly = revoked && readingLost,
        onCard = { name, phone, nickname -> entry.noteCard(current.session.userId, name, phone, nickname) },
        unsent = unsent,
        // Число оставляет тот аккаунт, что открыт: чужую очередь не прочитать — её база
        // зашифрована своим ключом покоя (Д11).
        onPending = { howMany ->
            entry.notePending(current.session.userId, howMany)
            unsent = unsent + (current.session.userId to howMany)
        },
        // Переключение меняет указатель и перечитывает устройство. Всё остальное
        // пересобирается само: `assemble` помнит по устройству, а у другого аккаунта
        // другая сессия и другой ключ покоя.
        onSwitchAccount = { userId ->
            // Переход на аккаунт с пином (ПЛАН-(ПН) Р2): сразу его замок, а «Отмена» на замке
            // вернёт сюда — этот аккаунт уже открыт.
            val target = entry.pin(userId)
            PinGate.returnTo = if (target.isOn() && !PinGate.isOpen(userId)) current.session.userId else null
            entry.switchAccount(userId)
            device = entry.created()
        },
        pin = pinHost,
        locked = locked,
        lockWho = lockWho,
        onUnlocked = {
            PinGate.opened(current.session.userId)
            PinGate.returnTo = null
            locked = false
        },
        onLockCancel = PinGate.returnTo?.takeIf { it != current.session.userId }?.let { back ->
            {
                PinGate.returnTo = null
                entry.switchAccount(back)
                device = entry.created()
            }
        },
        lockOthers = entry.accountList().filter { it.userId != current.session.userId }.map { other ->
            val card = entry.cardOf(other.userId)
            LockAccount(other.userId, io.tima.domain.account.AccountTitle.of(card?.name.orEmpty(), card?.nickname?.ifBlank { null } ?: other.nickname, other.userId))
        },
        onSignOut = signOut,
        // Перерегистрация (ДУ9): доказательство прежней фразы готово — выйти и войти тем же
        // номером новой личностью. Прежняя личность остаётся отложенной: она живёт до исхода (Р50).
        onRereg = { ready ->
            ReregHandoff.hold(ready)
            // М6: фраза прежней — новой личности, чтобы перенести её копию к себе.
            if (ready.words.isNotEmpty()) PriorCopyPhrase.hold(ready.words)
            signOut()
        },
        // Заведённый виртуальный аккаунт записывается и становится текущим — то есть
        // приложение сразу входит в него. Иначе человек, только что придумавший ему ник
        // и записавший фразу, оставался бы в прежнем аккаунте и гадал, что произошло.
        onVirtualCreated = { created ->
            entry.rememberAccount(
                Account(
                    userId = created.session.userId,
                    nickname = created.nickname,
                    virtual = true,
                ),
                created.session,
                created.deviceSecret,
            )
            device = entry.created()
        },
        // Принятый по передаче аккаунт записывается и становится текущим — тем же путём,
        // что и заведённый. Ник его сюда не приходит: сервер отдаёт при передаче только
        // то, чем входить, а имя аккаунта в списке подтянется после первого захода в
        // профиль. Виртуальным он помечается сразу: телефона у него нет и не будет.
        onTransferTaken = { taken ->
            entry.rememberAccount(
                Account(userId = taken.session.userId, virtual = true),
                taken.session,
                taken.deviceSecret,
            )
            device = entry.created()
        },
    )
}

@Composable
private fun Occurrence(entry: Entry, build: Build, onReturn: (String) -> Unit = {}, onEntered: () -> Unit) {
    val scope = rememberCoroutineScope()
    val authWords = Tima.words.auth
    var listed by remember { mutableStateOf(entry.accountList()) }
    var gone by remember { mutableStateOf(emptySet<String>()) }
    var checking by remember { mutableStateOf<String?>(null) }
    val store = remember {
        AuthStore(
            register = entry.registration,
            identities = AccountIdentitiesOverKodium,
            scope = scope,
            link = entry.link,
            deviceName = entry.platform.deviceName,
            // Вход по фразе — слова один раз до просьбы о ключе служебной группы (2а).
            onEnteredByPhrase = PhraseOnce::hold,
            onPhraseKnown = KeyCopyPhrase::hold,
            rereg = ReregHandoff.take(),
            checkPhrase = io.tima.core.encryption.PhraseCheckOverKodium,
        )
    }
    val state by store.state.collectAsState()

    // Оба конечных состояния означают одно: устройство есть. «Готово» и «уже заведено»
    // различаются только тем, кто его завёл, а приложению дальше всё равно.
    if (state is AuthState.Done || state is AuthState.CreatedAlready) onEntered()

    EntryScreen(
        state = state,
        onNumber = store::changedNumber,
        onCodeCountry = store::changedCountryCode,
        onCode = store::changedCode,
        onRequest = store::requestCode,
        onConfirm = store::confirm,
        onBack = store::back,
        onPhrase = store::changedPhrase,
        onEnterByPhrase = store::enterByPhrase,
        onStartAnew = store::startAnew,
        onPhraseSaved = store::savedPhrase,
        onConnect = store::connect,
        buildVersion = build.name,
        // Отложенные выходом аккаунты (А6): имя, номер с закрытой серединой, с какого дня
        // (заказчик 2026-10-06). Нажатие сначала спрашивает сервер: аккаунта нет — «Забыть».
        returnable = listed.map { account ->
            val card = entry.cardOf(account.userId)
            io.tima.feature.auth.ReturnAccount(
                userId = account.userId,
                label = io.tima.feature.auth.returnLabel(
                    userId = account.userId,
                    name = card?.name.orEmpty(),
                    nickname = card?.nickname?.ifBlank { null } ?: account.nickname,
                    phone = card?.phone.orEmpty(),
                    since = card?.since?.takeIf { it > 0 }?.let { authWords.returnSince(reregDate(it).substringBefore(' ')) },
                ),
                gone = account.userId in gone,
                checking = checking == account.userId,
            )
        },
        onReturn = { userId ->
            if (checking == null) {
                scope.launch {
                    checking = userId
                    val alive = runCatching { entry.aliveOnServer(userId) }.getOrNull()
                    checking = null
                    // Не узнали (нет сети) — возвращаем как раньше: отключение покажет экран аккаунта.
                    if (alive == false) gone = gone + userId else onReturn(userId)
                }
            }
        },
        onForget = { userId ->
            entry.forget(userId)
            gone = gone - userId
            listed = entry.accountList()
        },
    )
}

/**
 * Окно приложения: стан из полос, в нём список и то, что открыто.
 *
 * **Навигация здесь — три случая, и ни одного стека.** Стек на этом этапе был бы механизмом
 * без нужды: из подокна выходят «назад» в список, из списка открывают одно. На телефоне
 * подокно ЗАМЕНЯЕТ список, на широком стоит рядом — и это решает [Стан], а не код
 * навигации. Семь окон и рейка — К5.4.
 */
@Composable
private fun App(
    assembled: Assembled,
    platform: Platform,
    deviceSecret: ByteArray,
    /** Ключ подписи устройств этого телефона (ДУ1–ДУ2). */
    askSecrets: AskSecrets,
    linkCode: String?,
    /** Код передачи, принесённый камерой (Д12). См. пояснение у [Root]. */
    transferCode: String? = null,
    /** Кто ставит обновление; `null` — платформа не умеет. См. пояснение у [Root]. */
    installer: UpdateInstaller? = null,
    /** Аттестация ключа телефона (ДУ8); `null` — платформа не умеет. */
    attester: DeviceAttester? = null,
    /** Установщик запущен — пора закрыть приложение. */
    onLeaving: () -> Unit = {},
    /** «Закрыть приложение» — кнопка в рейке ПК и в подокне переходов, фон останавливается. `null` — кнопки нет. */
    onExit: (() -> Unit)? = null,
    /** «Выйти» — уйти с экрана, фон работает (заказчик 2026-09-30). `null` — платформа не умеет. */
    onLeave: (() -> Unit)? = null,
    /** Сканер кода подключения — только телефон (заказчик 2026-09-30, 1б). `null` — кнопки нет. */
    onScanCode: (() -> Unit)? = null,
    /** Запуск вместе с системой; `null` — раздела нет. См. [Root]. */
    loginStart: LoginStart? = null,
    /** Что платформа знает о себе для отчёта о проблеме (Б3). */
    facts: ProblemFacts = ProblemFacts(),
    /** Где платформа держит неотправленные отчёты. */
    reportsStore: ReportsStore = ReportsStore.Forgetful,
    /** Где платформа помнит начатую установку. */
    updateMemory: UpdateMemory = UpdateMemory.Forgetful,
    /** Где платформа держит выбранный срок хранения журнала. */
    diaryPolicy: AppearanceStore = AppearanceStore.Forgetful,
    /** Номер сборки — показывается в «Устройствах», см. пояснение там. */
    build: Build,
    appearance: Appearance,
    onAppearance: (Appearance) -> Unit,
    language: Language,
    onLanguage: (Language) -> Unit,
    /** Аккаунты этого устройства: основной и его виртуальные (Д11). */
    accounts: List<Account> = emptyList(),
    /** Карточка аккаунта на устройстве — имя, номер, ник (подпись одна на всё приложение, 2026-10-07). */
    cardOf: (String) -> io.tima.core.secrets.AccountCard? = { null },
    /** Профиль текущего пришёл или изменился — обновить его карточку. */
    onCard: (name: String, phone: String, nickname: String) -> Unit = { _, _, _ -> },
    /** Сколько нового у неоткрытого аккаунта — спрашивается сервер его входом; `null` — не узнали. */
    newsOf: suspend (String) -> Int? = { null },
    /** Вход аккаунта потерян (2026-11-20) — в переключателе бледно и «вход потерян». */
    lostOf: (String) -> Boolean = { false },
    /** Аккаунт открыт только для чтения (вход потерян): без фоновых циклов отправки и сверки. */
    readOnly: Boolean = false,
    onSwitchAccount: (String) -> Unit = {},
    /** Выйти из аккаунта на этом устройстве (ПЛАН-(А)-ВЫХОДА-ИЗ-АККАУНТА.md, А4). */
    onSignOut: () -> Unit = {},
    /** Перерегистрация подготовлена (ДУ9): выйти и войти тем же номером новой личностью. */
    onRereg: (io.tima.domain.account.PrepareRereg.Ready) -> Unit = {},
    /**
     * Заведён виртуальный аккаунт: записать его в список и войти в него.
     *
     * Записывает не экран: список аккаунтов и секреты живут в хранилище платформы, о
     * котором ни `feature`, ни `domain` не знают, — а войти значит пересобрать
     * окружение, то есть выйти на уровень выше.
     */
    onVirtualCreated: (VirtualStep.Created) -> Unit = {},
    /** Неотправленное по аккаунтам — для метки в переключателе (Д11). */
    unsent: Map<String, Int> = emptyMap(),
    /** Сколько осталось в очереди этого аккаунта после прохода. */
    onPending: (Int) -> Unit = {},
    /** Принятый по передаче аккаунт: записать в список и войти (Д12). */
    onTransferTaken: (TransferAcceptStep.Taken) -> Unit = {},
    /** Чем исполнять звонок; `null` — платформа звонить не умеет. См. [Root]. */
    callEngine: CallEngine? = null,
    /** Движок звукового чата (ПЛАН-(СЦ) СЦ7); `null` — звукового чата нет. */
    voiceEngine: CallEngine? = null,
    /** Пин-код этого аккаунта (ПЛАН-(ПН)); `null` — проверки, снимки. */
    pin: PinHost? = null,
    /** Замок стоит — поверх всего, кроме идущего звонка (Р11). */
    locked: Boolean = false,
    lockWho: io.tima.feature.auth.PinWho? = null,
    onUnlocked: () -> Unit = {},
    /** «Отмена» на замке после перехода на аккаунт с пином; `null` — кнопки нет. */
    onLockCancel: (() -> Unit)? = null,
    /** Другие аккаунты устройства — «Другой аккаунт» на замке. */
    lockOthers: List<LockAccount> = emptyList(),
) {
    val environment = assembled.environment
    val network = assembled.network
    val session = assembled.session
    val scope = rememberCoroutineScope()
    // Куда человек перешёл и в каком окне — в [Navigator] (ПЛАН-(РФ) РФ1): здесь только чтение и запись через него.
    // Окно начинается с «Телефона» и хранится у процесса ([CallKeep]), а не в окне: Android пересоздаёт окно сам
    // (Redmi 2026-09-30), и открытое окно 0 или 6 не должно пропадать вместе с ним.
    val windowState = remember(session.deviceId) { CallKeep.window(session.deviceId) }
    val navigator = remember(windowState) {
        Navigator(windowState) { what, details -> Journal.note(LogCode.NAV, what, *details.toTypedArray()) }
    }
    var where by navigator::where
    var window by navigator::window
    // Люди за идентификаторами — одно место на книгу, реплики и состав (2026-09-18).
    val people = remember(assembled) { People(network.directory, environment.bookStorage, scope, network.media) }
    // Общее ядро (ПЛАН-(РК) РК1): службы, платформа, область корутин, переходы и люди одним объектом. Его
    // получают держатели тем и маршруты подокон — вместо десятка переменных `App` каждому.
    val core = remember(assembled, platform, scope, navigator, people) {
        AppCore(assembled, platform, scope, navigator, people)
    }
    core.hold()
    // Список чатов — держателем (ПЛАН-(РК) РК3): `ChatsDesk.kt`.
    val chatsDesk = rememberChatsDesk(core)
    // Переходы и раскладка — держателем (ПЛАН-(РК) РК6): `NavDesk.kt`.
    val navDesk = rememberNavDesk(core)
    navDesk.RestoreJobs(locked)
    // Социум — держателем (ПЛАН-(РК) РК3): `SociumDesk.kt`.
    val sociumDesk = rememberSociumDesk(core)
    navDesk.PlaceJournal()

    // Аккаунты — держателем (ПЛАН-(РК) РК2): `AccountsDesk.kt`.
    val accountsDesk = rememberAccountsDesk(core)
    // Контакты и книга — держателем (ПЛАН-(РК) РК2): `BookDesk.kt`.
    val bookDesk = rememberBookDesk(core, chatsDesk)
    // Разделы каталога сообществ — держателем (ПЛАН-(РК) РК2): `CatalogDesk.kt`.
    val catalogDesk = rememberCatalogDesk(core)
    catalogDesk.Effects()
    // Указатели — держателем (ПЛАН-(РК) РК2): `PointersDesk.kt`.
    val pointersDesk = rememberPointersDesk(core)
    pointersDesk.Effects()
    navDesk.TapJobs(locked, accountsDesk)
    // Уборка папки медиа при запуске — по пределам из настроек (Решения §6).
    LaunchedEffect(assembled) {
        val saved = environment.settings.all().first()
        for (kind in listOf(io.tima.core.media.MediaFolder.PHOTO, io.tima.core.media.MediaFolder.FILE, io.tima.core.media.MediaFolder.VOICE)) {
            val d = io.tima.core.media.MediaLimits.defaultsOf(kind)
            val limits = io.tima.core.media.MediaLimits(
                keepDays = saved["media.$kind.days"]?.toIntOrNull() ?: d.keepDays,
                maxMegabytes = saved["media.$kind.mb"]?.toIntOrNull() ?: d.maxMegabytes,
            )
            val removed = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                io.tima.core.media.MediaSweep.sweep(environment.media, kind, limits, msNow())
            }
            if (removed > 0) Journal.note(LogCode.FILE_STORE, "уборка", "раздел" to kind, "убрано" to removed)
        }
    }
    // Голосовые сообщения и звуковой чат — держателем (ПЛАН-(РК) РК3): `VoiceDesk.kt`.
    val voiceDesk = rememberVoiceDesk(core, voiceEngine)
    voiceDesk.HubJobs()
    core.PeopleJobs()
    val wordsNow = Tima.words

    // Обновление и отчёты — держателем (ПЛАН-(РК) РК2): `EventsDesk.kt`.
    val updateDesk = rememberUpdateDesk(core, build, installer, onLeaving, updateMemory, reportsStore)
    updateDesk.StartJobs()

    accountsDesk.Effects(onCard)

    // Звонок — держателем (ПЛАН-(РК) РК5): `CallDesk.kt`.
    val callDesk = rememberCallDesk(core, chatsDesk, bookDesk, sociumDesk, callEngine)
    callDesk.LookJobs()

    // Числа вкладок, окон и строк — из журнала уведомлений (ПЛАН-(ЖУ)-ЖУРНАЛА-УВЕДОМЛЕНИЙ.md,
    // ЖУ2): по сущностям, а не по сообщениям, и из одного места.
    // Сверка журнала с базой при запуске (ЖУ1): после обновления журнал пуст, а
    // непрочитанное есть; прочитанное могли отметить мимо журнала.
    LaunchedEffect(assembled) {
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            runCatching {
                assembled.notices.reconcile(
                    unread = environment.readState.unreadChats(),
                    missed = environment.readState.missedUnseen(session.userId),
                    // Группы и каналы — по вершинам сервера, а не по базе (ПЛАН-(СЦ) §1.19, 5).
                    tops = assembled.liveStates?.activeTops(),
                    unreadGroups = assembled.liveStates?.unreadGroups().orEmpty(),
                )
            }.onFailure { Journal.trouble(LogCode.NOTICE, "журнал уведомлений не сверен", "почему" to it.message.orEmpty()) }
        }
    }

    // Стена и «Друзья» — держателем (ПЛАН-(РК) РК3): `WallKit.kt`.
    val wallDesk = rememberWallDesk(core)
    wallDesk.ShelfJobs()

    callDesk.HostJobs()

    navDesk.TabJobs()
    // Язык и страна, черновик отчёта о проблеме — держателем (ПЛАН-(РК) РК3): `SettingsDesk.kt`.
    val settingsDesk = rememberSettingsDesk(core)

    // Код снаружи открывает подтверждение поверх всего: человек только что навёл камеру и
    // ждёт ответа именно на это.
    LaunchedEffect(linkCode) {
        // Код заверения уже подключённого устройства (Р32) приходит тем же сканером.
        linkCode?.let { where = if (io.tima.core.network.CertifyQr.isCertify(it)) Where.Certify(it) else Where.Link(it) }
    }

    // Код передачи приходит тем же путём и ведёт на приём: человек навёл камеру на чужой
    // QR, и единственное, чего он ждёт, — поле для фразы. Сторона задаётся здесь, а не
    // переключателем на экране: принёсший код — принимающий, других вариантов нет.
    LaunchedEffect(transferCode) {
        transferCode?.let { where = Where.Transfer(virtualUserId = null, brought = it) }
    }

    wallDesk.FeedJobs()
    chatsDesk.Effects(callDesk.groupTitles)

    callDesk.GroupJobs()

    bookDesk.Effects()

    voiceDesk.RoomJobs(callDesk.callHost)
    sociumDesk.Effects(wallDesk)

    // Доверие устройства и работа сеанса — своим файлом (ПЛАН-(РК) РК4): `SessionJobs.kt`.
    val trustDesk = rememberTrustDesk(core, deviceSecret)
    trustDesk.AttestJobs(attester)
    core.SessionJobs()
    trustDesk.IdentityJobs()
    // Полоса разделов у личных переписок (Р4) — тем же сбором, что книга и сообщества:
    // все заведённые разделы, «Всё» и «Общий». До 2026-09-19 здесь стояло своё правило —
    // «только разделы, где есть переписка», — и заведённый раздел на полосе не появлялся.
    // Слова читаются ДО `remember`, а не внутри: внутри композиции нет, и `Tima.words`
    // там недоступен. Раньше вместо этого звался глобал `CurrentWords` — и, кроме
    // нарушения правила «глобал читается только в умолчании ссылки», это молча ломало
    // смену языка: словарь не был ключом, и полоса разделов оставалась на прежнем языке
    // до следующей пересборки по другой причине.
    val bookWords = Tima.words.book
    val chatSections: List<SectionTab> = bookDesk.chatSections(bookWords)

    // Копия аккаунта между устройствами (Р2а, ЖУ9): книга и отметки «просмотрено до».
    // Один раз на сборку — `remember`, иначе каждая перерисовка заводила бы новый цикл.
    val accountCopy = remember(assembled) {
        BookCopySync(
            environment = environment,
            store = network.accountStore,
            keys = assembled.keyOrchestrator,
            deviceId = session.deviceId,
            scope = scope,
            // Копия аккаунта — одна отправка за сессию, забор по событию (ЖУ9).
            shown = assembled.notices.shown,
            changes = assembled.storeChanges,
            readState = environment.readState,
            onReadElsewhere = { chatId -> assembled.notices.viewed(chatId, "прочитано на другом устройстве") },
            readsStore = network.readsStore,
            // Вошли по фразе — попросить ключ служебной группы, подписав словами (2а).
            keyRequest = io.tima.core.network.GroupKeyRecoveryOverHttp(network.keyRecovery) { gid, words ->
                io.tima.core.encryption.RecoverySignature.sign(words, gid, session.deviceId)
            },
            // Ключ копии из своего источника — запись в книге аккаунта (план КК, КК8).
            anchorStore = network.keyCopyStore,
        ).also {
            it.start()
            assembled.keyCopy?.book = it
        }
    }

    chatsDesk.Loops(readOnly, accountCopy, onPending)

    navDesk.SwitchJobs()

    val switchWindow: (InSide) -> Unit = { side -> navDesk.switchWindow(callDesk, side) }

    val place = navDesk.place(callDesk.callHost)
    val innerPopups = remember { InnerPopups() }

    if (bookDesk.InviteOverlay(place)) return

    if (bookDesk.NewContactOverlay(callDesk.callHost, callDesk.callPerson, callDesk.groupDesk, place)) return

    // Имя «Общего» — заранее и вне обработчиков: словарь читается композицией, а
    // перестановка разделов происходит в обычном обработчике нажатия.
    val commonName = Tima.words.book.commonSection

    if (bookDesk.SectionsOverlay(commonName, place)) return

    if (catalogDesk.SectionsOverlay(chatsDesk, commonName, place)) return

    if (catalogDesk.ViewOverlay(place)) return

    // Сущности указателей (ПЛАН-(УК) УК3): сообщество, группа, личная переписка — имя и что это.
    val pointerWords = Tima.words.book
    val pointerEntities: List<io.tima.feature.chat.PointerEntity> = pointersDesk.pointerList.groupBy { it.level }.map { (level, list) ->
        val id = level.substringAfter(':')
        when {
            level.startsWith("community:") -> io.tima.feature.chat.PointerEntity(
                level,
                sociumDesk.socialState.communities.firstOrNull { it.communityId == id }?.title ?: pointerWords.pointerKindCommunity,
                pointerWords.pointerKindCommunity,
                null,
                list,
            )
            level.startsWith("group:") -> {
                val g = sociumDesk.socialState.mine.firstOrNull { it.groupId == id }
                io.tima.feature.chat.PointerEntity(
                    level,
                    g?.title ?: chatsDesk.listState.chats.firstOrNull { it.chatId == id }?.title ?: id.take(8),
                    if (g?.kind == io.tima.domain.chat.GroupKind.Public) pointerWords.pointerKindGroupOpen else pointerWords.pointerKindGroupClosed,
                    null,
                    list,
                )
            }
            else -> {
                val chat = chatsDesk.listState.chats.firstOrNull { it.chatId == id }
                io.tima.feature.chat.PointerEntity(
                    level,
                    chat?.let { bookDesk.personOfChat(it)?.line(bookDesk.bookStateForChats.view.look(), PERSON_FIRST_LINE) ?: it.title } ?: id.take(8),
                    pointerWords.pointerKindChat,
                    chat?.let(bookDesk.faceOfChat),
                    list,
                )
            }
        }
    }.sortedByDescending { e -> e.pointers.maxOf { it.atMs } }
    // Подпись над сообщением указателя: автор; у сообщества — ещё и группа (ПЛАН-(УК) УК3).
    val pointerAuthorOf: (ChatLine) -> String? = { line ->
        val who = line.senderId?.let { core.peopleCards[it] }?.line(catalogDesk.communityView.look(), PERSON_FIRST_LINE)
        val group = sociumDesk.socialState.mine.firstOrNull { it.groupId == line.chatId }?.takeIf { it.communityId != null }?.title
        listOfNotNull(if (line.outgoing) null else who, group).joinToString(" · ").ifBlank { null }
    }
    val pointerLoading = pointerWords.pointerLoading
    val pointerUnavailable = pointerWords.pointerUnavailable
    val pointerLineOf: (io.tima.domain.chat.Pointer) -> ChatLine = { p ->
        p.asLine(pointersDesk.pointerFound["${p.chatId}/${p.serverId}"], pointerLoading, pointerUnavailable)
    }
    // Найти сообщения указателей: база устройства, сохранённая копия, сервер (ПЛАН-(УК) УК1).
    val lookUpPointers: (List<io.tima.domain.chat.Pointer>) -> Unit = { wanted ->
        for (p in wanted) {
            val key = "${p.chatId}/${p.serverId}"
            val known = pointersDesk.pointerFound[key]
            if (known != null && known !is io.tima.domain.chat.FoundMessage.Offline) continue
            scope.launch {
                val kind = if (p.level.startsWith(io.tima.domain.chat.MessagePicks.PERSONAL)) "personal" else "group"
                val found = runCatching { assembled.receiver.pointerFinder.find(kind, p.chatId, p.serverId) }
                    .getOrDefault(io.tima.domain.chat.FoundMessage.Offline)
                pointersDesk.pointerFound[key] = found
            }
        }
    }
    // Переход по указателю: в буфер сущности — «из Указателей» и «куда» (ПЛАН-(БП)), переписку — открыть.
    val openPointer: (io.tima.domain.chat.Pointer) -> Unit = { p ->
        pointersDesk.pointerLast = p
        navDesk.jumpBuffers?.let { buffers ->
            buffers.of(p.level).jumped(
                io.tima.domain.chat.JumpPoint("", 0, io.tima.domain.chat.JumpKind.POINTERS),
                io.tima.domain.chat.JumpPoint(p.chatId, p.serverId, io.tima.domain.chat.JumpKind.TO),
            )
            buffers.save(p.level)
        }
        Journal.note(LogCode.JUMP, "из указателей", "буфер" to p.level.substringBefore(':'))
        pointersDesk.pointerViewSheet = false
        navigator.open(Where.Chat(p.chatId, null, jumpTo = p.serverId), Via.Pointer)
    }

    if (pointersDesk.ViewOverlay(pointerEntities, pointerLineOf, lookUpPointers, openPointer, pointerAuthorOf, place)) return

    if (pointersDesk.SectionsOverlay(commonName, place)) return

    if (bookDesk.BookViewOverlay(navDesk.phoneTab, place)) return

    val groupView = callDesk.rememberGroupView()
    if (callDesk.GroupCallOverlay(groupView, place)) return

    if (accountsDesk.CloseQuestionOverlay(onExit, onLeave, place)) return

    if (accountsDesk.LeavingOverlay(unsent, onSwitchAccount, place)) return

    // Порог совместимости: сервер с этой сборкой больше не работает — дальше не рисуем.
    if (updateDesk.UpdateGateOverlay(place)) return

    // Очередь событий: её состояние создаётся здесь, ниже порога обновления, — как и раньше.
    val eventsDesk = rememberEventsDesk(updateDesk, trustDesk)
    if (eventsDesk.EventsOverlay(callDesk.callHost, accountsDesk.windowSwitcher, place)) return

    if (accountsDesk.SwitcherOverlay(
            accounts, newsOf, cardOf, lostOf, unsent, onSwitchAccount, onLeave, onExit,
            callDesk.callHost, callDesk.benchState, chatsDesk.noticeCounts, wallDesk.pageNow, wallDesk.friendsState, navDesk.goToWindow, place,
        )
    ) return

    // Ширины полос, выставленные мышью (заказчик 2026-09-27), — в настройках устройства:
    // у другого ПК свой экран, синхронизировать тут нечего.
    var stageStored by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    LaunchedEffect(Unit) { environment.settings.all().collect { stageStored = it } }

    // Полоса звонка, увеличение и фильтры своего видео — ниже цепочки окон, как и раньше.
    val callLive = callDesk.rememberCallLive()
    // Смотрит ли человек на приложение (заказчик 2026-10-20): окно на экране, замка нет, окно звонка
    // не открыто. Отсюда «прочитано» и снятие уведомлений — [rememberSeen].
    val windowUp by assembled.notices.shown.collectAsState()
    val behindLock = locked && pin != null && lockWho != null && !callDesk.callHost.active
    val looking = windowUp && !behindLock && window != Window.Call
    val seenAfter by remember { environment.settings.all().map { InsideKeys.seenSeconds(it) * 1_000L }.distinctUntilChanged() }
        .collectAsState(InsideKeys.SEEN_DEFAULT * 1_000L)
    // Уведомления внутри приложения (ПЛАН-(ВУ)): эмблема в шапке окна, карточка под шапкой подокна. Корень их состояние
    // **не читает**: оно меняется на каждом переходе, и всё приложение строилось бы второй раз. Живут в [InsideLayer].
    val headerEdges = remember { io.tima.core.ui.HeaderEdges() }
    val insideNow = remember { InsideNow() }
    val insideEmblem = rememberInsideEmblem(insideNow)
    val insideSubEmblem = rememberInsideSubEmblem(insideNow) { navigator.where }
    val screenHold = io.tima.core.ui.LocalScreenHold.current
    val openInside: (io.tima.domain.chat.InAppNotice) -> Unit = { n ->
        Journal.note(LogCode.NAV, "внутри приложения: открыто", "вид" to n.kind.name)
        assembled.inside.taken(n.key)
        when (val t = n.target) {
            // Чат — поверх открытого: «назад» ведёт туда, откуда ушли, и список уведомлений там на месте.
            is io.tima.domain.chat.InAppTarget.Chat -> navigator.open(Where.Chat(t.chatId, null), Via.InApp)
            io.tima.domain.chat.InAppTarget.Calls -> {
                navigator.enter(Window.Phone, Via.InApp)
                navDesk.windowTabs.choose(Window.Phone, WindowTab.Calls)
            }
            is io.tima.domain.chat.InAppTarget.Comment -> {
                sociumDesk.commentsTop = CommentsTop(
                    kind = t.kind, entityId = t.entityId, postId = t.postId, title = n.place.orEmpty(),
                    reactions = io.tima.domain.chat.Reactions(), vote = null, count = 0, closed = false, known = false,
                )
                navigator.open(
                    Where.Comments(t.entityId, t.postId, kind = t.kind, fromShowcase = t.kind != "channel", focus = t.commentId, focusThread = t.thread),
                    Via.InApp,
                )
            }
            is io.tima.domain.chat.InAppTarget.Thread -> navigator.open(Where.Thread(t.kind, t.entityId, t.title), Via.InApp)
            is io.tima.domain.chat.InAppTarget.Group -> navigator.open(Where.Chat(t.groupId, t.title, jumpTo = t.messageId), Via.InApp)
        }
    }
    // Свои ссылки (ПЛАН-(СЦ) СЦ2): карточка приглашения — подокно «Принять / Отказаться», ссылка на сущность — её
    // страница: группа своя — переписка, чужая — «Описание»; сообщество — его страница.
    fun openEntity(kind: io.tima.domain.chat.EntityKind, id: String) {
        where = when (kind) {
            io.tima.domain.chat.EntityKind.Community -> Where.Community(id)
            io.tima.domain.chat.EntityKind.Group ->
                if (sociumDesk.socialState.mine.any { it.groupId == id }) Where.Chat(id, null) else Where.Showcase("group", id, "")
            else -> Where.Showcase(kind.wire, id, "")
        }
    }
    val timaLink: (String) -> Boolean = { url ->
        val invite = io.tima.domain.chat.EntityInvites.inviteIdOf(url)
        // Ссылка TIMA `…/e/<код или имя>` (ПЛАН-(СЦ) §1.21): своя — в браузер не уходит. Что за ключом — спрашиваем сервер;
        // нет такого (или ключ не код и не имя) — окно «Такой ссылки нет», нет связи — оно же со словами про связь.
        val key = io.tima.domain.chat.EntityInvites.linkKeyOf(url)
        when {
            invite != null -> { where = Where.Invite(invite); true }
            key != null && !io.tima.domain.chat.EntityInvites.validLinkKey(key) -> {
                Journal.note(LogCode.NAV, "ссылка на сущность", "итог" to "не код и не имя")
                where = Where.LinkMissing(url, offline = false)
                true
            }
            key != null -> {
                scope.launch {
                    when (val found = network.invites.entityByKey(key)) {
                        is io.tima.core.network.LinkLookup.Found -> {
                            Journal.note(LogCode.NAV, "ссылка на сущность", "итог" to found.kind.wire)
                            openEntity(found.kind, found.id)
                        }
                        io.tima.core.network.LinkLookup.Missing -> {
                            Journal.note(LogCode.NAV, "ссылка на сущность", "итог" to "не найдена")
                            where = Where.LinkMissing(url, offline = false)
                        }
                        io.tima.core.network.LinkLookup.Offline -> {
                            Journal.note(LogCode.NAV, "ссылка на сущность", "итог" to "нет связи")
                            where = Where.LinkMissing(url, offline = true)
                        }
                    }
                }
                true
            }
            else -> false
        }
    }
    val sociumWordsNow = Tima.words.socium
    // Сведения сущности по ссылке — с сервера один раз, пока жив корень (одна ссылка в ленте не спрашивается заново);
    // «внутри ли я» — каждый раз из списков «Социума»: подписался — кнопка сразу «Открыть».
    val cardFacts = remember { mutableMapOf<String, Triple<io.tima.core.network.LinkLookup.Found, String, Int?>>() }
    // Что уже спрашивается: в группе одна ссылка стоит в десятке сообщений, и каждая карточка спрашивала сама — восемнадцать
    // одинаковых запросов за секунду (2026-12-18). Живёт дольше карточки: прокрутка её убирает, а ответ пригодится.
    val cardLoads = remember { mutableMapOf<String, kotlinx.coroutines.Deferred<Triple<io.tima.core.network.LinkLookup.Found, String, Int?>?>>() }
    // Сбой запроса — пусто. Отмена (карточка ушла из композиции) — не сбой: она идёт дальше, и неполный ответ не
    // запоминается (живая проверка 303: отменённый запрос числа запомнился как «числа нет», карточка — без подписчиков).
    suspend fun <T> softly(block: suspend () -> T): T? = try {
        block()
    } catch (e: kotlin.coroutines.cancellation.CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }
    // Карточка сущности в пузыре переписки (заказчик 2026-12-09): вид, название, описание, число, кнопка по положению.
    // Аватар — «Описание»; карточка — сама сущность; кнопка — открыть или подписаться / вступить.
    val entityCard = remember(sociumDesk.socialState, sociumDesk.entityAvatars) {
        object : io.tima.feature.chat.EntityCardPort {
            override suspend fun info(url: String): io.tima.feature.chat.EntityCardInfo? {
                val key = io.tima.domain.chat.EntityInvites.linkKeyOf(url)
                    ?.takeIf { io.tima.domain.chat.EntityInvites.validLinkKey(it) } ?: return null
                val facts = cardFacts[key] ?: cardLoads.getOrPut(key) {
                    scope.async {
                        try {
                            (network.invites.entityByKey(key) as? io.tima.core.network.LinkLookup.Found)?.let { got ->
                                val about = if (got.secret) "" else softly { network.invites.abouts(got.kind, listOf(got.id))[got.id] }.orEmpty()
                                val count = softly { network.invites.counts(got.kind, listOf(got.id))[got.id] }
                                Triple(got, about, count).also { cardFacts[key] = it }
                            }
                        } finally {
                            cardLoads.remove(key)
                        }
                    }
                }.await() ?: return null
                val (found, about, n) = facts
                val kind = found.kind
                val type = io.tima.domain.chat.EntityType(
                    kind,
                    if (found.public) io.tima.domain.chat.EntityReach.Public else io.tima.domain.chat.EntityReach.Personal,
                    found.secret,
                )
                val inside = sociumDesk.insideOf(kind.wire, found.id) || sociumDesk.roleOf(kind.wire, found.id) != null
                return io.tima.feature.chat.EntityCardInfo(
                    kind = kind.wire, id = found.id,
                    typeLabel = io.tima.feature.group.entityLinkTitle(type, "", sociumWordsNow),
                    title = found.title,
                    about = about,
                    count = n?.let { if (kind == io.tima.domain.chat.EntityKind.Group) sociumWordsNow.membersCount(it) else sociumWordsNow.subscribersCount(it) }.orEmpty(),
                    inside = inside,
                    actionLabel = when {
                        inside -> sociumWordsNow.cardOpen
                        kind == io.tima.domain.chat.EntityKind.Group -> sociumWordsNow.cardJoin
                        else -> sociumWordsNow.cardSubscribe
                    },
                    picture = sociumDesk.entityAvatars["${kind.wire}:${found.id}"]?.let { "tima-media://$it" },
                )
            }

            override fun page(info: io.tima.feature.chat.EntityCardInfo) {
                Journal.note(LogCode.NAV, "карточка сущности", "к" to "описанию")
                where = Where.Showcase(info.kind, info.id, info.title)
            }

            override fun open(info: io.tima.feature.chat.EntityCardInfo) {
                Journal.note(LogCode.NAV, "карточка сущности", "к" to "сущности")
                where = when (info.kind) {
                    "community" -> Where.Community(info.id)
                    "group" -> if (sociumDesk.insideOf("group", info.id)) Where.Chat(info.id, info.title) else Where.Showcase("group", info.id, info.title)
                    else -> if (info.inside || sociumDesk.typeOf("channel", info.id).reach == io.tima.domain.chat.EntityReach.Public) {
                        Where.ChannelFeed(info.id, info.title)
                    } else {
                        Where.Showcase("channel", info.id, info.title)
                    }
                }
            }

            // Подписка или вступление с ответом (заказчик 2026-12-10: «нужно обновлять статус без перезахода в переписку…
            // при нажатии должна изменить цвет на серый, и если проверка прошла на подписан — сменить название»). Работа —
            // в корне: карточка, ушедшая с экрана, подписку не обрывает. После — списки «Социума» перечитываются, порт
            // пересоздаётся, карточка спрашивает сведения заново и видит «внутри».
            override suspend fun join(info: io.tima.feature.chat.EntityCardInfo): Boolean {
                Journal.note(LogCode.NAV, "карточка сущности", "действие" to info.kind)
                val done = kotlinx.coroutines.CompletableDeferred<Boolean>()
                scope.launch {
                    val ok = runCatching {
                        when (info.kind) {
                            "group" -> {
                                sociumDesk.social.ask(info.id)
                                info.id in sociumDesk.social.state.first { info.id !in it.asking }.asked
                            }
                            "community" -> network.communities.subscribe(info.id, true)
                            else -> network.channels.subscribe(info.id, true)
                        }
                    }.getOrDefault(false)
                    Journal.note(LogCode.NAV, "карточка сущности: подписка", "вид" to info.kind, "итог" to ok.toString())
                    // Число подписчиков сменилось — сведения этой сущности перечитать.
                    if (ok) cardFacts.entries.removeAll { it.value.first.id == info.id }
                    sociumDesk.social.refresh()
                    done.complete(ok)
                }
                return done.await()
            }
        }
    }
    // Ссылка снаружи (ПЛАН-(СЦ) §1.21): система отдала `https://tim-a.ru/e/<код>` — открываем, когда цепочки
    // восстановлены и замок снят, как нажатие уведомления.
    val linkTap by LinkTaps.pending.collectAsState()
    LaunchedEffect(linkTap, navDesk.navRestored, locked) {
        val url = linkTap ?: return@LaunchedEffect
        if (!navDesk.navRestored || locked) return@LaunchedEffect
        LinkTaps.pending.value = null
        Journal.note(LogCode.NAV, "ссылка снаружи")
        timaLink(url)
    }
    CompositionLocalProvider(
        io.tima.feature.chat.LocalTimaLink provides timaLink,
        io.tima.feature.chat.LocalEntityCard provides entityCard,
        LocalLooking provides looking,
        LocalSeenAfterMs provides seenAfter,
        io.tima.core.ui.LocalHeaderEdges provides headerEdges,
        io.tima.core.ui.LocalHeaderEmblem provides insideEmblem,
        io.tima.core.ui.LocalSubwindowEmblem provides insideSubEmblem,
        LocalActiveCall provides callLive.activeCall.takeIf { callDesk.callHost.active && window != Window.Call },
        // Панель перехода (ПЛАН-(ВО) ВО2): показана по умолчанию (Р2); скрыта настройкой — пузыри в шапке (ВО3).
        // Подсказка к панели — пока не закрыли (ВО8): «Понятно» и «Настройки» помечают её показанной.
        io.tima.feature.shell.LocalWindowNavTip provides if (navDesk.layoutNav && navDesk.navTipSeen == false) {
            io.tima.feature.shell.WindowNavTip(
                onClose = {
                    Journal.note(LogCode.NAV, "подсказка", "итог" to "close")
                    scope.launch { runCatching { environment.settings.put(MainLayoutKeys.NAV_TIP, "1") } }
                },
                onSettings = {
                    Journal.note(LogCode.NAV, "подсказка", "итог" to "settings")
                    scope.launch { runCatching { environment.settings.put(MainLayoutKeys.NAV_TIP, "1") } }
                    where = Where.Settings(SettingsItem.MAIN_WINDOW)
                },
            )
        } else {
            null
        },
        // Панель скрыта — пузыри «Телефона» и «Социума» в шапке (ВО3); нажатие — окно и вкладка последнего пришедшего.
        io.tima.feature.shell.LocalHeaderNotices provides if (navDesk.layoutNav) {
            emptyList()
        } else {
            io.tima.feature.shell.HEADER_NOTICE_WINDOWS.mapNotNull { w ->
                val tabs = headerTabsOf(w)
                val n = tabs.sumOf { chatsDesk.noticeCounts.tab(it) }
                if (n == 0) {
                    null
                } else {
                    io.tima.feature.shell.HeaderNotice(w, n) {
                        val tab = chatsDesk.noticeCounts.latest(tabs)?.let { headerTabOf(w, it) }
                        navigator.enter(w, Via.HeaderNotice)
                        tab?.let { navDesk.windowTabs.choose(w, it) }
                    }
                }
            }
        },
        io.tima.feature.shell.LocalMainLayout provides navDesk.layoutOrder,
        io.tima.feature.shell.LocalWindowNav provides if (navDesk.layoutNav) {
            io.tima.feature.shell.WindowNav(
                current = window,
                windows = io.tima.feature.shell.navWindows(),
                counters = windowCounters(chatsDesk.noticeCounts, wallDesk.pageNow.wall?.followersNew ?: 0, wallDesk.friendsState.newCount),
                onSelect = { navDesk.goToWindow(it, Via.Panel) },
            )
        } else {
            null
        },
        io.tima.feature.shell.LocalWindowTabs provides navDesk.windowTabs,
        LocalInnerPopups provides innerPopups,
    ) {
    // Групповой звонок для окна 0 и области 3 широкого формата (ГЗ4, ГЗ8).
    val groupStage = callDesk.rememberGroupStage(groupView)
    androidx.compose.foundation.layout.Box(Modifier.fillMaxSize()) {
    Stage(
        modifier = Modifier.fillMaxSize(),
        // Свайп внутри сущности (ПЛАН-(МП) М21): после содержимого — у переписки свои горизонтальные жесты (перемотка
        // голосовых, выделение текста), и решают они первыми.
        mainModifier = if (where.swipesWindows) {
            Modifier.windowSwipe(
                onLeft = { switchWindow(InSide.Next) },
                onRight = { switchWindow(InSide.Previous) },
                beforeContent = false,
            )
        } else {
            Modifier
        },
        sizes = StageSizes(
            railCaption = when (stageStored[STAGE_RAIL]) {
                RAIL_CAPTIONS -> true
                RAIL_ICONS -> false
                else -> null
            },
            column = stageStored[STAGE_COLUMN]?.toIntOrNull()?.dp,
        ),
        onSizes = { chosen ->
            scope.launch {
                chosen.railCaption?.let { environment.settings.put(STAGE_RAIL, if (it) RAIL_CAPTIONS else RAIL_ICONS) }
                chosen.column?.let { environment.settings.put(STAGE_COLUMN, it.value.roundToInt().toString()) }
            }
        },
        // Рейка есть только на широких форматах: на телефоне окна меняют подокном.
        // Решает это Стан — он и не позовёт рейку там, где её нет в раскладке.
        rail = { layout ->
            Rail(
                layout = layout,
                current = window,
                // Рейка ПК — в точку окна: с его цепочкой подокон (ПЛАН-(МП) М3).
                onSelect = { selected -> navigator.enter(selected, Via.Rail) },
                counters = windowCounters(chatsDesk.noticeCounts, wallDesk.pageNow.wall?.followersNew ?: 0, wallDesk.friendsState.newCount),
                onSettings = navDesk.toSettings,
                inCall = callDesk.callHost.active,
                bench = callDesk.benchState.on,
                onExit = onExit?.let { { accountsDesk.closeAsked = true } },
            )
        },
        column = {
            // Собеседник окна 0: (незнакомый ли, как назвать). `null` — звонок групповой
            // или собеседник не известен: тогда название из CallHost.
            val callPeer: Pair<Boolean, String>? = callDesk.callHost.peerUserId.takeIf { window == Window.Call && it.isNotEmpty() && groupStage == null }?.let { id ->
                val who = bookDesk.personOfId(id)
                val look = bookDesk.bookStateForChats.view.look()
                // Словом «Незнакомый» — только в этом режиме «Вида»; в прочих — имя как у всех,
                // а цвет решает `callPeerTint` (заказчик 2026-10-08).
                if (bookDesk.strangerId(id) && look.stranger == io.tima.domain.chat.StrangerLook.Word) {
                    true to look.order.filter { it == PersonField.UserName || it == PersonField.Nick }
                        .firstNotNullOfOrNull { who.field(it) }.orEmpty()
                } else {
                    false to (who.line(look, PERSON_FIRST_LINE) ?: callDesk.callHost.peer)
                }
            }
            // Телефон и лицо собеседника окна 0 (заказчик 2026-10-08): номер второй строкой,
            // лицо — настоящим аватаром в голосовом звонке.
            val callPeerId = callDesk.callHost.peerUserId.takeIf { window == Window.Call && it.isNotEmpty() && groupStage == null }
            val callPeerPhone = callPeerId?.let { bookDesk.personOfId(it).phone }
            val callPeerFace = callPeerId?.let { id -> people.picture(id) }
            when (window) {
                // Окно 0 — звонок. Временное: пока идёт разговор. Экран чистый, всю
                // работу держит CallHost.
                Window.Call -> CallScreen(
                    state = callDesk.callHost.state,
                    // Окно, поднятое строкой звонка, открывается раньше, чем приезжают
                    // карточки людей, — имя подтягивается, как только карточка есть.
                    // Имя собеседника — тем же правилом, что у «Контактов» и «Звонков»
                    // (заказчик 2026-10-08): книга поверх карточки, по «Виду». Кого нет в
                    // книге — «Незнакомый» и первое из имени или ника. Групповой звонок
                    // зовётся своим названием.
                    peer = callPeer?.second ?: callDesk.callHost.peer,
                    stranger = callPeer?.first == true,
                    // Цвет имени: заблокированный — красный, незнакомый «цветом» — светло-оранжевый.
                    peerTint = callDesk.callHost.peerUserId.takeIf { callPeer != null }?.let { id ->
                        when {
                            bookDesk.blockedId(id) -> Tima.colors.alarm
                            bookDesk.strangerId(id) && bookDesk.bookStateForChats.view.stranger == io.tima.domain.chat.StrangerLook.Tinted -> Tima.colors.activity
                            else -> null
                        }
                    },
                    peerPhone = callPeerPhone,
                    peerFace = callPeerFace,
                    incoming = callDesk.callHost.incoming,
                    peerRinging = callDesk.callHost.delivered,
                    seconds = callDesk.callHost.seconds,
                    // Лента событий и обе картинки. Дорожки приходят потоками, а не
                    // полем состояния: состояние сравнивается на равенство при каждой
                    // перерисовке, а у живой дорожки равенства нет.
                    events = callDesk.callHost.events,
                    // Номер набора в забеге — им два телефона сверяются между собой.
                    // Показываем только при включённом стенде: обычному звонку это
                    // ничего не говорит.
                    // Полоса появляется только при нажатой «Начать прогон»: не нажата —
                    // звонок обычный, и номер прогона над лентой событий говорил бы о
                    // замере, которого нет.
                    bench = if (callDesk.benchState.armed && callDesk.benchState.total > 0) {
                        BenchLine(
                            at = callDesk.benchState.at,
                            total = callDesk.benchState.total,
                            preset = callDesk.benchState.preset.name,
                            last = callDesk.benchState.samples.lastOrNull(),
                            speakerOff = callDesk.benchState.speakerOff,
                        )
                    } else {
                        null
                    },
                    remoteVideo = callDesk.callHost.remoteVideo.collectAsState().value,
                    // Широкий формат: видео собеседника — в области 3, здесь кнопки и своё
                    // окошко (заказчик 2026-09-26). На телефоне области 3 нет — всё здесь.
                    remoteHere = LayoutLocal.current.phone,
                    localVideo = callDesk.callHost.localVideo.collectAsState().value,
                    // «Пожаловаться» (ПЛАН-(В)-ВИДЕО.md В7, В8): кадр собеседника — в момент
                    // нажатия, отчёт — о звонках, текст пишет человек.
                    onEventAction = { action ->
                        if (action == io.tima.core.call.CallAction.Report) {
                            scope.launch {
                                val frame = callDesk.callHost.remoteFrame()?.let { io.tima.core.media.reportJpeg(it) }
                                settingsDesk.problemPhotos = listOfNotNull(frame?.let { io.tima.feature.shell.ProblemPhoto("image/jpeg", it, fromCall = true) })
                                settingsDesk.problemKind = io.tima.feature.shell.ProblemKind.Calls
                                settingsDesk.problemDraft = ""
                                navDesk.cameFrom = Origin(Window.Call)
                                where = Where.Settings(SettingsItem.PROBLEM)
                            }
                        } else {
                            callDesk.callHost.act(action)
                        }
                    },
                    // Жест берётся тот же, что у остальных окон, и вешается ЗДЕСЬ:
                    // у пяти настоящих окон он живёт в их оправе, а окно 0 рисуется
                    // голым — оправы с шапкой и вкладками у звонка нет. Без этой
                    // строки окно 0 было окном, из которого нельзя выйти пальцем
                    // (живой прогон 2026-09-20, ЗВ2). С 2026-10-08 — только на области
                    // картинки и аватара, как у окон на содержимом: кнопки и переключатели
                    // внизу свайпом меняются сами.
                    swipeArea = Modifier.windowSwipe(
                        onLeft = { switchWindow(InSide.Next) },
                        onRight = { switchWindow(InSide.Previous) },
                        // В картинке свои горизонтальные жесты (ряд участников, рамка
                        // своего видео) — окно решает после них, как и прежде.
                        beforeContent = false,
                    ),
                    // «Принять» гасит строку звонка и мелодию сразу, не дожидаясь ленты.
                    // Нет движка (ПК без `livekit_ffi.dll`) — нет и кнопки: принять нечем,
                    // и обещать это нельзя (ПК0).
                    onAccept = if (callDesk.callHost.possible) {
                        {
                            callDesk.callHost.state.callId.takeIf { it.isNotEmpty() }?.let { assembled.notices.callOver(it) }
                            callDesk.callHost.accept()
                        }
                    } else {
                        null
                    },
                    onDecline = callDesk.callHost::hangUp,
                    onHangUp = callDesk.callHost::hangUp,
                    onMicrophone = callDesk.callHost::microphone,
                    onCamera = callDesk.callHost::camera,
                    onSpeaker = callDesk.callHost::speaker,
                    onSwitchCamera = callDesk.callHost::switchCamera,
                    // Групповой — сетка участников, «👥» — журнал звонка (ГЗ4, ГЗ6).
                    group = groupStage,
                    onCallAgain = if (callDesk.callHost.possible) callDesk.callHost::again else null,
                    redialVideo = callDesk.callHost.video,
                    onRedialKind = callDesk.callHost::redialAs,
                    onClose = {
                        callDesk.callHost.close()
                        navigator.leaveCall()
                    },
                    // Окно разговора (ПЛАН-(ЗН)): вид один — на двоих и в групповом (ЗН9).
                    fresh = callDesk.callLook.let { look ->
                        io.tima.feature.call.FreshCall(
                            onMinimize = {
                                Journal.note(LogCode.CALL, "окно звонка свёрнуто")
                                navigator.enter(Window.Phone, Via.Minimize)
                                navDesk.windowTabs.choose(Window.Phone, WindowTab.Chats)
                            },
                            onSaveTraffic = callDesk.callHost::saveTraffic,
                            onScreenShare = if (callDesk.callHost.screenShareable) callDesk.callHost::screenShare else null,
                            crop = if (look?.adapt == true) callDesk.callHost.crop else null,
                            onCrop = callDesk.callHost::cropCamera,
                            filters = callDesk.callHost.filters.takeIf { callDesk.callHost.filterable },
                            filterSection = callDesk.filterSection,
                            onFilterSection = { section ->
                                scope.launch { runCatching { environment.settings.put(io.tima.core.call.CallFilterKeys.SECTION, section.key) } }
                            },
                            zoom = io.tima.feature.call.CallZoom(
                                phone = !callDesk.pcZoom,
                                step = callDesk.zoomSaved.first,
                                hand = callDesk.zoomSaved.second,
                                crop = callDesk.callHost.crop,
                                onStep = { z ->
                                    Journal.note(LogCode.CALL, "увеличение изображения выбрано", "ступень" to z, "где" to "звонок")
                                    scope.launch { environment.settings.put(io.tima.core.call.CallLookKeys.ZOOM, io.tima.core.call.CameraCrop.label(z)) }
                                    callLive.zoomNow(io.tima.core.call.CallLookKeys.preset(z, callDesk.zoomSaved.second))
                                },
                                onHand = { h ->
                                    Journal.note(LogCode.CALL, "рука для увеличения выбрана", "рука" to io.tima.core.call.CallLookKeys.code(h), "где" to "звонок")
                                    scope.launch { environment.settings.put(io.tima.core.call.CallLookKeys.HAND, io.tima.core.call.CallLookKeys.code(h)) }
                                    callLive.zoomNow(io.tima.core.call.CallLookKeys.preset(callDesk.zoomSaved.first, h))
                                },
                                onCrop = { c ->
                                    scope.launch { environment.settings.put(io.tima.core.call.CallLookKeys.PC_CROP, io.tima.core.call.CallLookKeys.pcCropCode(c)) }
                                    callLive.zoomNow(c)
                                },
                            ),
                            onFilters = { next, final ->
                                callDesk.callHost.applyFilters(next)
                                if (final) {
                                    Journal.note(LogCode.CALL, "фильтры выбраны", "что" to next.describe())
                                    scope.launch {
                                        runCatching { io.tima.core.call.CallFilterKeys.write(next).forEach { (k, v) -> environment.settings.put(k, v) } }
                                    }
                                }
                            },
                        )
                    },
                    ownCrop = callDesk.callHost.crop,
                )

                Window.Phone -> PhoneWindow(
                    tagOf = { chat ->
                        callDesk.callGroupsTtl[chat.chatId]?.let { wordsNow.groupCall.ttl(((it - msNow()) / 3_600_000L).toInt().coerceAtLeast(0)) }
                    },
                    tab = navDesk.phoneTab,
                    onTab = { navDesk.phoneTab = it },
                    myUserId = session.userId,
                    callsState = callDesk.callsState,
                    // Имя и лицо в журнале — тем же механизмом, что везде (Д14): сервер
                    // знает только `user_id`, а «Аня Борисова» живёт в книге.
                    // У группового — создатель звонка: его имя и телефон в строке (2026-10-08).
                    personOfCall = { record -> bookDesk.personOfId(if (record.group) record.initiatorId else record.other(session.userId)) },
                    kindOfCall = { record -> bookDesk.kindOfId(if (record.group) record.initiatorId else record.other(session.userId)) },
                    kindOfChat = { chat -> chat.peerId?.takeIf { chat.kind == ChatKind.Personal }?.let(bookDesk.kindOfId) ?: io.tima.feature.chat.PersonKind.Known },
                    faceOfCall = { record -> people.picture(record.other(session.userId)) },
                    // Повтор звонит ТЕМ ЖЕ видом, каким звонили тогда (Ж6). Кнопка,
                    // молча звонящая голосом вместо видео, выглядит поломкой ровно один
                    // раз — а потом ей перестают верить.
                    // Строка группового звонка (заказчик 2026-10-08): аватар создателя с «ГЗ».
                    groupCallOf = { record ->
                        if (record.group) io.tima.feature.chat.GroupCallLine(face = bookDesk.creatorFaceOf(record.initiatorId)) else null
                    },
                    // Нажали на строку группового: чат звонка, а его нет — «Чат удалён».
                    onOpenGroupCall = { record ->
                        val chat = chatsDesk.listState.chats.firstOrNull { it.chatId == record.groupId }
                        if (chat == null) callDesk.callsNote = wordsNow.groupCall.chatDeleted
                        else where = Where.Chat(chat.chatId, chat.title)
                    },
                    callsNote = callDesk.callsNote,
                    onCallAgain = if (callDesk.callHost.possible) {
                        { record ->
                            // Кнопка группового: автору — повторить звонок, участнику — войти в
                            // идущий; чата нет — то же «Чат удалён», что у строки.
                            if (record.group) {
                                val chat = chatsDesk.listState.chats.firstOrNull { it.chatId == record.groupId }
                                if (chat == null) {
                                    callDesk.callsNote = wordsNow.groupCall.chatDeleted
                                } else {
                                    callDesk.groupDesk.again(
                                        record.groupId, chatsDesk.groupTitleOf(record.groupId), record.video,
                                        mine = record.initiatorId == session.userId,
                                    ) { callDesk.callsNote = it }
                                }
                            } else {
                                val id = record.other(session.userId)
                                val name = bookDesk.personOfId(id).line(bookDesk.bookState.view.look(), PERSON_FIRST_LINE).orEmpty()
                                callDesk.callPerson(id, name, record.video)
                            }
                        }
                    } else {
                        null
                    },
                    // Открыли «Звонки» — число вкладки обнуляется (ЖУ6): сущностей для
                    // просмотра там нет, всё и так увидели.
                    onOpenedCalls = { callDesk.callsLog.opened() },
                    // Снять уведомления «Звонков» — когда вкладку увидели, а не мельком (2026-10-20).
                    onCallsSeen = { assembled.notices.callsViewed() },
                    noticeCounts = chatsDesk.noticeCounts,
                    // Имя пользователя и ник у контактов — со справочника, пачкой по разу.
                    personOf = bookDesk.personOfBook,
                    // Картинка аватара — по карточке справочника, приезжает потоком.
                    faceOf = { entry -> entry.userId?.let { people.picture(it) } },
                    // ТОЛЬКО личные. Группы ушли на свою вкладку окна 5 — решение
                    // заказчика 2026-09-17; до него они стояли здесь вперемешку с
                    // личными, и это было временным размещением, записанным в
                    // `ИНТЕРФЕЙС/04-социум/ФУНКЦИОНАЛ.md`.
                    // Только личные. Группы звонка ушли во вкладку «Звонки» строкой с «ГЗ»
                    // (заказчик 2026-10-08: в «Чатах» они раздвоились).
                    // Запомнено: новый объект на каждую перерисовку окна не давал пропустить
                    // ни одного экрана «Телефона» (Redmi A3, 2026-10-08).
                    list = remember(chatsDesk.listState) { chatsDesk.listState.copy(chats = chatsDesk.listState.personal) },
                    // Ники — со справочника: в книге их нет, а искать по ним надо
                    // (Л19). У человека без номера ник — единственное, чем его найти.
                    book = remember(bookDesk.bookState, core.peopleCards) {
                        bookDesk.bookState.copy(
                            nicks = core.peopleCards.mapNotNull { (id, card) -> card.nick?.let { id to it } }.toMap(),
                        )
                    },
                    onSearchInBook = bookDesk.book::changedSearch,
                    personOfChat = bookDesk.personOfChat,
                    faceOfChat = bookDesk.faceOfChat,
                    callGroupOf = callDesk.callGroupOf,
                    receiptOfChat = { chat -> chatsDesk.liveReceipts[chat.chatId] },
                    typingOfChat = { chat -> (chatsDesk.liveTyping[chat.chatId] ?: 0) > chatsDesk.liveTick },
                    mutedKeys = sociumDesk.mutedAll,
                    onOpen = { where = Where.Chat(it.chatId, it.title) },
                    // Открыть можно только того, кто в TIMa: у остальных переписки нет
                    // и завести её не из чего — им «Пригласить».
                    onOpenPerson = { person ->
                        val id = person.userId
                        if (id != null) {
                            where = Where.Chat(bookDesk.openPersonalChat(id, person.name, person.phone, "контакты"), person.name)
                        }
                    },
                    // «Написать» — поиск по нику или телефону, как «Новый контакт» (заказчик 2026-10-24, 5а#).
                    onNew = {
                        bookDesk.findPurpose = io.tima.feature.chat.FindPurpose.Write
                        bookDesk.newContact = true
                    },
                    onSettings = navDesk.toSettings,
                    onSwitchWindows = { accountsDesk.windowSwitcher = true },
                    onNeighbourWindow = switchWindow,
                    onView = { bookDesk.bookView = true },
                    onToggleSection = bookDesk.book::openedSection,
                    onChooseSection = bookDesk.book::choseSection,
                    onSections = { bookDesk.sectionsScreen = true },
                    sectionOfChat = bookDesk.sectionOfChat,
                    newInSection = bookDesk.newInSection,
                    chatSections = chatSections,
                    chatSection = bookDesk.chatSection,
                    onChooseChatSection = { bookDesk.chatSection = it },
                    onAddContact = {
                        bookDesk.findPurpose = io.tima.feature.chat.FindPurpose.Contact
                        bookDesk.newContact = true
                    },
                    onNewCall = if (callDesk.callHost.possible) ({
                        bookDesk.findPurpose = io.tima.feature.chat.FindPurpose.Call
                        bookDesk.newContact = true
                    }) else null,
                    // Аватар в строке книги ведёт на личную страницу; остальная строка —
                    // в переписку. Того, кого нет в TIMa, открывать нечем: страница
                    // принадлежит аккаунту, а не номеру.
                    onFacePerson = { entry -> entry.userId?.let { where = Where.Person(it) } },
                    onFaceUser = { id -> where = Where.Person(id) },
                    // Строка «Звонков» — переписка; имя — из книги, если человек в ней есть.
                    onOpenUser = { id ->
                        val entry = bookDesk.bookState.all.firstOrNull { it.userId == id }
                        where = Where.Chat(bookDesk.openPersonalChat(id, entry?.name, entry?.phone, "звонки"), entry?.name)
                    },
                    // Звонок из строки книги. Только тому, у кого есть аккаунт: остальным
                    // звонит системный набиратель из подокна «Пригласить», и это другой
                    // звонок (ЗВ13).
                    onCallPerson = if (callDesk.callHost.possible) {
                        { entry ->
                            entry.userId?.let { peerId ->
                                callDesk.callPerson(peerId, bookDesk.personOfBook(entry).line(bookDesk.bookState.view.look(), PERSON_FIRST_LINE).orEmpty(), false)
                            }
                        }
                    } else {
                        null
                    },
                    // Видеозвонок оттуда же и тем же путём — разница в одном доводе
                    // `video` (Ж3, решение заказчика 2026-09-23). Своего пути у него
                    // нет и быть не должно: два способа завести звонок разошлись бы
                    // на первой же правке одного из них.
                    onVideoCallPerson = if (callDesk.callHost.possible) {
                        { entry ->
                            entry.userId?.let { peerId ->
                                callDesk.callPerson(peerId, bookDesk.personOfBook(entry).line(bookDesk.bookState.view.look(), PERSON_FIRST_LINE).orEmpty(), true)
                            }
                        }
                    } else {
                        null
                    },
                    onInvite = { bookDesk.inviting = it },
                    onOpenedContacts = bookDesk.book::refresh,
                    // ── КНОПКА РАЗРЕШЕНИЯ НАЗЫВАЕТ СЕБЯ (Л1) ────────────────
                    //
                    // Путь спрашивается у платформы при составе, а не в момент
                    // нажатия: надпись обязана быть верной ДО того, как нажали.
                    // `None` — телефонной книги нет вовсе, и кнопки тогда нет.
                    onAllowContacts = if (contactsAccessWay() == ContactsAccessWay.None) {
                        null
                    } else {
                        { askContactsAccess { granted -> if (granted) bookDesk.book.refresh() } }
                    },
                    allowInSettings = contactsAccessWay() == ContactsAccessWay.Settings,
                    // Сверка по требованию (Л2). На ПК сверять неоткуда — кнопки нет.
                    onRefreshContacts = if (contactsAccessWay() == ContactsAccessWay.None) {
                        null
                    } else {
                        // «Обновить» спрашивает снова, даже если от просьбы отказались.
                        bookDesk.book::askAgain
                    },
                    onRefuseContacts = if (contactsAccessWay() == ContactsAccessWay.None) null else bookDesk.book::refusePermission,
                )

                Window.Social -> {
                    // Вход в «Социум» каналы больше не дочитывает (заказчик 2026-11-30, «1а#»; ОУ решение 7 отменено): число
                    // канала держится в строке и на окне, пока не увидели его ленту.
                    // Списки обновляются при входе в окно: возвращаясь из группы, человек
                    // должен видеть её на месте, а не прежний снимок.
                    LaunchedEffect(Unit) { sociumDesk.social.refresh() }
                    // Раздел группы — из местной базы (`chats.section_id`); сервер разделов
                    // не знает. Группы без строки в базе — общий раздел.
                    val sectionOfGroup: (String) -> String = { id ->
                        chatsDesk.listState.groups.firstOrNull { it.chatId == id }?.sectionId.orEmpty()
                    }
                    // Тот же журнал уведомлений, что у строк (ЖУ2), — не `unread` базы.
                    val freshInCatalog: (String) -> Int = { key ->
                        val id = if (key == COMMON_SECTION) "" else key
                        val everyone = key.isEmpty() || key == ALL_SECTION
                        chatsDesk.listState.groups.count { chatsDesk.noticeCounts.chat(it.chatId, null) > 0 && (everyone || it.sectionId == id) }
                    }
                    val catalogTabs = sectionTabs(catalogDesk.communityShelves, catalogDesk.communityCommon, Tima.words.book)
                    // Поиск сущностей (ПЛАН-(СЦ) §1.22; заказчик 2026-12-09: «П1 а, П2 а, П3 а, П4 а»): кнопка поиска шапки —
                    // поле над «Каталогом» с видом; свои — с устройства, остальное — с сервера после паузы в наборе.
                    // Вставили ссылку TIMA — открываем её сразу.
                    var socialSearching by remember { mutableStateOf(false) }
                    var searchQuery by remember { mutableStateOf("") }
                    var searchKind by remember { mutableStateOf(io.tima.domain.chat.SearchKind.All) }
                    var searchFound by remember { mutableStateOf<List<io.tima.domain.chat.EntitySearchHit>?>(null) }
                    var searchOffline by remember { mutableStateOf(false) }
                    LaunchedEffect(searchQuery, searchKind, socialSearching) {
                        searchFound = null
                        searchOffline = false
                        val q = searchQuery.trim()
                        if (!socialSearching || q.length < 2) return@LaunchedEffect
                        if (io.tima.domain.chat.EntityInvites.isOwn(q)) {
                            Journal.note(LogCode.NAV, "поиск социума", "итог" to "ссылка")
                            if (timaLink(q)) {
                                searchQuery = ""
                                return@LaunchedEffect
                            }
                        }
                        kotlinx.coroutines.delay(SEARCH_PAUSE_MS)
                        val hits = network.invites.searchEntities(q, searchKind)
                        Journal.note(LogCode.NAV, "поиск социума", "найдено" to (hits?.size ?: -1))
                        searchOffline = hits == null
                        searchFound = hits
                    }
                    SocialWindow(
                        onSwitchWindows = { accountsDesk.windowSwitcher = true },
                        onSearch = {
                            socialSearching = !socialSearching
                            if (socialSearching) navDesk.socialTab = io.tima.feature.shell.WindowTab.Catalogue else searchQuery = ""
                            Journal.note(LogCode.NAV, "поиск социума", "открыт" to socialSearching)
                        },
                        onSettings = navDesk.toSettings,
                        onNeighbourWindow = switchWindow,
                        onCatalogView = { catalogDesk.communityViewSheet = true },
                        tab = navDesk.socialTab,
                        onTab = { navDesk.socialTab = it },
                        countOf = { t -> if (t == io.tima.feature.shell.WindowTab.Friends) wallDesk.friendsState.newCount else 0 },
                        // Полоса разделов (В/Г) — только в виде «полоса» и когда есть что выбирать.
                        catalogRow = if (!catalogDesk.communityView.folders && catalogDesk.communityShelves.isNotEmpty()) {
                            {
                                SectionsRow(
                                    tabs = catalogTabs,
                                    chosen = catalogDesk.catalogSection,
                                    icons = catalogDesk.communityView.icons,
                                    onPick = { catalogDesk.catalogSection = it },
                                    newIn = freshInCatalog,
                                )
                            }
                        } else {
                            null
                        },
                        catalog = {
                            if (socialSearching) {
                                val mineHits = remember(sociumDesk.socialState) {
                                    sociumDesk.socialState.mine.map { g ->
                                        io.tima.domain.chat.EntitySearchHit(sociumDesk.typeOf("group", g.groupId), g.groupId, g.title)
                                    } + sociumDesk.socialState.channels.map { c ->
                                        io.tima.domain.chat.EntitySearchHit(sociumDesk.typeOf("channel", c.channelId), c.channelId, c.title)
                                    } + sociumDesk.socialState.communities.map { m ->
                                        io.tima.domain.chat.EntitySearchHit(sociumDesk.typeOf("community", m.communityId), m.communityId, m.title)
                                    }
                                }
                                io.tima.feature.group.EntitySearchPanel(
                                    query = searchQuery,
                                    onQuery = { searchQuery = it },
                                    kind = searchKind,
                                    onKind = { searchKind = it },
                                    mine = io.tima.domain.chat.mineMatching(mineHits, searchQuery, searchKind),
                                    found = searchFound,
                                    offline = searchOffline,
                                    picture = { k, id -> sociumDesk.entityAvatars["$k:$id"]?.let { "tima-media://$it" } },
                                    onOpen = { hit ->
                                        Journal.note(LogCode.NAV, "поиск социума", "открыта" to hit.type.kind.wire)
                                        where = Where.Showcase(hit.type.kind.wire, hit.id, hit.title)
                                    },
                                )
                                return@SocialWindow
                            }
                            CatalogTab(
                                state = sociumDesk.socialState,
                                lookOf = sociumDesk.sociumLook,
                                ownColor = catalogDesk.communityView.ownColor?.let { androidx.compose.ui.graphics.Color(it.toULong() shl 32) },
                                list = catalogDesk.communityView.listLook(),
                                // Канал — пока окном «Описание» с его записями уровня 0; лента канала — К5.
                                onOpenChannel = { ch -> where = Where.ChannelFeed(ch.channelId, ch.title) },
                                // Число строки — по сообщениям, из вершины сервера (ПЛАН-(СЦ) §1.19, 3).
                                countOf = { groupId -> sociumDesk.sociumTops["group:$groupId"]?.unread ?: 0 },
                                onOpen = { where = Where.Chat(it.groupId, it.title) },
                                onNew = { where = Where.NewGroup },
                                onOpenCommunity = { where = Where.Community(it) },
                                onShowcase = { k, id, t -> where = Where.Showcase(k, id, t) },
                                // Разделы каталога — набор сообществ по «Виду» каталога.
                                layout = { groups, line ->
                                    CatalogSectioned(
                                        groups = groups,
                                        line = line,
                                        view = catalogDesk.communityView,
                                        sections = catalogDesk.communityShelves,
                                        // Группа — её раздел в базе (`chats.section_id`); канал и сообщество — в настройках
                                        // устройства (ПЛАН-(ВС) 15): переписки у них нет.
                                        sectionOf = { entry ->
                                            when (entry) {
                                                is io.tima.feature.group.CatalogEntry.Group -> sectionOfGroup(entry.group.groupId)
                                                else -> sociumDesk.entitySections[entry.key].orEmpty()
                                            }
                                        },
                                        chosen = catalogDesk.catalogSection,
                                        onChoose = { catalogDesk.catalogSection = it },
                                        collapsed = catalogDesk.catalogCollapsed,
                                        onToggle = { id ->
                                            catalogDesk.catalogCollapsed = if (id in catalogDesk.catalogCollapsed) catalogDesk.catalogCollapsed - id else catalogDesk.catalogCollapsed + id
                                        },
                                        freshIn = freshInCatalog,
                                        onSections = { catalogDesk.communitySectionsScreen = true },
                                        common = catalogDesk.communityCommon,
                                    )
                                },
                            )
                        },
                        // Лента друзей вместо карточек групп (10а): карточка стала событием «создал / вступил» с
                        // «Попроситься»; записи — стилем ленты канала, над записью — чья Стена и что сделал(а).
                        friends = {
                            LaunchedEffect(Unit) { wallDesk.friendsFeed.refresh() }
                            LaunchedEffect(wallDesk.friendsState.entries) {
                                people.want(wallDesk.friendsState.entries.flatMap { listOf(it.wallOwner, it.authorId) }.filter { it.isNotBlank() }.distinct())
                                wallDesk.friendsFeed.seenAll()
                            }
                            val youWord = Tima.words.socium.you
                            io.tima.feature.chat.WallScreen(
                                entries = wallDesk.friendsState.entries.map { e -> wallDesk.wallReactions[e.postId]?.let { e.copy(reactions = it) } ?: e },
                                loaded = wallDesk.friendsState.loaded,
                                friends = true,
                                nameOf = { uid ->
                                    if (uid == session.userId) youWord
                                    else core.peopleCards[uid]?.line(PersonLook.DEFAULT, PERSON_FIRST_LINE)?.takeIf { it.isNotBlank() } ?: uid.take(8)
                                },
                                trouble = wallDesk.friendsState.trouble,
                                onCloseTrouble = wallDesk.friendsFeed::troubleDismissed,
                                onEmotions = { e -> wallDesk.friendsRate = e },
                                onComments = { e -> if (e.channelId.isNotBlank() && (!e.commentsClosed || e.comments > 0)) where = Where.Comments(e.channelId, e.postId) },
                                onOpenOriginal = { e ->
                                    where = if (e.refKind == "channel") Where.ChannelFeed(e.refContainerId, e.sourceTitle, jumpTo = e.refMessageId)
                                    else Where.Chat(e.refContainerId, e.sourceTitle, jumpTo = e.refMessageId)
                                },
                                onOpenGroup = { e -> where = Where.Chat(e.eventGroupId, e.eventGroupTitle) },
                                onAsk = { e -> wallDesk.friendsFeed.ask(e.eventGroupId); Journal.note(LogCode.NAV, "попроситься из ленты друзей") },
                                asked = wallDesk.friendsState.asked,
                                onOwner = { uid -> where = Where.Person(uid) },
                            )
                            wallDesk.friendsRate?.let { e ->
                                val before = wallDesk.wallReactions[e.postId] ?: e.reactions
                                io.tima.feature.chat.EmotionSheet(
                                    reactions = before,
                                    onPick = { em ->
                                        wallDesk.wallReactions[e.postId] = before.with(em)
                                        scope.launch {
                                            val after = network.reactions.react("channel", e.channelId, e.postId, em)
                                            wallDesk.wallReactions[e.postId] = after ?: before
                                        }
                                    },
                                    onClose = { wallDesk.friendsRate = null },
                                )
                            }
                        },
                    )
                }

                Window.Media -> MediaWindow(
                    onSwitchWindows = { accountsDesk.windowSwitcher = true },
                    onSearch = {},
                    onSettings = navDesk.toSettings,
                    onNeighbourWindow = switchWindow,
                )

                Window.Activity -> ActivityWindow(
                    // «Ответы» — ленты с сущностями (ПЛАН-(СЦ) §1.9, СЦ15): забираются при входе в «Общение».
                    answers = {
                        var rows by remember { mutableStateOf<List<io.tima.domain.chat.ThreadRow>?>(null) }
                        // Ответы на мои комментарии (ПЛАН-(КВ), решение 8) — первыми; перечитываются по событию.
                        var replies by remember { mutableStateOf<List<io.tima.domain.chat.CommentReplyRow>>(emptyList()) }
                        var names by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
                        // «Ответы просмотрены до» (заказчик 2026-12-09, 1а#) — на устройстве, сервер не трогается: что
                        // пришло позже, новое. На этот заход новое считается по прежней отметке; новая — время последнего
                        // увиденного ответа (часы сервера, не телефона), пишется при уходе с вкладки.
                        var seenMs by remember { mutableStateOf(Long.MAX_VALUE) }
                        LaunchedEffect(Unit) {
                            seenMs = runCatching { environment.settings.all().first()[ANSWERS_SEEN_KEY]?.toLongOrNull() }.getOrNull() ?: 0L
                        }
                        val latestReply by rememberUpdatedState(replies.maxOfOrNull { it.atMs } ?: 0L)
                        DisposableEffect(Unit) {
                            onDispose {
                                val mark = latestReply
                                if (mark > 0) scope.launch { runCatching { environment.settings.put(ANSWERS_SEEN_KEY, mark.toString()) } }
                            }
                        }
                        LaunchedEffect(Unit) { rows = network.threads.mine() ?: emptyList() }
                        LaunchedEffect(sociumDesk.commentPing) {
                            val got = assembled.groupAnswers.list() ?: return@LaunchedEffect
                            replies = got
                            for ((k, list) in got.filter { it.entityId !in names }.groupBy { it.kind }) {
                                val kind = io.tima.domain.chat.EntityKind.entries.firstOrNull { it.wire == k } ?: continue
                                val ids = list.map { it.entityId }.distinct()
                                names = names + (runCatching { network.invites.titles(kind, ids) }.getOrNull() ?: emptyMap())
                            }
                        }
                        io.tima.feature.group.AnswersList(
                            rows,
                            time = { ms -> if (ms > 0) sociumTime(ms) else "" },
                            onOpen = { row ->
                                Journal.note(LogCode.NAV, "ответы: лента", "вид" to row.kind.wire)
                                where = Where.Thread(row.kind.wire, row.entityId, row.title)
                            },
                            replies = replies,
                            seenMs = seenMs,
                            replyTitle = { r -> names[r.entityId] ?: r.entityId.take(8) },
                            replyAuthor = { r -> bookDesk.bookState.all.firstOrNull { it.userId == r.authorId }?.name.orEmpty() },
                            // Аватар — страница сущности, как в «Социуме» (заказчик 2026-12-09).
                            onPage = { k, id, t -> where = Where.Showcase(k, id, t) },
                            picture = { k, id -> sociumDesk.entityAvatars["$k:$id"]?.let { "tima-media://$it" } },
                            // Вид сущности — как в «Социуме»: замок у секретной (живьём 297: у всех стоял шар).
                            type = sociumDesk.typeOf,
                            // Строка — одна на сущность (2026-12-09); нажатие — все её ответы, последний сверху.
                            onReply = { r ->
                                Journal.note(LogCode.NAV, "ответы: ответы в сущности", "вид" to r.kind)
                                where = Where.EntityReplies(r.kind, r.entityId, names[r.entityId].orEmpty())
                            },
                        )
                    },
                    onSwitchWindows = { accountsDesk.windowSwitcher = true },
                    onSearch = {},
                    onSettings = navDesk.toSettings,
                    onNeighbourWindow = switchWindow,
                    onPointersView = { pointersDesk.pointerViewSheet = true },
                    pointersRow = {
                        SectionsRow(
                            tabs = sectionTabs(pointersDesk.pointerShelves, pointersDesk.pointerCommon, Tima.words.book),
                            chosen = pointersDesk.pointerSection,
                            icons = pointersDesk.pointerView.icons,
                            onPick = { pointersDesk.pointerSection = it },
                        )
                    },
                    pointers = {
                        val opened = pointerEntities.firstOrNull { it.level == pointersDesk.pointerOpened }
                        LaunchedEffect(opened?.level, opened?.pointers?.size) { opened?.let { lookUpPointers(it.pointers) } }
                        io.tima.feature.chat.PointersTab(
                            entities = pointerEntities,
                            sections = pointersDesk.pointerShelves,
                            common = pointersDesk.pointerCommon,
                            section = pointersDesk.pointerSection,
                            opened = pointersDesk.pointerOpened,
                            onOpenEntity = { pointersDesk.pointerOpened = it },
                            lineOf = pointerLineOf,
                            authorOf = pointerAuthorOf,
                            onJump = openPointer,
                            onRemove = { list -> scope.launch { environment.picks.remove(list) } },
                            onRemoveEntity = { level -> scope.launch { environment.picks.removeLevel(level) }; if (pointersDesk.pointerOpened == level) pointersDesk.pointerOpened = null },
                            onMove = { list, to -> scope.launch { environment.picks.moveTo(list, to) } },
                            onRepeat = pointersDesk.pointerLast?.let { last -> { openPointer(last) } },
                        )
                    },
                )

                // Окно стенда — временное, как и окно 0: его видно, только пока
                // включён испытательный режим. Экран чистый, всю работу держит
                // BenchStore.
                Window.Bench -> {
                    // Наборы перечитываются при каждом открытии окна: файл могли
                    // заменить с ПК, и список обязан стать тем, что задали там.
                    LaunchedEffect(Unit) { callDesk.bench.reload() }
                    BenchScreen(
                    preset = callDesk.benchState.preset,
                    presets = callDesk.benchState.presets,
                    running = callDesk.benchState.running,
                    samples = callDesk.benchState.samples,
                    runs = callDesk.benchState.runs,
                    // Изменённый набор становится текущим сразу, без «Запомнить»: прогон
                    // начинают, покрутив ручки, а не сохранив их. Имя нужно только тем
                    // наборам, к которым вернутся.
                    inCall = callDesk.callHost.state.stage == CallStage.Connected,
                    lastFile = callDesk.benchState.lastFile,
                    skip = callDesk.benchState.skip,
                    armed = callDesk.benchState.armed,
                    onChange = callDesk.bench::choose,
                    onSave = callDesk.bench::save,
                    onForget = callDesk.bench::forget,
                    // Порядок обязателен: прогон закрывается ДО перезахода в комнату.
                    // Внутри одного прогона не бывает двух наборов, иначе в отчёт
                    // попадёт одно число про минуту, где было два разных кодека.
                    onApply = {
                        callDesk.bench.stop()
                        callDesk.callHost.applyPreset()
                    },
                    onArm = callDesk.bench::arm,
                    onStep = callDesk.bench::step,
                    onSkip = callDesk.bench::skipSeconds,
                    onStop = callDesk.bench::stop,
                    probing = callDesk.benchState.probing,
                    probeStep = callDesk.benchState.probeStep,
                    probeFile = callDesk.benchState.probeFile,
                    onProbe = callDesk.bench::probe,
                    speakerOff = callDesk.benchState.speakerOff,
                    onSpeakerOff = callDesk.bench::speakerOff,
                    // Жест тот же, что у окна 0, и по той же причине: у стенда нет оправы
                    // с шапкой, а окно, из которого нельзя выйти пальцем, — не окно.
                    modifier = Modifier.windowSwipe(
                        onLeft = { switchWindow(InSide.Next) },
                        onRight = { switchWindow(InSide.Previous) },
                    ),
                    )
                }

                Window.Page -> PageWindow(
                    onSwitchWindows = { accountsDesk.windowSwitcher = true },
                    onSearch = {},
                    onSettings = navDesk.toSettings,
                    onNeighbourWindow = switchWindow,
                    // Стена (ПЛАН-(ОЛ) ОЛ13, заказчик 2026-12-31): вкладки «Стена · Подписки»; справа от «Стены» —
                    // «⚙ Стена» с числом новых подписчиков, она открывает лист Стены.
                    wallButton = {
                        val state by wallDesk.page.state.collectAsState()
                        io.tima.feature.shell.WallSettingsButton(state.wall?.followersNew ?: 0) { wallDesk.wallSheet = true }
                    },
                    // «Подписки» (ПЛАН-(ОЛ) §3.7): каналы, группы, сообщества — из списков «Социума»; друзья и подписки на
                    // Стены — с сервера. Колокольчик — та же настройка уведомлений, что в описании сущности.
                    subscriptions = {
                        var circles by remember { mutableStateOf<WallCircles?>(null) }
                        var circlesTick by remember { mutableStateOf(0) }
                        var leaveAsk by remember { mutableStateOf<SubscriptionRow?>(null) }
                        LaunchedEffect(circlesTick) {
                            circles = loadWallCircles(network.walls)
                            circles?.let { c -> people.want(c.friends.map { it.userId } + c.following) }
                        }
                        LaunchedEffect(Unit) { sociumDesk.social.refresh() }
                        val w = Tima.words.wall
                        val nameOfPerson: (String) -> String = { uid ->
                            core.peopleCards[uid]?.line(PersonLook.DEFAULT, PERSON_FIRST_LINE)?.takeIf { it.isNotBlank() } ?: uid.take(8)
                        }
                        SubscriptionsTab(
                            channels = sociumDesk.socialState.channels.map { c ->
                                SubscriptionRow("channel:" + c.channelId, "channel", c.channelId, c.title, Tima.words.socium.channel,
                                    if (c.owner) w.ownerRole else w.subscribed, c.owner, bell = "channel:${c.channelId}" !in sociumDesk.mutedAll)
                            },
                            groups = sociumDesk.socialState.mine.map { g ->
                                val owner = g.myRole == io.tima.domain.chat.GroupRole.Owner
                                SubscriptionRow("group:" + g.groupId, "group", g.groupId, g.title,
                                    if (g.kind == io.tima.domain.chat.GroupKind.Public) w.publicGroup else w.privateGroup,
                                    if (owner) w.ownerRole else w.memberRole, owner, bell = "group:${g.groupId}" !in sociumDesk.mutedAll)
                            },
                            communities = sociumDesk.socialState.communities.filter { it.subscribed || it.owner }.map { m ->
                                SubscriptionRow("community:" + m.communityId, "community", m.communityId, m.title, Tima.words.socium.community,
                                    if (m.owner) w.ownerRole else w.subscribed, m.owner, bell = "community:${m.communityId}" !in sociumDesk.mutedAll)
                            },
                            friends = circles?.friends?.map { f ->
                                SubscriptionRow("friend:" + f.userId, "friend", f.userId, nameOfPerson(f.userId),
                                    w.inContacts + if (f.mutual) " · " + w.mutual else "", w.friend)
                            }.orEmpty(),
                            people = circles?.following?.map { uid ->
                                SubscriptionRow("person:$uid", "person", uid, nameOfPerson(uid), Tima.words.tabs.wall + " · " + w.subscription, w.subscription)
                            }.orEmpty(),
                            loaded = circles != null && sociumDesk.socialState.loaded,
                            onAvatar = { r ->
                                where = if (r.kind == "friend" || r.kind == "person") Where.Person(r.id) else Where.Showcase(r.kind, r.id, r.title)
                            },
                            onOpen = { r ->
                                where = when (r.kind) {
                                    "group" -> Where.Chat(r.id, r.title)
                                    "channel" -> Where.ChannelFeed(r.id, r.title)
                                    "community" -> Where.Showcase("community", r.id, r.title)
                                    else -> Where.PersonWall(r.id, r.title)
                                }
                            },
                            onMute = { r, on ->
                                assembled.liveStates?.mute(r.kind, r.id, on)
                                Journal.note(LogCode.NAV, "уведомления из подписок", "вид" to r.kind, "выключены" to on)
                            },
                            onUnsubscribe = { r ->
                                scope.launch {
                                    when (r.kind) {
                                        "channel" -> network.channels.subscribe(r.id, false)
                                        "community" -> network.communities.subscribe(r.id, false)
                                        "person" -> network.walls?.follow(r.id, false)
                                    }
                                    Journal.note(LogCode.NAV, "отписаться из подписок", "вид" to r.kind)
                                    sociumDesk.social.refresh()
                                    circlesTick++
                                }
                            },
                            onLeaveGroup = { r -> leaveAsk = r },
                            onRemoveFriend = { r ->
                                scope.launch {
                                    // Без удаления из контактов (заказчик 2026-12-31): закрыть ему Стену, книгу не трогать.
                                    network.friends.set(r.id, false)
                                    Journal.note(LogCode.NAV, "убрать из друзей")
                                    circlesTick++
                                }
                            },
                        )
                        leaveAsk?.let { r -> io.tima.core.ui.ProvidePlace(io.tima.core.ui.TextPlace.MENU) {
                            androidx.compose.foundation.layout.Box(
                                Modifier.fillMaxSize().background(Tima.colors.text.copy(alpha = 0.45f)).clickable { leaveAsk = null },
                                contentAlignment = androidx.compose.ui.Alignment.Center,
                            ) {
                                androidx.compose.foundation.layout.Box(Modifier.padding(16.dp).clickable(enabled = false) {}) {
                                    io.tima.core.ui.ConfirmPlate(
                                        title = w.leaveGroup + "?", text = r.title, cancel = Tima.words.common.cancel, action = w.leaveGroup,
                                        danger = true, onCancel = { leaveAsk = null },
                                        onAction = {
                                            leaveAsk = null
                                            scope.launch {
                                                network.groups.removeMember(r.id, session.userId)
                                                Journal.note(LogCode.NAV, "выйти из группы из подписок")
                                                sociumDesk.social.refresh()
                                            }
                                        },
                                    )
                                }
                            }
                        } }
                    },
                    // Записи — стилем ленты канала: черта со временем, плашка откликов, новые внизу; на месте
                    // пальцев — корзина. Обновляется при открытии вкладки — список меняется от чужих действий.
                    feed = {
                        val state by wallDesk.page.state.collectAsState()
                        LaunchedEffect(Unit) { wallDesk.page.refresh() }
                        LaunchedEffect(state.channelId) { if (state.channelId.isNotBlank()) wallDesk.page.refreshWall() }
                        val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
                        val youWord = Tima.words.socium.you
                        LaunchedEffect(state.entries) { people.want(state.entries.flatMap { listOf(it.authorId, it.carriedBy) }.filter { it.isNotBlank() }.distinct()) }
                        val nameOf: (String) -> String = { uid ->
                            if (uid == session.userId) youWord
                            else core.peopleCards[uid]?.line(PersonLook.DEFAULT, PERSON_FIRST_LINE)?.takeIf { it.isNotBlank() } ?: uid.take(8)
                        }
                        val shown = state.entries.map { e -> wallDesk.wallReactions[e.postId]?.let { e.copy(reactions = it) } ?: e }
                        val openOriginal: (io.tima.domain.chat.PageEntry) -> Unit = { e ->
                            where = if (e.refKind == "channel") Where.ChannelFeed(e.refContainerId, e.sourceTitle, jumpTo = e.refMessageId)
                            else Where.Chat(e.refContainerId, e.sourceTitle, jumpTo = e.refMessageId)
                        }
                        val openGroup: (io.tima.domain.chat.PageEntry) -> Unit = { e -> where = Where.Chat(e.eventGroupId, e.eventGroupTitle) }
                        io.tima.feature.chat.WallScreen(
                            entries = shown,
                            loaded = state.loaded,
                            mine = true,
                            nameOf = nameOf,
                            trouble = state.trouble,
                            onCloseTrouble = wallDesk.page::troubleDismissed,
                            pinnedPostId = state.pinnedPostId,
                            // Своя запись — удаление, другой копии нет: спрашиваем (Р16); ссылка и событие — без вопроса.
                            onRemove = { e -> if (e.isOwn) wallDesk.wallConfirm = e else wallDesk.page.remove(e.postId) },
                            onMenu = { e -> wallDesk.wallMenu = e },
                            onEmotions = { e -> wallDesk.wallRate = e },
                            onComments = if (state.commentsEnabled) ({ e -> if (state.channelId.isNotBlank()) where = Where.Comments(state.channelId, e.postId) }) else null,
                            onOpenOriginal = openOriginal,
                            onOpenGroup = openGroup,
                        )
                        if (wallDesk.wallSheet) {
                            io.tima.feature.chat.WallSheet(
                                settings = state.wall,
                                onClose = { wallDesk.wallSheet = false },
                                onAdd = if (wallDesk.page.canWrite && state.channelId.isNotBlank()) ({ wallDesk.wallSheet = false; wallDesk.page.openEditor() }) else null,
                                onFollowers = { wallDesk.wallSheet = false; wallDesk.page.loadFollowers(); where = Where.WallFollowers },
                                onShowTo = { wallDesk.wallSheet = false; wallDesk.wallShow = true },
                                onComments = wallDesk.page::wallComments,
                            )
                        }
                        if (wallDesk.wallShow) {
                            io.tima.feature.chat.WallShowToSheet(
                                current = state.wall?.showTo ?: io.tima.domain.chat.WallSettings.SHOW_FRIENDS,
                                onPick = { c -> wallDesk.page.showTo(c); wallDesk.wallShow = false; Journal.note(LogCode.NAV, "показывать Стену", "кому" to c) },
                                onClose = { wallDesk.wallShow = false },
                            )
                        }
                        wallDesk.wallMenu?.let { e ->
                            io.tima.feature.chat.WallRecordMenu(
                                entry = e,
                                pinned = state.pinnedPostId == e.postId,
                                onClose = { wallDesk.wallMenu = null },
                                onPin = if (e.isOwn) ({ wallDesk.page.pin(if (state.pinnedPostId == e.postId) null else e.postId); wallDesk.wallMenu = null }) else null,
                                onCopy = e.text?.takeIf { it.isNotBlank() }?.let { t -> { clipboard.setText(androidx.compose.ui.text.AnnotatedString(t)); wallDesk.wallMenu = null } },
                                onRemove = { wallDesk.wallMenu = null; if (e.isOwn) wallDesk.wallConfirm = e else wallDesk.page.remove(e.postId) },
                                onOpenOriginal = { wallDesk.wallMenu = null; openOriginal(e) },
                                onOpenGroup = { wallDesk.wallMenu = null; openGroup(e) },
                            )
                        }
                        wallDesk.wallConfirm?.let { e ->
                            io.tima.feature.chat.WallConfirmDelete(
                                onCancel = { wallDesk.wallConfirm = null },
                                onDelete = { wallDesk.page.remove(e.postId); wallDesk.wallConfirm = null; Journal.note(LogCode.NAV, "удалить свою запись Стены") },
                            )
                        }
                        wallDesk.wallRate?.let { e ->
                            val before = wallDesk.wallReactions[e.postId] ?: e.reactions
                            io.tima.feature.chat.EmotionSheet(
                                reactions = before,
                                onPick = { em ->
                                    wallDesk.wallReactions[e.postId] = before.with(em)
                                    scope.launch {
                                        val after = network.reactions.react("channel", state.channelId, e.postId, em)
                                        wallDesk.wallReactions[e.postId] = after ?: before
                                    }
                                },
                                onClose = { wallDesk.wallRate = null },
                            )
                        }
                        if (state.editorOpen) {
                            val settingsNow by environment.settings.all().collectAsState(initial = emptyMap())
                            PageEditor(
                                wallDesk.page, state, scope,
                                cardsOn = settingsNow[LINK_CARDS_KEY] != "0",
                                linkColor = settingsNow[LINK_COLOR_KEY].orEmpty(),
                                onLinkColor = { c -> scope.launch { environment.settings.put(LINK_COLOR_KEY, c) } },
                            )
                        }
                    },
                )
            }
        },
        // Видео собеседника на широком формате — в области 3, пока открыто окно звонка.
        // Групповой — сетка участников там же, где видео собеседника (ГЗ8: ПК).
        wideMain = if (groupStage != null && window == Window.Call && callDesk.callHost.state.stage == CallStage.Connected) {
            { io.tima.feature.call.GroupCallBody(groupStage, groupView, withSelf = false, modifier = Modifier.fillMaxSize()) }
        } else {
            callDesk.callHost.remoteVideo.collectAsState().value
                ?.takeIf { window == Window.Call }
                ?.let { remote -> { CallVideo(remote, Modifier.fillMaxSize()) } }
        },
        main = when (val current = where) {
            Where.Nothing -> null

            is Where.Transfer -> {
                { core.TransferRoute(current, accountsDesk, onTransferTaken) }
            }

            is Where.Ownership -> {
                { core.OwnershipRoute(current, sociumDesk) }
            }

            is Where.Voice -> {
                { core.VoiceRoute(current, sociumDesk, voiceDesk) }
            }

            is Where.Thread -> {
                { core.ThreadRoute(current) }
            }

            is Where.Appeals -> {
                { core.AppealsRoute(current) }
            }

            is Where.ChannelFeed -> {
                { core.ChannelFeedRoute(current, catalogDesk, chatsDesk, navDesk, sociumDesk, wallDesk) }
            }

            is Where.Roles -> {
                { core.RolesRoute(current, sociumDesk) }
            }

            is Where.Invite -> {
                { core.InviteRoute(current) }
            }

            is Where.EntityReplies -> {
                { core.EntityRepliesRoute(current, bookDesk, sociumDesk) }
            }

            is Where.LinkMissing -> {
                { core.LinkMissingRoute(current) }
            }

            is Where.Community -> {
                { core.CommunityRoute(current, catalogDesk, sociumDesk, voiceDesk) }
            }

            is Where.VoiceRooms -> {
                { core.VoiceRoomsRoute(current, voiceDesk) }
            }

            is Where.ManageVoice -> {
                { core.ManageVoiceRoute(current, voiceDesk) }
            }

            is Where.ManageComposition -> {
                { core.ManageCompositionRoute(current) }
            }

            is Where.Showcase -> {
                { core.ShowcaseRoute(current, bookDesk, navDesk, sociumDesk) }
            }

            is Where.Manage -> {
                { core.ManageRoute(current, sociumDesk) }
            }

            is Where.ManageMain -> {
                { core.ManageMainRoute(current, sociumDesk) }
            }

            is Where.Comments -> {
                { core.CommentsRoute(current, bookDesk, sociumDesk) }
            }

            Where.NewVirtual -> {
                { core.NewVirtualRoute(accountsDesk, onVirtualCreated) }
            }

            Where.SelfPage -> {
                { core.SelfPageRoute(accountsDesk) }
            }

            Where.Profile -> {
                { core.ProfileRoute(accountsDesk) }
            }

            Where.New -> {
                { core.NewRoute(bookDesk) }
            }

            is Where.Settings -> {
                {
                    core.SettingsRoute(
                        current,
                        accountsDesk,
                        bookDesk,
                        callDesk,
                        chatsDesk,
                        eventsDesk,
                        navDesk,
                        settingsDesk,
                        sociumDesk,
                        updateDesk,
                        wallDesk,
                        accounts,
                        appearance,
                        askSecrets,
                        build,
                        callEngine,
                        cardOf,
                        deviceSecret,
                        diaryPolicy,
                        facts,
                        language,
                        loginStart,
                        onAppearance,
                        onLanguage,
                        onRereg,
                        onScanCode,
                        onSignOut,
                        pin,
                        unsent,
                        accountCopy,
                    )
                }
            }

            is Where.Certify -> {
                { core.CertifyRoute(current, askSecrets, deviceSecret) }
            }

            is Where.Link -> {
                { core.LinkRoute(current, askSecrets, deviceSecret) }
            }

            is Where.Chat -> {
                {
                    core.ChatRoute(
                        current,
                        accountsDesk,
                        bookDesk,
                        callDesk,
                        catalogDesk,
                        chatsDesk,
                        navDesk,
                        pointersDesk,
                        settingsDesk,
                        sociumDesk,
                        trustDesk,
                        voiceDesk,
                        wallDesk,
                        callEngine,
                    )
                }
            }

            is Where.Person -> {
                { core.PersonRoute(current, bookDesk, callDesk) }
            }

            Where.WallFollowers -> {
                { core.WallFollowersRoute(wallDesk) }
            }

            is Where.PersonWall -> {
                { core.PersonWallRoute(current, wallDesk) }
            }

            Where.NewGroup -> {
                { core.NewGroupRoute() }
            }

            is Where.Subscribers -> {
                { core.SubscribersRoute(current, sociumDesk) }
            }

            // «Содержимое» (СЦ20) и «Управление → Сообщения» (СЦ18) — следующими этапами; входов в них пока нет.
            is Where.EntityContent -> {
                { core.EntityContentRoute(current, sociumDesk) }
            }

            is Where.EntitySearch -> {
                { core.EntitySearchRoute(current, sociumDesk) }
            }

            is Where.ManageMessages -> {
                { core.ManageMessagesRoute(current, sociumDesk) }
            }

            is Where.NotifySettings -> {
                { core.NotifySettingsRoute(current, sociumDesk) }
            }

            is Where.Members -> {
                { core.MembersRoute(current, bookDesk, catalogDesk, chatsDesk, sociumDesk) }
            }

            is Where.Access -> {
                { core.AccessRoute(current) }
            }
        },
    )
    // Уведомление внутри приложения — поверх содержимого, но под часами и замком (ПЛАН-(ВУ) §4).
    InsideLayer(
        inside = assembled.inside,
        now = insideNow,
        settings = environment.settings,
        place = insidePlace(window, where),
        talk = insideTalk(where),
        move = { navigator.lastMove },
        covered = { !looking || innerPopups.top != null || screenHold?.held == true },
        cards = people.cards,
        want = people::want,
        picture = { n -> people.picture(n.who) ?: sociumDesk.entityAvatars[n.who]?.let { "tima-media://$it" } },
        edges = headerEdges,
        sub = where != Where.Nothing,
        onOpen = openInside,
    )
    // Часы — пока строится окно, в которое перешли (Э4).
    HourglassLayer(navDesk.windowAwaited)
    // Замок пин-кода (ПЛАН-(ПН)) — поверх всего, но не поверх звонка: входящий принимается без
    // пина (Р11), а пин спрашивается, когда звонок кончился.
    if (locked && pin != null && lockWho != null && !callDesk.callHost.active) {
        PinLockLayer(pin, lockWho, onUnlocked, onLockCancel, lockOthers, onSwitchAccount)
    }
    // Замок — верхнее подокно; под ним — подокна, о которых сообщили сами экраны (поиск, листы
    // переписки). Песочные часы — не подокно: они не закрываются, а уходят сами.
    ScreenMarks(
        place,
        when {
            locked && pin != null && lockWho != null && !callDesk.callHost.active -> PopupCode.PIN_LOCK
            else -> innerPopups.top ?: PopupCode.NONE
        },
    )
    }
    }
}

/**
 * Подтверждение привязки: экран и его Store.
 *
 * Store живёт столько, сколько открыт экран, и ключом ему служит сам код: другой код —
 * другое устройство, и остатки прежнего состояния тут были бы опасны.
 */
@Composable
internal fun LinkConfirmation(
    network: DevicePorts,
    deviceSecret: ByteArray,
    /** Ключ подписи устройств этого телефона (ДУ2); `null` — телефон не подтверждён фразой. */
    signingKey: ByteArray?,
    code: String,
    scope: kotlinx.coroutines.CoroutineScope,
    onClose: () -> Unit,
    onTrusted: suspend (String, ByteArray) -> Unit = { _, _ -> },
) {
    val store = remember(code) {
        LinkStore(
            confirm = network.linkConfirmation(deviceIdentityFrom(deviceSecret), signingKey),
            scope = scope,
            code = code,
            onTrusted = onTrusted,
        )
    }
    val state by store.state.collectAsState()
    LinkScreen(state = state, onTrust = store::trust, onCancel = onClose)
}

/** Вид предложения на сервере — `problemKindSuggestion` в `server/internal/api/problems.go`. */
internal const val SUGGESTION_KIND = "suggestion"

/** Галочка «Показывать уровень сообщений» сущности — на устройстве (ПЛАН-(СЦ) §1.7, 2): ключ «вид:номер». */
internal const val PAGE_LEVELS = "page.levels."

/** Раздел каталога у канала и сообщества (ПЛАН-(ВС) 15): ключ — «вид:номер». */
internal const val ENTITY_SECTION = "social.section."

/** Пауза в наборе перед запросом поиска «Социума» (§1.22): набор подряд — один запрос. */
private const val SEARCH_PAUSE_MS = 350L

/** «Общение → Ответы просмотрены до» (2026-12-09, 1а#): время последнего увиденного ответа, мс по часам сервера. */
internal const val ANSWERS_SEEN_KEY = "answers.seen"

/** Сколько ответов закрытых групп открывать ради текста строки за один заход (ПЛАН-(УО)). */
internal const val ANSWER_TEXTS = 40

/** Где лежит «Позже» беды: время, до которого полоса молчит, мс. Пусто — не откладывали. */
internal fun bgLaterKey(trouble: BackgroundTrouble): String = "bg.later." + trouble.name.lowercase()

/** Рейка с подписями или значками и ширина колонки в точках — что выставлено мышью. */
private const val STAGE_RAIL = "stage.rail"
private const val STAGE_COLUMN = "stage.column"
private const val RAIL_CAPTIONS = "captions"
private const val RAIL_ICONS = "icons"

/**
 * Строка выбора звука — ВЗ4: общая мелодия или звук сообщения, а в журнале контактов —
 * своя мелодия человека (ВЗ8). Выбор ложится строкой в настройки устройства.
 *
 * @param fileName имя своего файла у себя без расширения: у общей мелодии «ring», у
 *   мелодии контакта — своё, чтобы выбор одного не затёр другой.
 */
@Composable
internal fun soundRow(
    settings: io.tima.domain.chat.Settings,
    key: String,
    use: SoundUse,
    fileName: String,
): SoundRow {
    val scope = rememberCoroutineScope()
    var all by remember(settings) { mutableStateOf<Map<String, String>>(emptyMap()) }
    LaunchedEffect(settings) { settings.all().collect { all = it } }
    var trouble by remember(key) { mutableStateOf<String?>(null) }
    val words = Tima.words.settings2
    val choice = soundChoiceOf(all[key])
    val save: (SoundChoice) -> Unit = { picked ->
        trouble = null
        scope.launch { settings.put(key, picked.wire()) }
    }
    val onPick: (SoundPick?) -> Unit = { pick ->
        when (pick) {
            null -> Unit
            SoundPick.Default -> save(SoundChoice.Default)
            is SoundPick.System -> save(SoundChoice.System(pick.uri, pick.title))
            is SoundPick.File -> save(SoundChoice.File(pick.path, pick.title))
            SoundPick.TooBig -> trouble = words.soundTooBig
            SoundPick.BadType -> trouble = words.soundBadType
        }
    }
    val system = rememberSystemSoundPicker(use, onPick)
    val file = rememberSoundFilePicker(fileName, onPick)
    return SoundRow(
        // Справа — каким путём выбрано, под названием настройки — что звучит (заказчик
        // 2026-10-01: «какая мелодия выбрана — название»). «Как в системе» тоже называется:
        // мелодия телефона.
        current = when (choice) {
            SoundChoice.Default -> words.soundDefault
            SoundChoice.Silent -> words.soundSilent
            is SoundChoice.System -> words.soundFromSystem
            is SoundChoice.File -> words.soundFromFile
        },
        sound = when (choice) {
            SoundChoice.Default -> systemDefaultSoundTitle(use)
            SoundChoice.Silent -> null
            is SoundChoice.System -> choice.title.ifBlank { null }
            is SoundChoice.File -> choice.title.ifBlank { null }
        },
        onSystem = if (systemSoundsAvailable) system else null,
        onFile = file,
        onSilent = { save(SoundChoice.Silent) },
        onDefault = { save(SoundChoice.Default) },
        trouble = trouble,
        picked = when (choice) {
            SoundChoice.Default -> io.tima.feature.shell.SoundPicked.Default
            SoundChoice.Silent -> io.tima.feature.shell.SoundPicked.Silent
            is SoundChoice.System -> io.tima.feature.shell.SoundPicked.System
            is SoundChoice.File -> io.tima.feature.shell.SoundPicked.File
        },
    )
}

/** Отметка «ключи переписки уже просили сами» — в настройках аккаунта, латиницей. */
internal const val CHAT_KEYS_ASKED = "chat.keys.asked."

/**
 * Номера сообщений переписки, к которым ключа не осталось ни у кого (ответ сервера на просьбу,
 * 2026-10-06): их не просят снова. Имя латиницей — то, что приложение кладёт на диск.
 */
internal const val CHAT_KEYS_LOST = "chat.keys.lost."

/** Сами просим ключи переписки не чаще раза в сутки. */
internal const val CHAT_KEYS_AGAIN_MS = 24 * 60 * 60_000L

/** «✕» строки поиска окна — для сценариев на телефонах (ПЛАН-(МС)). */
const val SEARCH_CLOSE_TAG: String = "search:close"

/** Потолок стороны исходника при сведении: 4096×3072 — около 50 МБ в памяти, один раз. */
internal const val MADE_MAX_SIDE = 4096

/** Слова журнала голосовых (`VOICE`, РЕЕСТР): событие экрана — строкой журнала. */
internal fun voiceWord(e: io.tima.feature.chat.VoiceEvent): String = when (e) {
    io.tima.feature.chat.VoiceEvent.OPEN_FAILED -> "не вышло открыть"
    io.tima.feature.chat.VoiceEvent.PLAYING -> "играет"
    io.tima.feature.chat.VoiceEvent.ENDED -> "доиграло, дальше не голосовое"
    io.tima.feature.chat.VoiceEvent.ENDED_NEXT -> "доиграло, следующее голосовое"
    io.tima.feature.chat.VoiceEvent.RECORD_STARTED -> "запись начата"
    io.tima.feature.chat.VoiceEvent.NO_MICROPHONE -> "микрофон недоступен: нет микрофона"
    io.tima.feature.chat.VoiceEvent.NO_CODEC -> "микрофон недоступен: нет кодека"
    io.tima.feature.chat.VoiceEvent.RECORD_STOPPED -> "запись остановлена"
    io.tima.feature.chat.VoiceEvent.RECORD_DELETED -> "запись удалена"
}

/** Слова журнала окна проигрывания (`PLAYER`, РЕЕСТР). */
private fun playerWord(e: io.tima.feature.chat.PlayerEvent): String = when (e) {
    io.tima.feature.chat.PlayerEvent.OPENED -> "открыто"
    io.tima.feature.chat.PlayerEvent.STARTED -> "пошло"
    io.tima.feature.chat.PlayerEvent.FAILED -> "движок не смог"
    io.tima.feature.chat.PlayerEvent.TIMEOUT -> "сторож: ни кадра, ни звука за 15 с"
    io.tima.feature.chat.PlayerEvent.SWITCHED -> "сменён движок"
    io.tima.feature.chat.PlayerEvent.TO_BROWSER -> "в браузер"
    io.tima.feature.chat.PlayerEvent.AWAY -> "проигрыватель сайта ушёл с видео"
    io.tima.feature.chat.PlayerEvent.RESTARTED -> "перезапуск"
    io.tima.feature.chat.PlayerEvent.QUALITY -> "качество"
}

/**
 * Что за m3u8 (ПЛАН-(ВМ) Р34–Р36): читает список тем же безопасным загрузчиком, что карточки ссылок;
 * у главного без видео — ещё и первый вариант. Длительность записи — сумма кусков.
 */
internal suspend fun probeStream(cards: io.tima.core.network.LinkCardsOverHttp, url: String): io.tima.feature.chat.MediaProbe? {
    val (at, text) = cards.text(url, 256 * 1024) ?: return null
    val info = io.tima.domain.chat.M3u8.parse(text, at) ?: return null
    val variant = if (info.master && !info.video) info.firstVariant?.let { v -> cards.text(v, 256 * 1024)?.let { (a, t) -> io.tima.domain.chat.M3u8.parse(t, a) } } else null
    val kind = io.tima.domain.chat.M3u8.widgetOf(info, variant)
    return io.tima.feature.chat.MediaProbe(kind, (variant ?: info).durationMs)
}

/** Время строки Социума (ПЛАН-(СЦ) СЦ3): сегодня — часы, в этом году — число и месяц, раньше — с годом. */
internal fun sociumTime(atMs: Long, nowMs: Long = kotlinx.datetime.Clock.System.now().toEpochMilliseconds()): String {
    val zone = kotlinx.datetime.TimeZone.currentSystemDefault()
    val at = kotlinx.datetime.Instant.fromEpochMilliseconds(atMs).toLocalDateTime(zone)
    val now = kotlinx.datetime.Instant.fromEpochMilliseconds(nowMs).toLocalDateTime(zone)
    fun two(n: Int) = n.toString().padStart(2, '0')
    return when {
        at.date == now.date -> two(at.hour) + ":" + two(at.minute)
        at.year == now.year -> two(at.dayOfMonth) + "." + two(at.monthNumber)
        else -> two(at.dayOfMonth) + "." + two(at.monthNumber) + "." + at.year
    }
}

/** Запись канала оформленной (СЦ22): тело документом, иначе узлы и разметка; `null` — не разобралось. */
internal fun channelRich(p: io.tima.domain.chat.ChannelFeedPost): io.tima.domain.chat.RichContent? {
    if (p.bodyB64.isNotEmpty()) {
        val bytes = runCatching {
            kotlin.io.encoding.Base64.UrlSafe.withPadding(kotlin.io.encoding.Base64.PaddingOption.ABSENT_OPTIONAL).decode(p.bodyB64)
        }.getOrNull()
        bytes?.let { io.tima.core.encryption.TextBodyCodec.decodeLine(it)?.rich }?.let { return it }
    }
    if (p.nodes.isEmpty()) return null
    return io.tima.core.encryption.ComposedBodiesOverKodium.readOpen(p.nodes, p.markup)?.rich
}
