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

    // Каркас главного экрана — `RootFrame.kt` (ПЛАН-(РК) РК8).
    core.Frame(
        accountsDesk,
        bookDesk,
        callDesk,
        catalogDesk,
        chatsDesk,
        eventsDesk,
        navDesk,
        pointersDesk,
        settingsDesk,
        sociumDesk,
        trustDesk,
        updateDesk,
        voiceDesk,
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
        lockOthers,
        lockWho,
        locked,
        loginStart,
        onAppearance,
        onExit,
        onLanguage,
        onLockCancel,
        onRereg,
        onScanCode,
        onSignOut,
        onSwitchAccount,
        onTransferTaken,
        onUnlocked,
        onVirtualCreated,
        pin,
        unsent,
        accountCopy,
        chatSections,
        groupView,
        innerPopups,
        lookUpPointers,
        openPointer,
        place,
        pointerAuthorOf,
        pointerEntities,
        pointerLineOf,
        switchWindow,
    )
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
internal const val SEARCH_PAUSE_MS = 350L

/** «Общение → Ответы просмотрены до» (2026-12-09, 1а#): время последнего увиденного ответа, мс по часам сервера. */
internal const val ANSWERS_SEEN_KEY = "answers.seen"

/** Сколько ответов закрытых групп открывать ради текста строки за один заход (ПЛАН-(УО)). */
internal const val ANSWER_TEXTS = 40

/** Где лежит «Позже» беды: время, до которого полоса молчит, мс. Пусто — не откладывали. */
internal fun bgLaterKey(trouble: BackgroundTrouble): String = "bg.later." + trouble.name.lowercase()

/** Рейка с подписями или значками и ширина колонки в точках — что выставлено мышью. */
internal const val STAGE_RAIL = "stage.rail"
internal const val STAGE_COLUMN = "stage.column"
internal const val RAIL_CAPTIONS = "captions"
internal const val RAIL_ICONS = "icons"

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
