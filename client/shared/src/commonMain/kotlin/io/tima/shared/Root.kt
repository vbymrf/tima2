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
    // Заблокированные не показываются в окне «Телефон» и не считаются (Л8). Потоком,
    // а не разовым списком: разблокировали — переписка возвращается сама.
    val list = remember { ChatsStore(environment.chats, scope, blocked = environment.book.blocked()) }
    // Куда человек перешёл и в каком окне — в [Navigator] (ПЛАН-(РФ) РФ1): здесь только чтение и запись через него.
    // Окно начинается с «Телефона» и хранится у процесса ([CallKeep]), а не в окне: Android пересоздаёт окно сам
    // (Redmi 2026-09-30), и открытое окно 0 или 6 не должно пропадать вместе с ним.
    val windowState = remember(session.deviceId) { CallKeep.window(session.deviceId) }
    val navigator = remember(windowState) {
        Navigator(windowState) { what, details -> Journal.note(LogCode.NAV, what, *details.toTypedArray()) }
    }
    var where by navigator::where
    var window by navigator::window
    // Вид главного окна (ПЛАН-(ВО)): панель перехода — показана, пока настройка не сказала «0» (Р2).
    val layoutNav by remember { environment.settings.all().map { it[MainLayoutKeys.NAV] != "0" }.distinctUntilChanged() }.collectAsState(true)
    // Раскладка главного окна (ПЛАН-(ВО) ВО4): где вкладки, разделы и панель перехода относительно списка.
    val layoutOrder by remember { environment.settings.all().map { io.tima.feature.shell.layoutOf(it[MainLayoutKeys.ORDER]) }.distinctUntilChanged() }
        .collectAsState(io.tima.feature.shell.DEFAULT_LAYOUT)
    // Режим адаптации и увеличение (ПЛАН-(ЗН) ЗН5, ЗН8). Снимок берётся при начале звонка. Вид окна один (ЗН9).
    // ПК (движок с выбором устройств) — своя обрезка кнопками (ФЗ17, решение 10): ступень и сдвиг, без руки.
    val pcZoom = callEngine is io.tima.core.call.CallDevices
    val callLookNow by remember(pcZoom) {
        environment.settings.all().map {
            CallLookSnap(
                io.tima.core.call.CallLookKeys.adapt(it),
                if (pcZoom) io.tima.core.call.CallLookKeys.pcCrop(it) else io.tima.core.call.CallLookKeys.preset(it),
            )
        }.distinctUntilChanged()
    }.collectAsState(CallLookSnap(adapt = false, preset = io.tima.core.call.CameraCrop.FULL))
    // Выбор увеличения — для строки в листе звонка (ФЗ11).
    val zoomSaved by remember {
        environment.settings.all().map { io.tima.core.call.CallLookKeys.zoom(it) to io.tima.core.call.CallLookKeys.hand(it) }.distinctUntilChanged()
    }.collectAsState(1f to io.tima.core.call.CallHand.Right)
    // Последний открытый раздел листа «Фильтры» (ФЗ9).
    val filterSection by remember {
        environment.settings.all().map { io.tima.core.call.FilterSection.of(it[io.tima.core.call.CallFilterKeys.SECTION]) }.distinctUntilChanged()
    }.collectAsState(io.tima.core.call.FilterSection.Beauty)
    // Стандарт при обновлении (ФЗ13, заказчик 2026-11-12, вариант «б»): один раз — увеличение 1.3× обеими (телефон),
    // фильтры включены, «Сглаживание» 50; дальше выбор человека не трогается.
    LaunchedEffect(pcZoom) {
        runCatching {
            val all = environment.settings.all().first()
            val writes = io.tima.core.call.CallDefaults.writes(all, phone = !pcZoom)
            if (writes.isNotEmpty()) {
                writes.forEach { (k, v) -> environment.settings.put(k, v) }
                Journal.note(LogCode.CALL, "стандарт звонка при обновлении", "что" to writes.keys.joinToString(" "))
            }
        }
    }
    var callLook by remember { mutableStateOf<CallLookSnap?>(null) }
    // Фильтры своего видео (ПЛАН-(ФЗ)): выбор помнится в настройках устройства (решение 6) и сразу уходит в движок.
    val savedFilters by remember {
        environment.settings.all().map { io.tima.core.call.CallFilterKeys.read(it) }.distinctUntilChanged()
    }.collectAsState(null)
    // Настройка «Переходы» (ПЛАН-(МП) М5): куда ведёт вход в окно каждым способом.
    val arriveStored by remember {
        environment.settings.all().map { all -> all.filterKeys { it.startsWith(MainLayoutKeys.ARRIVE) } }.distinctUntilChanged()
    }.collectAsState(emptyMap())
    SideEffect { navigator.arriveBy = arriveFrom(arriveStored) }
    // Цепочки переходов переживают перезапуск (ПЛАН-(МП) М6, М19): читаются один раз — после снятия замка, чтобы
    // переписка не мелькнула до пин-кода (М13), и только если человек ещё никуда не перешёл (ссылка, уведомление).
    // Пишутся при каждой смене, с выдержкой: уход в фон и выход из окна записи не теряют.
    val navStored by androidx.compose.runtime.produceState<String?>(null) {
        value = runCatching { environment.settings.all().first()[MainLayoutKeys.CHAINS] }.getOrNull().orEmpty()
    }
    var navRestored by remember { mutableStateOf(false) }
    LaunchedEffect(navStored, locked) {
        val text = navStored ?: return@LaunchedEffect
        if (navRestored || locked) return@LaunchedEffect
        navRestored = true
        if (text.isNotEmpty() && navigator.untouched) {
            val (chains, origins) = NavStore.decode(text)
            navigator.restore(chains, origins)
            Journal.note(LogCode.NAV, "восстановлено", "окон" to chains.count { it.value.isNotEmpty() }, "откуда" to origins.size)
        }
    }
    LaunchedEffect(navRestored) {
        if (!navRestored) return@LaunchedEffect
        @OptIn(kotlinx.coroutines.FlowPreview::class)
        snapshotFlow { navigator.stored() }.distinctUntilChanged().debounce(600).collect { text ->
            runCatching { environment.settings.put(MainLayoutKeys.CHAINS, text) }
        }
    }
    // Подсказка к панели перехода (ВО8) показана? `null` — ещё не прочли настройки: не мигать подсказкой.
    val navTipSeen by remember { environment.settings.all().map { it[MainLayoutKeys.NAV_TIP] == "1" }.distinctUntilChanged() }
        .collectAsState(null)
    // Буферы переходов (ПЛАН-(БП)): на устройстве, в настройках; читаются один раз — дальше живут здесь.
    val jumpStored by androidx.compose.runtime.produceState<Map<String, String>?>(null) {
        value = runCatching { environment.settings.all().first() }.getOrDefault(emptyMap())
    }
    val jumpBuffers = remember(jumpStored != null) {
        jumpStored?.let { stored ->
            io.tima.feature.chat.JumpBuffers(stored) { k, v -> scope.launch { runCatching { environment.settings.put(k, v) } } }
        }
    }
    // Суперсообщение группы из «Описания» (ПЛАН-(ЗО) ЗО5): переписка откроется с редактором, в
    // котором уже стоят подкладки всех сообщений уровня 0.
    var superDraft by remember { mutableStateOf<Pair<String, io.tima.domain.chat.ShowcaseDraft>?>(null) }
    // Фото, пересылаемое из просмотра в другую переписку (2026-10-18): номер переписки, файл, вид.
    var forwardItems by remember { mutableStateOf<Pair<String, List<io.tima.feature.chat.Forwarded>>?>(null) }
    // Сообщение «Описания», открытое ради комментариев и оценки (ПЛАН-(СЦ) §1.18, 11): верх окна комментариев.
    var showcaseOpen by remember { mutableStateOf<Pair<io.tima.domain.chat.ShowcaseLine, io.tima.domain.chat.ShowcaseExtra?>?>(null) }
    // Основное сообщение окна комментариев: плашка с оценками и аватар в шапке (ПЛАН-(КВ), решения 3, 4, 11).
    var commentsTop by remember { mutableStateOf<CommentsTop?>(null) }
    // Куда человек ходил — второй вопрос правила журнала («что он делал»). Пишется смена,
    // а не каждая перерисовка: журнал должен читаться, а не разбухать.
    // Кодом, а не названием (заказчик 2026-09-27): код один на любом языке и находится
    // поиском в любом отчёте. Что значит код — в РЕЕСТР, для человека.
    LaunchedEffect(where) { Journal.note(LogCode.SCREEN_OPEN, whereCode(where)) }

    /**
     * Показать окно 0 — **и убрать то, что его закрывает**.
     *
     * ── ДВА ШАГА, И ВТОРОЙ ЗАБЫВАЕТСЯ ───────────────────────────────────────
     *
     * Переписка, книга, личная страница, настройки — всё это подокна, и лежат они ПОВЕРХ
     * окна. Сменить окно под подокном значит открыть звонок невидимым: он идёт, а человек
     * видит прежний экран.
     *
     * Так уже было с исходящим (ЗВ1) — там второй шаг дописали. **На входящем он остался
     * забытым**, и это оказалось хуже: звонящий волен нажать «позвонить» откуда угодно, а
     * принимающий чаще всего сидит именно в переписке. Вызов приходил, журнал честно
     * писал «входящий звонок», экран не менялся, и через сорок пять секунд сторож клал
     * трубку. Со стороны выглядело как «позвонить нельзя в принципе» (2026-09-20).
     *
     * Поэтому вход в окно 0 теперь один на всех: и набор, и входящий, и плашка.
     */
    fun showCall() {
        // Откуда ушли в звонок — запоминается: конец звонка вернёт туда (ПЛАН-(МП) М10).
        navigator.toCall()
    }
    // Смена окна — тоже «что человек делал»: половина жалоб про конкретное окно.
    // В журнал — ключ, а не надпись: журнал читает чинящий, и запись не должна менять
    // вид от языка приложения.
    // Номер — тот, которым окна зовёт заказчик: окно 0 — звонок, окно 6 — стенд.
    LaunchedEffect(window) { Journal.note(LogCode.WINDOW_OPEN, window.name, "номер" to window.ordinal) }
    var windowSwitcher by remember { mutableStateOf(false) }
    // Панель «Переключение окон» — подокно без своего `Where`, и без этой строки её в
    // журнале не было вовсе.
    LaunchedEffect(windowSwitcher) { if (windowSwitcher) Journal.note(LogCode.SCREEN_OPEN, "switcher") }
    // Куда уходим, если очередь непуста. null — вопрос не задан: отдельного флага
    // «спрашиваем» не заводим, чтобы «спрашиваем, но некуда» не стало возможным.
    var leavingTo by remember { mutableStateOf<String?>(null) }
    // «Закрыть приложение» сначала спрашивает: закрыть или выйти (заказчик 2026-09-30, 3а).
    var closeAsked by remember { mutableStateOf(false) }
    // Подокно «Вид» вкладки «Контакты»: настроек три группы и они независимы, перебор
    // по кругу не дал бы угадать следующее состояние.
    var bookView by remember { mutableStateOf(false) }
    /** Разделы набора сообществ — поток из базы, читают каталог Социума, меню чата и мастер. */
    val communityRows by environment.communitySections.sections().collectAsState(initial = emptyList())
    /** Обычные разделы набора сообществ и отдельно «Общий» — как у книги. */
    val communityShelves = communityRows.filterNot { it.common }
    val communityCommon = communityRows.firstOrNull { it.common }
    // ── «Вид» набора сообществ: каталог Социума (решение заказчика 2026-09-18) ──
    // Свой вид под своим префиксом настроек: у набора сообществ свои разделы, и как их
    // показывать — тоже своё. Читается тем же потоком настроек, что и вид книги.
    // В памяти — сразу, в настройки — следом: `save` пишет шесть ключей по одному, и вид,
    // выведенный из настроек на полпути, затирал бы второе нажатие первым (так и вышло на
    // Redmi 2026-09-18: «Папки» не удержались после «Ярлычков»).
    var communityView by remember { mutableStateOf(BookView()) }
    LaunchedEffect(environment) {
        environment.settings.all().collect { communityView = BookView.from(it, BookView.COMMUNITY) }
    }
    var communityViewSheet by remember { mutableStateOf(false) }
    // ── Указатели (ПЛАН-(УК)): подборка устройства, свои разделы и свой «Вид» под префиксом `pointers` ──
    val pointerList by remember(environment) { environment.picks.pointers() }.collectAsState(initial = emptyList())
    val pointerShelfRows by remember(environment) { environment.pointerSections.sections() }.collectAsState(initial = emptyList())
    val pointerShelves = pointerShelfRows.filterNot { it.common }
    val pointerCommon = pointerShelfRows.firstOrNull { it.common }
    var pointerView by remember { mutableStateOf(BookView()) }
    LaunchedEffect(environment) {
        environment.settings.all().collect { pointerView = BookView.from(it, BookView.POINTERS) }
    }
    var pointerViewSheet by remember { mutableStateOf(false) }
    var pointerSectionsScreen by remember { mutableStateOf(false) }
    var pointerSection by remember { mutableStateOf("") }
    var pointerOpened by remember { mutableStateOf<String?>(null) }
    // Найденные сообщения указателей: ключ — «переписка/номер».
    val pointerFound = remember { androidx.compose.runtime.mutableStateMapOf<String, io.tima.domain.chat.FoundMessage>() }
    // Последний переход по указателю — «назад» вкладки повторяет его (заказчик 2026-10-21); помнится один.
    var pointerLast by remember { mutableStateOf<io.tima.domain.chat.Pointer?>(null) }
    /** Вкладка Социума — здесь, чтобы пережить подокно «Вид» (оно перестраивает окно). */
    // «Социум» открывается на «Каталоге» — он первый (заказчик 2026-10-05).
    // Вкладки окон — правило состава журнала («открытие окна, вкладки»); до 2026-10-08 их не
    // было, и «открыл Звонки» приходилось угадывать по запросу `calls/seen`.
    // Вкладки всех окон — одно место (беда 2026-10-08); у «Социума» и «Телефона» — оно же.
    val windowTabs = remember { io.tima.feature.shell.WindowTabs() }
    // Нажали строку уведомления (ПЛАН-(МП) М8): одна переписка — в неё, несколько — на вкладку; «откуда» запоминается.
    // Ждём восстановления цепочек и снятия замка: иначе восстановленное перекрыло бы переход.
    val noticeTap by NoticeTaps.pending.collectAsState()
    LaunchedEffect(noticeTap, navRestored, locked) {
        val code = noticeTap ?: return@LaunchedEffect
        if (!navRestored || locked) return@LaunchedEffect
        NoticeTaps.pending.value = null
        val (tab, entity) = NoticeTaps.parse(code) ?: return@LaunchedEffect
        val target = noticeWindowOf(tab)
        navigator.enter(target, Via.SystemNotice)
        windowTabs.choose(target, windowTabOf(tab))
        if (entity != null && (tab == io.tima.domain.chat.NoticeTab.Chats || tab == io.tima.domain.chat.NoticeTab.Groups)) {
            navigator.open(Where.Chat(entity, null), Via.SystemNotice)
        }
    }
    // Системная «Назад» (ПЛАН-(МП) М7): сначала закрыть переключатель окон, потом — по цепочке переходов.
    DisposableEffect(navigator) {
        SystemBack.handle = {
            val top = navigator.where
            when {
                SystemBack.inner?.invoke() == true -> true
                windowSwitcher -> {
                    windowSwitcher = false
                    true
                }
                // Пункт настроек — назад в их список, как кнопкой в шапке пункта: настройки — одно звено цепочки.
                top is Where.Settings && top.item != null -> {
                    navigator.open(Where.Settings(), Via.Open)
                    true
                }
                else -> navigator.back()
            }
        }
        onDispose { SystemBack.handle = null }
    }
    var socialTab by remember(windowTabs) { windowTabs.state(Window.Social, WindowTab.Catalogue) }
    LaunchedEffect(socialTab) { Journal.note(LogCode.SCREEN_OPEN, "tab", "окно" to Window.Social.name, "вкладка" to socialTab.name) }
    // Люди за идентификаторами — одно место на книгу, реплики и состав (2026-09-18).
    val people = remember(assembled) { People(network.directory, environment.bookStorage, scope, network.media) }
    // Загрузчику картинок — хранилище этой сессии: аватары по номеру файла (ПЛАН-(ЗК) ЗК3).
    val pictureSource = LocalPictureSource.current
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
    // Голосовые — один проигрыватель на всё приложение (ПЛАН-(ВМ) §2.4): новое ставит прежнее на
    // паузу. Файл — из своей папки, иначе у сервера; открывается в памяти, на диск не ложится.
    val voiceHub = remember(assembled) {
        io.tima.feature.chat.VoiceHub(scope) { m ->
            when (val got = assembled.receiver.postman.obtain(m)) {
                is PostmanFiles.Obtained.Got -> io.tima.core.encryption.MediaFiles.open(m.key, got.sealed)
                else -> null
            }
        }.also { hub ->
            hub.onEvent = { what, id, seconds -> Journal.note(LogCode.VOICE, voiceWord(what), "файл" to id.take(8), "секунд" to seconds) }
        }
    }
    DisposableEffect(voiceHub) { onDispose { voiceHub.stop() } }
    // Играет что-то одно (ПЛАН-(ВМ) §3.7): голосовое ставит «Аудио» на паузу и наоборот.
    val audioHubHere = io.tima.feature.chat.LocalMediaActions.current.audio
    SideEffect {
        voiceHub.onStart = { audioHubHere?.stop() }
        audioHubHere?.onStart = { voiceHub.stop() }
        // Нажали полосу «сейчас играет» — переписка, где запущено, и к сообщению (заказчик 2026-10-24).
        audioHubHere?.onOpenPlace = { place ->
            Journal.note(LogCode.JUMP, "из «сейчас играет»")
            where = Where.Chat(place.chatId, null, jumpTo = place.messageId)
        }
    }
    SideEffect {
        pictureSource?.media = network.media
        pictureSource?.links = network.links
        // Своя папка — первой (Решения §6): фото вне пузыря у почтальона живёт недолго.
        pictureSource?.local = { id -> assembled.receiver.postman.local(id) }
        pictureSource?.keep = { id, sealed -> assembled.receiver.postman.keepSeen(id, sealed) }
    }
    val peopleCards by people.cards.collectAsState()
    val peopleHues by people.hues.collectAsState()
    val wordsNow = Tima.words
    // Штамп отправителя из каждого события о сообщении (сервер 0052/0053): счётчик профиля
    // и цвет в группе. Карточка переспрашивается только при разнице счётчика.
    LaunchedEffect(assembled) {
        assembled.senderStamps.collect { people.stamp(it.userId, it.profileRev, it.groupId, it.hue) }
    }
    var communitySectionsScreen by remember { mutableStateOf(false) }
    /** Выбранный раздел в каталоге и свёрнутые разделы гармошки. */
    var catalogSection by remember { mutableStateOf("") }
    var catalogCollapsed by remember { mutableStateOf(setOf<String>()) }
    /** Экран управления разделами — из меню «Вид» (ПЛАН-(РЗ)-РАЗДЕЛОВ Р2). */
    var sectionsScreen by remember { mutableStateOf(false) }
    // Кого приглашаем. null — подокно закрыто: отдельного флага не заводим, чтобы
    // «открыто, но некого» не стало возможным состоянием.
    var inviting by remember { mutableStateOf<BookEntry?>(null) }
    var newContact by remember { mutableStateOf(false) }
    // Зачем открыто подокно поиска человека: завести контакт, «Написать», «Позвонить» (заказчик 2026-10-24, 5а#).
    var findPurpose by remember { mutableStateOf(io.tima.feature.chat.FindPurpose.Contact) }

    // Обновление живёт на уровне окна, а не внутри вкладки настроек, и причина не в
    // экономии: у него два потребителя. Вкладка «Обновление» — один; второй — порог
    // совместимости (уровень 2), который обязан сработать до того, как человек куда-то
    // нажал. Два магазина означали бы два разных ответа сервера на один вопрос.
    val update = remember {
        UpdateStore(
            versions = { versionOffer(network, platform) },
            scope = scope,
            installed = build.name,
            installedCode = build.code,
            stream = build.stream,
            installer = installer,
            onLeaving = onLeaving,
            memory = updateMemory,
        )
    }
    val updateState by update.state.collectAsState()

    // Отчёты, не ушедшие в прошлый раз, — включая записанные при падении. Досылка при
    // запуске, а не по кнопке: человек, у которого приложение закрылось само, второй раз
    // за отчётом не пойдёт (ПЛАН-(Б)-ОТЛАДКИ.md, Б7).
    val reporting = remember { Reporting(network.problems, ReportQueue(reportsStore)) }
    LaunchedEffect(assembled) {
        // Отметка запуска: без неё непонятно, к какому открытию приложения относятся
        // строки ниже, а отчёт присылают после нескольких запусков подряд.
        Journal.note(
            LogCode.APP_START,
            "приложение запущено",
            "версия" to build.name,
            "поток" to build.stream,
            "платформа" to platform.packageKind.ifBlank { platform.server },
            "аккаунт" to session.userId,
        )

        // Токен обновляется ДО первых вызовов, а не по первому отказу: приложение,
        // открытое через сутки, иначе начинало бы работу с череды 401 — их бы починил
        // перехват, но человек успел бы увидеть пустые списки (находка 2026-09-06).
        network.tokenKeeper?.renewIfStale()

        val sent = reporting.deliver()
        if (sent > 0) Journal.note(LogCode.REPORT_SENT, "досланы отложенные отчёты", "сколько" to sent)
    }

    val contacts = remember {
        NewContactStore(
            add = AddContact(environment.bookStorage, network.friends, network.discovery),
            book = environment.bookStorage,
            discovery = network.discovery,
            scope = scope,
            // Поиск по нику: единственный способ завести того, у кого номера нет вовсе.
            nicknames = network.directory,
            // Карточка найденного — показать, кого добавляют (заказчик 2026-09-26).
            people = { userId -> people.person(userId) },
        )
    }
    val contactsState by contacts.state.collectAsState()
    val invite = remember { platformInvite() }
    val profile = remember {
        // Номер сюда не приходит: в сессии его нет (userId, deviceId, токен), а
        // сервер отдаёт телефон только собеседникам по переписке. Строка номера в
        // профиле поэтому пуста — до тех пор, пока номер не начнёт храниться рядом
        // с сессией. Числится в ПЛАН-(Д)-КОНТАКТОВ.md, Д8.
        ProfileStore(profile = network.profile, phone = "", scope = scope, media = network.media)
    }
    val profileState by profile.state.collectAsState()
    // Карточка аккаунта — свежая, когда профиль пришёл или изменился (2026-10-07): по ней подписан
    // аккаунт на замке, на входе и в панели переходов, и устаревшее имя там видно сразу. Пустой
    // профиль (ещё не загружен) карточку не затирает.
    LaunchedEffect(profileState.loadedName, profileState.savedNickname, profileState.phone) {
        if (profileState.loadedName.isNotBlank() || profileState.savedNickname.isNotBlank() || profileState.phone.isNotBlank()) {
            onCard(profileState.loadedName, profileState.phone, profileState.savedNickname)
        }
    }
    // Кто я — с сервера, один раз на сборку корня. Телефон отсюда уходит и в шапку
    // переключения окон: сессия его не хранит (0050).
    LaunchedEffect(profile) { profile.refresh() }

    // Виртуальный аккаунт: ник проверяется тем же профилем, что и свой, а создание
    // заверяется фразой владельца — кода из SMS у аккаунта без телефона не будет.
    val newVirtual = remember {
        NewVirtualStore(
            create = CreateVirtual(
                api = network.virtuals,
                keys = DeviceKeyFactoryOverKodium,
                identities = AccountIdentitiesOverKodium,
                signer = IdentitySignerOverKodium,
                platform = platform.server,
            ),
            profile = network.profile,
            scope = scope,
        )
    }
    val newVirtualState by newVirtual.state.collectAsState()

    // Свои виртуальные аккаунты и передача: оба про распоряжение аккаунтом, оба живут
    // столько же, сколько окно.
    val virtuals = remember { VirtualsStore(network.virtuals, scope) }
    val virtualsState by virtuals.state.collectAsState()
    val transfer = remember {
        TransferStore(
            transfer = TransferVirtual(
                api = network.transfers,
                keys = DeviceKeyFactoryOverKodium,
                prover = TransferProverOverKodium,
                platform = platform.server,
            ),
            payloadOf = TransferQr::payload,
            parse = TransferQr::parse,
            scope = scope,
        )
    }
    val transferState by transfer.state.collectAsState()

    // Контакты: своя книга — прочитанное с телефона плюс заведённое руками (Д2…Д5).
    // Поток из базы: прочитанное и итог сверки появляются сами, без опроса.
    val book = remember {
        BookStore(
            book = environment.book,
            settings = environment.settings,
            sync = SyncBook(platformPhoneBook(), environment.bookStorage, network.discovery),
            scope = scope,
            edit = environment.bookStorage,
            lists = RemoveContact(environment.bookStorage, network.friends),
        )
    }
    // Журнал звонков (Ж2): поток из базы плюс поход на сервер при открытии вкладки.
    //
    // Читается как переписка, наполняется иначе: переписка приезжает кадрами событий и
    // расшифровывается, а журнал сервер знает сам — сходили, записали, показали.
    val callsLog = remember {
        CallsStore(
            log = environment.callLog,
            history = network.callHistory,
            scope = scope,
            me = session.userId,
            settings = environment.settings,
            now = { msNow() },
            // Просмотрено — на все устройства человека: сервер разошлёт «seen» лентой,
            // а здесь строки снимаются сразу, не дожидаясь её.
            seenRemote = { ids ->
                ids.forEach { assembled.notices.missedSeen(it) }
                network.calls.seen(ids)
            },
        )
    }
    val callsState by callsLog.state.collectAsState()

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
    val noticeCounts by remember {
        environment.noticeJournal.active().let { flow -> kotlinx.coroutines.flow.flow { flow.collect { emit(io.tima.domain.chat.NoticeCounts(it)) } } }
    }.collectAsState(io.tima.domain.chat.NoticeCounts.NONE)

    // Окно 2 «Социум»: свои группы и карточки, которые открыли контакты. Списки живут
    // здесь, а не в оболочке: рама знает раму, работа с сервером — дело feature-group.
    // Снимок «Каталога» — в настройках устройства под номером личности (заказчик 2026-11-19): при запуске окно
    // сразу показывает прошлые строки, сеть потом обновляет.
    val social = remember {
        SocialStore(
            GroupsOverHttp(network.groups), scope, network.communities, channels = { network.channels.mine() },
            restore = { SocialSnapshot.decode(runCatching { environment.settings.all().first()[SocialSnapshot.key(session.userId)] }.getOrNull()) },
            keep = { s -> environment.settings.put(SocialSnapshot.key(session.userId), SocialSnapshot.encode(s)) },
        )
    }
    // Окно 5 «Страница»: своя лента — своё и принесённое. Один Store на приложение: одна
    // страница у человека, и второй показывал бы то же самое со своим отставанием.
    // Ленты на устройстве (ПЛАН-(ОЛ) ОЛ20): Стена своя и чужие, «Друзья».
    val feedShelf = rememberFeedShelf(environment)
    val page = remember {
        PageStore(
            network.pages, scope, switches = network.commentSwitches,
            // Своя запись — тем же редактором, что сообщение (Решения §10.2).
            writer = io.tima.domain.chat.WriteToPage(network.pagePosts, io.tima.core.encryption.ComposedBodiesOverKodium),
            // Черновик записи — зашифрованным, переживает перезапуск (журнал работ, строка 30).
            drafts = LoggedDrafts(environment.drafts),
            bodies = io.tima.core.encryption.ComposedBodiesOverKodium,
            // Стена (ПЛАН-(ОЛ) ОЛ13): лист, подписчики, закрепление — Стена и есть канал.
            walls = network.walls,
            pinOf = { ch -> network.reactions.channelPin(ch) },
            setPin = { ch, post -> network.reactions.setChannelPin(ch, post) },
            restore = { feedShelf.load(FeedShelf.wall(session.userId)) },
            keep = { list -> feedShelf.keep(FeedShelf.wall(session.userId), list, replace = true) },
        )
    }
    // Стена: лист, «Показывать», меню записи, «Удалить запись?», эмоции — состояние окна (ПЛАН-(ОЛ) ОЛ13).
    var wallSheet by remember { mutableStateOf(false) }
    var wallShow by remember { mutableStateOf(false) }
    var wallMenu by remember { mutableStateOf<io.tima.domain.chat.PageEntry?>(null) }
    var wallConfirm by remember { mutableStateOf<io.tima.domain.chat.PageEntry?>(null) }
    var wallRate by remember { mutableStateOf<io.tima.domain.chat.PageEntry?>(null) }
    var friendsRate by remember { mutableStateOf<io.tima.domain.chat.PageEntry?>(null) }
    // «Сохранить на Стену» — WallKit.kt (вынесено из App: предел размера метода JVM).
    val wallKit = remember(page) { WallKit(network, page) }
    val wallReactions = remember { androidx.compose.runtime.mutableStateMapOf<Long, io.tima.domain.chat.Reactions>() }

    // Звонок: окно 0 живёт, пока идёт разговор (макет 21-call.md, решение заказчика
    // 2026-09-19). Движок приходит от платформы — общий код Context не видит; `null`
    // означает «эта платформа звонить не умеет», и тогда окна 0 нет вовсе.
    // Стенд звонков — испытательный режим за флагом (ПЛАН-(С)-СТЕНДА-ЗВОНКОВ §4).
    //
    // **Заводится всегда, даже когда флаг выключен**, и это не расточительство: он
    // хранит выбранный набор публикации, а набор работает и без стенда — выключение
    // флага уносит обвязку, но не выбор. Замеров при выключенном флаге он не делает.
    //
    // Стенд и ведущий звонка — у процесса ([CallKeep], заказчик 2026-09-30, 1а): окно Android
    // пересоздаётся системой, и прогон со звонком не должны уходить вместе с ним.
    val kept = remember(callEngine, session.deviceId) {
        CallKeep.kept(session.deviceId, callEngine) { keepScope ->
            val bench = BenchStore(environment.settings, callEngine, keepScope)
            // Набор — ЛЯМБДОЙ, а не значением: `CallHost` живёт от запуска до запуска, а набор
            // меняют на экране стенда посреди его жизни. Снятый значением, он застыл бы на том,
            // что было выбрано при старте.
            //
            // Прогон — звонок при нажатой «Начать прогон» (`armed`), и кодек пресета в нём не
            // заменяется (заказчик 2026-09-25). Без неё звонок обычный, даже при включённом
            // испытательном режиме, — кодек по умению телефона.
            //
            // Испытательный режим выключен — набора нет вовсе: обычный звонок, H.264 или VP8,
            // потолок от сервера (ПЛАН-(В)-ВИДЕО.md В3, В5б). Стенд при этом не меняется.
            // «Видео при сворачивании» (1в) — ссылкой на поток настроек: меняют посреди жизни.
            val cameraInBackground = environment.settings.all()
                .map { io.tima.core.call.HardwareCodingKeys.cameraInBackground(it) }
                .stateIn(keepScope, kotlinx.coroutines.flow.SharingStarted.Eagerly, false)
            val host = CallHost(
                network.calls,
                callEngine,
                keepScope,
                preset = { bench.state.value.let { if (it.on) it.preset.copy(exact = it.armed) else null } },
                cameraInBackground = { cameraInBackground.value },
                ringback = io.tima.core.call.CallTones::ringback,
                busyTone = io.tima.core.call.CallTones::busy,
            )
            CallKeep.Kept(callEngine, bench, host)
        }
    }
    val bench = kept.bench
    // Выбор микрофона, колонок и камеры — в движок с запуска (ПЛАН-(ПК)-ЗВОНКОВ-ПК).
    followCallSetup(callEngine as? io.tima.core.call.CallDevices, environment.settings)
    // Переключатели «Настройки → Звонки» — в движок, и в идущий звонок тоже (ПЛАН-(В)-ВИДЕО.md В4).
    LaunchedEffect(callEngine) {
        val live = callEngine ?: return@LaunchedEffect
        environment.settings.all().collect { live.setHardwareCoding(io.tima.core.call.HardwareCodingKeys.read(it)) }
    }
    val benchState by bench.state.collectAsState()

    val callHost = kept.host

    // Входящий звонок приходит каналом событий. Имя собеседника берём тем же механизмом,
    // что везде (Д14): карточка справочника поверх книги — иначе человек увидит
    // идентификатор вместо имени ровно в тот момент, когда решает, брать ли трубку.
    //
    // Каждое событие — по порядку, из очереди (`CallPings`, отчёт FTPB 2026-09-27). Раньше
    // окно читало одно значение, и «звонит» нового звонка затиралось «завершён» прошлого.
    // `callPingsSeen` — сколько событий съедено: по нему поручение из строки звонка ниже
    // узнаёт, что звонок мог стать нашим.
    var callPingsSeen by remember { mutableStateOf(0L) }
    // Названия групп для вызова в групповой звонок: список переписок собирается ниже, а
    // события звонка разбираются здесь (заполняется по списку, см. `groupTitleOf`).
    val groupTitles = remember { androidx.compose.runtime.mutableStateMapOf<String, String>() }
    LaunchedEffect(assembled) {
        assembled.callPings.each { callPing ->
            val parts = callPing.split("|")
            when {
                // **Сверяем, о каком звонке речь.** Раньше любой кадр `call.state` клал нашу
                // трубку: у человека может идти один звонок и висеть отказ по другому, и
                // чужой конец обрывал живой разговор.
                // Ответили на другом устройстве этого же человека: закрываем окно, звонок
                // не трогаем — он идёт там.
                parts.size == 3 && parts[0] == "перехвачен" ->
                    if (callHost.active && callHost.callIs(parts[1])) callHost.takenElsewhere()
                parts.size == 3 && parts[0] == "конец" ->
                    // Слово сервера едет дальше: `busy` означает, что собеседник занят
                    // другим разговором, и сказал это его собственный телефон.
                    if (callHost.active && callHost.callIs(parts[1])) callHost.ended(parts[2])
                // Собеседник вышел из комнаты — по вебхуку SFU, а не нажатием. Так кончается
                // звонок, у которого вторую сторону убили или она потеряла сеть насовсем:
                // нажимать «Завершить» там было некому.
                //
                // **Проверяем, чей уход.** Сегодня звонок один на один, и уход собеседника
                // его кончает; в группе уход одного из пятерых разговора не кончит, и менять
                // придётся здесь.
                parts.size == 3 && parts[0] == "ушёл" ->
                    if (callHost.active && callHost.peerIs(parts[2])) callHost.hangUp()
                // Вызов не забрало ни одно устройство собеседника. Трубку не кладём: это
                // слово о связи, а не о человеке (ADR-0025 §1а).
                parts.size == 3 && parts[0] == "недоступен" -> callHost.peerOffline(parts[1])
                // Вызов дошёл до телефона собеседника (ВЗ0а): «Вызов…» становится «Звонит».
                parts.size == 3 && parts[0] == "доставлен" -> callHost.peerRinging(parts[1])
                // Зовут в групповой звонок (ГЗ3): принять — войти в звонок группы.
                parts.size == 5 && parts[0] == "группа" -> {
                    val callId = parts[1]
                    val fromId = parts[2]
                    people.want(listOf(fromId))
                    val title = groupTitles[parts[4]] ?: wordsNow.groupCall.title
                    callHost.ringGroup(callId, parts[4], title, fromId, video = parts[3] == "video")
                    showCall()
                }
                // Команда создателя группового звонка — мне (решения 5, 6, 17).
                parts.size == 4 && parts[0] == "команда" -> callHost.controlled(parts[1], parts[2], parts[3])
                parts.size == 3 && parts[0].isNotEmpty() -> {
                    val (callId, fromId, kind) = parts
                    people.want(listOf(fromId))
                    callHost.ring(
                        callId = callId,
                        fromId = fromId,
                        // Словарь «Вида» здесь ещё не собран — он ниже; для входящего
                        // довольно того, как человек назвал себя сам. Имя из книги подставит
                        // экран, когда звонок откроется.
                        fromName = peopleCards[fromId]?.line(PersonLook.DEFAULT, PERSON_FIRST_LINE).orEmpty(),
                        video = kind == "video",
                    )
                    showCall()
                }
            }
            callPingsSeen++
        }
    }

    // ── ПОРУЧЕНИЕ ИЗ СТРОКИ ЗВОНКА (ВЗ1, ВЗ2) ──────────────────────────────
    //
    // «Принять» на замке или нажатие на полноэкранный вызов поднимает окно; звонок к этому
    // времени мог ещё не дойти до `CallHost` (окно новое, лента применится через миг).
    // Поэтому ждём, пока звонок станет нашим, и только тогда исполняем.
    val callOrder by CallRequests.order.collectAsState()
    LaunchedEffect(callOrder, callHost.active, callPingsSeen) {
        val order = callOrder ?: return@LaunchedEffect
        if (!callHost.active || !callHost.callIs(order.callId)) return@LaunchedEffect
        CallRequests.done(order.callId)
        showCall()
        people.want(listOf(callHost.peerUserId))
        if (order.accept && callHost.incoming && callHost.state.stage != CallStage.Connected) {
            assembled.notices.callOver(order.callId)
            Journal.note(LogCode.CALL, "приняли из строки уведомления", "звонок" to order.callId.take(8))
            callHost.accept()
        }
    }

    // Звонок кончился и окно закрыли — уходим туда, откуда пришли. Оставить человека в
    // окне, которого больше нет, нельзя: свайп и переключатель его уже не показывают.
    // Отключённое окно (Медиа, 2026-10-08) могло остаться открытым с прошлого запуска — в нём
    // не задерживаемся: ни свайпом, ни переключателем оттуда не уйти в понятное место.
    LaunchedEffect(window) { if (window in Window.OFF) window = Window.Phone }
    // Отчёт 3TFA, 2026-12-07: окно ПК в трее не перерисовывается, и звонок, начавшийся и принятый на телефоне, пока оно
    // спрятано, для эффекта по ключу не случался вовсе — через час окно открылось на «Принять или отклонить».
    LaunchedEffect(navigator, callHost) { leaveEndedCall(navigator) { callHost.active } }
    LaunchedEffect(callHost.active) {
        // Разговор кончился — за строкой о нём идём сейчас, а не при следующем заходе
        // во вкладку. На журнал смотрят СРАЗУ после звонка, и строка, появляющаяся
        // через минуту, читается как потеря.
        //
        // Срабатывает и при запуске, когда звонка нет вовсе, — и это не лишнее: счётчик
        // пропущенных обязан быть верным до того, как во вкладку заглянут, а не после.
        if (!callHost.active) callsLog.callEnded()
    }
    // Страна, язык письма и два переключателя отбора. Один магазин на приложение: настройка
    // одна, и второй показывал бы то же самое со своим отставанием.
    val locale = remember { LocaleStore(network.locales, environment.settings, scope) }
    // Под записью ответили — перечитываем страницу, если она открыта. Счётчик под записью
    // меняется сам, без нажатия (ADR-0024, следствие 5).
    //
    // Полки уведомлений в приложении нет вовсе: ни списка событий, ни значка, ни push.
    // Поэтому «уведомление автору» выполнено настолько, насколько есть куда его показать;
    // остальное заводится вместе с полкой, отдельной работой.
    val commentPing by assembled.commentPings.collectAsState()
    LaunchedEffect(commentPing) {
        if (commentPing != 0L) page.refresh()
    }
    var phoneTab by remember(windowTabs) { windowTabs.state(Window.Phone, WindowTab.Chats) }
    LaunchedEffect(phoneTab) { Journal.note(LogCode.SCREEN_OPEN, "tab", "окно" to Window.Phone.name, "вкладка" to phoneTab.name) }

    // Откуда ушли в настройки (ПЛАН-(Б)-ОТЛАДКИ.md, Б2). Запоминается ЗДЕСЬ, в момент
    // перехода: к моменту отправки отчёта «текущее окно» будет «Настройки», то есть
    // бесполезным. Вкладка есть только у окна «Телефон» — у остальных её пока нет, и
    // выдумывать нечего.
    var cameFrom by remember { mutableStateOf<Origin?>(null) }
    /** Черновик отчёта о проблеме — подставляется из подокна неотправленного сообщения. */
    var problemDraft by remember { mutableStateOf("") }
    // Отчёт из окна 0: о звонках и с кадром собеседника (ПЛАН-(В)-ВИДЕО.md В7, В8).
    var problemPhotos by remember { mutableStateOf(emptyList<io.tima.feature.shell.ProblemPhoto>()) }
    var problemKind by remember { mutableStateOf(io.tima.feature.shell.ProblemKind.Other) }

    // Когда начался этот запуск. В снимке отчёта из него получается строка «сеанс идёт
    // 6 мин» — она говорит, сколько журнала мы вообще застали: журнал живёт в памяти
    // процесса, и после убийства приложения в нём только новое.
    val startedAt = remember { nowMillis() }
    val startedWords = { howLongSince(startedAt) }
    val toSettings: () -> Unit = {
        cameFrom = Origin(
            window,
            // Вкладка в отчёте называется ПО-РУССКИ и всегда: отчёт читает тот, кто
            // чинит, и переведённый он перестаёт совпадать с тем, что ищут поиском
            // (ПЛАН-(Я)-ЯЗЫКА, «что не переводится»).
            if (window == Window.Phone) RussianWords.tabs.label(phoneTab) else "",
        )
        where = Where.Settings()
    }

    val new = remember {
        NewChatStore(
            start = StartPersonalChat(
                directory = network.directory,
                chats = SqlChatBook(environment.db, environment.cipher),
                ids = PersonalChatIdsOverKodium,
            ),
            myUserId = session.userId,
            scope = scope,
        )
    }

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

    val socialState by social.state.collectAsState()
    // «Друзья» в «Социуме» — лента Стен друзей и подписок (ПЛАН-(ОЛ) ОЛ16). Полученное не вычищается; число новых —
    // на вкладке и на окне, без уведомлений на телефон (11а).
    val friendsFeed = rememberFriendsFeed(network, environment, session.userId, scope, feedShelf, page)
    val friendsState by friendsFeed.state.collectAsState()
    // Лист своей Стены — ради числа новых подписчиков на «Странице» и на «⚙ Стена» (Р13).
    val pageNow by page.state.collectAsState()
    val listState by list.state.collectAsState()
    LaunchedEffect(listState.chats) {
        for (chat in listState.chats) {
            if (chat.kind == ChatKind.Group) chat.title?.takeIf { it.isNotBlank() }?.let { groupTitles[chat.chatId] = it }
        }
    }
    /** Название группы для звонка и приглашения; неизвестной — «Групповой звонок». */
    fun groupTitleOf(groupId: String): String =
        listState.chats.firstOrNull { it.chatId == groupId }?.title?.takeIf { it.isNotBlank() }
            ?: wordsNow.groupCall.title

    // ── Р4: разделы у личных переписок ─────────────────────────────────────────
    // Раздел переписки — раздел собеседника в книге. Считается здесь, где видны и книга,
    // и переписки; своего поля у переписки нет и заводить его незачем.
    var chatSection by remember { mutableStateOf("") }
    val bookStateForChats by book.state.collectAsState()
    // ── ЕДИНОЕ ОТОБРАЖЕНИЕ ЧЕЛОВЕКА В ОКНЕ «ТЕЛЕФОН» ──────────────────────────
    //
    // Решение заказчика 2026-09-19: «поправь отображение во вкладке „Чаты“, чтобы
    // отображение встало единым для окна „Телефон“; единый механизм сделай».
    //
    // Собеседник личной переписки — тот же человек, что строка книги: карточка справочника
    // плюс имя из книги поверх неё. Отсюда и имя по «Виду», и аватар, и раздел переписки
    // (Р4). У группы собеседника нет — там остаётся название переписки.
    //
    // **Кто это, спрашивается один раз.** До 2026-09-19 раздел искал человека по `userId`, а
    // имя не искало вовсе — и на одном экране получались два ответа про одного. Ищется
    // по `userId`, а **если не нашлось — по номеру карточки**: то же правило, что в
    // `People.whoIs`. Оно нужно не для красоты — на стенде нашлась переписка, чей
    // `peer_id` не совпал ни с одним `user_id` книги, хотя номер у человека тот же:
    // аккаунт был заведён заново, а книга держит прежний идентификатор.
    //
    // Ищется по индексу, построенному раз на смену книги, а не проходом по книге в каждой
    // строке (ПЛАН-(БС) Э5.3). Совпадение по идентификатору главнее совпадения по номеру.
    val bookIndex = remember(bookStateForChats.all, bookStateForChats.everyone) {
        BookIndex(bookStateForChats.all, bookStateForChats.everyone)
    }
    val entryOfChat: (ChatSummary) -> BookEntry? = { chat ->
        chat.peerId?.takeIf { chat.kind == ChatKind.Personal }?.let { id ->
            bookIndex.entry(id, peopleCards[id]?.phone)
        }
    }
    val sectionOfChat: (ChatSummary) -> String = { chat -> entryOfChat(chat)?.sectionId ?: "" }

    // ── СТРОКА ПЕРЕПИСКИ ЗАВОДИТСЯ ПРИ ВХОДЕ, А НЕ ПРИ ПЕРВОМ СООБЩЕНИИ ───────
    //
    // Беда 2026-09-19, найдена заказчиком на realme и Samsung: вход в переписку из
    // «Контактов» строку `chats` НЕ заводил — он только считал `chat_id` из пары и
    // переходил. Список переписок выводится из сообщений и потому такую переписку
    // показывал; собеседника у неё при этом не было, и следствий выходило три сразу:
    //
    //   1. в списке она звалась «Без имени» — имени неоткуда взять;
    //   2. личная страница из её шапки не открывалась — некого открывать;
    //   3. **сообщения молча не уходили**: `Sender.prepare` отказывается, не зная, кому
    //      адресовать, и человек видел «ждёт» без объяснения.
    //
    // Redmi работал потому, что там переписку завели «Новой перепиской» по номеру — а
    // там строка пишется (`StartPersonalChat`). То есть беда зависела от того, каким
    // входом человек воспользовался, и потому выглядела как «работает не на всех».
    val chatBook = remember(environment) { SqlChatBook(environment.db, environment.cipher) }
    fun openPersonalChat(peerId: String, name: String?, phone: String?, from: String): String {
        val chatId = PersonalChatIdsOverKodium.personalChatId(session.userId, peerId)
        if (!environment.chatFacts.knows(chatId)) {
            chatBook.remember(
                chatId = chatId,
                kind = ChatKind.Personal,
                // Имя — то, что знаем сейчас; показывается оно всё равно по «Виду» (Д14),
                // а эта строка нужна отправке и странице, а не экрану.
                title = name?.takeIf { it.isNotBlank() } ?: phone,
                peerId = peerId,
            )
            // Каким входом заведена — иначе пустую переписку в отчёте не объяснить (беда 2026-10-08).
            Journal.note(LogCode.CHAT_PEER, "переписка заведена", "откуда" to from)
        }
        return chatId
    }

    // ── ГРУППОВОЙ ЗВОНОК (ПЛАН-(ГЗ)-ГРУППОВЫХ-ЗВОНКОВ ГЗ5–ГЗ7) ──────────────────────
    //
    // Настройка, журнал звонка, полоса «Идёт звонок» и приглашения — у [GroupCallDesk];
    // сам звонок — у [CallHost]. Приглашение — обычное сообщение со ссылкой на группу в
    // личную переписку: формат конверта не меняется (Plan.md §0.0, решение 5), а войти по
    // ссылке может только участник группы — это проверяет сервер.
    val groupDesk = remember(assembled) {
        GroupCallDesk(
            calls = network.calls,
            groups = GroupsOverHttp(network.groups),
            createChat = CreateGroupChat(
                groups = GroupsOverHttp(network.groups),
                directory = network.directory,
                chats = SqlChatBook(environment.db, environment.cipher),
                rotator = { groupId, reason ->
                    if (assembled.keyOrchestrator.rotate(groupId, reason)) RotateStep.Rotated else RotateStep.Refused("ротация не удалась")
                },
            ),
            host = callHost,
            scope = scope,
            me = session.userId,
            sendTo = { userId, text -> environment.send.send(openPersonalChat(userId, null, null, "приглашение в звонок"), text) },
            // Новая временная группа — сразу в «Чаты»: её срок узнаём сверкой групп.
            onCallGroupCreated = { scope.launch { runCatching { assembled.receiver.syncGroups() } } },
            onShowCall = { showCall() },
            invitedBefore = { groupId ->
                runCatching { environment.settings.all().first()[INVITED_PREFIX + groupId] }.getOrNull()
                    ?.split(',')?.filter { it.isNotBlank() }?.toSet().orEmpty()
            },
            rememberInvited = { groupId, who -> runCatching { environment.settings.put(INVITED_PREFIX + groupId, who.joinToString(",")) } },
            myTitle = {
                peopleCards[session.userId]?.let { me -> me.nick?.takeIf { it.isNotBlank() }?.let { "@$it" } ?: io.tima.domain.chat.selfName(me.userName) ?: me.name }
            },
        )
    }
    LaunchedEffect(groupDesk) {
        people.want(listOf(session.userId))
        callHost.myUserId = { session.userId }
        callHost.onStarted = { groupId, _, invited -> groupDesk.sendInvites(groupId, invited) }
        // Строки звонка в переписке группы — у себя, в переписку не уходят (8б).
        callHost.onGroupLine = { groupId, key, text -> runCatching { environment.journal.note(groupId, key, text, msNow()) } }
    }
    val callGroupsTtl by assembled.callGroups.collectAsState()
    // Сроки временных групп — при запуске, чтобы «удалится через» было видно сразу.
    LaunchedEffect(assembled) { runCatching { assembled.receiver.syncGroups() } }
    LaunchedEffect(assembled) {
        assembled.groupEvents.collect { (groupId, state) ->
            if (state == "deleted") groupDesk.live.remove(groupId) else groupDesk.refresh(groupId)
            groupDesk.inviteChanged(groupId, state, groupTitleOf(groupId))
        }
    }

    // Починка уже заведённых переписок без собеседника: у кого в книге есть
    // идентификатор, тому считается тот же `chat_id`, и если строки о переписке нет —
    // она дописывается. Разовая: после неё `knows` уже правда.
    LaunchedEffect(listState.chats, bookStateForChats.all) {
        val broken = listState.personal.filter { it.peerId == null }.map { it.chatId }.toSet()
        if (broken.isEmpty()) return@LaunchedEffect
        for (entry in bookStateForChats.all) {
            val id = entry.userId ?: continue
            val chatId = PersonalChatIdsOverKodium.personalChatId(session.userId, id)
            if (chatId !in broken) continue
            chatBook.remember(chatId, ChatKind.Personal, entry.name ?: entry.phone, id)
            Journal.note(LogCode.CHAT_PEER, "переписке дописан собеседник", "откуда" to "починка")
        }
    }
    /**
     * Человек за строкой книги: имя пользователя и ник — со справочника, имя — из книги
     * поверх них.
     *
     * Вынесено из места вызова, когда у книги появилась кнопка «позвонить» (ЗВ13): она
     * тоже должна звать человека так же, как зовёт его строка. Второй способ назвать
     * человека — ровно та беда, которую заказчик нашёл 2026-09-19 у «Чатов».
     */
    val personOfBook: (BookEntry) -> ChatPerson = { entry ->
        entry.userId?.let { people.want(listOf(it)) }
        (entry.userId?.let { peopleCards[it] } ?: ChatPerson()).withBookName(entry.name, entry.phone)
    }

    /**
     * Человек за идентификатором — **одним правилом** для вкладки «Звонки» и окна 0
     * (заказчик 2026-10-08): карточка сервера (как назвал себя, ник) и имя из книги поверх —
     * то же, что у «Чатов». До этого окно 0 брало только карточку, а «Звонки» — только книгу,
     * и незнакомый в журнале звался «Без имени».
     */
    // Незнакомый — человека нет в книге; то же правило, что у окна 0 (2026-10-08). Себя
    // незнакомым не называем.
    val strangerId: (String) -> Boolean = { id ->
        id.isNotEmpty() && id != session.userId && !bookIndex.has(id)
    }
    // Кто человек для меня — для цвета и слова имени в «Чатах» и «Звонках» (2026-10-08).
    // Заблокированный лежит в книге, но не в её показываемой части — поэтому первым.
    val blockedId: (String) -> Boolean = { id ->
        bookIndex.blocked(id)
    }
    val kindOfId: (String) -> io.tima.feature.chat.PersonKind = { id ->
        when {
            blockedId(id) -> io.tima.feature.chat.PersonKind.Blocked
            strangerId(id) -> io.tima.feature.chat.PersonKind.Stranger
            else -> io.tima.feature.chat.PersonKind.Known
        }
    }
    val personOfId: (String) -> ChatPerson = { id ->
        people.want(listOf(id))
        val entry = bookIndex.entry(id)
        (peopleCards[id] ?: ChatPerson()).withBookName(entry?.name, entry?.phone)
    }

    val mutedAll by (assembled.liveStates?.muted ?: remember { kotlinx.coroutines.flow.MutableStateFlow(emptySet<String>()) }).collectAsState()
    // Строки Социума (ПЛАН-(СЦ) СЦ3): последнее сообщение и его время — из своей базы (личные группы расшифрованы
    // здесь же) и из вершин «зашли, забрали» (открытые группы и каналы — текстом с сервера); что новее, то и в строке.
    val sociumChats by remember(environment) { environment.chats.list(io.tima.domain.chat.ObserveChats.MAX_PAGE) }
        .collectAsState(initial = emptyList())
    val sociumTops by (assembled.liveStates?.tops ?: remember { kotlinx.coroutines.flow.MutableStateFlow(emptyMap<String, LiveStates.Top>()) }).collectAsState()
    val sociumByChat = remember(sociumChats) { sociumChats.associateBy { it.chatId } }
    // Звуковой чат строкой окон папки (2026-12-10): сколько сейчас, сколько может, наш ли.
    val voiceRoomLine: (io.tima.core.network.VoiceChatInfo, String?) -> io.tima.feature.group.VoiceRoomLine = { c, mine ->
        io.tima.feature.group.VoiceRoomLine(
            roomId = c.roomId, title = c.title, now = c.present.size, max = c.maxParticipants, mine = c.roomId == mine,
            allowMute = c.allowMute, hostAllowed = c.hostAllowed, hostCanKick = c.hostCanKick,
        )
    }
    val wordsNowSocium = Tima.words.socium
    // Звуковой чат (ПЛАН-(СЦ) СЦ7): своя сессия на своём движке; звонок ставит её на паузу (§1.5, 4).
    val voice = remember(voiceEngine) { voiceEngine?.let { VoiceSession(network.voiceChats, it, scope) } }
    val voiceState = voice?.state?.collectAsState()?.value
    LaunchedEffect(voice) {
        if (voice != null) androidx.compose.runtime.snapshotFlow { callHost.active }.collect { voice.onCall(it) }
    }
    SideEffect {
        val vst = voiceState
        VoiceStripSlot.current = if (voice != null && vst?.inside == true && where !is Where.Voice) {
            {
                // Сколько в чате: собеседники движка и я (ПЛАН-(ВС) ВС5).
                val others by voice.peers.collectAsState()
                io.tima.feature.group.VoiceStrip(
                    title = vst.title, allowMute = vst.chat?.allowMute ?: true, mic = vst.mic,
                    onOpen = { vst.chat?.let { c -> where = Where.Voice(c.roomId, vst.title, c.communityId) } },
                    onMic = voice::mic, onLeave = voice::leave,
                    count = others.size + 1,
                )
            }
        } else {
            null
        }
    }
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
    val typeOf: (String, String) -> io.tima.domain.chat.EntityType = { kind, id ->
        when (kind) {
            "group" -> socialState.mine.firstOrNull { it.groupId == id }?.type
                ?: io.tima.domain.chat.EntityType(io.tima.domain.chat.EntityKind.Group, io.tima.domain.chat.EntityReach.Public)
            "channel" -> socialState.channels.firstOrNull { it.channelId == id }?.type
                ?: io.tima.domain.chat.EntityType(io.tima.domain.chat.EntityKind.Channel, io.tima.domain.chat.EntityReach.Public)
            else -> io.tima.domain.chat.EntityType(io.tima.domain.chat.EntityKind.Community, io.tima.domain.chat.EntityReach.Public)
        }
    }
    // Внутри ли я: участник группы, подписчик канала или сообщества.
    val insideOf: (String, String) -> Boolean = { kind, id ->
        when (kind) {
            "group" -> socialState.mine.any { it.groupId == id }
            "community" -> socialState.communities.any { it.communityId == id }
            else -> socialState.channels.any { it.channelId == id }
        }
    }
    // «Показывать участников» (СЦ19) — «вид:номер» → включено; спрашивается при входе на страницу.
    val showMembersOf = remember { androidx.compose.runtime.mutableStateMapOf<String, Boolean>() }
    // Запрос «Найти» — «вид:номер» → строка; живёт, пока живо приложение: вернулся из найденного — запрос на месте
    // (живьём 278: поле опустевало).
    val findQueries = remember { androidx.compose.runtime.mutableStateMapOf<String, String>() }
    val pageTabBar: @Composable (String, String, String, io.tima.feature.group.PageTab) -> Unit = { kind, id, title, now ->
        LaunchedEffect(kind, id) {
            val k = io.tima.domain.chat.EntityKind.fromWire(kind) ?: io.tima.domain.chat.EntityKind.Group
            network.invites.showMembers(k, listOf(id))[id]?.let { showMembersOf["$kind:$id"] = it }
        }
        io.tima.feature.group.EntityTabsBar(
            // «Участники» («Подписчики» у канала и сообщества): команде всегда, участнику — по «Показывать участников»
            // (СЦ19); «Содержимое» — кто внутри группы или канала (СЦ20).
            tabs = io.tima.feature.group.pageTabs(
                roleOf(kind, id),
                hasMembers = true,
                showMembers = insideOf(kind, id) && showMembersOf["$kind:$id"] == true,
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
    val levelsShown = remember { androidx.compose.runtime.mutableStateMapOf<String, Boolean>() }
    // Раздел каталога у канала и сообщества (ПЛАН-(ВС) 15) — «вид:номер» → раздел; у группы раздел в базе переписки.
    val entitySections = remember { androidx.compose.runtime.mutableStateMapOf<String, String>() }
    LaunchedEffect(environment) {
        environment.settings.all().collect { saved ->
            for ((k, v) in saved) if (k.startsWith(ENTITY_SECTION)) entitySections[k.removePrefix(ENTITY_SECTION)] = v
        }
    }
    val moveEntityTo: (String, String) -> Unit = { key, section ->
        entitySections[key] = section
        scope.launch { runCatching { environment.settings.put(ENTITY_SECTION + key, section) } }
    }
    LaunchedEffect(environment) {
        val saved = runCatching { environment.settings.all().first() }.getOrDefault(emptyMap())
        for ((k, v) in saved) if (k.startsWith(PAGE_LEVELS)) levelsShown[k.removePrefix(PAGE_LEVELS)] = v == "1"
    }
    // Аватары сущностей (СЦ5) — одним запросом на вид при входе в Социум и после смены.
    var avatarsTick by remember { mutableStateOf(0) }
    var entityAvatars by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var entityAbouts by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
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
                muted = "community:$id" in mutedAll,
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
    // Отметки и «печатает» для списка «Чаты» (ПЛАН-(ОП)); секунды — чтобы «печатает» гасло само.
    val liveReceipts by (assembled.liveStates?.receipts ?: remember { kotlinx.coroutines.flow.MutableStateFlow(emptyMap<String, io.tima.feature.chat.ChatReceipt>()) }).collectAsState()
    val liveTyping by (assembled.liveStates?.typing ?: remember { kotlinx.coroutines.flow.MutableStateFlow(emptyMap<String, Long>()) }).collectAsState()
    var liveTick by remember { mutableStateOf(msNow()) }
    LaunchedEffect(liveTyping) {
        liveTick = msNow()
        while (liveTyping.values.any { it > liveTick }) {
            kotlinx.coroutines.delay(1_000)
            liveTick = msNow()
        }
    }

    // Короткое слово во вкладке «Звонки»: «Чат удалён», «Звонок сейчас не идёт» — и гаснет.
    var callsNote by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(callsNote) {
        if (callsNote != null) {
            kotlinx.coroutines.delay(CALLS_NOTE_MS)
            callsNote = null
        }
    }

    val personOfChat: (ChatSummary) -> ChatPerson? = { chat ->
        chat.peerId?.takeIf { chat.kind == ChatKind.Personal }?.let { id ->
            people.want(listOf(id))
            val entry = entryOfChat(chat)
            (peopleCards[id] ?: ChatPerson()).withBookName(entry?.name, entry?.phone)
        }
    }
    // ── ГРУППА ЗВОНКА: СОЗДАТЕЛЬ ─────────────────────────────────────────────
    //
    // Заказчик 2026-10-02: имя человека (не ник), создавшего групповой звонок, — отдельной
    // строкой в окне звонка, в списках «Чаты» и «Группы», в шапке переписки; его аватар — с
    // «ГЗ» поверх. Создатель временной группы звонка — её владелец.
    // Владелец — из сверки групп при запуске; окно «Социум» знает его тоже, но загружается
    // только при открытии, и до того строки «кто создал» не было (проверка 2026-10-02).
    val callOwners by assembled.callOwners.collectAsState()
    // ДУ6: с номера начали заново (событие или проверка при запуске); заявки в группы.
    // Аттестация ключа телефона (ДУ8, Р22): один раз на установку — сервер в режиме «записывать»
    // видит, какие телефоны и прошивки проходят. Выключенный сервер ответит «пусто», и это не беда.
    // Вторая дорога — требование сервера у этого телефона (ПЛАН-(ЗБ)-ЗАЩИТЫ-ОТ-БОТОВ ЗБ1): под ним
    // сервер отказывает во всём, кроме аттестации, и отметка «уже аттестован» тогда не в счёт.
    val attestKey = "trust.attested.v2"
    suspend fun attestNow(at: DeviceAttester, why: String) {
        val token = network.directory.identityChallenge() ?: return
        val identity = deviceIdentityFrom(deviceSecret)
        val signed = io.tima.core.encryption.DeviceTrustCheck.deviceCertBytes(identity.encryptionPublic, identity.signingPublic)
        val proof = runCatching { at.attest(token, signed) }
            .onFailure { Journal.trouble(LogCode.DEVICE_TRUST, "аттестация не сделалась", "причина" to (it.message ?: "?"), "зачем" to why) }
            .getOrNull() ?: return
        val state = network.keys.sendAttestation(token, proof.chain, proof.signature)
        Journal.note(LogCode.DEVICE_TRUST, "аттестация отправлена", "итог" to (state ?: "не дошла"), "сертификатов" to proof.chain.size, "зачем" to why)
        // Отметка — только когда сервер её принял: не дошла или не прошла — повторим при запуске.
        if (state == "verified") runCatching { environment.settings.put(attestKey, "1") }
    }
    LaunchedEffect(assembled.session.userId, attester) {
        val at = attester ?: return@LaunchedEffect
        // v2: прежняя отметка ставилась и при неудаче — Honor тогда не прошёл из-за строгого
        // разбора сертификата на сервере, и повторять было некому.
        if (runCatching { environment.settings.all().first()[attestKey] }.getOrNull() != null) return@LaunchedEffect
        attestNow(at, "установка")
    }
    LaunchedEffect(assembled.session.userId, attester) {
        // Требований бывает очередь — на каждый отказанный запрос; проверка одна на пачку и не
        // чаще раза в полминуты: сама она секунды, а повторять её на каждом отказе — петля.
        var last = 0L
        io.tima.core.network.AttestationDemand.raised.collect { count ->
            if (count == 0L) return@collect
            val at = attester
            if (at == null) {
                // ПК: аттестации нет вовсе — требование к нему означает остановку, сказать один раз.
                if (last == 0L) Journal.trouble(LogCode.DEVICE_TRUST, "сервер требует аттестацию, а на этом устройстве её нет")
                last = 1L
                return@collect
            }
            val now = msNow()
            if (now - last < ATTEST_AGAIN_MS) return@collect
            last = now
            Journal.note(LogCode.DEVICE_TRUST, "сервер требует аттестацию телефона — прохожу")
            attestNow(at, "требование сервера")
        }
    }

    // Двойники из-за округлённого номера сообщения (сервер до 2026-10-02) — убрать один раз.
    LaunchedEffect(assembled.session.userId) {
        val key = "repair.rounded.v1"
        if (runCatching { environment.settings.all().first()[key] }.getOrNull() != null) return@LaunchedEffect
        val dropped = runCatching { io.tima.core.database.SqlMessageRepair(environment.db).dropRoundedTwins() }.getOrNull() ?: return@LaunchedEffect
        Journal.note(LogCode.DEVICE_TRUST, "двойники из-за округлённого номера убраны", "строк" to dropped)
        runCatching { environment.settings.put(key, "1") }
    }

    // Свои сообщения второй строкой (беда 2026-10-21, открытая группа «зашли, забрали») — убрать один раз.
    LaunchedEffect(assembled.session.userId) {
        val key = "repair.echo.v1"
        if (runCatching { environment.settings.all().first()[key] }.getOrNull() != null) return@LaunchedEffect
        val dropped = runCatching { io.tima.core.database.SqlMessageRepair(environment.db).dropOwnEchoes() }.getOrNull() ?: return@LaunchedEffect
        Journal.note(LogCode.DEVICE_TRUST, "свои двойники убраны", "строк" to dropped)
        runCatching { environment.settings.put(key, "1") }
    }

    // Ключи уже прочитанного — на устройство, один раз после обновления (план КК, КК9): до него ключи
    // сообщений не хранились, и стирание доставленных обёрток (КК10) унесло бы последний их источник.
    LaunchedEffect(assembled.session.userId) {
        val key = "keys.harvested.v1"
        if (runCatching { environment.settings.all().first()[key] }.getOrNull() != null) return@LaunchedEffect
        kotlinx.coroutines.delay(30_000L)
        while (true) {
            if (runCatching { assembled.receiver.harvestMessageKeys() }.getOrNull() != null) break
            kotlinx.coroutines.delay(15 * 60_000L)
        }
        runCatching { environment.settings.put(key, "1") }
    }

    // Недоступное и непроверенное — разобрать заново при запуске (план КК, КК2, КК13). Поводы повтора — ключи
    // группы и «недостающих нет» — у застрявшего до обновления не наступают: просьба о ключах раз в сутки на
    // переписку, и нажатие на «Не расшифровано» в эти сутки ничего не будит (Redmi, «gruppa», 231).
    LaunchedEffect(assembled.session.userId) {
        kotlinx.coroutines.delay(20_000L)
        runCatching { assembled.receiver.reopenUnreadable() }
    }

    // Секрет копии на телефоне стирается (план КК, КК11), когда ключ копии запомнен (КК8) и ключи прочитанного
    // собраны (КК9): копия открывается только фразой, QR-передача — из своих ключей.
    LaunchedEffect(assembled.session.userId) {
        val copy = assembled.keyCopy ?: return@LaunchedEffect
        kotlinx.coroutines.delay(90_000L)
        while (true) {
            val harvested = runCatching { environment.settings.all().first()["keys.harvested.v1"] }.getOrNull() != null
            if (runCatching { copy.dropStoredSecret(harvested) }.getOrDefault(false)) break
            kotlinx.coroutines.delay(15 * 60_000L)
        }
    }

    // Переписки «с собой», заведённые своим сообщением с другого устройства (отчёт X63M,
    // 2026-10-23), — собеседника по списку сервера. Без отметки: нечего чинить — сеть не трогается.
    LaunchedEffect(assembled.session.userId) {
        runCatching { assembled.receiver.repairSelfPeers() }
    }

    // История личных переписок (ИУ1, ИУ3): своё устройство передало — забрать; при первом
    // запуске — строки всех своих переписок и всё, что уже можно прочесть.
    LaunchedEffect(assembled.session.userId) {
        assembled.historyReady.collect { chat -> runCatching { assembled.receiver.pullHistory(chat, null) } }
    }
    LaunchedEffect(assembled.session.userId) {
        val key = "history.swept.v1"
        // История групп (ИУ3) — своей отметкой: устройства, прошедшие личную сверку до неё,
        // свежими уже не считаются и групп не забирают.
        val groupsKey = "history.groups.swept.v1"
        // «Свежее» решается один раз, до первой забранной страницы, и запоминается: после
        // личной истории переписки на устройстве уже есть, и второй раз решить было бы не по
        // чему. Не удалось забрать группы — попытка повторится при следующем запуске.
        val groupsPending = "history.groups.pending.v1"
        // Фраза, введённая при входе или выданная новому аккаунту, — копии ключей: вывести пару,
        // опубликовать открытый ключ, на телефоне сохранить секрет (модель Matrix, М1, Р46).
        KeyCopyPhrase.take()?.let { words -> runCatching { assembled.keyCopy?.onPhrase(words) } }
        // М6 (Р55): новая личность после перерегистрации — копию прежней в свою, прежнюю — в свои.
        PriorCopyPhrase.take()?.let { oldWords ->
            val prior = runCatching { network.directory.reregState() }.getOrNull()
                ?.takeIf { it.active && it.role == "new" }?.oldUserId?.takeIf { it.isNotBlank() }
            if (prior != null) {
                environment.priorIdentities.add(prior)
                val adopted = runCatching { assembled.keyCopy?.adoptPrior(oldWords, prior) }.getOrNull()
                Journal.note(LogCode.DEVICE_TRUST, "перенос копии прежней личности", "исход" to (adopted?.name ?: "сбой"))
            }
        }
        val marks = runCatching { environment.settings.all().first() }.getOrNull() ?: return@LaunchedEffect
        if (marks[key] == null) {
            // Только на свежем устройстве — без единой личной переписки. На работающем сверка
            // вернула бы в переписку то, что человек у себя удалил: сервер этого не знает.
            val fresh = runCatching { io.tima.core.database.SqlChatRehome(environment.db).personalPeers().isEmpty() }.getOrDefault(false)
            if (!fresh) {
                runCatching { environment.settings.put(key, "1") }
                runCatching { environment.settings.put(groupsKey, "1") }
                return@LaunchedEffect
            }
            runCatching { environment.settings.put(groupsPending, "1") }
            // Сначала копия ключей (М3): она даёт всё за срок хранения и ключи групп; передача и
            // обёртки за 90 дней — следом, на случай если копии нет.
            assembled.keyCopy?.copyIdentity()?.let { copy ->
                val fromCopy = runCatching { assembled.receiver.pullFromCopy(copy) }.getOrNull()
                Journal.note(LogCode.DEVICE_TRUST, "история из копии при первом запуске", "новых" to (fromCopy ?: -1))
            }
            val added = runCatching { assembled.receiver.pullAllHistory() }.getOrNull() ?: return@LaunchedEffect
            Journal.note(LogCode.DEVICE_TRUST, "история при первом запуске забрана", "новых" to added)
            runCatching { environment.settings.put(key, "1") }
        } else if (marks[groupsKey] == null && marks[groupsPending] == null) {
            runCatching { environment.settings.put(groupsKey, "1") }
            return@LaunchedEffect
        }
        if (marks[groupsKey] != null) return@LaunchedEffect
        val groupsAdded = runCatching { assembled.receiver.pullAllGroupHistory() }.getOrNull() ?: return@LaunchedEffect
        Journal.note(LogCode.DEVICE_TRUST, "история групп при первом запуске забрана", "новых" to groupsAdded)
        runCatching { environment.settings.put(groupsKey, "1") }
    }

    // Копия ключей заведена (этим устройством раньше или другим) — дозалить в неё то, что здесь
    // уже есть, один раз на эпоху (Р44). Позже сверки истории: свежее устройство сначала
    // поднимает своё из копии. Не вышло — повтор через пятнадцать минут.
    LaunchedEffect(assembled.session.userId) {
        val copy = assembled.keyCopy ?: return@LaunchedEffect
        kotlinx.coroutines.delay(60_000L)
        while (runCatching { copy.backfillOnce() }.getOrDefault(false).not()) kotlinx.coroutines.delay(15 * 60_000L)
    }

    // Один человек — одна переписка (ДУ6, Р26): при запуске и раз в пять минут — пока окно на
    // экране. Свёрнутое приложение не сверяет: композиция живёт и в фоне, и цикл будил телефон
    // каждые пять минут впустую (заказчик 2026-10-06, батарея). Вернулись позже — сверка сразу.
    LaunchedEffect(assembled.session.userId) {
        val chain = IdentityChain(environment, network.directory, assembled.session.userId, ::msNow)
        while (true) {
            assembled.notices.shown.first { it }
            runCatching { chain.refresh() }
            kotlinx.coroutines.delay(5 * 60_000L)
        }
    }
    val identityReplaced by assembled.identityReplaced.collectAsState()
    val deviceAdded by assembled.deviceAdded.collectAsState()
    val reregEvent by assembled.rereg.collectAsState()
    // Р54: идёт перерегистрация, а это прежняя личность (С) — собеседники пишут новому ключу,
    // и в личной переписке С предупреждается, что ответ придёт не ей. Узнаём при запуске и на
    // каждом событии перерегистрации.
    var reregOld by remember { mutableStateOf(false) }
    LaunchedEffect(assembled.session.userId, reregEvent) {
        reregOld = runCatching { network.directory.reregState() }.getOrNull()?.let { it.active && it.role == "old" } == true
    }
    // Это устройство не заверено, а сервер в «требовать» (отчёт QMTG, заказчик 2026-10-06):
    // собеседники его не видят, и человек узнаёт об этом событием с кнопкой, как о разрешениях.
    // Узнаём при запуске и по выходе из настроек — там его и заверяют. Сеть не ответила —
    // «не знаю», и событие не показывается.
    var uncertified by remember { mutableStateOf<Boolean?>(null) }
    val inSettings = where is Where.Settings
    LaunchedEffect(assembled.session.userId, inSettings) {
        if (inSettings) return@LaunchedEffect
        val own = (assembled.identity ?: deviceIdentityFrom(deviceSecret)).signingPublic
        val answer = runCatching { network.keys.devicesOf(assembled.session.userId) }.getOrNull()
        if (answer is io.tima.core.network.DeviceKeysResult.Devices) uncertified = OwnDeviceTrust.needsCertify(answer, own)
    }
    val identityClaims by assembled.identityClaims.collectAsState()
    LaunchedEffect(assembled.session.userId) {
        val me = assembled.session.userId
        val status = runCatching { network.directory.identities(listOf(me)) }.getOrNull()?.get(me)
        if (status != null && !status.current && !status.cancelled) assembled.identityReplaced.value = true
    }
    val callOwnerOf: (String) -> String? = { groupId ->
        groupId.takeIf { it in callGroupsTtl }?.let { gid ->
            callOwners[gid] ?: socialState.mine.firstOrNull { it.groupId == gid }?.ownerId?.ifBlank { null }
        }
    }
    // Имя человека: из книги, иначе из его карточки; ник — только если имени нет вовсе.
    val creatorNameOf: (String) -> String? = { id ->
        people.want(listOf(id))
        val card = peopleCards[id]
        bookStateForChats.all.firstOrNull { it.userId == id }?.name?.takeIf { it.isNotBlank() }
            ?: card?.name?.takeIf { it.isNotBlank() }
            ?: io.tima.domain.chat.selfName(card?.userName)
            ?: card?.nick?.takeIf { it.isNotBlank() }?.let { "@$it" }
    }
    val creatorFaceOf: (String) -> String? = { id -> people.picture(id) }
    val callCreatorName: (String) -> String? = { groupId -> callOwnerOf(groupId)?.let(creatorNameOf) }
    val callCreatorFace: (String) -> String? = { groupId -> callOwnerOf(groupId)?.let(creatorFaceOf) }
    val callGroupOf: (ChatSummary) -> io.tima.feature.chat.CallGroupLook? = { chat ->
        if (chat.kind == ChatKind.Group && chat.chatId in callGroupsTtl) {
            io.tima.feature.chat.CallGroupLook(callCreatorName(chat.chatId), callCreatorFace(chat.chatId))
        } else {
            null
        }
    }
    // Аватар — номером файла: грузит и подгоняет под место загрузчик (ПЛАН-(ЗК) ЗК4).
    val faceOfChat: (ChatSummary) -> String? = { chat ->
        chat.peerId?.takeIf { chat.kind == ChatKind.Personal }?.let { id -> people.picture(id) }
    }
    // Строка «Чатов».
    // Янтарная цифра раздела — сколько людей раздела написали новое. Считается по личным
    // перепискам с новым **в журнале уведомлений** — том же, что у строк, вкладки и значка
    // приложения (ЖУ2). До 2026-10-05 считалось по `unread` базы, а в нём навсегда оставались
    // не открывшиеся сообщения: у раздела стояло 3, у строк и на значке — ничего (заказчик, Г).
    val newInSection: (String) -> Int = { key ->
        val id = if (key == COMMON_SECTION) "" else key
        val everyone = key.isEmpty() || key == ALL_SECTION
        listState.personal.count { chat -> noticeCounts.chat(chat.chatId, null) > 0 && (everyone || sectionOfChat(chat) == id) }
    }
    // Полоса разделов у личных переписок (Р4) — тем же сбором, что книга и сообщества:
    // все заведённые разделы, «Всё» и «Общий». До 2026-09-19 здесь стояло своё правило —
    // «только разделы, где есть переписка», — и заведённый раздел на полосе не появлялся.
    // Слова читаются ДО `remember`, а не внутри: внутри композиции нет, и `Tima.words`
    // там недоступен. Раньше вместо этого звался глобал `CurrentWords` — и, кроме
    // нарушения правила «глобал читается только в умолчании ссылки», это молча ломало
    // смену языка: словарь не был ключом, и полоса разделов оставалась на прежнем языке
    // до следующей пересборки по другой причине.
    val bookWords = Tima.words.book
    val chatSections: List<SectionTab> = remember(
        bookStateForChats.sections,
        bookStateForChats.common,
        listState.chats,
        bookWords,
    ) {
        sectionTabs(bookStateForChats.sections, bookStateForChats.common, bookWords)
    }
    val bookState by book.state.collectAsState()
    val newState by new.state.collectAsState()

    // Переписка начата — открываем её. Один и тот же признак ведёт и к открытию, и к
    // закрытию подокна: иначе они однажды разойдутся.
    LaunchedEffect(newState.started) {
        val chatId = newState.started ?: return@LaunchedEffect
        where = Where.Chat(chatId, newState.number)
        new.reset()
    }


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

    // Фоновые циклы — в своём файле: это политика времени, а не навигация.
    //
    // Очередь убыла — сообщение ушло, сеть поднята: копия аккаунта уходит в тот же момент,
    // если в ней есть неотданное (ЖУ9). Иначе — в конце сессии.
    var pendingBefore by remember { mutableStateOf(-1) }
    if (!readOnly) BackgroundLoops(assembled, platform, changeSign = listState, onPending = { howMany ->
        if (pendingBefore > howMany) accountCopy.sessionEnded()
        pendingBefore = howMany
        onPending(howMany)
    })

    /**
     * Начать звонок откуда угодно — из шапки переписки, из книги, с личной страницы.
     *
     * **Одно место, а не три копии.** Звонок — это три шага подряд: позвать `CallHost`,
     * перейти в окно 0 и **закрыть подокно**. Забытый третий шаг и был бедой первого
     * живого звонка (ЗВ1): звонок шёл под открытой перепиской, и его не было видно.
     * Три копии этой тройки разошлись бы на первой же правке.
     */
    val callPerson: (String, String, Boolean) -> Unit = { peerId, name, video ->
        callHost.start(peerId, name, video)
        showCall()
    }

    // Свайп по средней зоне ведёт к соседнему окну в порядке переключателя, и ряд
    // **замкнут в кольцо**: с последнего окна свайп ведёт на первое и обратно.
    //
    // ── ЭТО ОБРАТНОЕ ПРЕЖНЕМУ РЕШЕНИЮ, И ВОТ ПОЧЕМУ ─────────────────────────
    //
    // Здесь стояло «края не заворачиваются: человек, дойдя до края, видит, что край
    // есть». Довод был не пустой, но его перевесило то, что временные окна стоят по
    // разным концам ряда: звонок первым, стенд последним. Без кольца из окна звонка до
    // стенда пять свайпов — ровно в тот момент, когда нужен один (заказчик 2026-09-21).
    //
    // Кольцо при этом ничего не прячет: переключатель окон показывает весь ряд целиком,
    // и где он кончается, видно там.
    // ── ПЕСОЧНЫЕ ЧАСЫ ПРИ СМЕНЕ ОКНА (ПЛАН-(БС) Э4, заказчик 2026-10-08) ─────
    //
    // Окно строится с нуля, и на слабом телефоне кадр перехода долгий: экран стоял, человек
    // свайпал ещё раз и проскакивал дальше. Теперь переход — в два кадра: первым рисуются
    // часы поверх прежнего окна, вторым строится новое. Часы снимаются, когда новое окно
    // нарисовано. После быстрого перехода часов нет — окно меняется сразу, без лишнего кадра.
    //
    // Ожидаемое окно корень **не читает** — ни в теле, ни ключом эффекта: иначе показ и снятие
    // часов перестраивали бы весь корень, а это ровно та работа, которую часы прикрывают
    // (Redmi 2026-10-09: два лишних кадра по 140 мс на переход). Читает его только слой часов.
    val windowAwaited = remember { mutableStateOf<Window?>(null) }
    val switchClock = remember { WindowSwitchClock() }
    // Вход в окно — способом (ПЛАН-(МП) М3): свайп — в точку окна, переключатель — в начальное положение, то есть
    // цепочка окна пустеет и вкладка — первая. Способ ждущего перехода — рядом с ним, не состоянием: часы его не читают.
    val awaitedBy = remember { arrayOf(Via.Switcher) }
    val arriveAt: (Window, Via) -> Unit = { target, by ->
        if (navigator.enter(target, by) == Arrive.Start && (by == Via.Switcher || by == Via.Panel)) windowTabs.reset(target)
    }
    val goToWindow: (Window, Via) -> Unit = { target, by ->
        when {
            target == window -> arriveAt(target, by)
            switchClock.needed -> {
                awaitedBy[0] = by
                windowAwaited.value = target
            }
            else -> {
                switchClock.started()
                arriveAt(target, by)
            }
        }
    }
    LaunchedEffect(Unit) {
        snapshotFlow { windowAwaited.value }.collect { target ->
            if (target == null) return@collect
            withFrameNanos { } // кадр с часами нарисован
            switchClock.started()
            arriveAt(target, awaitedBy[0])
        }
    }
    LaunchedEffect(window) {
        withFrameNanos { } // новое окно нарисовано
        switchClock.finished()?.let { ms -> Journal.note(LogCode.SCREEN_OPEN, "окно построено", "окно" to window.name, "мс" to ms) }
        windowAwaited.value = null
    }

    val switchWindow: (InSide) -> Unit = { where_ ->
        // По показанным окнам, а не по перечню: окно 0 есть только во время звонка, и
        // свайпом в него попадать, когда его нет в переключателе, было бы странно.
        val order = Window.shown(callHost.active, benchState.on)
        val at = order.indexOf(window)
        if (at >= 0) {
            // Прибавляем размер до остатка: у отрицательного числа остаток в Kotlin
            // отрицателен, и свайп с первого окна ушёл бы в -1, то есть никуда.
            val step = if (where_ == InSide.Next) 1 else -1
            Journal.note(LogCode.SCREEN_OPEN, "swipe", "из" to window.name, "куда" to where_.name)
            goToWindow(order[(at + step + order.size) % order.size], Via.Swipe)
        }
    }

    // Пара меток для сценариев (ПЛАН-(МО)-МЕТОК-ОКОН): место считается здесь, подокно — в каждой
    // ветке ниже, у которой свой `return`: такое подокно подменяет весь экран, и места под ним
    // в дереве нет. Место в паре — то, куда вернёмся, закрыв подокно.
    val place = placeCode(window, where, callHost) { w ->
        when (w) {
            Window.Phone -> phoneTab
            Window.Social -> socialTab
            Window.Media -> windowTabs.state(Window.Media, WindowTab.Common).value
            Window.Activity -> windowTabs.state(Window.Activity, WindowTab.Answers).value
            Window.Page -> windowTabs.state(Window.Page, WindowTab.Feed).value
            else -> null
        }
    }
    val innerPopups = remember { InnerPopups() }

    // Переключатель окон лежит ПОВЕРХ стана, а не внутри колонки: он перекрывает
    // всё окно, включая главную область, и затемняет то, из чего его открыли.
    inviting?.let { person ->
        InviteScreen(
            person = person,
            // Текст один на все три способа: разница только в том, чем его понесут.
            onSms = { invite.sms(person.phone, INVITE_TEXT); inviting = null },
            onCall = { invite.call(person.phone); inviting = null },
            onShare = { invite.share(INVITE_TEXT); inviting = null },
            onClose = { inviting = null },
        )
        ScreenMarks(place, PopupCode.INVITE)
        return
    }

    if (newContact) {
        // Лицо найденного качается по требованию, как у страницы человека.
        NewContactScreen(
            state = contactsState,
            onPhone = contacts::changedPhone,
            onPhoneLeft = contacts::leftPhone,
            onCountryCode = contacts::changedCountryCode,
            onName = contacts::changedName,
            onSection = contacts::changedSection,
            // Закрытие — сохранили или ушли — чистит форму: иначе следующее открытие
            // показывало прошлого человека и работало как правка (заказчик 2026-09-26).
            // «В контакты» из «Написать» и «Позвонить» подокно не закрывает: дальше — само действие.
            onSave = {
                if (findPurpose == io.tima.feature.chat.FindPurpose.Contact) contacts.save { contacts.reset(); newContact = false } else contacts.save { }
            },
            onBack = { contacts.reset(); newContact = false },
            purpose = findPurpose,
            // Найденному — переписка: есть — открыть, нет — завести (заказчик 2026-10-24, 5а#). В книгу не кладём.
            onWrite = { userId ->
                val entry = bookState.all.firstOrNull { it.userId == userId }
                val name = (entry?.let(personOfBook) ?: contactsState.foundPerson)?.line(bookState.view.look(), io.tima.feature.chat.PERSON_FIRST_LINE)
                val phone = entry?.phone ?: contactsState.normalized
                contacts.reset()
                newContact = false
                where = Where.Chat(openPersonalChat(userId, name, phone, "написать"), name)
            },
            onCall = if (callHost.possible) ({ userId, way ->
                val entry = bookState.all.firstOrNull { it.userId == userId }
                val name = (entry?.let(personOfBook) ?: contactsState.foundPerson)?.line(bookState.view.look(), io.tima.feature.chat.PERSON_FIRST_LINE).orEmpty()
                contacts.reset()
                newContact = false
                when (way) {
                    io.tima.feature.chat.CallWay.Audio -> callPerson(userId, name, false)
                    io.tima.feature.chat.CallWay.Video -> callPerson(userId, name, true)
                    // Групповой — настройка, где он уже отмечен (ГЗ7), как со страницы человека.
                    io.tima.feature.chat.CallWay.Group -> groupDesk.fromPerson(userId)
                }
            }) else null,
            onOpenPerson = { userId ->
                contacts.reset()
                newContact = false
                where = Where.Person(userId)
            },
            onBy = contacts::chooseBy,
            face = contactsState.foundUserId?.let { people.picture(it) },
            // Завести раздел прямо из подокна контакта: человек уже набрал его имя, и
            // отсылать его за тем же именем в другое место значит набрать дважды.
            onCreateSection = contacts::createTypedSection,
            onNick = contacts::changedNick,
            onFindNick = contacts::searchNick,
            onPickNick = contacts::pickNick,
        )
        ScreenMarks(
            place,
            when (findPurpose) {
                io.tima.feature.chat.FindPurpose.Contact -> PopupCode.CONTACT_NEW
                io.tima.feature.chat.FindPurpose.Write -> PopupCode.FIND_WRITE
                io.tima.feature.chat.FindPurpose.Call -> PopupCode.FIND_CALL
            },
        )
        return
    }

    // Имя «Общего» — заранее и вне обработчиков: словарь читается композицией, а
    // перестановка разделов происходит в обычном обработчике нажатия.
    val commonName = Tima.words.book.commonSection

    if (sectionsScreen) {
        SectionsScreen(
            sections = bookState.sections,
            countOf = bookState::countIn,
            onAdd = book::addSection,
            onRename = book::renameSection,
            // Имя «Общего» уходит в store: если строки у него ещё нет, её заводят
            // при перестановке — переставить можно только записанное.
            onMove = { id, up -> book.moveSection(id, up, commonName = commonName) },
            onRemove = book::removeSection,
            onBack = { sectionsScreen = false },
            common = bookState.common,
            onRenameCommon = book::renameCommon,
        )
        ScreenMarks(place, PopupCode.SECTIONS)
        return
    }

    // Управление набором сообществ — тот же экран, что у книги, другой набор.
    if (communitySectionsScreen) {
        val shelves = environment.communitySections
        SectionsScreen(
            sections = communityShelves,
            // «Общий» приходит своим ключом, а у групп он — ПУСТОЙ раздел: переводим.
            countOf = { key ->
                val id = if (key == COMMON_SECTION) "" else key
                listState.groups.count { it.sectionId == id }
            },
            onAdd = { name, icon -> scope.launch { shelves.add(name.trim(), icon) } },
            onRename = { id, name, icon -> scope.launch { shelves.rename(id, name.trim(), icon) } },
            onMove = { id, up ->
                // Ровно как у книги (`BookStore.moveSection`): «Общий» стоит в общем
                // порядке, места проставляются всему списку заново, а его строка заводится
                // только если после перестановки он перестал быть последним.
                val list = orderedSections(communityShelves, communityCommon, commonName)
                val at = list.indexOfFirst { it.id == id }
                val to = if (up) at - 1 else at + 1
                if (at >= 0 && to in list.indices) {
                    val moved = list.toMutableList().apply { add(to, removeAt(at)) }
                    scope.launch {
                        if (communityCommon == null && moved.last().id != COMMON_SECTION) {
                            shelves.setCommon(commonName, 0)
                        }
                        moved.forEachIndexed { place, section -> shelves.place(section.id, place) }
                    }
                }
            },
            onRemove = { id ->
                scope.launch { shelves.remove(id) }
                if (catalogSection == id) catalogSection = ""
            },
            onBack = { communitySectionsScreen = false },
            // Набор про сообщества: на полках группы, а не люди, и слова экрана — их.
            forPeople = false,
            common = communityCommon,
            onRenameCommon = { name, icon -> scope.launch { shelves.setCommon(name.trim(), icon) } },
        )
        ScreenMarks(place, PopupCode.COMMUNITY_SECTIONS)
        return
    }

    if (communityViewSheet) {
        BookViewSheet(
            view = communityView,
            onChange = { changed ->
                communityView = changed
                scope.launch { changed.save(environment.settings, BookView.COMMUNITY) }
            },
            onClose = { communityViewSheet = false },
            onSections = {
                communityViewSheet = false
                communitySectionsScreen = true
            },
            forPeople = false,
            withList = true,
        )
        ScreenMarks(place, PopupCode.COMMUNITY_VIEW)
        return
    }

    // Сущности указателей (ПЛАН-(УК) УК3): сообщество, группа, личная переписка — имя и что это.
    val pointerWords = Tima.words.book
    val pointerEntities: List<io.tima.feature.chat.PointerEntity> = pointerList.groupBy { it.level }.map { (level, list) ->
        val id = level.substringAfter(':')
        when {
            level.startsWith("community:") -> io.tima.feature.chat.PointerEntity(
                level,
                socialState.communities.firstOrNull { it.communityId == id }?.title ?: pointerWords.pointerKindCommunity,
                pointerWords.pointerKindCommunity,
                null,
                list,
            )
            level.startsWith("group:") -> {
                val g = socialState.mine.firstOrNull { it.groupId == id }
                io.tima.feature.chat.PointerEntity(
                    level,
                    g?.title ?: listState.chats.firstOrNull { it.chatId == id }?.title ?: id.take(8),
                    if (g?.kind == io.tima.domain.chat.GroupKind.Public) pointerWords.pointerKindGroupOpen else pointerWords.pointerKindGroupClosed,
                    null,
                    list,
                )
            }
            else -> {
                val chat = listState.chats.firstOrNull { it.chatId == id }
                io.tima.feature.chat.PointerEntity(
                    level,
                    chat?.let { personOfChat(it)?.line(bookStateForChats.view.look(), PERSON_FIRST_LINE) ?: it.title } ?: id.take(8),
                    pointerWords.pointerKindChat,
                    chat?.let(faceOfChat),
                    list,
                )
            }
        }
    }.sortedByDescending { e -> e.pointers.maxOf { it.atMs } }
    // Подпись над сообщением указателя: автор; у сообщества — ещё и группа (ПЛАН-(УК) УК3).
    val pointerAuthorOf: (ChatLine) -> String? = { line ->
        val who = line.senderId?.let { peopleCards[it] }?.line(communityView.look(), PERSON_FIRST_LINE)
        val group = socialState.mine.firstOrNull { it.groupId == line.chatId }?.takeIf { it.communityId != null }?.title
        listOfNotNull(if (line.outgoing) null else who, group).joinToString(" · ").ifBlank { null }
    }
    val pointerLoading = pointerWords.pointerLoading
    val pointerUnavailable = pointerWords.pointerUnavailable
    val pointerLineOf: (io.tima.domain.chat.Pointer) -> ChatLine = { p ->
        p.asLine(pointerFound["${p.chatId}/${p.serverId}"], pointerLoading, pointerUnavailable)
    }
    // Найти сообщения указателей: база устройства, сохранённая копия, сервер (ПЛАН-(УК) УК1).
    val lookUpPointers: (List<io.tima.domain.chat.Pointer>) -> Unit = { wanted ->
        for (p in wanted) {
            val key = "${p.chatId}/${p.serverId}"
            val known = pointerFound[key]
            if (known != null && known !is io.tima.domain.chat.FoundMessage.Offline) continue
            scope.launch {
                val kind = if (p.level.startsWith(io.tima.domain.chat.MessagePicks.PERSONAL)) "personal" else "group"
                val found = runCatching { assembled.receiver.pointerFinder.find(kind, p.chatId, p.serverId) }
                    .getOrDefault(io.tima.domain.chat.FoundMessage.Offline)
                pointerFound[key] = found
            }
        }
    }
    // Переход по указателю: в буфер сущности — «из Указателей» и «куда» (ПЛАН-(БП)), переписку — открыть.
    val openPointer: (io.tima.domain.chat.Pointer) -> Unit = { p ->
        pointerLast = p
        jumpBuffers?.let { buffers ->
            buffers.of(p.level).jumped(
                io.tima.domain.chat.JumpPoint("", 0, io.tima.domain.chat.JumpKind.POINTERS),
                io.tima.domain.chat.JumpPoint(p.chatId, p.serverId, io.tima.domain.chat.JumpKind.TO),
            )
            buffers.save(p.level)
        }
        Journal.note(LogCode.JUMP, "из указателей", "буфер" to p.level.substringBefore(':'))
        pointerViewSheet = false
        navigator.open(Where.Chat(p.chatId, null, jumpTo = p.serverId), Via.Pointer)
    }

    if (pointerViewSheet) {
        BookViewSheet(
            view = pointerView,
            onChange = { changed ->
                pointerView = changed
                scope.launch { changed.save(environment.settings, BookView.POINTERS) }
            },
            onClose = { pointerViewSheet = false },
            onSections = {
                pointerViewSheet = false
                pointerSectionsScreen = true
            },
            forPeople = false,
            pointersLedger = { mod ->
                LaunchedEffect(pointerList) { lookUpPointers(pointerList) }
                io.tima.feature.chat.PointersLedgerPage(
                    entities = pointerEntities,
                    sections = pointerShelves,
                    common = pointerCommon,
                    lineOf = pointerLineOf,
                    onMove = { list, to -> scope.launch { environment.picks.moveTo(list, to) } },
                    onRemove = { list -> scope.launch { environment.picks.remove(list) } },
                    onJump = openPointer,
                    modifier = mod,
                    authorOf = pointerAuthorOf,
                )
            },
        )
        ScreenMarks(place, PopupCode.POINTER_VIEW)
        return
    }

    // Разделы указателей — тот же экран, третий набор (ПЛАН-(УК) УК2).
    if (pointerSectionsScreen) {
        val shelves = environment.pointerSections
        SectionsScreen(
            sections = pointerShelves,
            countOf = { key -> pointerList.count { it.sectionId.ifEmpty { COMMON_SECTION } == key } },
            onAdd = { name, icon -> scope.launch { shelves.add(name.trim(), icon) } },
            onRename = { id, name, icon -> scope.launch { shelves.rename(id, name.trim(), icon) } },
            onMove = { id, up ->
                val list = orderedSections(pointerShelves, pointerCommon, commonName)
                val at = list.indexOfFirst { it.id == id }
                val to = if (up) at - 1 else at + 1
                if (at >= 0 && to in list.indices) {
                    val moved = list.toMutableList().apply { add(to, removeAt(at)) }
                    scope.launch {
                        if (pointerCommon == null && moved.last().id != COMMON_SECTION) shelves.setCommon(commonName, 0)
                        moved.forEachIndexed { place, section -> shelves.place(section.id, place) }
                    }
                }
            },
            onRemove = { id ->
                scope.launch { shelves.remove(id) }
                if (pointerSection == id) pointerSection = ""
            },
            onBack = { pointerSectionsScreen = false },
            forPeople = false,
            forPointers = true,
            common = pointerCommon,
            onRenameCommon = { name, icon -> scope.launch { shelves.setCommon(name.trim(), icon) } },
        )
        ScreenMarks(place, PopupCode.POINTER_SECTIONS)
        return
    }

    // Выбор мелодии для выделенных в журнале контактов (ВЗ8) и выбранное сейчас — для
    // строки «♪ мелодия» у каждого.
    var ledgerSound by remember { mutableStateOf<List<BookEntry>?>(null) }
    var soundsNow by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    val silentWord = Tima.words.settings2.soundSilent
    LaunchedEffect(Unit) { environment.settings.all().collect { soundsNow = it } }
    if (bookView) {
        Box(Modifier.fillMaxSize()) {
        BookViewSheet(
            view = bookState.view,
            onChange = book::changedView,
            onClose = { bookView = false },
            onSections = {
                bookView = false
                sectionsScreen = true
            },
            // У журнала звонков разделов нет: предлагать их там значило бы обещать
            // несуществующее.
            withSections = phoneTab != WindowTab.Calls,
            // «Список» — строки и отступы «Чатов» (заказчик 2026-11-20).
            withList = true,
            // Списки — только у контактов: в журнале звонков книги нет, и вход в неё
            // оттуда вёл бы в чужое окно.
            everyone = if (phoneTab == WindowTab.Calls) emptyList() else bookState.everyone,
            onPickList = book::movedTo,
            personOf = personOfBook,
            // Журнал контактов (ВЗ8): раздел, список и своя мелодия — нескольким сразу.
            sections = bookState.sections,
            onPickSection = { ids, sectionId ->
                scope.launch { ids.forEach { environment.bookStorage.moveTo(it, sectionId) } }
            },
            soundTitleOf = { entry ->
                entry.userId?.let { uid -> soundsNow[SoundKeys.ringOf(uid)] }
                    ?.takeIf { it.isNotBlank() }
                    ?.let { soundTitle(soundChoiceOf(it), silentWord) }
            },
            onOpenPerson = { entry ->
                entry.userId?.let {
                    bookView = false
                    where = Where.Person(it)
                }
            },
            onSound = { chosen -> ledgerSound = chosen },
            faceOf = { entry -> entry.userId?.let { people.picture(it) } },
        )
        ledgerSound?.let { targets ->
            ContactSoundSheet(
                settings = environment.settings,
                targets = targets,
                onClose = { ledgerSound = null },
            )
        }
        }
        ScreenMarks(place, if (ledgerSound != null) PopupCode.CONTACT_SOUND else PopupCode.CONTACT_VIEW)
        return
    }

    // Вид группового — один на окно 0, область 3 ПК и настройку звонка; выбор сохраняется
    // и становится видом следующего звонка (заказчик 2026-10-01).
    val groupView = remember(assembled) { io.tima.feature.call.GroupView() }
    LaunchedEffect(groupView) {
        runCatching { environment.settings.all().first()[GROUP_VIEW_KEY] }.getOrNull()?.let { groupView.restore(it) }
        snapshotFlow { groupView.saved() }.collect { runCatching { environment.settings.put(GROUP_VIEW_KEY, it) } }
    }
    // Новый звонок — с первой страницы, ничего не развёрнуто, места наверху заново.
    LaunchedEffect(callHost.group?.groupId) {
        groupView.page = 0
        groupView.expanded = null
        groupView.choosing = false
        groupView.eventsOpen = false
        groupView.eventsSeenLast = null
    }
    // Окна группового звонка — поверх всего: настройка и журнал звонка (ГЗ5, ГЗ6).
    val groupNameOf: (String) -> String = { uid ->
        if (uid == session.userId) {
            peopleCards[uid]?.line(PersonLook.DEFAULT, PERSON_FIRST_LINE)?.takeIf { it.isNotBlank() } ?: wordsNow.groupCall.stateSelf
        } else {
            people.want(listOf(uid))
            bookState.everyone.firstOrNull { it.userId == uid }?.let { personOfBook(it).line(bookState.view.look(), PERSON_FIRST_LINE) }
                ?: peopleCards[uid]?.line(bookState.view.look(), PERSON_FIRST_LINE)
                ?: wordsNow.chat.nameless
        }
    }
    val groupFaceOf: (String) -> String? = { uid -> people.picture(uid) }
    if (GroupCallOverlays(
            desk = groupDesk,
            host = callHost,
            me = session.userId,
            nameOf = groupNameOf,
            faceOf = groupFaceOf,
            book = bookState.everyone.mapNotNull { e ->
                val uid = e.userId?.takeIf { it != session.userId } ?: return@mapNotNull null
                val name = personOfBook(e).line(bookState.view.look(), PERSON_FIRST_LINE) ?: e.name ?: e.phone
                io.tima.feature.chat.CallCandidate(uid, name, lettersOf(name), groupFaceOf(uid), e.sectionId)
            }.distinctBy { it.userId },
            sections = bookState.sections,
            view = bookState.view,
            onShowCall = { showCall() },
            onOpenChat = { groupId, title ->
                where = Where.Chat(groupId, title)
                groupDesk.trouble = null
            },
            groupView = groupView,
        )
    ) {
        ScreenMarks(place, if (groupDesk.ledger != null) PopupCode.CALL_LEDGER else PopupCode.CALL_SETUP)
        return
    }

    if (closeAsked && onExit != null) {
        CloseQuestionSheet(
            onClose = {
                closeAsked = false
                onExit()
            },
            onLeave = onLeave?.let { leave ->
                {
                    closeAsked = false
                    windowSwitcher = false
                    leave()
                }
            },
            onCancel = { closeAsked = false },
        )
        ScreenMarks(place, PopupCode.CLOSE_QUESTION)
        return
    }

    // Уход из аккаунта с непустой очередью — вопрос, а не сообщение (Д11). Оба ответа
    // законны: молча уйти значит соврать про «отправляется», молча ждать — задержать
    // того, кто спешит.
    val leaving = leavingTo
    if (leaving != null) {
        AccountLeavingSheet(
            howMany = unsent[session.userId] ?: 0,
            // «Подождать» ничего не запускает: отправка и так идёт, пока мы в аккаунте.
            // Обещать здесь «сейчас дошлём» значило бы обещать сеть.
            onWait = { leavingTo = null },
            onLeaveNow = {
                leavingTo = null
                windowSwitcher = false
                onSwitchAccount(leaving)
            },
            onClose = { leavingTo = null },
        )
        ScreenMarks(place, PopupCode.ACCOUNT_LEAVING)
        return
    }

    // ── ЖИВОЙ КАНАЛ ТОЖЕ УМЕЕТ СКАЗАТЬ «УСТАРЕЛО» ───────────────────────────
    //
    // Ручку версии спрашивают при запуске и по кнопке, а соединение живёт сутками.
    // Сборка, переставшая понимать кадры, до сих пор просто переставала получать
    // события — неотличимо от плохой сети. Теперь сервер отказывает словом, а мы по
    // этому слову перечитываем версию: порог показывает она, и двух мест, решающих
    // «пора обновиться», не заводим.
    val outdated by assembled.outdated.collectAsState()
    LaunchedEffect(outdated) { if (outdated) update.check() }

    // Порог совместимости (уровень 2, О5). Стоит раньше всего остального: сервер сказал,
    // что с этой сборкой больше не работает, и показывать список переписок значило бы
    // обещать доставку, которой не будет. Обходного пути нет намеренно — обходить нечего.
    LaunchedEffect(updateState.mustUpdate) {
        if (updateState.mustUpdate) Journal.note(LogCode.SCREEN_OPEN, "update.required")
    }
    if (updateState.mustUpdate) {
        UpdateGate(
            state = updateState,
            onInstall = update::ask,
            onConfirm = update::install,
            onDismiss = update::dismiss,
            canInstall = update.canInstall,
        )
        ScreenMarks(place, PopupCode.UPDATE_REQUIRED)
        return
    }

    // ── СОБЫТИЯ — ОДНОЙ ОЧЕРЕДЬЮ (ПЛАН-(СБ)-СОБЫТИЙ, заказчик 2026-09-27) ─────────────
    //
    // Здесь только сведения: есть ли каждое событие — да, нет или ещё не знаю. Что
    // открыть, что в списке и что «новое», решает [EventQueue]. До 2026-09-27 каждое
    // событие было своим `if`, важность — порядком этих `if`, и отсюда пять бед плана:
    // мелькание, подмена под пальцем, возврат после переписки, неправдивый журнал, два
    // события подряд.
    //
    // После порога обновления, а не до: там работать нельзя вовсе.

    // Беды фона (ВЗ0г). Сверка событийная: запуск процесса, возврат окна, входящий
    // (`BackgroundWatch`), — каждая сверка обновляет сведения.
    var bgFacts by remember { mutableStateOf(backgroundFacts()) }
    DisposableEffect(Unit) {
        BackgroundWatch.onCheck = { bgFacts = it }
        onDispose { BackgroundWatch.onCheck = null }
    }
    // `null` — отметки «Позже» ещё не прочитаны. До 2026-09-27 здесь стоял пустой список,
    // и спрятанное на неделю мелькало при каждом запуске (Redmi, отчёт QN4N). Теперь
    // это «не знаю», и очередь такое событие не показывает.
    var bgLater by remember { mutableStateOf<Map<String, String>?>(null) }
    LaunchedEffect(Unit) { environment.settings.all().collect { bgLater = it } }
    // Исправленная беда забывает своё «Позже»: иначе, вернувшись, она молчала бы неделю.
    LaunchedEffect(bgFacts) {
        val fixed = buildList {
            if (bgFacts.notices == true) add(BackgroundTrouble.Notices)
            if (bgFacts.calls == true) add(BackgroundTrouble.Calls)
            if (bgFacts.awake == true) add(BackgroundTrouble.Battery)
        }
        val later = bgLater ?: environment.settings.all().first()
        for (t in fixed) {
            if (!later[bgLaterKey(t)].isNullOrEmpty()) environment.settings.put(bgLaterKey(t), "")
        }
    }

    // ВЗ0б: разрешение на уведомления спрашивается само — один раз на установку, окном
    // системы. **Пока вопрос не отвечен, событие про уведомления — «не знаю»** (заказчик
    // 2026-09-27): иначе под системным окном стояло бы наше «включите уведомления» — два
    // вопроса об одном. Отказали — событие ждёт следующего запуска: переспрашивать в ту же
    // секунду незачем.
    var noticesAsk by remember { mutableStateOf(NoticesAsk.Deciding) }
    LaunchedEffect(Unit) {
        val asked = environment.settings.all().first()[NOTICES_AUTO_ASKED]
        if (asked.isNullOrEmpty() && notifyAccessWay() == NotifyAccessWay.Ask) {
            noticesAsk = NoticesAsk.Asking
            environment.settings.put(NOTICES_AUTO_ASKED, "1")
            Journal.note(LogCode.BG_NOTICES, "спрашиваем разрешение на уведомления — первый запуск")
            askNotifyAccess {
                BackgroundWatch.check("ответ на разрешение уведомлений")
                noticesAsk = if (notifyAccessWay() == NotifyAccessWay.Given) NoticesAsk.Settled else NoticesAsk.DeniedNow
            }
        } else {
            noticesAsk = NoticesAsk.Settled
        }
    }

    val news = updateState.news
    // Факт установки пишется ЗДЕСЬ, а не в UpdateStore: оболочка про журнал не знает и
    // знать не должна — она зависит только от core-ui. Здесь же сходятся оба.
    LaunchedEffect(news) {
        when (news) {
            is UpdateNews.Installed -> Journal.note(
                LogCode.UPD_INSTALLED,
                "обновление встало",
                "версия" to news.versionName,
            )
            is UpdateNews.Broken -> Journal.trouble(
                LogCode.UPD_BROKEN,
                "установку начали и не довели",
                "хотели" to news.wanted,
                "осталось" to news.current,
            )
            else -> Unit
        }
    }

    // ── Сведения для очереди ───────────────────────────────────────────────────
    val later = bgLater
    fun bgPresence(fact: Boolean?, trouble: BackgroundTrouble): Presence = when {
        // `null` — платформе спрашивать нечего (ПК): беды нет, а не «не знаю».
        fact != false -> Presence.No
        later == null -> Presence.Unknown
        (later[bgLaterKey(trouble)]?.toLongOrNull() ?: 0L) > msNow() -> Presence.No
        else -> Presence.Yes
    }
    // «Установку не довели» и важное обновление — одна карточка (заказчик 2026-09-27):
    // действие у них одно. Важное известно только от сервера: пока он не ответил и
    // другого повода нет — «не знаю».
    val brokenNews = news as? UpdateNews.Broken
    val importantOffer = updateState.offer?.takeIf { updateState.important }
    // Копии ключей нет — спросить фразу один раз и только на телефоне (план КК, КК7 б).
    var noCopyAsk by remember(assembled.session.userId) { mutableStateOf<Boolean?>(null) }
    LaunchedEffect(assembled.session.userId) {
        val copy = assembled.keyCopy
        if (copy == null || platform.server !in io.tima.domain.account.PHONES) {
            noCopyAsk = false
            return@LaunchedEffect
        }
        if (runCatching { environment.settings.all().first()[NO_COPY_ASKED] }.getOrNull() != null) {
            noCopyAsk = false
            return@LaunchedEffect
        }
        kotlinx.coroutines.delay(60_000L)
        noCopyAsk = runCatching { copy.missing() }.getOrNull() ?: false
    }
    val eventPresence: Map<EventKind, Presence> = mapOf(
        EventKind.Update to when {
            brokenNews != null || importantOffer != null -> Presence.Yes
            updateState.expect -> Presence.Unknown
            else -> Presence.No
        },
        EventKind.Notices to when (noticesAsk) {
            NoticesAsk.Deciding, NoticesAsk.Asking -> Presence.Unknown
            NoticesAsk.DeniedNow -> Presence.No
            NoticesAsk.Settled -> bgPresence(bgFacts.notices, BackgroundTrouble.Notices)
        },
        // Без уведомлений неважно, выключен ли канал: включать его человек пойдёт в то же
        // место и увидит сам.
        EventKind.Calls to if (bgFacts.notices == false) Presence.No else bgPresence(bgFacts.calls, BackgroundTrouble.Calls),
        EventKind.Battery to bgPresence(bgFacts.awake, BackgroundTrouble.Battery),
        EventKind.Installed to if (news is UpdateNews.Installed) Presence.Yes else Presence.No,
        // ДУ6: с номера начали заново — важнее всего; заявки новых личностей в группы.
        EventKind.IdentityReplaced to if (identityReplaced) Presence.Yes else Presence.No,
        EventKind.IdentityClaim to if (identityClaims.isNotEmpty()) Presence.Yes else Presence.No,
        // Р48: к аккаунту добавлено новое устройство.
        EventKind.DeviceAdded to if (deviceAdded != null) Presence.Yes else Presence.No,
        EventKind.Uncertified to when (uncertified) {
            true -> Presence.Yes
            false -> Presence.No
            null -> Presence.Unknown
        },
        // ДУ9: перерегистрация — извещение стороне.
        EventKind.Rereg to if (reregEvent != null) Presence.Yes else Presence.No,
        // Копии ключей нет — один раз на телефоне (план КК, КК7 б).
        EventKind.NoCopy to when (noCopyAsk) {
            true -> Presence.Yes
            false -> Presence.No
            null -> Presence.Unknown
        },
    )
    var eventMemory by remember { mutableStateOf(EventMemory()) }
    // Перерегистрация (ДУ9) идёт шагами — запуск, спор, окно, исход, — и каждое следующее событие
    // обязано показаться, даже если прежнее уже закрыли: очередь помнит закрытое до конца
    // запуска, и живьём 2026-10-05 «окно открылось» и «исход» на ПК не показались.
    LaunchedEffect(reregEvent) {
        if (reregEvent != null) eventMemory = eventMemory.copy(closed = eventMemory.closed - EventKind.Rereg)
    }
    // Показывать — на главном экране и не во время звонка: окно поверх разговора его бы
    // закрыло, а поверх переписки — оторвало бы от неё. Нельзя — очередь просто ждёт.
    // Панель «Переключение окон» тоже ждём (заказчик 2026-09-27): человек в ней выбирает,
    // куда идти, и событие, закрывшее её собой, отняло бы этот выбор.
    val eventView = EventQueue.view(
        eventPresence,
        eventMemory,
        allowed = !callHost.active && where == Where.Nothing && !windowSwitcher,
    )

    // Журнал: состав очереди — при каждом изменении; «показано» — когда на экране.
    LaunchedEffect(eventView.waiting) {
        Journal.note(LogCode.NOTICE, "очередь событий", "стоят" to eventView.waiting.joinToString(", ") { it.name }.ifEmpty { "—" })
    }
    LaunchedEffect(eventView.current) {
        val shown = eventView.current ?: return@LaunchedEffect
        eventMemory = EventQueue.shown(eventMemory, eventView)
        Journal.note(LogCode.NOTICE, "событие показано", "что" to shown.name, "номер" to "${eventView.position} из ${eventView.total}")
    }

    val openEvent = eventView.current
    if (openEvent != null) {
        val warn = Tima.words.settings2
        val upd = Tima.words.update
        fun close(kind: EventKind, how: String) {
            Journal.note(LogCode.NOTICE, "событие закрыто", "что" to kind.name, "чем" to how)
            eventMemory = EventQueue.close(eventMemory, kind)
        }
        val authWords = Tima.words.auth
        val socialWords = Tima.words.social
        val chatWords = Tima.words.chat
        fun lineTitle(kind: EventKind): String = when (kind) {
            EventKind.IdentityReplaced -> authWords.replacedTitle
            EventKind.IdentityClaim -> socialWords.identityClaims
            EventKind.DeviceAdded -> authWords.deviceAddedTitle
            EventKind.Uncertified -> authWords.uncertifiedTitle
            EventKind.NoCopy -> chatWords.noCopyTitle
            EventKind.Rereg -> authWords.reregTitle
            EventKind.Update -> upd.importantOut.takeIf { importantOffer != null } ?: upd.broken
            EventKind.Notices -> warn.eventsLineNotices
            EventKind.Calls -> warn.eventsLineCalls
            EventKind.Battery -> warn.eventsLineBattery
            EventKind.Installed -> upd.installed
        }
        fun background(kind: EventKind, trouble: BackgroundTrouble, text: String) = NoticeEntry(
            notice = io.tima.feature.shell.Notice(title = warn.warnTitle, text = text, details = listOf(warn.warnWhere)),
            actions = listOf(
                NoticeAction(warn.warnFix) {
                    close(kind, "Включить")
                    where = Where.Settings(SettingsItem.PERMISSIONS)
                },
                NoticeAction(warn.warnLater, ButtonKind.Quiet) {
                    close(kind, "Позже — на неделю")
                    scope.launch {
                        environment.settings.put(bgLaterKey(trouble), (msNow() + BG_LATER_MS).toString())
                    }
                },
            ),
        )
        val entry: NoticeEntry = when (openEvent) {
            // ДУ6: «С вашего номера начали заново» — отменить фразой на экране «Устройства».
            EventKind.IdentityReplaced -> NoticeEntry(
                notice = io.tima.feature.shell.Notice(title = Tima.words.auth.replacedTitle, text = Tima.words.auth.replacedAbout),
                actions = listOf(
                    NoticeAction(Tima.words.auth.replacedCancel, ButtonKind.Dangerous) {
                        close(EventKind.IdentityReplaced, "Отменить")
                        where = Where.Settings(SettingsItem.DEVICES)
                    },
                    NoticeAction(Tima.words.auth.replacedItsMe, ButtonKind.Quiet) {
                        close(EventKind.IdentityReplaced, "Это я")
                    },
                ),
            )
            // ДУ9: перерегистрация — текст стороны по §2б, «Открыть» ведёт к панели.
            EventKind.Rereg -> NoticeEntry(
                notice = io.tima.feature.shell.Notice(
                    title = if (reregEvent?.kind?.startsWith("phone_") == true) Tima.words.auth.phoneChangeTitle else Tima.words.auth.reregTitle,
                    text = reregNoticeText(reregEvent, assembled.session.userId, Tima.words.auth),
                ),
                actions = listOf(
                    NoticeAction(Tima.words.auth.deviceAddedOpen) {
                        close(EventKind.Rereg, "Открыть устройства")
                        assembled.rereg.value = null
                        where = Where.Settings(SettingsItem.DEVICES)
                    },
                    NoticeAction(warn.eventsGotIt, ButtonKind.Quiet) {
                        close(EventKind.Rereg, "Понятно")
                        assembled.rereg.value = null
                    },
                ),
            )
            // Р48: новое своё устройство. Обычно это смена телефона; не вы — отключить.
            EventKind.DeviceAdded -> NoticeEntry(
                notice = io.tima.feature.shell.Notice(
                    title = Tima.words.auth.deviceAddedTitle,
                    text = Tima.words.auth.deviceAddedText(deviceAdded.orEmpty()),
                ),
                actions = listOf(
                    NoticeAction(Tima.words.auth.deviceAddedOpen) {
                        close(EventKind.DeviceAdded, "Открыть устройства")
                        assembled.deviceAdded.value = null
                        where = Where.Settings(SettingsItem.DEVICES)
                    },
                    NoticeAction(warn.eventsGotIt, ButtonKind.Quiet) {
                        close(EventKind.DeviceAdded, "Понятно")
                        assembled.deviceAdded.value = null
                    },
                ),
            )
            // Устройство не заверено — к «Секретной фразе и устройствам», там «Подтвердить
            // фразой» или код заверения для телефона. «Позже» — до следующего запуска, а не на
            // неделю, как у разрешений: без заверения переписка не идёт вовсе.
            EventKind.Uncertified -> NoticeEntry(
                notice = io.tima.feature.shell.Notice(title = authWords.uncertifiedTitle, text = authWords.uncertifiedText),
                actions = listOf(
                    NoticeAction(authWords.uncertifiedConfirm) {
                        close(EventKind.Uncertified, "Подтвердить фразой")
                        where = Where.Settings(SettingsItem.DEVICES)
                    },
                    NoticeAction(warn.warnLater, ButtonKind.Quiet) { close(EventKind.Uncertified, "Позже") },
                ),
            )
            // Копии ключей нет (план КК, КК7 б): к «Секретной фразе и устройствам», там «Завести копию». Просьба
            // одна: и «Ввести фразу», и «Позже» её больше не показывают — строка на том экране остаётся.
            EventKind.NoCopy -> NoticeEntry(
                notice = io.tima.feature.shell.Notice(title = Tima.words.chat.noCopyTitle, text = Tima.words.chat.noCopyText),
                actions = listOf(
                    NoticeAction(Tima.words.chat.noCopyEnter) {
                        close(EventKind.NoCopy, "Ввести фразу")
                        scope.launch { runCatching { environment.settings.put(NO_COPY_ASKED, "1") } }
                        noCopyAsk = false
                        where = Where.Settings(SettingsItem.DEVICES)
                    },
                    NoticeAction(warn.warnLater, ButtonKind.Quiet) {
                        close(EventKind.NoCopy, "Позже")
                        scope.launch { runCatching { environment.settings.put(NO_COPY_ASKED, "1") } }
                        noCopyAsk = false
                    },
                ),
            )
            // Заявка новой личности в группу — к составу группы, там «Подтвердить».
            EventKind.IdentityClaim -> NoticeEntry(
                notice = io.tima.feature.shell.Notice(title = Tima.words.social.identityClaims, text = Tima.words.social.identityClaimConfirm),
                actions = listOf(
                    NoticeAction(Tima.words.social.identityClaimConfirm) {
                        close(EventKind.IdentityClaim, "Открыть")
                        identityClaims.firstOrNull()?.let { g ->
                            assembled.identityClaims.value = assembled.identityClaims.value - g
                            where = Where.Members(g, null)
                        }
                    },
                    NoticeAction(warn.warnLater, ButtonKind.Quiet) { close(EventKind.IdentityClaim, "Позже") },
                ),
            )
            // Действие уводит туда, где обновление и живёт, — на вкладку настроек
            // (решение заказчика 2026-09-06): установки внутри события нет вовсе.
            EventKind.Update -> NoticeEntry(
                notice = if (importantOffer != null) {
                    io.tima.feature.shell.Notice(
                        title = upd.importantOut,
                        text = upd.availableVersion(importantOffer.versionName),
                        details = listOfNotNull(
                            brokenNews?.let { upd.brokenText(it.wanted, it.current.ifBlank { upd.version }) },
                            importantOffer.notes.takeIf { it.isNotBlank() }?.let { upd.whatChanged(it) },
                            upd.oldMayMisbehave,
                        ),
                    )
                } else {
                    (brokenNews ?: UpdateNews.Broken("", "", "")).notice(upd)
                },
                actions = listOf(
                    NoticeAction(warn.eventsGoToUpdate, tag = io.tima.feature.shell.EVENTS_UPDATE_TAG) {
                        close(EventKind.Update, "Перейти к обновлению")
                        update.dismissNews()
                        where = Where.Settings(SettingsItem.UPDATE)
                    },
                    NoticeAction(warn.warnLater, ButtonKind.Quiet) {
                        close(EventKind.Update, "Позже")
                        update.dismissNews()
                    },
                ),
            )
            EventKind.Notices -> background(openEvent, BackgroundTrouble.Notices, warn.warnNotices)
            EventKind.Calls -> background(openEvent, BackgroundTrouble.Calls, warn.warnCalls)
            EventKind.Battery -> background(openEvent, BackgroundTrouble.Battery, warn.warnBattery)
            // Установилось — решать нечего, и вести некуда.
            EventKind.Installed -> NoticeEntry(
                notice = (news as? UpdateNews.Installed ?: UpdateNews.Installed("", "")).notice(upd),
                actions = listOf(
                    NoticeAction(warn.eventsGotIt) {
                        close(EventKind.Installed, "Понятно")
                        update.dismissNews()
                    },
                ),
            )
        }
        NoticeQueueScreen(
            current = entry,
            position = eventView.position,
            total = eventView.total,
            rest = eventView.rest.map { line ->
                NoticeLine(lineTitle(line.kind), line.fresh) {
                    Journal.note(LogCode.NOTICE, "открыто из списка", "что" to line.kind.name)
                    eventMemory = EventQueue.open(eventMemory, line.kind)
                }
            },
            onNext = if (eventView.rest.isNotEmpty()) ({ close(openEvent, "Следующее") }) else null,
            onSkipAll = {
                Journal.note(LogCode.NOTICE, "пропущены все — до следующего запуска", "сколько" to eventView.waiting.size)
                eventMemory = EventQueue.skipAll(eventMemory)
            },
        )
        ScreenMarks(place, PopupCode.NOTICE)
        return
    }

    // Полученное у других аккаунтов — спрашивается при открытии панели (заказчик 2026-10-07): у
    // каждого свой вход, и сообщения им сейчас не приходят — число знает только сервер.
    var accountNews by remember { mutableStateOf<Map<String, Int>>(emptyMap()) }
    LaunchedEffect(windowSwitcher) {
        if (!windowSwitcher) return@LaunchedEffect
        accounts.filter { it.userId != session.userId }.forEach { other ->
            launch {
                val n = runCatching { newsOf(other.userId) }.getOrNull() ?: return@launch
                accountNews = accountNews + (other.userId to n)
            }
        }
    }

    if (windowSwitcher) {
        // Подпись аккаунта — одна на всё приложение (2026-10-07): имя, @ник, служебное имя. У
        // текущего — из профиля: он свежее карточки.
        val accountTitles = accounts.map { account ->
            val card = cardOf(account.userId)
            account.userId to if (account.userId == session.userId) {
                io.tima.domain.account.AccountTitle.of(profileState.loadedName, profileState.savedNickname, account.userId)
            } else {
                io.tima.domain.account.AccountTitle.of(card?.name.orEmpty(), card?.nickname?.ifBlank { null } ?: account.nickname, account.userId)
            }
        }
        WindowSwitchingScreen(
            current = window,
            inCall = callHost.active,
            // Звонок первой строкой панели: окно 0 её не замещает, и без этой строки
            // входящий, пришедший при открытой панели, было нечем принять.
            onCall = if (callHost.active) {
                {
                    navigator.toCall()
                    windowSwitcher = false
                }
            } else {
                null
            },
            callRinging = callHost.incoming && callHost.state.stage != CallStage.Connected &&
                callHost.state.stage != CallStage.Ended,
            callPeer = callHost.peer,
            bench = benchState.on,
            // Имя, ник и телефон — из профиля (0050). До этого здесь стояли заглушки:
            // userId вместо имени и «@» с восемью знаками id вместо ника.
            name = profileState.name.ifBlank { Tima.words.chat.nameless },
            alias = profileState.savedNickname.takeIf { it.isNotBlank() }?.let { "@$it" } ?: "",
            phone = profileState.phone,
            avatar = remember(profileState.avatarBytes) { profileState.avatarBytes?.let(::decodeImage) },
            counters = windowCounters(noticeCounts, pageNow.wall?.followersNew ?: 0, friendsState.newCount),
            onSelect = { selected ->
                goToWindow(selected, Via.Switcher)
                windowSwitcher = false
            },
            onSettings = {
                where = Where.Settings()
                windowSwitcher = false
            },
            // Значок и своё имя в шапке — на свою страницу «Я»; правка профиля — с неё.
            onProfile = {
                where = Where.SelfPage
                windowSwitcher = false
            },
            // Аккаунты — здесь же: это единственное место, где человек видит, от чьего
            // лица он в приложении, и менять это надо там же, где смотрят.
            accounts = accountTitles,
            // Потерянный вход (2026-11-20) — бледно и «вход потерян»; такие не опрашиваются.
            lost = remember(windowSwitcher, accountNews) { accounts.map { it.userId }.filter { lostOf(it) }.toSet() },
            currentAccount = session.userId,
            unsent = unsent,
            // У текущего — непрочитанное окон: оно уже посчитано для чисел на окнах выше.
            news = accountNews + (session.userId to windowCounters(noticeCounts, pageNow.wall?.followersNew ?: 0, friendsState.newCount).values.sum()),
            onAccount = { userId ->
                if ((unsent[session.userId] ?: 0) > 0) {
                    leavingTo = userId
                } else {
                    windowSwitcher = false
                    onSwitchAccount(userId)
                }
            },
            // Виртуальный не заводит виртуальных — сервер это отвергает (Д10), и
            // предлагать здесь то, что не сработает, нельзя.
            // «Выйти» — сразу, «Закрыть приложение» — через вопрос (заказчик 2026-09-30).
            onLeave = onLeave?.let { leave ->
                {
                    windowSwitcher = false
                    leave()
                }
            },
            onExit = onExit?.let { { closeAsked = true } },
            onNewAccount = if (accounts.none { it.userId == session.userId && it.virtual }) {
                {
                    windowSwitcher = false
                    where = Where.NewVirtual
                }
            } else {
                null
            },
            onClose = { windowSwitcher = false },
        )
        ScreenMarks(place, PopupCode.SWITCHER)
        return
    }

    // Ширины полос, выставленные мышью (заказчик 2026-09-27), — в настройках устройства:
    // у другого ПК свой экран, синхронизировать тут нечего.
    var stageStored by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    LaunchedEffect(Unit) { environment.settings.all().collect { stageStored = it } }

    // Плашка идущего звонка — во всех окнах, кроме самого звонка: предлагать «перейти в
    // звонок» тому, кто в нём стоит, незачем. Окно 0 временное, и без плашки оно
    // теряется: ушёл свайпом в «Чаты» — и не знаешь, разговор идёт или уже кончился.
    // Один объект на всё время: секунды читает только плашка (ПЛАН-(БС) Э5.6), а новый
    // объект на каждую перерисовку корня перерисовывал бы все окна, которые его читают.
    val activeCall = remember(callHost, session.deviceId) { ActiveCall(seconds = { callHost.seconds }, onOpen = { showCall() }) }
    // Панель звонка над шапкой рисует корень (ПЛАН-(ВО) ВО1); здесь — что показывать и куда вести.
    val callStripHolder = LocalCallStrip.current
    DisposableEffect(callHost, callStripHolder) {
        callStripHolder?.value = CallStripModel(
            callHost,
            // Законченный звонок — без панели: «Звонок завершён» живёт в окне звонка, а не над шапкой.
            shown = { callHost.active && callHost.state.stage != CallStage.Ended && navigator.window != Window.Call },
            onOpen = { showCall() },
            onEnd = {
                Journal.note(LogCode.CALL, "завершить с панели над шапкой")
                callHost.hangUp()
                callHost.close()
            },
        )
        onDispose { callStripHolder?.value = null }
    }
    // Звонок начался — звук в сообщениях на паузу; после звонка он на паузе и остаётся (ПЛАН-(ВО) Р12).
    LaunchedEffect(callHost.active) { if (callHost.active) audioHubHere?.stop() }
    // Разговор соединился — сеть есть: стоящий канал событий поднимается по его слову (ПЛАН-(СВ) §2).
    LaunchedEffect(callHost.state.stage) { if (callHost.state.stage == CallStage.Connected) network.links.heard(io.tima.core.network.LinkVoice.Call) }
    // «Увеличение изображения» (ПЛАН-(ЗН) ЗН8, заказчик 2026-11-10): с начала разговора на двоих, только передняя
    // камера; сменили на заднюю — весь кадр, вернули переднюю — снова увеличение. Уходит собеседнику.
    val zoomPreset = callLook?.preset
    val talkingNow = callHost.active && callHost.state.stage == CallStage.Connected
    LaunchedEffect(talkingNow, callHost.state.cameraFront, callHost.group == null, zoomPreset) {
        val preset = zoomPreset ?: return@LaunchedEffect
        if (!talkingNow || callHost.group != null || preset.full) return@LaunchedEffect
        val want = if (callHost.state.cameraFront) preset else io.tima.core.call.CameraCrop.FULL
        if (callHost.crop != want) {
            Journal.note(LogCode.CALL, "увеличение изображения", "стало" to want.describe(), "камера" to if (callHost.state.cameraFront) "передняя" else "задняя")
            callHost.cropCamera(want)
        }
    }
    // Сохранённые фильтры — в движок при запуске и при смене настройки извне (выбор пальцем уже там).
    LaunchedEffect(savedFilters) {
        val saved = savedFilters ?: return@LaunchedEffect
        if (saved != callHost.filters) callHost.applyFilters(saved)
    }
    // Сменили камеру — «Лицо» и «Морщины» на задней не рисуются (ФЗ10).
    LaunchedEffect(callHost.state.cameraFront) { callHost.refilter() }
    // Увеличение выбрано в звонке (ФЗ11, ФЗ17): сразу в движок — с передней камеры, на двоих; уходит собеседнику.
    fun zoomNow(preset: io.tima.core.call.CameraCrop) {
        callLook = callLook?.copy(preset = preset)
        if (!talkingNow || callHost.group != null) return
        val want = if (pcZoom || callHost.state.cameraFront) preset else io.tima.core.call.CameraCrop.FULL
        Journal.note(LogCode.CALL, "увеличение изображения в звонке", "стало" to want.describe())
        callHost.cropCamera(want)
    }
    LaunchedEffect(callHost.active) {
        callLook = if (callHost.active) {
            callLookNow.also { look ->
                Journal.note(
                    LogCode.CALL, "вид окна звонка", "адаптация" to look.adapt,
                    "увеличение" to look.preset.describe(),
                )
            }
        } else {
            null
        }
    }
    // Смотрит ли человек на приложение (заказчик 2026-10-20): окно на экране, замка нет, окно звонка
    // не открыто. Отсюда «прочитано» и снятие уведомлений — [rememberSeen].
    val windowUp by assembled.notices.shown.collectAsState()
    val behindLock = locked && pin != null && lockWho != null && !callHost.active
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
                windowTabs.choose(Window.Phone, WindowTab.Calls)
            }
            is io.tima.domain.chat.InAppTarget.Comment -> {
                commentsTop = CommentsTop(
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
                if (socialState.mine.any { it.groupId == id }) Where.Chat(id, null) else Where.Showcase("group", id, "")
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
    val entityCard = remember(socialState, entityAvatars) {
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
                val inside = insideOf(kind.wire, found.id) || roleOf(kind.wire, found.id) != null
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
                    picture = entityAvatars["${kind.wire}:${found.id}"]?.let { "tima-media://$it" },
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
                    "group" -> if (insideOf("group", info.id)) Where.Chat(info.id, info.title) else Where.Showcase("group", info.id, info.title)
                    else -> if (info.inside || typeOf("channel", info.id).reach == io.tima.domain.chat.EntityReach.Public) {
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
                                social.ask(info.id)
                                info.id in social.state.first { info.id !in it.asking }.asked
                            }
                            "community" -> network.communities.subscribe(info.id, true)
                            else -> network.channels.subscribe(info.id, true)
                        }
                    }.getOrDefault(false)
                    Journal.note(LogCode.NAV, "карточка сущности: подписка", "вид" to info.kind, "итог" to ok.toString())
                    // Число подписчиков сменилось — сведения этой сущности перечитать.
                    if (ok) cardFacts.entries.removeAll { it.value.first.id == info.id }
                    social.refresh()
                    done.complete(ok)
                }
                return done.await()
            }
        }
    }
    // Ссылка снаружи (ПЛАН-(СЦ) §1.21): система отдала `https://tim-a.ru/e/<код>` — открываем, когда цепочки
    // восстановлены и замок снят, как нажатие уведомления.
    val linkTap by LinkTaps.pending.collectAsState()
    LaunchedEffect(linkTap, navRestored, locked) {
        val url = linkTap ?: return@LaunchedEffect
        if (!navRestored || locked) return@LaunchedEffect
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
        LocalActiveCall provides activeCall.takeIf { callHost.active && window != Window.Call },
        // Панель перехода (ПЛАН-(ВО) ВО2): показана по умолчанию (Р2); скрыта настройкой — пузыри в шапке (ВО3).
        // Подсказка к панели — пока не закрыли (ВО8): «Понятно» и «Настройки» помечают её показанной.
        io.tima.feature.shell.LocalWindowNavTip provides if (layoutNav && navTipSeen == false) {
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
        io.tima.feature.shell.LocalHeaderNotices provides if (layoutNav) {
            emptyList()
        } else {
            io.tima.feature.shell.HEADER_NOTICE_WINDOWS.mapNotNull { w ->
                val tabs = headerTabsOf(w)
                val n = tabs.sumOf { noticeCounts.tab(it) }
                if (n == 0) {
                    null
                } else {
                    io.tima.feature.shell.HeaderNotice(w, n) {
                        val tab = noticeCounts.latest(tabs)?.let { headerTabOf(w, it) }
                        navigator.enter(w, Via.HeaderNotice)
                        tab?.let { windowTabs.choose(w, it) }
                    }
                }
            }
        },
        io.tima.feature.shell.LocalMainLayout provides layoutOrder,
        io.tima.feature.shell.LocalWindowNav provides if (layoutNav) {
            io.tima.feature.shell.WindowNav(
                current = window,
                windows = io.tima.feature.shell.navWindows(),
                counters = windowCounters(noticeCounts, pageNow.wall?.followersNew ?: 0, friendsState.newCount),
                onSelect = { goToWindow(it, Via.Panel) },
            )
        } else {
            null
        },
        io.tima.feature.shell.LocalWindowTabs provides windowTabs,
        LocalInnerPopups provides innerPopups,
    ) {
    // Групповой звонок для окна 0 и области 3 широкого формата (ГЗ4, ГЗ8).
    val forbiddenMics = callHost.group?.groupId?.let { gid ->
        groupDesk.live[gid]?.call?.members?.filter { it.micForbidden }?.map { it.userId }?.toSet()
    }.orEmpty()
    val forbiddenVideos = callHost.group?.groupId?.let { gid ->
        groupDesk.live[gid]?.call?.members?.filter { it.videoForbidden }?.map { it.userId }?.toSet()
    }.orEmpty()
    val groupStage = callHost.group?.let { g ->
        // Порядок — по входу (4б): вошедший в конец, ушедший выпадает.
        val order = callHost.peerOrder
        val peers = callHost.peers.collectAsState().value.sortedBy { p -> order.indexOf(p.identity).let { if (it < 0) Int.MAX_VALUE else it } }
        val me = session.userId
        val selfName = Tima.words.groupCall.stateSelf
        val tiles = listOf(
            io.tima.feature.call.GroupTile(
                key = "me", name = selfName,
                letters = lettersOf(peopleCards[me]?.line(PersonLook.DEFAULT, PERSON_FIRST_LINE) ?: selfName),
                video = callHost.localVideo.collectAsState().value,
                microphoneOn = callHost.state.microphoneOn, speaking = callHost.state.selfSpeaking, paused = false, self = true,
                cameraOn = callHost.state.cameraOn,
                userId = me,
                micForbidden = callHost.micForbidden,
                videoForbidden = callHost.videoForbidden,
                face = people.picture(me),
            ),
        ) + peers.map { p ->
            val name = peopleCards[p.userId]?.line(PersonLook.DEFAULT, PERSON_FIRST_LINE)
                ?: bookStateForChats.all.firstOrNull { it.userId == p.userId }?.let { it.name ?: it.phone }
                ?: Tima.words.chat.nameless
            io.tima.feature.call.GroupTile(
                key = p.identity, name = name, letters = lettersOf(name), video = p.video,
                microphoneOn = p.microphoneOn, speaking = p.speaking, paused = p.paused, self = false,
                // Показывает себя — клетка; нет — строка «голосом» (заказчик 2026-10-01).
                cameraOn = p.cameraOn,
                userId = p.userId,
                micForbidden = forbiddenMics.contains(p.userId),
                videoForbidden = forbiddenVideos.contains(p.userId),
                // Аватар — тот же, что в списках (заказчик 2026-10-02: были только буквы).
                face = people.picture(p.userId),
                // Пропажа видео — на клетке того, у кого пропало (заказчик 2026-10-01).
                bench = p.bench,
                incoming = p.incoming,
                videoTrouble = when (val loss = p.videoLoss) {
                    null -> null
                    io.tima.core.call.RemoteVideoLoss.NotArriving -> wordsNow.groupCall.tileVideoNotArriving
                    is io.tima.core.call.RemoteVideoLoss.NotDecoding -> wordsNow.groupCall.tileVideoNotDecoding(loss.codec)
                },
            )
        }
        LaunchedEffect(peers.map { it.userId }) {
            people.want(peers.map { it.userId }.filter { it != me })
        }
        io.tima.feature.call.GroupStage(
            title = g.title,
            // В окне — кто начал звонок; у группы звонка это и её создатель.
            creator = g.creatorId.ifBlank { null }?.let(creatorNameOf) ?: callCreatorName(g.groupId),
            creatorFace = g.creatorId.ifBlank { null }?.let(creatorFaceOf) ?: callCreatorFace(g.groupId),
            tiles = tiles,
            count = peers.distinctBy { it.userId }.size + 1,
            max = g.rules.max,
            paused = callHost.state.roomPaused,
            mine = g.mine,
            onParticipants = groupDesk::openLive,
            onStopAll = { callHost.control(io.tima.core.call.GroupControl.Stop) },
            view = groupView,
            pinnedKey = callHost.state.roomPinned.takeIf { it.isNotEmpty() }?.let { pin ->
                if (pin == me) "me" else peers.firstOrNull { it.userId == pin }?.identity
            },
            // «Голос» и «📌» — только у создателя (заказчик 2026-10-01).
            onVoice = if (g.mine) ({ t ->
                callHost.control(
                    if (t.micForbidden) io.tima.core.call.GroupControl.AllowMic else io.tima.core.call.GroupControl.MuteMic,
                    t.userId,
                )
                groupDesk.refreshSoon(g.groupId)
            }) else null,
            // Конец группового — своё окно: автор создаёт заново, остальные присоединяются,
            // пока звонок в группе идёт (заказчик 2026-10-02).
            onCreateAgain = { callHost.createAgain() },
            onJoinAgain = {
                groupDesk.live[g.groupId]?.call?.let { live -> groupDesk.join(live.callId, g.groupId, g.title) }
            },
            joinLive = groupDesk.live[g.groupId]?.call?.let { it.callId != callHost.state.callId } == true,
            onPin = if (g.mine) ({ t ->
                val pinnedNow = callHost.state.roomPinned == t.userId
                callHost.control(if (pinnedNow) io.tima.core.call.GroupControl.Unpin else io.tima.core.call.GroupControl.Pin, t.userId)
            }) else null,
        )
    }
    // Правило мест вида «Говорящий» — раз в полсекунды: замолчавший становится вытесняемым
    // по времени, а не по событию.
    val stageNow by rememberUpdatedState(groupStage)
    LaunchedEffect(callHost.group?.groupId, groupView.mode) {
        if (callHost.group == null || groupView.mode != io.tima.feature.call.GroupMode.Speaker) return@LaunchedEffect
        while (true) {
            val st = stageNow ?: break
            val peersKeys = st.tiles.filter { !it.self }.map { it.key }
            val order = peersKeys + "me"
            val speaking = st.tiles.filter { it.speaking }.map { it.key }.toSet()
            groupView.slots = groupView.speaker.update(order, speaking, st.pinnedKey, msNow())
            delay(500)
        }
    }
    // Запреты голоса — со слов сервера, пока идёт групповой: пузыри и журнал звонка.
    LaunchedEffect(callHost.group?.groupId) {
        val g = callHost.group ?: return@LaunchedEffect
        while (true) {
            groupDesk.refresh(g.groupId)
            delay(5_000)
        }
    }
    // Принимаем видео только видимых на странице (2а): ушла страница — отписка.
    val visibleNow = groupStage?.let { st ->
        io.tima.feature.call.groupVisible(io.tima.feature.call.groupPages(io.tima.feature.call.gridTiles(st.tiles, groupView), groupView.perPage), groupView)
    }
    LaunchedEffect(visibleNow) { visibleNow?.let { callHost.showPeers(it) } }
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
                counters = windowCounters(noticeCounts, pageNow.wall?.followersNew ?: 0, friendsState.newCount),
                onSettings = toSettings,
                inCall = callHost.active,
                bench = benchState.on,
                onExit = onExit?.let { { closeAsked = true } },
            )
        },
        column = {
            // Собеседник окна 0: (незнакомый ли, как назвать). `null` — звонок групповой
            // или собеседник не известен: тогда название из CallHost.
            val callPeer: Pair<Boolean, String>? = callHost.peerUserId.takeIf { window == Window.Call && it.isNotEmpty() && groupStage == null }?.let { id ->
                val who = personOfId(id)
                val look = bookStateForChats.view.look()
                // Словом «Незнакомый» — только в этом режиме «Вида»; в прочих — имя как у всех,
                // а цвет решает `callPeerTint` (заказчик 2026-10-08).
                if (strangerId(id) && look.stranger == io.tima.domain.chat.StrangerLook.Word) {
                    true to look.order.filter { it == PersonField.UserName || it == PersonField.Nick }
                        .firstNotNullOfOrNull { who.field(it) }.orEmpty()
                } else {
                    false to (who.line(look, PERSON_FIRST_LINE) ?: callHost.peer)
                }
            }
            // Телефон и лицо собеседника окна 0 (заказчик 2026-10-08): номер второй строкой,
            // лицо — настоящим аватаром в голосовом звонке.
            val callPeerId = callHost.peerUserId.takeIf { window == Window.Call && it.isNotEmpty() && groupStage == null }
            val callPeerPhone = callPeerId?.let { personOfId(it).phone }
            val callPeerFace = callPeerId?.let { id -> people.picture(id) }
            when (window) {
                // Окно 0 — звонок. Временное: пока идёт разговор. Экран чистый, всю
                // работу держит CallHost.
                Window.Call -> CallScreen(
                    state = callHost.state,
                    // Окно, поднятое строкой звонка, открывается раньше, чем приезжают
                    // карточки людей, — имя подтягивается, как только карточка есть.
                    // Имя собеседника — тем же правилом, что у «Контактов» и «Звонков»
                    // (заказчик 2026-10-08): книга поверх карточки, по «Виду». Кого нет в
                    // книге — «Незнакомый» и первое из имени или ника. Групповой звонок
                    // зовётся своим названием.
                    peer = callPeer?.second ?: callHost.peer,
                    stranger = callPeer?.first == true,
                    // Цвет имени: заблокированный — красный, незнакомый «цветом» — светло-оранжевый.
                    peerTint = callHost.peerUserId.takeIf { callPeer != null }?.let { id ->
                        when {
                            blockedId(id) -> Tima.colors.alarm
                            strangerId(id) && bookStateForChats.view.stranger == io.tima.domain.chat.StrangerLook.Tinted -> Tima.colors.activity
                            else -> null
                        }
                    },
                    peerPhone = callPeerPhone,
                    peerFace = callPeerFace,
                    incoming = callHost.incoming,
                    peerRinging = callHost.delivered,
                    seconds = callHost.seconds,
                    // Лента событий и обе картинки. Дорожки приходят потоками, а не
                    // полем состояния: состояние сравнивается на равенство при каждой
                    // перерисовке, а у живой дорожки равенства нет.
                    events = callHost.events,
                    // Номер набора в забеге — им два телефона сверяются между собой.
                    // Показываем только при включённом стенде: обычному звонку это
                    // ничего не говорит.
                    // Полоса появляется только при нажатой «Начать прогон»: не нажата —
                    // звонок обычный, и номер прогона над лентой событий говорил бы о
                    // замере, которого нет.
                    bench = if (benchState.armed && benchState.total > 0) {
                        BenchLine(
                            at = benchState.at,
                            total = benchState.total,
                            preset = benchState.preset.name,
                            last = benchState.samples.lastOrNull(),
                            speakerOff = benchState.speakerOff,
                        )
                    } else {
                        null
                    },
                    remoteVideo = callHost.remoteVideo.collectAsState().value,
                    // Широкий формат: видео собеседника — в области 3, здесь кнопки и своё
                    // окошко (заказчик 2026-09-26). На телефоне области 3 нет — всё здесь.
                    remoteHere = LayoutLocal.current.phone,
                    localVideo = callHost.localVideo.collectAsState().value,
                    // «Пожаловаться» (ПЛАН-(В)-ВИДЕО.md В7, В8): кадр собеседника — в момент
                    // нажатия, отчёт — о звонках, текст пишет человек.
                    onEventAction = { action ->
                        if (action == io.tima.core.call.CallAction.Report) {
                            scope.launch {
                                val frame = callHost.remoteFrame()?.let { io.tima.core.media.reportJpeg(it) }
                                problemPhotos = listOfNotNull(frame?.let { io.tima.feature.shell.ProblemPhoto("image/jpeg", it, fromCall = true) })
                                problemKind = io.tima.feature.shell.ProblemKind.Calls
                                problemDraft = ""
                                cameFrom = Origin(Window.Call)
                                where = Where.Settings(SettingsItem.PROBLEM)
                            }
                        } else {
                            callHost.act(action)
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
                    onAccept = if (callHost.possible) {
                        {
                            callHost.state.callId.takeIf { it.isNotEmpty() }?.let { assembled.notices.callOver(it) }
                            callHost.accept()
                        }
                    } else {
                        null
                    },
                    onDecline = callHost::hangUp,
                    onHangUp = callHost::hangUp,
                    onMicrophone = callHost::microphone,
                    onCamera = callHost::camera,
                    onSpeaker = callHost::speaker,
                    onSwitchCamera = callHost::switchCamera,
                    // Групповой — сетка участников, «👥» — журнал звонка (ГЗ4, ГЗ6).
                    group = groupStage,
                    onCallAgain = if (callHost.possible) callHost::again else null,
                    redialVideo = callHost.video,
                    onRedialKind = callHost::redialAs,
                    onClose = {
                        callHost.close()
                        navigator.leaveCall()
                    },
                    // Окно разговора (ПЛАН-(ЗН)): вид один — на двоих и в групповом (ЗН9).
                    fresh = callLook.let { look ->
                        io.tima.feature.call.FreshCall(
                            onMinimize = {
                                Journal.note(LogCode.CALL, "окно звонка свёрнуто")
                                navigator.enter(Window.Phone, Via.Minimize)
                                windowTabs.choose(Window.Phone, WindowTab.Chats)
                            },
                            onSaveTraffic = callHost::saveTraffic,
                            onScreenShare = if (callHost.screenShareable) callHost::screenShare else null,
                            crop = if (look?.adapt == true) callHost.crop else null,
                            onCrop = callHost::cropCamera,
                            filters = callHost.filters.takeIf { callHost.filterable },
                            filterSection = filterSection,
                            onFilterSection = { section ->
                                scope.launch { runCatching { environment.settings.put(io.tima.core.call.CallFilterKeys.SECTION, section.key) } }
                            },
                            zoom = io.tima.feature.call.CallZoom(
                                phone = !pcZoom,
                                step = zoomSaved.first,
                                hand = zoomSaved.second,
                                crop = callHost.crop,
                                onStep = { z ->
                                    Journal.note(LogCode.CALL, "увеличение изображения выбрано", "ступень" to z, "где" to "звонок")
                                    scope.launch { environment.settings.put(io.tima.core.call.CallLookKeys.ZOOM, io.tima.core.call.CameraCrop.label(z)) }
                                    zoomNow(io.tima.core.call.CallLookKeys.preset(z, zoomSaved.second))
                                },
                                onHand = { h ->
                                    Journal.note(LogCode.CALL, "рука для увеличения выбрана", "рука" to io.tima.core.call.CallLookKeys.code(h), "где" to "звонок")
                                    scope.launch { environment.settings.put(io.tima.core.call.CallLookKeys.HAND, io.tima.core.call.CallLookKeys.code(h)) }
                                    zoomNow(io.tima.core.call.CallLookKeys.preset(zoomSaved.first, h))
                                },
                                onCrop = { c ->
                                    scope.launch { environment.settings.put(io.tima.core.call.CallLookKeys.PC_CROP, io.tima.core.call.CallLookKeys.pcCropCode(c)) }
                                    zoomNow(c)
                                },
                            ),
                            onFilters = { next, final ->
                                callHost.applyFilters(next)
                                if (final) {
                                    Journal.note(LogCode.CALL, "фильтры выбраны", "что" to next.describe())
                                    scope.launch {
                                        runCatching { io.tima.core.call.CallFilterKeys.write(next).forEach { (k, v) -> environment.settings.put(k, v) } }
                                    }
                                }
                            },
                        )
                    },
                    ownCrop = callHost.crop,
                )

                Window.Phone -> PhoneWindow(
                    tagOf = { chat ->
                        callGroupsTtl[chat.chatId]?.let { wordsNow.groupCall.ttl(((it - msNow()) / 3_600_000L).toInt().coerceAtLeast(0)) }
                    },
                    tab = phoneTab,
                    onTab = { phoneTab = it },
                    myUserId = session.userId,
                    callsState = callsState,
                    // Имя и лицо в журнале — тем же механизмом, что везде (Д14): сервер
                    // знает только `user_id`, а «Аня Борисова» живёт в книге.
                    // У группового — создатель звонка: его имя и телефон в строке (2026-10-08).
                    personOfCall = { record -> personOfId(if (record.group) record.initiatorId else record.other(session.userId)) },
                    kindOfCall = { record -> kindOfId(if (record.group) record.initiatorId else record.other(session.userId)) },
                    kindOfChat = { chat -> chat.peerId?.takeIf { chat.kind == ChatKind.Personal }?.let(kindOfId) ?: io.tima.feature.chat.PersonKind.Known },
                    faceOfCall = { record -> people.picture(record.other(session.userId)) },
                    // Повтор звонит ТЕМ ЖЕ видом, каким звонили тогда (Ж6). Кнопка,
                    // молча звонящая голосом вместо видео, выглядит поломкой ровно один
                    // раз — а потом ей перестают верить.
                    // Строка группового звонка (заказчик 2026-10-08): аватар создателя с «ГЗ».
                    groupCallOf = { record ->
                        if (record.group) io.tima.feature.chat.GroupCallLine(face = creatorFaceOf(record.initiatorId)) else null
                    },
                    // Нажали на строку группового: чат звонка, а его нет — «Чат удалён».
                    onOpenGroupCall = { record ->
                        val chat = listState.chats.firstOrNull { it.chatId == record.groupId }
                        if (chat == null) callsNote = wordsNow.groupCall.chatDeleted
                        else where = Where.Chat(chat.chatId, chat.title)
                    },
                    callsNote = callsNote,
                    onCallAgain = if (callHost.possible) {
                        { record ->
                            // Кнопка группового: автору — повторить звонок, участнику — войти в
                            // идущий; чата нет — то же «Чат удалён», что у строки.
                            if (record.group) {
                                val chat = listState.chats.firstOrNull { it.chatId == record.groupId }
                                if (chat == null) {
                                    callsNote = wordsNow.groupCall.chatDeleted
                                } else {
                                    groupDesk.again(
                                        record.groupId, groupTitleOf(record.groupId), record.video,
                                        mine = record.initiatorId == session.userId,
                                    ) { callsNote = it }
                                }
                            } else {
                                val id = record.other(session.userId)
                                val name = personOfId(id).line(bookState.view.look(), PERSON_FIRST_LINE).orEmpty()
                                callPerson(id, name, record.video)
                            }
                        }
                    } else {
                        null
                    },
                    // Открыли «Звонки» — число вкладки обнуляется (ЖУ6): сущностей для
                    // просмотра там нет, всё и так увидели.
                    onOpenedCalls = { callsLog.opened() },
                    // Снять уведомления «Звонков» — когда вкладку увидели, а не мельком (2026-10-20).
                    onCallsSeen = { assembled.notices.callsViewed() },
                    noticeCounts = noticeCounts,
                    // Имя пользователя и ник у контактов — со справочника, пачкой по разу.
                    personOf = personOfBook,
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
                    list = remember(listState) { listState.copy(chats = listState.personal) },
                    // Ники — со справочника: в книге их нет, а искать по ним надо
                    // (Л19). У человека без номера ник — единственное, чем его найти.
                    book = remember(bookState, peopleCards) {
                        bookState.copy(
                            nicks = peopleCards.mapNotNull { (id, card) -> card.nick?.let { id to it } }.toMap(),
                        )
                    },
                    onSearchInBook = book::changedSearch,
                    personOfChat = personOfChat,
                    faceOfChat = faceOfChat,
                    callGroupOf = callGroupOf,
                    receiptOfChat = { chat -> liveReceipts[chat.chatId] },
                    typingOfChat = { chat -> (liveTyping[chat.chatId] ?: 0) > liveTick },
                    mutedKeys = mutedAll,
                    onOpen = { where = Where.Chat(it.chatId, it.title) },
                    // Открыть можно только того, кто в TIMa: у остальных переписки нет
                    // и завести её не из чего — им «Пригласить».
                    onOpenPerson = { person ->
                        val id = person.userId
                        if (id != null) {
                            where = Where.Chat(openPersonalChat(id, person.name, person.phone, "контакты"), person.name)
                        }
                    },
                    // «Написать» — поиск по нику или телефону, как «Новый контакт» (заказчик 2026-10-24, 5а#).
                    onNew = {
                        findPurpose = io.tima.feature.chat.FindPurpose.Write
                        newContact = true
                    },
                    onSettings = toSettings,
                    onSwitchWindows = { windowSwitcher = true },
                    onNeighbourWindow = switchWindow,
                    onView = { bookView = true },
                    onToggleSection = book::openedSection,
                    onChooseSection = book::choseSection,
                    onSections = { sectionsScreen = true },
                    sectionOfChat = sectionOfChat,
                    newInSection = newInSection,
                    chatSections = chatSections,
                    chatSection = chatSection,
                    onChooseChatSection = { chatSection = it },
                    onAddContact = {
                        findPurpose = io.tima.feature.chat.FindPurpose.Contact
                        newContact = true
                    },
                    onNewCall = if (callHost.possible) ({
                        findPurpose = io.tima.feature.chat.FindPurpose.Call
                        newContact = true
                    }) else null,
                    // Аватар в строке книги ведёт на личную страницу; остальная строка —
                    // в переписку. Того, кого нет в TIMa, открывать нечем: страница
                    // принадлежит аккаунту, а не номеру.
                    onFacePerson = { entry -> entry.userId?.let { where = Where.Person(it) } },
                    onFaceUser = { id -> where = Where.Person(id) },
                    // Строка «Звонков» — переписка; имя — из книги, если человек в ней есть.
                    onOpenUser = { id ->
                        val entry = bookState.all.firstOrNull { it.userId == id }
                        where = Where.Chat(openPersonalChat(id, entry?.name, entry?.phone, "звонки"), entry?.name)
                    },
                    // Звонок из строки книги. Только тому, у кого есть аккаунт: остальным
                    // звонит системный набиратель из подокна «Пригласить», и это другой
                    // звонок (ЗВ13).
                    onCallPerson = if (callHost.possible) {
                        { entry ->
                            entry.userId?.let { peerId ->
                                callPerson(peerId, personOfBook(entry).line(bookState.view.look(), PERSON_FIRST_LINE).orEmpty(), false)
                            }
                        }
                    } else {
                        null
                    },
                    // Видеозвонок оттуда же и тем же путём — разница в одном доводе
                    // `video` (Ж3, решение заказчика 2026-09-23). Своего пути у него
                    // нет и быть не должно: два способа завести звонок разошлись бы
                    // на первой же правке одного из них.
                    onVideoCallPerson = if (callHost.possible) {
                        { entry ->
                            entry.userId?.let { peerId ->
                                callPerson(peerId, personOfBook(entry).line(bookState.view.look(), PERSON_FIRST_LINE).orEmpty(), true)
                            }
                        }
                    } else {
                        null
                    },
                    onInvite = { inviting = it },
                    onOpenedContacts = book::refresh,
                    // ── КНОПКА РАЗРЕШЕНИЯ НАЗЫВАЕТ СЕБЯ (Л1) ────────────────
                    //
                    // Путь спрашивается у платформы при составе, а не в момент
                    // нажатия: надпись обязана быть верной ДО того, как нажали.
                    // `None` — телефонной книги нет вовсе, и кнопки тогда нет.
                    onAllowContacts = if (contactsAccessWay() == ContactsAccessWay.None) {
                        null
                    } else {
                        { askContactsAccess { granted -> if (granted) book.refresh() } }
                    },
                    allowInSettings = contactsAccessWay() == ContactsAccessWay.Settings,
                    // Сверка по требованию (Л2). На ПК сверять неоткуда — кнопки нет.
                    onRefreshContacts = if (contactsAccessWay() == ContactsAccessWay.None) {
                        null
                    } else {
                        // «Обновить» спрашивает снова, даже если от просьбы отказались.
                        book::askAgain
                    },
                    onRefuseContacts = if (contactsAccessWay() == ContactsAccessWay.None) null else book::refusePermission,
                )

                Window.Social -> {
                    // Вход в «Социум» каналы больше не дочитывает (заказчик 2026-11-30, «1а#»; ОУ решение 7 отменено): число
                    // канала держится в строке и на окне, пока не увидели его ленту.
                    // Списки обновляются при входе в окно: возвращаясь из группы, человек
                    // должен видеть её на месте, а не прежний снимок.
                    LaunchedEffect(Unit) { social.refresh() }
                    // Раздел группы — из местной базы (`chats.section_id`); сервер разделов
                    // не знает. Группы без строки в базе — общий раздел.
                    val sectionOfGroup: (String) -> String = { id ->
                        listState.groups.firstOrNull { it.chatId == id }?.sectionId.orEmpty()
                    }
                    // Тот же журнал уведомлений, что у строк (ЖУ2), — не `unread` базы.
                    val freshInCatalog: (String) -> Int = { key ->
                        val id = if (key == COMMON_SECTION) "" else key
                        val everyone = key.isEmpty() || key == ALL_SECTION
                        listState.groups.count { noticeCounts.chat(it.chatId, null) > 0 && (everyone || it.sectionId == id) }
                    }
                    val catalogTabs = sectionTabs(communityShelves, communityCommon, Tima.words.book)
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
                        onSwitchWindows = { windowSwitcher = true },
                        onSearch = {
                            socialSearching = !socialSearching
                            if (socialSearching) socialTab = io.tima.feature.shell.WindowTab.Catalogue else searchQuery = ""
                            Journal.note(LogCode.NAV, "поиск социума", "открыт" to socialSearching)
                        },
                        onSettings = toSettings,
                        onNeighbourWindow = switchWindow,
                        onCatalogView = { communityViewSheet = true },
                        tab = socialTab,
                        onTab = { socialTab = it },
                        countOf = { t -> if (t == io.tima.feature.shell.WindowTab.Friends) friendsState.newCount else 0 },
                        // Полоса разделов (В/Г) — только в виде «полоса» и когда есть что выбирать.
                        catalogRow = if (!communityView.folders && communityShelves.isNotEmpty()) {
                            {
                                SectionsRow(
                                    tabs = catalogTabs,
                                    chosen = catalogSection,
                                    icons = communityView.icons,
                                    onPick = { catalogSection = it },
                                    newIn = freshInCatalog,
                                )
                            }
                        } else {
                            null
                        },
                        catalog = {
                            if (socialSearching) {
                                val mineHits = remember(socialState) {
                                    socialState.mine.map { g ->
                                        io.tima.domain.chat.EntitySearchHit(typeOf("group", g.groupId), g.groupId, g.title)
                                    } + socialState.channels.map { c ->
                                        io.tima.domain.chat.EntitySearchHit(typeOf("channel", c.channelId), c.channelId, c.title)
                                    } + socialState.communities.map { m ->
                                        io.tima.domain.chat.EntitySearchHit(typeOf("community", m.communityId), m.communityId, m.title)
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
                                    picture = { k, id -> entityAvatars["$k:$id"]?.let { "tima-media://$it" } },
                                    onOpen = { hit ->
                                        Journal.note(LogCode.NAV, "поиск социума", "открыта" to hit.type.kind.wire)
                                        where = Where.Showcase(hit.type.kind.wire, hit.id, hit.title)
                                    },
                                )
                                return@SocialWindow
                            }
                            CatalogTab(
                                state = socialState,
                                lookOf = sociumLook,
                                ownColor = communityView.ownColor?.let { androidx.compose.ui.graphics.Color(it.toULong() shl 32) },
                                list = communityView.listLook(),
                                // Канал — пока окном «Описание» с его записями уровня 0; лента канала — К5.
                                onOpenChannel = { ch -> where = Where.ChannelFeed(ch.channelId, ch.title) },
                                // Число строки — по сообщениям, из вершины сервера (ПЛАН-(СЦ) §1.19, 3).
                                countOf = { groupId -> sociumTops["group:$groupId"]?.unread ?: 0 },
                                onOpen = { where = Where.Chat(it.groupId, it.title) },
                                onNew = { where = Where.NewGroup },
                                onOpenCommunity = { where = Where.Community(it) },
                                onShowcase = { k, id, t -> where = Where.Showcase(k, id, t) },
                                // Разделы каталога — набор сообществ по «Виду» каталога.
                                layout = { groups, line ->
                                    CatalogSectioned(
                                        groups = groups,
                                        line = line,
                                        view = communityView,
                                        sections = communityShelves,
                                        // Группа — её раздел в базе (`chats.section_id`); канал и сообщество — в настройках
                                        // устройства (ПЛАН-(ВС) 15): переписки у них нет.
                                        sectionOf = { entry ->
                                            when (entry) {
                                                is io.tima.feature.group.CatalogEntry.Group -> sectionOfGroup(entry.group.groupId)
                                                else -> entitySections[entry.key].orEmpty()
                                            }
                                        },
                                        chosen = catalogSection,
                                        onChoose = { catalogSection = it },
                                        collapsed = catalogCollapsed,
                                        onToggle = { id ->
                                            catalogCollapsed = if (id in catalogCollapsed) catalogCollapsed - id else catalogCollapsed + id
                                        },
                                        freshIn = freshInCatalog,
                                        onSections = { communitySectionsScreen = true },
                                        common = communityCommon,
                                    )
                                },
                            )
                        },
                        // Лента друзей вместо карточек групп (10а): карточка стала событием «создал / вступил» с
                        // «Попроситься»; записи — стилем ленты канала, над записью — чья Стена и что сделал(а).
                        friends = {
                            LaunchedEffect(Unit) { friendsFeed.refresh() }
                            LaunchedEffect(friendsState.entries) {
                                people.want(friendsState.entries.flatMap { listOf(it.wallOwner, it.authorId) }.filter { it.isNotBlank() }.distinct())
                                friendsFeed.seenAll()
                            }
                            val youWord = Tima.words.socium.you
                            io.tima.feature.chat.WallScreen(
                                entries = friendsState.entries.map { e -> wallReactions[e.postId]?.let { e.copy(reactions = it) } ?: e },
                                loaded = friendsState.loaded,
                                friends = true,
                                nameOf = { uid ->
                                    if (uid == session.userId) youWord
                                    else peopleCards[uid]?.line(PersonLook.DEFAULT, PERSON_FIRST_LINE)?.takeIf { it.isNotBlank() } ?: uid.take(8)
                                },
                                trouble = friendsState.trouble,
                                onCloseTrouble = friendsFeed::troubleDismissed,
                                onEmotions = { e -> friendsRate = e },
                                onComments = { e -> if (e.channelId.isNotBlank() && (!e.commentsClosed || e.comments > 0)) where = Where.Comments(e.channelId, e.postId) },
                                onOpenOriginal = { e ->
                                    where = if (e.refKind == "channel") Where.ChannelFeed(e.refContainerId, e.sourceTitle, jumpTo = e.refMessageId)
                                    else Where.Chat(e.refContainerId, e.sourceTitle, jumpTo = e.refMessageId)
                                },
                                onOpenGroup = { e -> where = Where.Chat(e.eventGroupId, e.eventGroupTitle) },
                                onAsk = { e -> friendsFeed.ask(e.eventGroupId); Journal.note(LogCode.NAV, "попроситься из ленты друзей") },
                                asked = friendsState.asked,
                                onOwner = { uid -> where = Where.Person(uid) },
                            )
                            friendsRate?.let { e ->
                                val before = wallReactions[e.postId] ?: e.reactions
                                io.tima.feature.chat.EmotionSheet(
                                    reactions = before,
                                    onPick = { em ->
                                        wallReactions[e.postId] = before.with(em)
                                        scope.launch {
                                            val after = network.reactions.react("channel", e.channelId, e.postId, em)
                                            wallReactions[e.postId] = after ?: before
                                        }
                                    },
                                    onClose = { friendsRate = null },
                                )
                            }
                        },
                    )
                }

                Window.Media -> MediaWindow(
                    onSwitchWindows = { windowSwitcher = true },
                    onSearch = {},
                    onSettings = toSettings,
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
                        LaunchedEffect(commentPing) {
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
                            replyAuthor = { r -> bookState.all.firstOrNull { it.userId == r.authorId }?.name.orEmpty() },
                            // Аватар — страница сущности, как в «Социуме» (заказчик 2026-12-09).
                            onPage = { k, id, t -> where = Where.Showcase(k, id, t) },
                            picture = { k, id -> entityAvatars["$k:$id"]?.let { "tima-media://$it" } },
                            // Вид сущности — как в «Социуме»: замок у секретной (живьём 297: у всех стоял шар).
                            type = typeOf,
                            // Строка — одна на сущность (2026-12-09); нажатие — все её ответы, последний сверху.
                            onReply = { r ->
                                Journal.note(LogCode.NAV, "ответы: ответы в сущности", "вид" to r.kind)
                                where = Where.EntityReplies(r.kind, r.entityId, names[r.entityId].orEmpty())
                            },
                        )
                    },
                    onSwitchWindows = { windowSwitcher = true },
                    onSearch = {},
                    onSettings = toSettings,
                    onNeighbourWindow = switchWindow,
                    onPointersView = { pointerViewSheet = true },
                    pointersRow = {
                        SectionsRow(
                            tabs = sectionTabs(pointerShelves, pointerCommon, Tima.words.book),
                            chosen = pointerSection,
                            icons = pointerView.icons,
                            onPick = { pointerSection = it },
                        )
                    },
                    pointers = {
                        val opened = pointerEntities.firstOrNull { it.level == pointerOpened }
                        LaunchedEffect(opened?.level, opened?.pointers?.size) { opened?.let { lookUpPointers(it.pointers) } }
                        io.tima.feature.chat.PointersTab(
                            entities = pointerEntities,
                            sections = pointerShelves,
                            common = pointerCommon,
                            section = pointerSection,
                            opened = pointerOpened,
                            onOpenEntity = { pointerOpened = it },
                            lineOf = pointerLineOf,
                            authorOf = pointerAuthorOf,
                            onJump = openPointer,
                            onRemove = { list -> scope.launch { environment.picks.remove(list) } },
                            onRemoveEntity = { level -> scope.launch { environment.picks.removeLevel(level) }; if (pointerOpened == level) pointerOpened = null },
                            onMove = { list, to -> scope.launch { environment.picks.moveTo(list, to) } },
                            onRepeat = pointerLast?.let { last -> { openPointer(last) } },
                        )
                    },
                )

                // Окно стенда — временное, как и окно 0: его видно, только пока
                // включён испытательный режим. Экран чистый, всю работу держит
                // BenchStore.
                Window.Bench -> {
                    // Наборы перечитываются при каждом открытии окна: файл могли
                    // заменить с ПК, и список обязан стать тем, что задали там.
                    LaunchedEffect(Unit) { bench.reload() }
                    BenchScreen(
                    preset = benchState.preset,
                    presets = benchState.presets,
                    running = benchState.running,
                    samples = benchState.samples,
                    runs = benchState.runs,
                    // Изменённый набор становится текущим сразу, без «Запомнить»: прогон
                    // начинают, покрутив ручки, а не сохранив их. Имя нужно только тем
                    // наборам, к которым вернутся.
                    inCall = callHost.state.stage == CallStage.Connected,
                    lastFile = benchState.lastFile,
                    skip = benchState.skip,
                    armed = benchState.armed,
                    onChange = bench::choose,
                    onSave = bench::save,
                    onForget = bench::forget,
                    // Порядок обязателен: прогон закрывается ДО перезахода в комнату.
                    // Внутри одного прогона не бывает двух наборов, иначе в отчёт
                    // попадёт одно число про минуту, где было два разных кодека.
                    onApply = {
                        bench.stop()
                        callHost.applyPreset()
                    },
                    onArm = bench::arm,
                    onStep = bench::step,
                    onSkip = bench::skipSeconds,
                    onStop = bench::stop,
                    probing = benchState.probing,
                    probeStep = benchState.probeStep,
                    probeFile = benchState.probeFile,
                    onProbe = bench::probe,
                    speakerOff = benchState.speakerOff,
                    onSpeakerOff = bench::speakerOff,
                    // Жест тот же, что у окна 0, и по той же причине: у стенда нет оправы
                    // с шапкой, а окно, из которого нельзя выйти пальцем, — не окно.
                    modifier = Modifier.windowSwipe(
                        onLeft = { switchWindow(InSide.Next) },
                        onRight = { switchWindow(InSide.Previous) },
                    ),
                    )
                }

                Window.Page -> PageWindow(
                    onSwitchWindows = { windowSwitcher = true },
                    onSearch = {},
                    onSettings = toSettings,
                    onNeighbourWindow = switchWindow,
                    // Стена (ПЛАН-(ОЛ) ОЛ13, заказчик 2026-12-31): вкладки «Стена · Подписки»; справа от «Стены» —
                    // «⚙ Стена» с числом новых подписчиков, она открывает лист Стены.
                    wallButton = {
                        val state by page.state.collectAsState()
                        io.tima.feature.shell.WallSettingsButton(state.wall?.followersNew ?: 0) { wallSheet = true }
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
                        LaunchedEffect(Unit) { social.refresh() }
                        val w = Tima.words.wall
                        val nameOfPerson: (String) -> String = { uid ->
                            peopleCards[uid]?.line(PersonLook.DEFAULT, PERSON_FIRST_LINE)?.takeIf { it.isNotBlank() } ?: uid.take(8)
                        }
                        SubscriptionsTab(
                            channels = socialState.channels.map { c ->
                                SubscriptionRow("channel:" + c.channelId, "channel", c.channelId, c.title, Tima.words.socium.channel,
                                    if (c.owner) w.ownerRole else w.subscribed, c.owner, bell = "channel:${c.channelId}" !in mutedAll)
                            },
                            groups = socialState.mine.map { g ->
                                val owner = g.myRole == io.tima.domain.chat.GroupRole.Owner
                                SubscriptionRow("group:" + g.groupId, "group", g.groupId, g.title,
                                    if (g.kind == io.tima.domain.chat.GroupKind.Public) w.publicGroup else w.privateGroup,
                                    if (owner) w.ownerRole else w.memberRole, owner, bell = "group:${g.groupId}" !in mutedAll)
                            },
                            communities = socialState.communities.filter { it.subscribed || it.owner }.map { m ->
                                SubscriptionRow("community:" + m.communityId, "community", m.communityId, m.title, Tima.words.socium.community,
                                    if (m.owner) w.ownerRole else w.subscribed, m.owner, bell = "community:${m.communityId}" !in mutedAll)
                            },
                            friends = circles?.friends?.map { f ->
                                SubscriptionRow("friend:" + f.userId, "friend", f.userId, nameOfPerson(f.userId),
                                    w.inContacts + if (f.mutual) " · " + w.mutual else "", w.friend)
                            }.orEmpty(),
                            people = circles?.following?.map { uid ->
                                SubscriptionRow("person:$uid", "person", uid, nameOfPerson(uid), Tima.words.tabs.wall + " · " + w.subscription, w.subscription)
                            }.orEmpty(),
                            loaded = circles != null && socialState.loaded,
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
                                    social.refresh()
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
                                                social.refresh()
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
                        val state by page.state.collectAsState()
                        LaunchedEffect(Unit) { page.refresh() }
                        LaunchedEffect(state.channelId) { if (state.channelId.isNotBlank()) page.refreshWall() }
                        val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
                        val youWord = Tima.words.socium.you
                        LaunchedEffect(state.entries) { people.want(state.entries.flatMap { listOf(it.authorId, it.carriedBy) }.filter { it.isNotBlank() }.distinct()) }
                        val nameOf: (String) -> String = { uid ->
                            if (uid == session.userId) youWord
                            else peopleCards[uid]?.line(PersonLook.DEFAULT, PERSON_FIRST_LINE)?.takeIf { it.isNotBlank() } ?: uid.take(8)
                        }
                        val shown = state.entries.map { e -> wallReactions[e.postId]?.let { e.copy(reactions = it) } ?: e }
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
                            onCloseTrouble = page::troubleDismissed,
                            pinnedPostId = state.pinnedPostId,
                            // Своя запись — удаление, другой копии нет: спрашиваем (Р16); ссылка и событие — без вопроса.
                            onRemove = { e -> if (e.isOwn) wallConfirm = e else page.remove(e.postId) },
                            onMenu = { e -> wallMenu = e },
                            onEmotions = { e -> wallRate = e },
                            onComments = if (state.commentsEnabled) ({ e -> if (state.channelId.isNotBlank()) where = Where.Comments(state.channelId, e.postId) }) else null,
                            onOpenOriginal = openOriginal,
                            onOpenGroup = openGroup,
                        )
                        if (wallSheet) {
                            io.tima.feature.chat.WallSheet(
                                settings = state.wall,
                                onClose = { wallSheet = false },
                                onAdd = if (page.canWrite && state.channelId.isNotBlank()) ({ wallSheet = false; page.openEditor() }) else null,
                                onFollowers = { wallSheet = false; page.loadFollowers(); where = Where.WallFollowers },
                                onShowTo = { wallSheet = false; wallShow = true },
                                onComments = page::wallComments,
                            )
                        }
                        if (wallShow) {
                            io.tima.feature.chat.WallShowToSheet(
                                current = state.wall?.showTo ?: io.tima.domain.chat.WallSettings.SHOW_FRIENDS,
                                onPick = { c -> page.showTo(c); wallShow = false; Journal.note(LogCode.NAV, "показывать Стену", "кому" to c) },
                                onClose = { wallShow = false },
                            )
                        }
                        wallMenu?.let { e ->
                            io.tima.feature.chat.WallRecordMenu(
                                entry = e,
                                pinned = state.pinnedPostId == e.postId,
                                onClose = { wallMenu = null },
                                onPin = if (e.isOwn) ({ page.pin(if (state.pinnedPostId == e.postId) null else e.postId); wallMenu = null }) else null,
                                onCopy = e.text?.takeIf { it.isNotBlank() }?.let { t -> { clipboard.setText(androidx.compose.ui.text.AnnotatedString(t)); wallMenu = null } },
                                onRemove = { wallMenu = null; if (e.isOwn) wallConfirm = e else page.remove(e.postId) },
                                onOpenOriginal = { wallMenu = null; openOriginal(e) },
                                onOpenGroup = { wallMenu = null; openGroup(e) },
                            )
                        }
                        wallConfirm?.let { e ->
                            io.tima.feature.chat.WallConfirmDelete(
                                onCancel = { wallConfirm = null },
                                onDelete = { page.remove(e.postId); wallConfirm = null; Journal.note(LogCode.NAV, "удалить свою запись Стены") },
                            )
                        }
                        wallRate?.let { e ->
                            val before = wallReactions[e.postId] ?: e.reactions
                            io.tima.feature.chat.EmotionSheet(
                                reactions = before,
                                onPick = { em ->
                                    wallReactions[e.postId] = before.with(em)
                                    scope.launch {
                                        val after = network.reactions.react("channel", state.channelId, e.postId, em)
                                        wallReactions[e.postId] = after ?: before
                                    }
                                },
                                onClose = { wallRate = null },
                            )
                        }
                        if (state.editorOpen) {
                            val settingsNow by environment.settings.all().collectAsState(initial = emptyMap())
                            PageEditor(
                                page, state, scope,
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
        wideMain = if (groupStage != null && window == Window.Call && callHost.state.stage == CallStage.Connected) {
            { io.tima.feature.call.GroupCallBody(groupStage, groupView, withSelf = false, modifier = Modifier.fillMaxSize()) }
        } else {
            callHost.remoteVideo.collectAsState().value
                ?.takeIf { window == Window.Call }
                ?.let { remote -> { CallVideo(remote, Modifier.fillMaxSize()) } }
        },
        main = when (val current = where) {
            Where.Nothing -> null

            is Where.Transfer -> {
                {
                    LaunchedEffect(current) {
                        // Сторона задаётся тем, откуда пришли, а не переключателем на
                        // экране: «передаю» и «принимаю» — разные намерения, и путать их
                        // здесь дороже всего.
                        val virtualId = current.virtualUserId
                        if (virtualId != null) transfer.giveCode(virtualId) else transfer.takingSide(current.brought)
                    }
                    TransferScreen(
                        state = transferState,
                        onGiveCode = { current.virtualUserId?.let(transfer::giveCode) },
                        onCancel = { transfer.cancel() },
                        onCode = transfer::changedCode,
                        onPhrase = transfer::changedPhrase,
                        onTake = transfer::take,
                        // «Назад» — закрыть звено, а не открыть родителя по имени (беда 2026-11-18: из подокна,
                        // открытого не из родителя, такой «назад» уводил вперёд и замыкал круг).
                        onBack = { where = Where.Nothing },
                        onDone = {
                            where = Where.Nothing
                            transferState.taken?.let(onTransferTaken)
                        },
                    )
                }
            }

            is Where.Ownership -> {
                {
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
                    val isOwner = roleOf(current.kind, current.id) == io.tima.domain.chat.GroupRole.Owner
                    io.tima.feature.group.OwnershipScreen(
                        state = ownState,
                        title = current.title,
                        nameOf = { id -> peopleCards[id]?.line(PersonLook.DEFAULT, PERSON_FIRST_LINE)?.takeIf { it.isNotBlank() } ?: id.take(8) },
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
                                    social.refresh()
                                }
                            },
                            onCancel = {
                                scope.launch {
                                    val ok = network.invites.deleteEntity(kind, current.id, cancel = true)
                                    Journal.note(LogCode.NAV, "отменить удаление", "вид" to current.kind, "вышло" to ok)
                                    deleteTick++
                                    social.refresh()
                                }
                            },
                        ),
                    )
                }
            }

            is Where.Voice -> {
                {
                    val vs = voice
                    if (vs == null) {
                        LaunchedEffect(current) { where = Where.Nothing }
                    } else {
                        val st = vs.state.collectAsState().value
                        val peers by vs.peers.collectAsState()
                        LaunchedEffect(current) {
                            if (st.chat?.roomId != current.roomId) {
                                if (st.inside) vs.leave()
                                vs.enter(current.roomId, current.title)
                            }
                        }
                        LaunchedEffect(st.chat?.roomId) {
                            while (true) { vs.refresh(); kotlinx.coroutines.delay(5_000) }
                        }
                        val chat = st.chat
                        val staff = roleOf("community", current.communityId).let {
                            it == io.tima.domain.chat.GroupRole.Owner || it == io.tima.domain.chat.GroupRole.Admin
                        }
                        val youWord = Tima.words.socium.you
                        val nameOf: (String) -> String = { id ->
                            if (id == session.userId) youWord
                            else peopleCards[id]?.line(PersonLook.DEFAULT, PERSON_FIRST_LINE)?.takeIf { it.isNotBlank() } ?: id.take(8)
                        }
                        LaunchedEffect(chat?.present) { chat?.present?.let { people.want(it) } }
                        Column(androidx.compose.ui.Modifier.fillMaxSize()) {
                            st.trouble?.let { t ->
                                io.tima.core.ui.Trouble(
                                    when (t) {
                                        io.tima.core.network.VoiceEnterStep.Full -> Tima.words.socium.voiceFull
                                        io.tima.core.network.VoiceEnterStep.Kicked -> Tima.words.socium.voiceKicked
                                        else -> Tima.words.trouble.offline
                                    },
                                )
                            }
                            io.tima.feature.group.VoiceChatScreen(
                                title = current.title,
                                people = chat?.present.orEmpty().map { uid ->
                                    io.tima.feature.group.VoicePerson(uid, nameOf(uid), peers.any { it.userId == uid && it.speaking }, chat?.hostId == uid)
                                },
                                allowMute = chat?.allowMute ?: true,
                                mic = st.mic,
                                sound = st.sound,
                                paused = st.paused,
                                canTakeHost = chat != null && chat.hostAllowed && chat.hostId.isEmpty(),
                                onKick = if (chat != null && (staff || (chat.hostId == assembled.session.userId && chat.hostCanKick))) {
                                    { uid -> if (uid != assembled.session.userId) vs.kick(uid) }
                                } else {
                                    null
                                },
                                onTakeHost = { vs.host(assembled.session.userId) },
                                onMic = vs::mic,
                                onSound = vs::sound,
                                onText = chat?.groupId?.takeIf { it.isNotEmpty() }?.let { g -> { where = Where.Chat(g, current.title) } },
                                onLeave = { vs.leave(); where = Where.Nothing },
                                onBack = { where = Where.Nothing },
                            )
                            // Настройки чата — в «Управление → Звуковые чаты» сообщества (заказчик 2026-12-10: «все настройки вынесем
                            // в страницу сообщества Управление»).
                        }
                    }
                }
            }

            is Where.Thread -> {
                {
                    // «Написать» и «Обращения» (§1.9, СЦ15) — вид переписки и та же панель, что в ней (СЦ26, §1.13, 5).
                    val kind = io.tima.domain.chat.EntityKind.fromWire(current.kind) ?: io.tima.domain.chat.EntityKind.Group
                    val asEntity = current.userId.isNotEmpty()
                    var page by remember(current) { mutableStateOf<io.tima.domain.chat.ThreadPage?>(null) }
                    var tick by remember(current) { mutableStateOf(0) }
                    var outcome by remember(current) { mutableStateOf<io.tima.domain.chat.ThreadStep?>(null) }
                    var said by remember(current) { mutableStateOf<String?>(null) }
                    var blockAsk by remember(current) { mutableStateOf(false) }
                    LaunchedEffect(current, tick) {
                        val got = if (asEntity) network.threads.withPerson(kind, current.id, current.userId) else network.threads.mineWith(kind, current.id)
                        page = got
                        val last = got?.messages?.lastOrNull()?.messageId ?: 0L
                        if (last > 0) {
                            if (asEntity) network.threads.readAs(kind, current.id, current.userId, last) else network.threads.read(got!!.kind, got.entityId, last)
                        }
                    }
                    val w = Tima.words.socium
                    val offlineWord = Tima.words.trouble.offline
                    val stepWord: (io.tima.domain.chat.ThreadStep?) -> String? = { st ->
                        when (st) {
                            io.tima.domain.chat.ThreadStep.NotAccepting -> w.notAccepting
                            io.tima.domain.chat.ThreadStep.Blocked -> w.threadBlocked
                            io.tima.domain.chat.ThreadStep.PeopleLimit -> w.peopleLimit
                            io.tima.domain.chat.ThreadStep.Offline -> offlineWord
                            is io.tima.domain.chat.ThreadStep.Refused -> st.reason
                            else -> null
                        }
                    }
                    val post: suspend (ByteArray, String) -> Boolean = { body, preview ->
                        val p = page
                        val step = if (asEntity) {
                            network.threads.writeAs(kind, current.id, current.userId, body, preview)
                        } else {
                            network.threads.write(p?.kind ?: kind, p?.entityId ?: current.id, body, preview)
                        }
                        Journal.note(LogCode.NAV, "лента сущности: отправлено", "как" to if (asEntity) "entity" else "user", "итог" to (step::class.simpleName ?: "?"))
                        outcome = step
                        if (step == io.tima.domain.chat.ThreadStep.Sent) tick++
                        step == io.tima.domain.chat.ThreadStep.Sent
                    }
                    val uploads = remember(current) { SealedUploads({ network.media }) }
                    val sink = remember(current) {
                        BodySink(scope, uploads, current.kind, current.id, w.threadPhoto, w.contentVoice, offlineWord, { said = it }, post)
                    }
                    val chatId = "thread:" + current.kind + ":" + current.id + ":" + current.userId
                    val lines = remember(page) {
                        // От новых к старым — как у переписки (лента снизу вверх).
                        page?.messages.orEmpty().sortedByDescending { it.messageId }.map { m ->
                            val d = io.tima.core.encryption.TextBodyCodec.decodeLine(m.body)
                            entityLine(chatId, m.messageId, d?.text?.takeIf { it.isNotBlank() } ?: m.preview, d?.rich, m.fromEntity == asEntity, m.atMs, m.authorId)
                        }
                    }
                    val personName = peopleCards[current.userId]?.line(PersonLook.DEFAULT, PERSON_FIRST_LINE)?.takeIf { it.isNotBlank() } ?: current.userId.take(8)
                    Box(Modifier.fillMaxSize()) {
                        EntityChat(
                            title = if (asEntity) personName else current.title,
                            caption = if (asEntity) current.title else w.threadAbout,
                            lines = lines,
                            environment = environment,
                            uploads = uploads,
                            scope = scope,
                            sink = sink,
                            sendText = { text -> post(io.tima.core.encryption.TextBodyCodec.encodeTyped(text), text.take(120)) },
                            sendDoc = { doc ->
                                val body = io.tima.core.encryption.ComposedBodiesOverKodium.encode(doc, null)
                                body != null && post(body, io.tima.core.encryption.ComposedBodiesOverKodium.content(doc).displayText().take(120))
                            },
                            onBack = { where = Where.Nothing },
                            onHeader = { where = if (asEntity) Where.Person(current.userId) else Where.Showcase(current.kind, current.id, current.title) },
                            // Команда: «Заблокировать человека» — в «⋮» шапки (§1.13, макет).
                            onMore = if (asEntity) ({ blockAsk = true }) else null,
                            notice = said ?: stepWord(outcome),
                        )
                        val p = page
                        if (blockAsk && p != null) {
                            OneActionSheet(
                                title = personName,
                                action = if (p.blocked) w.unblockPerson else w.blockPerson,
                                onAction = {
                                    blockAsk = false
                                    scope.launch { network.threads.block(kind, current.id, current.userId, !p.blocked); tick++ }
                                },
                                onClose = { blockAsk = false },
                            )
                        }
                    }
                }
            }

            is Where.Appeals -> {
                {
                    val kind = io.tima.domain.chat.EntityKind.fromWire(current.kind) ?: io.tima.domain.chat.EntityKind.Group
                    var appeals by remember(current) { mutableStateOf<io.tima.domain.chat.Appeals?>(null) }
                    var tick by remember(current) { mutableStateOf(0) }
                    LaunchedEffect(current, tick) {
                        appeals = network.threads.appeals(kind, current.id)
                        appeals?.rows?.map { it.userId }?.let { people.want(it) }
                    }
                    io.tima.feature.group.AppealsScreen(
                        title = current.title,
                        appeals = appeals,
                        nameOf = { id -> peopleCards[id]?.line(PersonLook.DEFAULT, PERSON_FIRST_LINE)?.takeIf { it.isNotBlank() } ?: id.take(8) },
                        time = { ms -> if (ms > 0) sociumTime(ms) else "" },
                        onAccept = { on -> scope.launch { network.threads.setAccepts(kind, current.id, on); tick++ } },
                        onOpen = { row -> where = Where.Thread(current.kind, current.id, current.title, row.userId) },
                        onBack = { where = Where.Nothing },
                    )
                }
            }

            is Where.ChannelFeed -> {
                {
                    // Лента канала (СЦ27, §1.13, 6; §1.14, 4) — без пузыря (ПЛАН-(СЦ) §1.18, СЦ37–СЦ38): «Лента» или «Статья»,
                    // та же панель у команды; шапка ведёт на страницу канала, как у группы («О канале» нет). Хранится на
                    // устройстве (СЦ22): сохранённое — сразу, пришедший отрезок заменяет сохранённый.
                    var posts by remember(current) { mutableStateOf<List<io.tima.domain.chat.ChannelFeedPost>?>(null) }
                    // Ответ сервера получен (или его не будет — нет связи): по нему, а не по сохранённому, ищется первая
                    // непрочитанная (живьём на Samsung, 283, 2026-11-25: сохранённое без новой записи — черты не было).
                    var loaded by remember(current) { mutableStateOf(false) }
                    var tick by remember(current) { mutableStateOf(0) }
                    // Открыли на записи («Найти», «Показать в переписке») — сохранённое целиком, чтобы запись была в ленте.
                    var shown by remember(current) { mutableStateOf(if (current.jumpTo != null) 100_000 else 50) }
                    var said by remember(current) { mutableStateOf<String?>(null) }
                    var editor by remember(current) { mutableStateOf<EditorRequest?>(null) }
                    val cache = environment.socialCache
                    val keep: suspend (List<io.tima.domain.chat.ChannelFeedPost>, Long) -> Unit = { got, before ->
                        val from = got.minOfOrNull { it.postId } ?: 0L
                        val to = if (before > 0) before - 1 else Long.MAX_VALUE
                        cache.putPosts(current.channelId, if (got.size < 50) 1L else from, to, got.map { Triple(it.postId, it.atMs, it.raw) })
                    }
                    LaunchedEffect(current, tick, shown) {
                        val saved = cache.posts(current.channelId, shown).mapNotNull { io.tima.core.network.channelPostOf(it.third) }
                        if (saved.isNotEmpty()) posts = saved
                        val got = network.invites.channelPosts(current.channelId)
                        if (got != null) {
                            keep(got, 0L)
                            posts = cache.posts(current.channelId, shown).mapNotNull { io.tima.core.network.channelPostOf(it.third) }.ifEmpty { got }
                        } else if (saved.isEmpty()) {
                            posts = emptyList()
                        }
                        loaded = true
                        Journal.note(LogCode.NAV, "лента канала", "сохранено" to saved.size, "с сервера" to (got?.size ?: -1))
                    }
                    val role = roleOf("channel", current.channelId)
                    val staffHere = role == io.tima.domain.chat.GroupRole.Owner || role == io.tima.domain.chat.GroupRole.Moderator || role == io.tima.domain.chat.GroupRole.Admin
                    // Роль есть — канал в своих, то есть подписан (владелец подписан всегда). Нет — оценивать нельзя (3а#).
                    val subscribedHere = role != null
                    val w = Tima.words.socium
                    val offlineWord = Tima.words.trouble.offline
                    val of = io.tima.domain.chat.ShowcaseOf("channel", current.channelId)
                    val publish: suspend (ByteArray?, String) -> Boolean = { body, text ->
                        val ok = network.invites.channelPublish(current.channelId, text, body = body, nodes = listOf(text))
                        Journal.note(LogCode.NAV, "запись в канал", "тело" to (body != null), "вышло" to ok)
                        tick++
                        ok
                    }
                    val uploads = remember(current) { SealedUploads({ network.media }) }
                    val sink = remember(current) {
                        BodySink(scope, uploads, "channel", current.channelId, w.threadPhoto, w.contentVoice, offlineWord, { said = it }) { body, preview -> publish(body, preview) }
                    }
                    var channelMenu by remember(current) { mutableStateOf(false) }
                    val list = posts.orEmpty()
                    val byId = remember(list) { list.associateBy { it.postId } }
                    val lines = remember(list) {
                        // От новых к старым — как у переписки (лента снизу вверх).
                        list.sortedByDescending { it.postId }.map { p ->
                            val line = entityLine("channel:" + current.channelId, p.postId, p.text, channelRich(p), false, p.atMs, p.authorId, replies = p.comments, level = p.level)
                            // Служебная запись (2026-12-10, «В2а») — строкой по центру, без откликов.
                            if (p.system.isEmpty()) line else line.copy(
                                display = io.tima.domain.chat.MessageDisplay.SYSTEM, rich = null,
                                text = wordsNowSocium.communityLinkLine(channel = true, title = p.text, linked = p.system == "community_linked"),
                            )
                        }
                    }
                    // «Лента» или «Статья» — своя у каждого канала, новый канал — «Лентой»; «Показать кнопку в шапке» — одна на
                    // все каналы (§1.18, 8).
                    val looks by remember { environment.settings.all() }.collectAsState(emptyMap())
                    val article = looks[ChannelLookKeys.MODE + current.channelId] == ChannelLookKeys.ARTICLE
                    val headerButton = looks[ChannelLookKeys.BUTTON] == "1"
                    val setArticle: (Boolean) -> Unit = { on ->
                        scope.launch { runCatching { environment.settings.put(ChannelLookKeys.MODE + current.channelId, if (on) ChannelLookKeys.ARTICLE else ChannelLookKeys.FEED) } }
                        Journal.note(LogCode.NAV, "вид канала", "статья" to on)
                    }
                    // Эмоции и пальцы меняются нажатием сразу; сервер отвечает — его ответ главнее.
                    val reactionsNow = remember(current) { androidx.compose.runtime.mutableStateMapOf<Long, io.tima.domain.chat.Reactions>() }
                    val votesNow = remember(current) { androidx.compose.runtime.mutableStateMapOf<Long, Int>() }
                    var rateFor by remember(current) { mutableStateOf<ChatLine?>(null) }
                    var askSubscribe by remember(current) { mutableStateOf(false) }
                    var chosen by remember(current) { mutableStateOf<List<ChatLine>>(emptyList()) }
                    var forwardChosen by remember(current) { mutableStateOf(false) }
                    var pinnedId by remember(current) { mutableStateOf(0L) }
                    LaunchedEffect(current) { network.reactions.channelPin(current.channelId)?.let { pinnedId = it } }
                    // Первая непрочитанная — по последней записи, которую это устройство уже показывало (§1.18, 10).
                    // Считается один раз за открытие, по ответу сервера; отметка «показано» идёт за новыми записями, пока
                    // лента открыта, — пришедшее при открытой ленте в следующий раз новым не считается.
                    var firstUnread by remember(current) { mutableStateOf(-1L) }
                    val newest = list.maxOfOrNull { it.postId } ?: 0L
                    LaunchedEffect(current, loaded, newest) {
                        if (!loaded || newest <= 0) return@LaunchedEffect
                        val key = ChannelLookKeys.SEEN + current.channelId
                        if (firstUnread < 0) {
                            val seen = runCatching { environment.settings.all().first()[key] }.getOrNull()?.toLongOrNull() ?: 0L
                            firstUnread = if (seen <= 0) 0L else list.filter { it.postId > seen }.minOfOrNull { it.postId } ?: 0L
                        }
                        runCatching { environment.settings.put(key, newest.toString()) }
                    }
                    // Число канала гаснет, когда его ленту увидели (заказчик 2026-11-30, «1а#»): столько же на экране, как у группы.
                    // Пока лента на экране — новое в ней не уведомляет, а пришедшая запись подгружается в ленту.
                    val feedSeen = rememberSeen(current.channelId)
                    DisposableEffect(current.channelId, feedSeen) {
                        if (feedSeen) assembled.notices.watching(current.channelId)
                        onDispose { if (feedSeen) assembled.notices.watching(null) }
                    }
                    val liveTop = sociumTops["channel:${current.channelId}"]?.topId ?: 0L
                    LaunchedEffect(current.channelId, liveTop) {
                        if (loaded && liveTop > newest && newest > 0) tick++
                    }
                    LaunchedEffect(current.channelId, feedSeen, loaded, newest) {
                        if (!feedSeen || !loaded || newest <= 0) return@LaunchedEffect
                        assembled.liveStates?.readEntity("channel", current.channelId, newest)
                        assembled.notices.channelViewed(current.channelId, "лента канала просмотрена")
                    }
                    val reactionsOf: (ChatLine) -> io.tima.domain.chat.Reactions = { line ->
                        reactionsNow[line.serverId]
                            ?: byId[line.serverId]?.let { io.tima.domain.chat.Reactions(it.reactions, it.myEmotion) }
                            ?: io.tima.domain.chat.Reactions()
                    }
                    val records = io.tima.feature.chat.RecordLook(
                        reactions = reactionsOf,
                        vote = { line -> votesNow[line.serverId] ?: byId[line.serverId]?.myVote ?: 0 },
                        // Пальцы — подписчику; команда свой канал себе не подбирает.
                        voting = !staffHere,
                        comments = { line -> byId[line.serverId]?.let { it.comments to it.commentsClosed } ?: (0 to false) },
                        onEmotions = { line -> if (subscribedHere) rateFor = line else askSubscribe = true },
                        onComments = { line ->
                            val post = byId[line.serverId]
                            commentsTop = CommentsTop(
                                kind = "channel", entityId = current.channelId, postId = line.serverId, title = current.title,
                                reactions = reactionsOf(line),
                                vote = if (staffHere) null else votesNow[line.serverId] ?: post?.myVote ?: 0,
                                count = post?.comments ?: 0, closed = post?.commentsClosed ?: false,
                            )
                            where = Where.Comments(current.channelId, line.serverId)
                        },
                        onVote = { line, v ->
                            if (!subscribedHere) {
                                askSubscribe = true
                            } else {
                                val was = votesNow[line.serverId] ?: byId[line.serverId]?.myVote ?: 0
                                votesNow[line.serverId] = v
                                scope.launch { if (!network.reactions.vote(current.channelId, line.serverId, v)) votesNow[line.serverId] = was }
                                Journal.note(LogCode.NAV, "палец записи", "оценка" to v)
                            }
                        },
                        onMenu = {},
                        article = article,
                    )
                    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
                    val shareOut = remember { io.tima.core.contacts.platformInvite() }
                    val chatWords = Tima.words.chat
                    val pickLevel = "channel:" + current.channelId
                    val pickOne: (ChatLine) -> Unit = { line ->
                        scope.launch {
                            val result = runCatching { environment.picks.add(pickLevel, "channel:" + current.channelId, line.serverId) }.getOrNull()
                            said = when (result) {
                                io.tima.domain.chat.PickResult.Added -> chatWords.picked
                                io.tima.domain.chat.PickResult.Already -> chatWords.pickedAlready
                                io.tima.domain.chat.PickResult.Full -> chatWords.picksFull
                                else -> null
                            }
                        }
                    }
                    Box(Modifier.fillMaxSize()) {
                        EntityChat(
                            title = current.title,
                            caption = typeOf("channel", current.channelId).let { t ->
                                if (t.secret) w.secretChannel else if (t.reach == io.tima.domain.chat.EntityReach.Public) w.publicChannel else w.channel
                            },
                            lines = lines,
                            environment = environment,
                            uploads = uploads,
                            scope = scope,
                            sink = sink,
                            sendText = { text -> publish(io.tima.core.encryption.TextBodyCodec.encodeTyped(text), text) },
                            sendDoc = { d ->
                                val body = io.tima.core.encryption.ComposedBodiesOverKodium.encode(d, null)
                                body != null && publish(body, io.tima.core.encryption.ComposedBodiesOverKodium.content(d).displayText())
                            },
                            onBack = { where = Where.Nothing },
                            canWrite = staffHere,
                            onHeader = { where = Where.Showcase("channel", current.channelId, current.title) },
                            onMore = { channelMenu = true },
                            // Комментарии — областью плашки под записью (§1.18, 8), а не строкой «Комментарии · N».
                            onThread = { postId ->
                                val post = byId[postId]
                                commentsTop = CommentsTop(
                                    kind = "channel", entityId = current.channelId, postId = postId, title = current.title,
                                    reactions = reactionsNow[postId]
                                        ?: post?.let { io.tima.domain.chat.Reactions(it.reactions, it.myEmotion) }
                                        ?: io.tima.domain.chat.Reactions(),
                                    vote = if (staffHere) null else votesNow[postId] ?: post?.myVote ?: 0,
                                    count = post?.comments ?: 0, closed = post?.commentsClosed ?: false,
                                )
                                where = Where.Comments(current.channelId, postId)
                            },
                            banner = if (list.size >= shown) ({
                                io.tima.core.ui.Button(
                                    w.channelMore,
                                    onClick = {
                                        scope.launch {
                                            val oldest = list.minOfOrNull { it.postId } ?: return@launch
                                            network.invites.channelPosts(current.channelId, before = oldest)?.let { keep(it, oldest) }
                                            shown += 50
                                        }
                                    },
                                    kind = io.tima.core.ui.ButtonKind.Quiet,
                                    modifier = androidx.compose.ui.Modifier.padding(horizontal = io.tima.core.ui.TimaSpacing.about3).testTag(io.tima.feature.group.ChannelFeedTags.MORE),
                                )
                            }) else null,
                            // Меню записи — у всех (§1.18, 8): своих и чужих записей у канала нет — модератор и выше правит и
                            // удаляет любую, закрепляет; подписчику — поделиться, скопировать, в указатели, выбрать несколько.
                            menu = { line ->
                                val p = byId[line.serverId]
                                EntityMenu(
                                    own = staffHere,
                                    onShare = line.text?.takeIf { it.isNotBlank() }?.let { text ->
                                        {
                                            if (!shareOut.share(text)) {
                                                clipboard.setText(androidx.compose.ui.text.AnnotatedString(text))
                                                said = chatWords.copied
                                            }
                                        }
                                    },
                                    onPick = { pickOne(line) },
                                    onChoose = { chosen = listOf(line) },
                                    // «Сохранить на Стену» — ссылкой на запись канала; секретный канал — нельзя (ПЛАН-(ОЛ) §4).
                                    onSaveToWall = if (socialState.channels.firstOrNull { it.channelId == current.channelId }?.secret == true || line.serverId <= 0) null else ({
                                        scope.launch { wallKit.saveRefs("channel", current.channelId, listOf(line))?.let { said = it } }
                                    }),
                                    onPin = if (staffHere) ({
                                        val next = if (pinnedId == line.serverId) null else line.serverId
                                        scope.launch { if (network.reactions.setChannelPin(current.channelId, next)) pinnedId = next ?: 0L }
                                    }) else null,
                                    pinned = pinnedId == line.serverId,
                                    onEdit = p?.takeIf { staffHere }?.let { post ->
                                        val doc = post.bodyB64.takeIf { it.isNotEmpty() }?.let { b ->
                                            runCatching {
                                                io.tima.core.encryption.TextBodyCodec.editDoc(
                                                    kotlin.io.encoding.Base64.UrlSafe.withPadding(kotlin.io.encoding.Base64.PaddingOption.ABSENT_OPTIONAL).decode(b), emptyList(),
                                                )
                                            }.getOrNull()
                                        } ?: io.tima.core.encryption.ComposedBodiesOverKodium.openDoc(post.nodes, post.markup)
                                        doc?.let { d0 ->
                                            {
                                                editor = EditorRequest(d0, title = w.editingTitle) { d ->
                                                    val text = io.tima.core.encryption.ComposedBodiesOverKodium.content(d).displayText()
                                                    network.showcase.editOpen(of, post.postId, io.tima.domain.chat.OpenBody(text, listOf(text), ""),
                                                        io.tima.core.encryption.ComposedBodiesOverKodium.encode(d, null)).also { tick++ }
                                                }
                                            }
                                        }
                                    },
                                    onDelete = if (staffHere) ({ scope.launch { network.showcase.deleteOpen(of, line.serverId); tick++ } }) else null,
                                )
                            },
                            records = records,
                            firstUnread = firstUnread.coerceAtLeast(0L),
                            // Значок в шапке — режим, в который переключит (3а#), по настройке «Показать кнопку в шапке».
                            headerExtra = if (headerButton) ({
                                Box(
                                    Modifier.size(io.tima.core.ui.TimaSizes.iconButton)
                                        .background(Tima.colors.text.copy(alpha = 0.06f), androidx.compose.foundation.shape.CircleShape)
                                        .clickable { setArticle(!article) }
                                        .testTag(io.tima.feature.chat.RecordTags.MODE),
                                    contentAlignment = androidx.compose.ui.Alignment.Center,
                                ) { io.tima.feature.chat.RecordIcon(io.tima.feature.chat.modeIcon(toArticle = !article), Tima.colors.text) }
                            }) else null,
                            choosing = EntityChoosing(
                                chosen = chosen.map { it.dedupKey }.toSet(),
                                toggle = { line ->
                                    chosen = if (chosen.any { it.dedupKey == line.dedupKey }) chosen.filterNot { it.dedupKey == line.dedupKey } else chosen + line
                                },
                                bar = {
                                    io.tima.feature.chat.SelectionBar(
                                        count = chosen.size,
                                        onPick = { chosen.forEach(pickOne); chosen = emptyList() },
                                        onCopy = chosen.filter { !it.text.isNullOrBlank() }.takeIf { it.isNotEmpty() }?.let { texts ->
                                            {
                                                clipboard.setText(androidx.compose.ui.text.AnnotatedString(texts.sortedBy { it.atMs }.mapNotNull { it.text }.joinToString("\n\n")))
                                                said = chatWords.copied
                                                chosen = emptyList()
                                            }
                                        },
                                        onForward = if (listState.chats.isNotEmpty()) ({ forwardChosen = true }) else null,
                                        onDelete = if (staffHere) ({
                                            val ids = chosen.map { it.serverId }
                                            chosen = emptyList()
                                            scope.launch { ids.forEach { network.showcase.deleteOpen(of, it) }; tick++ }
                                        }) else null,
                                        onClose = { chosen = emptyList() },
                                    )
                                },
                                clear = { chosen = emptyList() },
                            ),
                            onInnerBack = {
                                when {
                                    rateFor != null -> { rateFor = null; true }
                                    askSubscribe -> { askSubscribe = false; true }
                                    forwardChosen -> { forwardChosen = false; true }
                                    else -> false
                                }
                            },
                            pins = EntityPins(
                                ids = listOfNotNull(pinnedId.takeIf { it > 0 }),
                                may = staffHere,
                                onUnpin = if (staffHere) ({ scope.launch { if (network.reactions.setChannelPin(current.channelId, null)) pinnedId = 0L } }) else null,
                            ),
                            editorRequest = editor,
                            onEditorClosed = { editor = null },
                            notice = said,
                            jumpPlace = current.jumpTo?.let { target ->
                                jumpBuffers?.let { buffers ->
                                    val chat = "channel:" + current.channelId
                                    io.tima.feature.chat.JumpPlace(
                                        buffers = buffers,
                                        chatId = chat,
                                        key = io.tima.domain.chat.JumpBuffer.keyOf(chat, false),
                                        jumpTo = target,
                                    )
                                }
                            },
                        )
                        if (channelMenu) {
                            val key = "channel:${current.channelId}"
                            io.tima.feature.chat.ChatMenuSheet(
                                sections = communityShelves,
                                currentSection = entitySections[key].orEmpty(),
                                onMoveTo = { sectionId -> moveEntityTo(key, sectionId) },
                                onClose = { channelMenu = false },
                                group = true,
                                notifyOff = assembled.liveStates?.let { key in mutedAll },
                                onNotifyOff = assembled.liveStates?.let { l -> { off: Boolean -> l.mute("channel", current.channelId, off) } },
                                title = Tima.words.socium.channelSettings,
                                // «Лента» ↔ «Статья» — первым и крупнее; «Показать кнопку в шапке» — одна на все каналы (§1.18, 8).
                                mode = io.tima.feature.chat.ModeTile(
                                    title = if (article) w.modeFeed else w.modeArticle,
                                    about = (if (article) w.modeFeedAbout else w.modeArticleAbout) + " — " + w.modeSwitch,
                                    icon = io.tima.feature.chat.modeIcon(toArticle = !article),
                                    onClick = { setArticle(!article) },
                                ),
                                headerButton = headerButton,
                                onHeaderButton = { on -> scope.launch { runCatching { environment.settings.put(ChannelLookKeys.BUTTON, if (on) "1" else "0") } } },
                            )
                        }
                        // «Оценка» (§1.18, 9): одна эмоция, можно сменить или снять; ниже — все, что уже поставлены.
                        rateFor?.let { line ->
                            io.tima.feature.chat.EmotionSheet(
                                reactions = reactionsOf(line),
                                onPick = { e ->
                                    val before = reactionsOf(line)
                                    reactionsNow[line.serverId] = before.with(e)
                                    scope.launch {
                                        val after = network.reactions.react("channel", current.channelId, line.serverId, e)
                                        reactionsNow[line.serverId] = after ?: before
                                    }
                                    Journal.note(LogCode.NAV, "эмоция записи", "эмоция" to (e ?: "снята"))
                                },
                                onClose = { rateFor = null },
                            )
                        }
                        // Не подписчик нажал эмоции или палец — объяснение и «Подписаться» (3а#).
                        if (askSubscribe) {
                            io.tima.feature.chat.SubscribeAsk(
                                onSubscribe = {
                                    scope.launch {
                                        val ok = network.channels.subscribe(current.channelId, true)
                                        Journal.note(LogCode.NAV, "подписаться на канал", "откуда" to "оценка", "итог" to ok.toString())
                                        social.refresh()
                                    }
                                },
                                onClose = { askSubscribe = false },
                            )
                        }
                        // Переслать выбранное — в переписку из списка, текстом (§1.18, 8).
                        if (forwardChosen) {
                            val targets = listState.chats.map { it.chatId to (it.title ?: chatWords.nameless) }
                            io.tima.feature.chat.ChoiceSheet(
                                title = chatWords.photoForwardTitle,
                                items = targets.map { io.tima.feature.chat.Choice(title = it.second) },
                                empty = chatWords.photoForwardTitle,
                                onCancel = { forwardChosen = false },
                                onPick = { i ->
                                    val (target, title) = targets[i]
                                    val items = chosen.sortedBy { it.atMs }.mapNotNull { l -> l.text?.takeIf { it.isNotBlank() }?.let { io.tima.feature.chat.Forwarded.Text(it, marks = false) } }
                                    forwardChosen = false
                                    chosen = emptyList()
                                    if (items.isNotEmpty()) {
                                        forwardItems = target to items
                                        where = Where.Chat(target, title)
                                    }
                                },
                            )
                        }
                    }
                }
            }

            is Where.Roles -> {
                {
                    // Журнал ролей (СЦ6); у канала и сообщества — ещё модераторы или админы списком.
                    val kind = io.tima.domain.chat.EntityKind.fromWire(current.kind) ?: io.tima.domain.chat.EntityKind.Group
                    val group = kind == io.tima.domain.chat.EntityKind.Group
                    var entries by remember(current) { mutableStateOf<List<io.tima.domain.chat.RoleLogEntry>?>(null) }
                    var staff by remember(current) { mutableStateOf<List<String>?>(if (group) null else emptyList()) }
                    // Админы канала (СЦ21): подпись в строке, «Назначить админом» — владельцу, админ снимает только модераторов.
                    var channelAdmins by remember(current) { mutableStateOf<Set<String>>(emptySet()) }
                    val channel = kind == io.tima.domain.chat.EntityKind.Channel
                    val myRole = roleOf(current.kind, current.id)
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
                            else peopleCards[id]?.line(PersonLook.DEFAULT, PERSON_FIRST_LINE)?.takeIf { it.isNotBlank() } ?: id.take(8)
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
            }

            is Where.Invite -> {
                {
                    val store = remember(current) { io.tima.feature.group.InviteStore(network.invites, scope, current.inviteId) }
                    val inviteState by store.state.collectAsState()
                    LaunchedEffect(current) { store.refresh() }
                    io.tima.feature.group.InviteScreen(
                        state = inviteState,
                        onAccept = { Journal.note(LogCode.NAV, "приглашение", "итог" to "accept"); store.answer(true) },
                        onDecline = { Journal.note(LogCode.NAV, "приглашение", "итог" to "decline"); store.answer(false) },
                        onTell = store::tell,
                        onOpen = { inv ->
                            where = when (inv.kind) {
                                io.tima.domain.chat.EntityKind.Community -> Where.Community(inv.entityId)
                                io.tima.domain.chat.EntityKind.Group -> Where.Chat(inv.entityId, inv.title)
                                else -> Where.Showcase(inv.kind.wire, inv.entityId, inv.title)
                            }
                        },
                        onBack = { where = Where.Nothing },
                    )
                }
            }

            is Where.EntityReplies -> {
                {
                    // Ответы на мои комментарии в одной сущности (2026-12-09): тот же запрос, что у «Ответов», — свои строки.
                    var list by remember(current) { mutableStateOf<List<io.tima.domain.chat.CommentReplyRow>?>(null) }
                    LaunchedEffect(current) {
                        list = assembled.groupAnswers.list()
                            ?.filter { it.kind == current.kind && it.entityId == current.id }
                            ?.sortedByDescending { it.atMs }
                            ?: emptyList()
                        // Текст закрытой группы сервер не отдаёт — строки дополняются по мере открытия, верхние первыми.
                        for (r in list.orEmpty().filter { it.inChat && it.text.isBlank() }.take(ANSWER_TEXTS)) {
                            val text = assembled.groupAnswers.textOf(r)?.let { insideText(it, wordsNow) } ?: continue
                            list = list?.map { if (it.inChat && it.commentId == r.commentId) it.copy(text = text) else it }
                        }
                    }
                    io.tima.feature.group.EntityRepliesScreen(
                        title = current.title,
                        replies = list,
                        name = { uid -> bookState.all.firstOrNull { it.userId == uid }?.name ?: uid.take(8) },
                        time = { ms -> if (ms > 0) sociumTime(ms) else "" },
                        // Как по указателю: к комментарию — вложение раскрывается, комментарий подсвечивается.
                        onOpen = open@{ r ->
                            if (r.inChat) {
                                // Ответ в переписке группы — она сама, у этого сообщения (ПЛАН-(УО) §5).
                                Journal.note(LogCode.NAV, "ответы: к сообщению группы", "упоминание" to r.mention)
                                where = Where.Chat(r.entityId, current.title.ifBlank { null }, jumpTo = r.commentId)
                                return@open
                            }
                            Journal.note(LogCode.NAV, "ответы: к комментарию", "вид" to r.kind, "вложен" to (r.threadCommentId > 0))
                            commentsTop = CommentsTop(
                                kind = r.kind, entityId = r.entityId, postId = r.messageId,
                                title = current.title, reactions = io.tima.domain.chat.Reactions(),
                                vote = null, count = 0, closed = false, known = false,
                            )
                            where = Where.Comments(
                                r.entityId, r.messageId, kind = r.kind, fromShowcase = r.kind != "channel",
                                focus = r.commentId, focusThread = r.threadCommentId,
                            )
                        },
                        onBack = { where = Where.Nothing },
                    )
                }
            }

            is Where.LinkMissing -> {
                {
                    io.tima.feature.group.LinkMissingScreen(current.link, current.offline, onBack = { where = Where.Nothing })
                }
            }

            is Where.Community -> {
                {
                    val store = remember(current) {
                        CommunityStore(network.communities, scope, current.communityId)
                    }
                    val communityState by store.state.collectAsState()
                    LaunchedEffect(current) { store.refresh() }
                    // «⋮» сообщества (ПЛАН-(ВС) 15): раздел каталога и уведомления, как у канала.
                    var communityMenu by remember(current) { mutableStateOf(false) }
                    val openCommunityItem: (io.tima.domain.chat.CommunityItem) -> Unit = { item ->
                        if (item.kind == CommunityKinds.GROUP) {
                            // Не вступившему — «Описание», а не пустая переписка (ПЛАН-(ЗО) ЗО4).
                            where = if (socialState.mine.any { it.groupId == item.id }) {
                                Where.Chat(item.id, item.title)
                            } else {
                                Where.Showcase("group", item.id, item.title)
                            }
                        } else if (item.kind == CommunityKinds.CHANNEL) {
                            // Канал внутри сообщества — его лента, как из каталога (ПЛАН-(ВС) 13).
                            where = Where.ChannelFeed(item.id, item.title)
                        }
                    }
                    Box(Modifier.fillMaxSize()) {
                    // Закрепление «Звуковые чаты» (2026-12-10): чаты сообщества — при входе, при входе и выходе из чата и
                    // раз в 10 с; прежний список грузился раз при открытии, и вышедший оставался «внутри» (беда 2026-12-10).
                    var folderRooms by remember(current) { mutableStateOf<List<io.tima.core.network.VoiceChatInfo>?>(null) }
                    if (voice != null) {
                        LaunchedEffect(current, voiceState?.inside, voiceState?.chat?.roomId) {
                            while (true) {
                                network.voiceChats.list(current.communityId)?.let { folderRooms = it }
                                kotlinx.coroutines.delay(10_000)
                            }
                        }
                    }
                    val myRoomHere = voiceState?.takeIf { it.inside }?.chat?.takeIf { it.communityId == current.communityId }
                    val pin = folderRooms?.takeIf { it.isNotEmpty() }?.let { list ->
                        val mine = myRoomHere?.let { m -> list.firstOrNull { it.roomId == m.roomId } ?: m }
                        io.tima.feature.group.VoicePin(
                            rooms = list.size,
                            talking = list.sumOf { it.present.size },
                            mine = mine?.title?.ifBlank { voiceState?.title.orEmpty() },
                            mineNow = mine?.present?.size ?: 0,
                            mineMax = mine?.maxParticipants ?: 0,
                        )
                    }
                    CommunityScreen(
                        onMenu = { communityMenu = true },
                        state = communityState,
                        onBack = { where = Where.Nothing },
                        // Строка — та же, что в «Каталоге» (2026-12-10: «отображение как в общей ленте Социум Каталог»).
                        itemRow = { item ->
                            val type = typeOf(item.kind, item.id).let { t0 ->
                                if (item.personal && !insideOf(item.kind, item.id)) t0.copy(reach = io.tima.domain.chat.EntityReach.Personal) else t0
                            }
                            val look = sociumLook(item.kind, item.id)
                            io.tima.feature.group.EntityRow(
                                title = item.title,
                                type = type,
                                role = roleOf(item.kind, item.id),
                                look = look,
                                onClick = { openCommunityItem(item) },
                                avatar = {
                                    io.tima.core.ui.Avatar(
                                        letters = item.title.take(2).uppercase(),
                                        picture = look.picture,
                                        size = io.tima.core.ui.LocalListLook.current.avatar,
                                    )
                                },
                            )
                        },
                        // Элемент состава открывается тем же экраном, что и обычно: сообщество ничем не владеет.
                        onOpenItem = { item -> openCommunityItem(item) },
                        onAbout = { where = Where.Showcase("community", current.communityId, communityState.title) },
                        avatarPicture = entityAvatars["community:${current.communityId}"]?.let { "tima-media://$it" },
                        voicePin = pin,
                        onVoicePin = { where = Where.VoiceRooms(current.communityId, communityState.title) },
                    )
                    if (communityMenu) {
                        val key = "community:${current.communityId}"
                        io.tima.feature.chat.ChatMenuSheet(
                            sections = communityShelves,
                            currentSection = entitySections[key].orEmpty(),
                            onMoveTo = { sectionId -> moveEntityTo(key, sectionId) },
                            onClose = { communityMenu = false },
                            group = true,
                            notifyOff = assembled.liveStates?.let { key in mutedAll },
                            onNotifyOff = assembled.liveStates?.let { l -> { off: Boolean -> l.mute("community", current.communityId, off) } },
                            title = Tima.words.socium.communitySettings,
                        )
                    }
                    }
                }
            }

            is Where.VoiceRooms -> {
                {
                    // Список звуковых чатов (2026-12-10, 3а): при входе, при входе и выходе из чата и раз в 5 с.
                    var rooms by remember(current) { mutableStateOf<List<io.tima.core.network.VoiceChatInfo>?>(null) }
                    var loaded by remember(current) { mutableStateOf(false) }
                    LaunchedEffect(current, voiceState?.inside, voiceState?.chat?.roomId) {
                        while (true) {
                            val got = network.voiceChats.list(current.communityId)
                            if (got != null || !loaded) rooms = got
                            loaded = true
                            kotlinx.coroutines.delay(5_000)
                        }
                    }
                    val mine = voiceState?.takeIf { it.inside }?.chat?.roomId
                    io.tima.feature.group.VoiceRoomsScreen(
                        title = current.title,
                        rooms = if (loaded) rooms?.map { voiceRoomLine(it, mine) } else emptyList(),
                        loaded = loaded,
                        onEnter = { r ->
                            Journal.note(LogCode.NAV, "звуковые чаты: в чат", "наш" to r.mine.toString())
                            where = Where.Voice(r.roomId, r.title, current.communityId)
                        },
                        onBack = { where = Where.Nothing },
                    )
                }
            }

            is Where.ManageVoice -> {
                {
                    var rooms by remember(current) { mutableStateOf<List<io.tima.core.network.VoiceChatInfo>?>(null) }
                    var loaded by remember(current) { mutableStateOf(false) }
                    var tick by remember(current) { mutableStateOf(0) }
                    LaunchedEffect(current, tick) {
                        rooms = network.voiceChats.list(current.id)
                        loaded = true
                    }
                    val mine = voiceState?.takeIf { it.inside }?.chat?.roomId
                    io.tima.feature.group.ManageVoiceScreen(
                        title = current.title,
                        rooms = if (loaded) rooms?.map { voiceRoomLine(it, mine) } else emptyList(),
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
                                voice?.refresh()
                            }
                        },
                        onBack = { where = Where.Nothing },
                    )
                }
            }

            is Where.ManageComposition -> {
                {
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
            }

            is Where.Showcase -> {
                {
                    // Открыто ссылкой — названия в переходе нет (2026-11-25: шапка была пустой): с сервера, у несекретных.
                    var linkTitle by remember(current.kind, current.id) { mutableStateOf("") }
                    LaunchedEffect(current.kind, current.id, current.title) {
                        if (current.title.isBlank()) {
                            val k = io.tima.domain.chat.EntityKind.fromWire(current.kind) ?: io.tima.domain.chat.EntityKind.Group
                            network.invites.titles(k, listOf(current.id))[current.id]?.let { linkTitle = it }
                        }
                    }
                    val shownTitle = current.title.ifBlank { linkTitle }
                    // Подписка на канал (2026-11-25: «Подписаться» у канала молчала — ветки не было).
                    val subscribeChannel: (String, Boolean) -> Unit = { channelId, on ->
                        scope.launch {
                            val ok = network.channels.subscribe(channelId, on)
                            Journal.note(LogCode.NAV, if (on) "подписаться на канал" else "отписаться от канала", "итог" to ok.toString())
                            social.refresh()
                        }
                    }
                    ShowcaseWindow(
                        of = io.tima.domain.chat.ShowcaseOf(current.kind, current.id),
                        title = shownTitle,
                        source = assembled.receiver.showcase,
                        showcaseApi = network.showcase,
                        scope = scope,
                        // Своё положение: группа — в составе ли, сообщество — подписан ли; владелец.
                        member = when (current.kind) {
                            "group" -> socialState.mine.any { it.groupId == current.id }
                            "community" -> socialState.communities.any { it.communityId == current.id }
                            else -> true
                        },
                        owner = when (current.kind) {
                            "group" -> socialState.mine.firstOrNull { it.groupId == current.id }?.myRole == io.tima.domain.chat.GroupRole.Owner
                            "community" -> socialState.communities.firstOrNull { it.communityId == current.id }?.owner == true
                            else -> false
                        },
                        onJoin = {
                            when (current.kind) {
                                "group" -> social.ask(current.id)
                                "community" -> scope.launch { network.communities.subscribe(current.id, true); social.refresh() }
                                "channel" -> subscribeChannel(current.id, true)
                            }
                        },
                        // Группа — переписка с редактором; сообщество — редактор здесь же.
                        onGroupSuper = { doc ->
                            superDraft = current.id to io.tima.domain.chat.ShowcaseDraft(doc)
                            where = Where.Chat(current.id, shownTitle)
                        },
                        onBack = { where = Where.Nothing },
                        // Комментарии и оценка сообщения «Описания» — по настройке сущности (§1.18, 11).
                        onComments = { line, extra ->
                            showcaseOpen = line to extra
                            val teamHere = roleOf(current.kind, current.id).let { r ->
                                r == io.tima.domain.chat.GroupRole.Owner || r == io.tima.domain.chat.GroupRole.Admin ||
                                    r == io.tima.domain.chat.GroupRole.Moderator
                            }
                            commentsTop = CommentsTop(
                                // Название — показанное (живьём 297: «Описание», открытое ссылкой, давало шапке комментариев пустое — «+»).
                                kind = current.kind, entityId = current.id, postId = line.serverId, title = shownTitle,
                                reactions = extra?.reactions ?: io.tima.domain.chat.Reactions(),
                                // Пальцы — только у канала и не команде (§1.18, 4а).
                                vote = if (current.kind == "channel" && !teamHere) extra?.myVote ?: 0 else null,
                                count = extra?.comments ?: 0, closed = extra?.commentsClosed ?: false,
                            )
                            Journal.note(LogCode.SHOWCASE, "комментарии описания", "вид" to current.kind)
                            where = Where.Comments(current.id, line.serverId, kind = current.kind, fromShowcase = true)
                        },
                        tabs = { pageTabBar(current.kind, current.id, shownTitle, io.tima.feature.group.PageTab.About) },
                        jumpTo = current.jumpTo,
                        // Шапка — туда же, куда строка сущности в «Социуме» (заказчик 2026-12-09: «из описания попасть туда
                        // нельзя никак»): группа — переписка, канал — лента, сообщество — его страница. Группа — только
                        // участнику, закрытый канал — подписчику: остальным там ничего не покажут. Под «Описанием» уже
                        // есть это место — навигатор возвращает к нему, цепочка не растёт.
                        onHeader = when (current.kind) {
                            "group" -> if (insideOf("group", current.id)) ({
                                Journal.note(LogCode.NAV, "описание: шапка", "к" to "переписке")
                                where = Where.Chat(current.id, shownTitle)
                            }) else null
                            "channel" -> if (insideOf("channel", current.id) ||
                                typeOf("channel", current.id).reach == io.tima.domain.chat.EntityReach.Public
                            ) ({
                                Journal.note(LogCode.NAV, "описание: шапка", "к" to "ленте")
                                where = Where.ChannelFeed(current.id, shownTitle)
                            }) else null
                            else -> ({
                                Journal.note(LogCode.NAV, "описание: шапка", "к" to "сообществу")
                                where = Where.Community(current.id)
                            })
                        },
                        top = {
                            val kind = current.kind
                            val id = current.id
                            val role = roleOf(kind, id)
                            // Число участников или подписчиков (§4б п. 9) — с сервера при входе на страницу.
                            val inside = when (kind) {
                                "group" -> socialState.mine.any { it.groupId == id }
                                "community" -> socialState.communities.any { it.communityId == id }
                                else -> socialState.channels.any { it.channelId == id }
                            }
                            // Сущности нет в списках «Социума» (только что создана, открыта ссылкой сразу после) — списки
                            // заново: иначе владелец видел «Не подписан» и «Подписаться» (живьём 300, 2026-12-09).
                            LaunchedEffect(kind, id) {
                                if (!inside && role == null) {
                                    Journal.note(LogCode.NAV, "описание: списки заново", "вид" to kind)
                                    social.refresh()
                                }
                            }
                            // Вступил или вышел — число заново (2026-11-25: после «Подписаться» оставалось прежним).
                            var pageCount by remember(kind, id) { mutableStateOf<Int?>(null) }
                            LaunchedEffect(kind, id, inside) {
                                val k = io.tima.domain.chat.EntityKind.fromWire(kind) ?: io.tima.domain.chat.EntityKind.Group
                                pageCount = network.invites.counts(k, listOf(id))[id]
                            }
                            // Описание сущности (2026-11-24) — с сервера при входе: страницу открывают и не вступившие, у
                            // кого её нет в списке «Социума»; до ответа — то, что прочитано для списка.
                            var pageAbout by remember(kind, id) { mutableStateOf(entityAbouts["$kind:$id"]) }
                            LaunchedEffect(kind, id) {
                                val k = io.tima.domain.chat.EntityKind.fromWire(kind) ?: io.tima.domain.chat.EntityKind.Group
                                network.invites.abouts(k, listOf(id))[id]?.let { pageAbout = it }
                            }
                            val muted = "$kind:$id" in mutedAll
                            // «Поделиться» без связи — строка под панелью (2026-12-09).
                            var shareTrouble by remember(kind, id) { mutableStateOf<String?>(null) }
                            val shareOfflineText = Tima.words.socium.shareOffline
                            // Переписка с сущностью (СЦ16): заблокирована мной — пузырь говорит об этом.
                            var threadBlocked by remember(kind, id) { mutableStateOf(false) }
                            LaunchedEffect(kind, id) {
                                val k = io.tima.domain.chat.EntityKind.fromWire(kind) ?: io.tima.domain.chat.EntityKind.Group
                                threadBlocked = network.threads.mineWith(k, id)?.state == io.tima.domain.chat.ThreadState.Blocked
                            }
                            io.tima.feature.group.EntityAboutTop(
                                threadBlocked = threadBlocked,
                                title = shownTitle,
                                type = typeOf(kind, id),
                                role = role,
                                inside = inside,
                                group = kind == "group",
                                notify = if (muted) io.tima.feature.group.NotifyState.Off else io.tima.feature.group.NotifyState.On,
                                onJoin = if (inside) null else {
                                    {
                                        when (kind) {
                                            "group" -> social.ask(id)
                                            "community" -> scope.launch { network.communities.subscribe(id, true); social.refresh() }
                                            "channel" -> subscribeChannel(id, true)
                                        }
                                    }
                                },
                                // Подокно «Уведомления» (СЦ16): новое в сущности и сообщения от неё мне.
                                onNotify = { where = Where.NotifySettings(kind, id, shownTitle) },
                                // «Найти» — после «Настройки» (2026-11-23).
                                onFind = { where = Where.EntitySearch(kind, id, shownTitle) },
                                // Владелец не уходит, пока не передал (409 owner_locked). Из канала отписывается подписчик;
                                // команде канала отписка не показывается — её роль подпиской не снимается.
                                onLeave = if (!inside || role == io.tima.domain.chat.GroupRole.Owner ||
                                    (kind == "channel" && role != io.tima.domain.chat.GroupRole.Member)
                                ) null else {
                                    {
                                        scope.launch {
                                            Journal.note(LogCode.NAV, "выйти из сущности", "вид" to kind)
                                            when (kind) {
                                                "group" -> network.groups.removeMember(id, session.userId)
                                                "community" -> network.communities.subscribe(id, false)
                                                "channel" -> network.channels.subscribe(id, false)
                                            }
                                            social.refresh()
                                            // Из канала — в «Социум» с начала (3а#): лента канала без подписки — не то, куда хотели.
                                            if (kind == "channel") goToWindow(Window.Social, Via.Switcher) else where = Where.Nothing
                                        }
                                    }
                                },
                                // «Написать» — любой, кто видит страницу (§1.9, 3); у элемента сообщества — лента сообщества.
                                onWrite = { where = Where.Thread(kind, id, shownTitle) },
                                // «Поделиться» — у публичных несекретных (§1.6, 2; §1.8, 3): ссылка на сущность
                                // https://tim-a.ru/e/<имя или код> (ПЛАН-(СЦ) §1.21). Прежних tima://entity/… нет (заказчик
                                // 2026-12-09: «они не нужны»): нет связи — так и сказано под панелью.
                                // Закрытым и секретным — тем, кто внутри или в команде (заказчик 2026-12-09: «Поделиться
                                // показывать, если подписан / владелец закрытым и секретным»).
                                onShare = typeOf(kind, id).takeIf {
                                    (it.reach == io.tima.domain.chat.EntityReach.Public && !it.secret) || inside || role != null
                                }?.let { t ->
                                    {
                                        scope.launch {
                                            val key = network.invites.linkKey(t.kind, id)
                                            Journal.note(LogCode.NAV, "поделиться сущностью", "вид" to kind, "ссылка" to if (key != null) "есть" else "нет связи")
                                            shareTrouble = if (key == null) shareOfflineText else null
                                            key?.let { invite.share(shownTitle + "\n" + io.tima.domain.chat.EntityInvites.webLink(it)) }
                                        }
                                    }
                                },
                                count = pageCount?.let { n -> if (kind == "group") Tima.words.socium.membersCount(n) else Tima.words.socium.subscribersCount(n) },
                                about = pageAbout,
                                note = shareTrouble,
                                // Звуковые чаты сообщества (2026-12-10) — закреплением папки и в «Управлении», не на «Описании».
                                extra = null,
                                avatarPicture = entityAvatars["$kind:$id"]?.let { "tima-media://$it" },
                                // «Показывать уровень сообщений» — в «Настройках» (§1.14, 2).
                                showLevels = null,
                                onShowLevels = { on ->
                                    levelsShown["$kind:$id"] = on
                                    scope.launch { runCatching { environment.settings.put(PAGE_LEVELS + "$kind:$id", if (on) "1" else "0") } }
                                },
                            )
                        },
                    )
                }
            }

            is Where.Manage -> {
                {
                    val kind = io.tima.domain.chat.EntityKind.fromWire(current.kind) ?: io.tima.domain.chat.EntityKind.Group
                    io.tima.feature.group.ManageScreen(
                        title = current.title,
                        tabs = { pageTabBar(current.kind, current.id, current.title, io.tima.feature.group.PageTab.Manage) },
                        sections = io.tima.feature.group.manageSections(roleOf(current.kind, current.id), kind),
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
            }

            is Where.ManageMain -> {
                {
                    val kind = io.tima.domain.chat.EntityKind.fromWire(current.kind) ?: io.tima.domain.chat.EntityKind.Group
                    val wasSecret = typeOf(current.kind, current.id).secret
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
                    LaunchedEffect(current) { showMembersNow = network.invites.showMembers(kind, listOf(current.id))[current.id] }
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
                                    if (ok) { picture = "tima-media://$id"; avatarsTick++ }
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
                                        scope.launch { if (network.invites.setAvatar(kind, current.id, "")) { picture = null; avatarsTick++ } }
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
                                if (ok) showMembersOf["${current.kind}:${current.id}"] = on else showMembersNow = !on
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
                                    if (ok) avatarsTick++
                                }
                                if (secret != wasSecret) ok = network.invites.set(kind, current.id, secret) && ok
                                Journal.note(LogCode.NAV, "управление: основное", "вышло" to ok)
                                saved = ok
                                if (ok) social.refresh()
                            }
                        },
                        onBack = { where = Where.Nothing },
                    )
                }
            }

            is Where.Comments -> {
                {
                    // Окно комментариев (ПЛАН-(КВ)): у канала — комментарии записи; у группы и сообщества — комментарии к
                    // сообщению «Описания». Комментарий «Описания» группы — ответ ветки уровня 0, подписанный устройством:
                    // уходит сообщением группы, а не ручкой комментариев (решение 9).
                    val opened = commentsTop?.takeIf { it.entityId == current.channelId && it.postId == current.postId }
                    // Открыли без оценок записи («Общение → Ответы») — спросить сервер: у канала — выдача ленты на одну
                    // запись, у «Описания» — его страница. Плашка под шапкой — всегда (решение 11), а не ложный «0».
                    var fetchedTop by remember(current) { mutableStateOf<CommentsTop?>(null) }
                    LaunchedEffect(current) {
                        if (opened?.known == true) return@LaunchedEffect
                        val title = opened?.title.orEmpty()
                        fetchedTop = if (current.kind == "channel") {
                            val team = roleOf("channel", current.channelId).let { r ->
                                r == io.tima.domain.chat.GroupRole.Owner || r == io.tima.domain.chat.GroupRole.Admin ||
                                    r == io.tima.domain.chat.GroupRole.Moderator
                            }
                            runCatching { network.invites.channelPosts(current.channelId, before = current.postId + 1, limit = 1) }
                                .getOrNull()?.firstOrNull { it.postId == current.postId }?.let { p ->
                                    CommentsTop(
                                        kind = "channel", entityId = current.channelId, postId = current.postId, title = title,
                                        reactions = io.tima.domain.chat.Reactions(p.reactions, p.myEmotion),
                                        vote = if (team) null else p.myVote, count = p.comments, closed = p.commentsClosed,
                                    )
                                }
                        } else {
                            runCatching { network.showcase.page(io.tima.domain.chat.ShowcaseOf(current.kind, current.channelId)) }
                                .getOrNull()?.extras?.get(current.postId)?.let { e ->
                                    CommentsTop(
                                        kind = current.kind, entityId = current.channelId, postId = current.postId, title = title,
                                        reactions = e.reactions, vote = null, count = e.comments, closed = e.commentsClosed,
                                    )
                                }
                        }
                    }
                    val top = opened?.takeIf { it.known } ?: fetchedTop
                    val comments = remember(current) {
                        CommentsStore(
                            if (current.kind == "channel") network.comments else network.level0Comments(current.kind),
                            scope, current.channelId, current.postId,
                            groupPost = if (current.kind == "group") { text, body, replyTo ->
                                val now = kotlinx.datetime.Clock.System.now().toEpochMilliseconds()
                                when (val step = assembled.groupSender.sendShowcaseComment(current.channelId, current.postId, text, replyTo, now, prepared = body)) {
                                    is io.tima.domain.chat.GroupSendStep.Sent -> io.tima.domain.chat.CommentStep.Written(step.messageId)
                                    is io.tima.domain.chat.GroupSendStep.Duplicate -> io.tima.domain.chat.CommentStep.Written(step.messageId)
                                    is io.tima.domain.chat.GroupSendStep.Offline -> io.tima.domain.chat.CommentStep.Offline(step.retryAfterMs)
                                    is io.tima.domain.chat.GroupSendStep.Refused ->
                                        if (step.reason == "comments_closed") io.tima.domain.chat.CommentStep.Closed
                                        else io.tima.domain.chat.CommentStep.Refused(step.reason)
                                    io.tima.domain.chat.GroupSendStep.Banned -> io.tima.domain.chat.CommentStep.Refused("banned")
                                    is io.tima.domain.chat.GroupSendStep.SlowMode -> io.tima.domain.chat.CommentStep.Refused("slow_mode")
                                    io.tima.domain.chat.GroupSendStep.UnknownKeyVersion -> io.tima.domain.chat.CommentStep.Refused("unknown_gk_version")
                                }
                            } else null,
                        )
                    }
                    val commentsState by comments.state.collectAsState()
                    LaunchedEffect(current) { comments.refresh() }
                    LaunchedEffect(current, top) { if (top?.closed == true) comments.knownClosed() }
                    var topReactions by remember(current) { mutableStateOf(top?.reactions ?: io.tima.domain.chat.Reactions()) }
                    var topVote by remember(current) { mutableStateOf(top?.vote ?: 0) }
                    // Оценки пришли с сервера позже открытия — в плашку.
                    LaunchedEffect(fetchedTop) {
                        fetchedTop?.let { topReactions = it.reactions; topVote = it.vote ?: 0 }
                    }
                    var rateOpen by remember(current) { mutableStateOf(false) }
                    // Канал, а я не подписан — оценивать нельзя, вместо отказа — «Оценивают подписчики» (3а#).
                    val channelOutside = current.kind == "channel" && roleOf("channel", current.channelId) == null
                    var askSubscribe by remember(current) { mutableStateOf(false) }
                    // Редактор комментария (заказчик 2026-11-30): открыт — документ, с которого начат; `null` — закрыт.
                    var commentEditor by remember(current) { mutableStateOf<io.tima.domain.chat.ComposedDoc?>(null) }
                    // Системная «Назад» сначала закрывает редактор, «Оценку» и вопрос, потом окно (как в ленте канала, 6984c6fc).
                    val commentsBack by androidx.compose.runtime.rememberUpdatedState<() -> Boolean>({
                        when {
                            commentEditor != null -> { commentEditor = null; true }
                            rateOpen -> { rateOpen = false; true }
                            askSubscribe -> { askSubscribe = false; true }
                            else -> false
                        }
                    })
                    DisposableEffect(Unit) {
                        SystemBack.inner = { commentsBack() }
                        onDispose { SystemBack.inner = null }
                    }
                    // Вложения (ПЛАН-(КВ), решение 1): та же скрепка, что у «мест, где пишется сообщение», — тело с фото,
                    // файлом, голосовым, контактом, местом, ссылкой уходит комментарием. Файлы у группы — ссылкой на облако.
                    val commentWords = Tima.words.socium
                    val commentOffline = Tima.words.trouble.offline
                    val commentUploads = remember(current) { SealedUploads({ network.media }) }
                    val commentSink = remember(current) {
                        BodySink(scope, commentUploads, current.kind, current.channelId, commentWords.threadPhoto,
                            commentWords.contentVoice, commentOffline, { comments.say(it) }) { body, preview -> comments.sendBody(body, preview) }
                    }
                    val commentPanel = rememberPanelAttach(commentSink, filesByLink = current.kind == "group")
                    val commentsCanAttach = !commentsState.closed && !commentsState.gone && commentsState.canWrite
                    val commentClosedWord = Tima.words.comments.closed
                    Box(Modifier.fillMaxSize()) {
                    val editing = commentEditor
                    if (editing != null) {
                        // Тот же редактор, что у переписки, с той же «Вставкой»; документ уходит телом комментария, ответом —
                        // если над строкой ввода стоит «Ответ: имя».
                        CommentEditor(
                            start = editing,
                            environment = environment,
                            scope = scope,
                            uploads = commentUploads,
                            filesByLink = current.kind == "group",
                            desktop = platform == Platform.DESKTOP,
                            sendFile = commentSink::sendFile,
                            send = { body, preview ->
                                if (comments.sendBody(body, preview)) {
                                    comments.draft("")
                                    null
                                } else {
                                    comments.state.value.let { s -> if (s.closed) commentClosedWord else s.trouble ?: commentOffline }
                                }
                            },
                            onClose = { commentEditor = null },
                        )
                    } else {
                    // До какого комментария дочитано — на телефоне (2026-12-09, 2а а): в следующий раз — с первого нового.
                    // Отметок «прочитано» у комментариев нет, сервер не трогается.
                    val seenKey = "comments.seen.${current.kind}:${current.channelId}:${current.postId}"
                    var commentsSeen by remember(current) { mutableStateOf(-1L) }
                    LaunchedEffect(current) {
                        commentsSeen = runCatching { environment.settings.all().first()[seenKey]?.toLongOrNull() }.getOrNull() ?: 0L
                    }
                    val newestSeen by rememberUpdatedState(
                        (commentsState.entries + commentsState.replies.values.flatten()).maxOfOrNull { it.place } ?: 0L,
                    )
                    DisposableEffect(current) {
                        onDispose {
                            val mark = newestSeen
                            if (mark > 0) scope.launch { runCatching { environment.settings.put(seenKey, mark.toString()) } }
                        }
                    }
                    CommentsScreen(
                        seenUpTo = commentsSeen,
                        state = commentsState,
                        // Имя берётся из книги: экран её не читает сам, иначе у каждого
                        // экрана завёлся бы свой способ звать человека.
                        nameOf = { userId ->
                            bookState.all.firstOrNull { it.userId == userId }?.name
                                // Имени нет — показываем короткий номер, а не пустоту:
                                // строка без подписи читается как поломка списка.
                                ?: userId.take(8)
                        },
                        onBack = { where = Where.Nothing },
                        onDraft = comments::draft,
                        onSend = comments::send,
                        onReply = comments::reply,
                        onCancelReply = comments::cancelReply,
                        onToggle = comments::toggle,
                        onMore = comments::more,
                        // Свой комментарий канала убирается; у «Описания» убрать здесь нельзя.
                        onDelete = if (current.kind == "channel") comments::remove else null,
                        onCloseTrouble = comments::closeTrouble,
                        count = top?.count,
                        avatar = top?.title?.let { lettersOf(it) },
                        // Шапка — в сущность к сообщению (заказчик 2026-12-09): запись канала — лента на ней; «Описание»
                        // (сообщение уровня 0 группы, сообщества или канала) — окно «Описание». Под окном уже есть это
                        // место — навигатор возвращает к нему, а не наращивает цепочку (Navigator.open).
                        onHeader = {
                            val name = top?.title?.takeIf { it.isNotBlank() }
                                ?: socialState.channels.firstOrNull { it.channelId == current.channelId }?.title
                                ?: socialState.mine.firstOrNull { it.groupId == current.channelId }?.title
                                ?: socialState.communities.firstOrNull { it.communityId == current.channelId }?.title
                                ?: ""
                            val toFeed = current.kind == "channel" && !current.fromShowcase
                            Journal.note(LogCode.NAV, "комментарии: шапка", "к" to if (toFeed) "ленте" else "описанию")
                            where = if (toFeed) Where.ChannelFeed(current.channelId, name, jumpTo = current.postId)
                            else Where.Showcase(current.kind, current.channelId, name, jumpTo = current.postId)
                        },
                        avatarPicture = entityAvatars["${current.kind}:${current.channelId}"]?.let { "tima-media://$it" },
                        focus = current.focus,
                        focusThread = current.focusThread,
                        myId = session.userId,
                        // У комментария «Описания» группы текста нет — он в теле сообщения.
                        textOf = { e ->
                            e.text.ifEmpty { e.body?.let { io.tima.core.encryption.TextBodyCodec.decodeLine(it)?.text }.orEmpty() }
                        },
                        // Тело с вложениями — оформленным, как сообщение группы; простой текст — строкой.
                        richOf = { e -> e.body?.let { io.tima.core.encryption.TextBodyCodec.decodeLine(it)?.rich } },
                        onAttach = if (commentsCanAttach) commentPanel.onAttach else null,
                        attachItems = commentPanel.items,
                        // Редактор — с тем, что набрано в строке ввода.
                        onEditor = if (commentsCanAttach) ({
                            commentEditor = io.tima.domain.chat.ComposedDoc(items = listOf(io.tima.domain.chat.ComposedItem.Text(commentsState.draft)))
                        }) else null,
                        // Под шапкой — плашка с оценками основного сообщения; здесь же его оценивают (решения 4, 11).
                        top = if (top == null) null else ({
                            io.tima.feature.chat.ReactionBand(
                                reactions = topReactions,
                                onEmotions = { if (channelOutside) askSubscribe = true else rateOpen = true },
                                vote = if (top.vote != null) topVote else null,
                                onVote = { v ->
                                    if (channelOutside) {
                                        askSubscribe = true
                                    } else {
                                        val was = topVote
                                        topVote = v
                                        scope.launch { if (!network.reactions.vote(current.channelId, current.postId, v)) topVote = was }
                                    }
                                },
                                wrap = true,
                            )
                        }),
                    )
                    PanelAttachDialogs(commentPanel, commentSink, environment, commentUploads, scope)
                    if (rateOpen) {
                        io.tima.feature.chat.EmotionSheet(
                            reactions = topReactions,
                            onPick = { e ->
                                val before = topReactions
                                topReactions = before.with(e)
                                scope.launch {
                                    topReactions = network.reactions.react(current.kind, current.channelId, current.postId, e) ?: before
                                }
                            },
                            onClose = { rateOpen = false },
                        )
                    }
                    if (askSubscribe) {
                        io.tima.feature.chat.SubscribeAsk(
                            onSubscribe = {
                                scope.launch {
                                    val ok = network.channels.subscribe(current.channelId, true)
                                    Journal.note(LogCode.NAV, "подписаться на канал", "откуда" to "комментарии", "итог" to ok.toString())
                                    social.refresh()
                                }
                            },
                            onClose = { askSubscribe = false },
                        )
                    }
                    }
                    }
                }
            }

            Where.NewVirtual -> {
                {
                    NewVirtualScreen(
                        state = newVirtualState,
                        onNickname = newVirtual::changedNickname,
                        onNext = newVirtual::toPhrase,
                        onPhrase = newVirtual::changedPhrase,
                        onConfirm = newVirtual::confirm,
                        onBack = {
                            // «Назад» с первого шага закрывает экран, со второго —
                            // возвращает к нику. Решает это магазин: он знает, какой
                            // шаг открыт, а навигация — нет.
                            if (newVirtualState.step == NewVirtualStep.Nickname) {
                                where = Where.Nothing
                            } else {
                                newVirtual.back()
                            }
                        },
                        onDone = {
                            // Слова записаны. Дальше вход в заведённый аккаунт: список и
                            // секреты — уровнем выше, здесь только сказать, что готово.
                            where = Where.Nothing
                            newVirtualState.created?.let(onVirtualCreated)
                        },
                    )
                }
            }

            Where.SelfPage -> {
                {
                    SelfPageScreen(
                        state = profileState,
                        onBack = { where = Where.Nothing },
                        onEdit = { where = Where.Profile },
                        face = remember(profileState.avatarBytes) { profileState.avatarBytes?.let(::decodeImage) },
                    )
                }
            }

            Where.Profile -> {
                {
                    ProfileScreen(
                        state = profileState,
                        onName = profile::changedName,
                        onNickname = profile::changedNickname,
                        onSave = profile::save,
                        onBack = { where = Where.Nothing },
                        onAvatar = profile::croppedAvatar,
                        onAvatarRemove = profile::removeAvatar,
                    )
                }
            }

            Where.New -> {
                {
                    NewChatScreen(
                        state = newState,
                        onNumber = new::changedNumber,
                        onCountryCode = new::changedCountryCode,
                        onFind = new::find,
                        onBack = {
                            where = Where.Nothing
                            new.reset()
                        },
                    )
                }
            }

            is Where.Settings -> {
                {
                    Settings(
                        // «Отключённые» — названия по списку переписок (ПЛАН-(ОУ)).
                        mutedList = mutedAll.map { key ->
                            val id = key.substringAfter(':')
                            val chat = listState.chats.firstOrNull { it.chatId == id }
                            key to (chat?.let { c -> personOfChat(c)?.line(bookStateForChats.view.look(), io.tima.feature.chat.PERSON_FIRST_LINE) ?: c.title } ?: id.take(8))
                        },
                        onUnmute = { key -> assembled.liveStates?.mute(key.substringBefore(':'), key.substringAfter(':'), false) },
                        pin = pin,
                        opened = current.item,
                        onOpen = { where = Where.Settings(it) },
                        onSignOut = onSignOut,
                        onRereg = onRereg,
                        onScanCode = onScanCode,
                        accountCopy = accountCopy,
                        network = network,
                        scope = scope,
                        platform = platform,
                        build = build,
                        appearance = appearance,
                        onAppearance = onAppearance,
                        deviceTrust = remember(askSecrets) {
                            DeviceTrustActionsOverNetwork(
                                keys = network.keys,
                                users = network.directory,
                                sms = network.sms,
                                onPhrase = { w -> assembled.keyCopy?.onPhrase(w) },
                                keyCopy = assembled.keyCopy,
                                userId = assembled.session.userId,
                                identity = deviceIdentityFrom(deviceSecret),
                                asks = askSecrets,
                                phone = platform.server in io.tima.domain.account.PHONES,
                                // Заверенному по коду — ключи групп и история переписок (ИУ2).
                                onCertified = { id, pub ->
                                    scope.launch {
                                        runCatching { assembled.keyOrchestrator.handOver(id, pub) }
                                        HistoryHandover(network.history, assembled.session.deviceId, assembled.identity ?: deviceIdentityFrom(deviceSecret), network.keyCopy, assembled.keyCopy?.copyIdentity(), localKeys = io.tima.core.database.SqlMessageKeys(environment.db, environment.cipher)::of).handOver(id, pub)
                                    }
                                },
                            )
                        },
                        language = language,
                        onLanguage = onLanguage,
                        locale = locale,
                        onIdentityRestored = { assembled.identityReplaced.value = false },
                        onBack = { where = Where.Nothing },
                        profile = profile,
                        profileState = profileState,
                        virtuals = virtuals,
                        virtualsState = virtualsState,
                        onNewVirtual = { where = Where.NewVirtual },
                        accountRows = accountRows(accounts, session.userId, profileState, cardOf, virtualsState),
                        onTransfer = { userId -> where = Where.Transfer(userId) },
                        update = update,
                        updateState = updateState,
                        bench = bench,
                        benchState = benchState,
                        problemFacts = facts.copy(
                            build = build.name,
                            stream = build.stream,
                            nickname = profileState.nickname,
                            userId = session.userId,
                            deviceId = session.deviceId,
                            signedIn = session.accessToken.isNotBlank(),
                        ),
                        origin = cameFrom,
                        problemDraft = problemDraft,
                        problemPhotos = problemPhotos,
                        problemKind = problemKind,
                        draftSteps = {
                            io.tima.domain.chat.DraftSteps.report(LoggedDrafts(environment.drafts).withSuffix(io.tima.domain.chat.DraftSteps.SUFFIX))
                        },
                        reporting = reporting,
                        diaryPolicy = diaryPolicy,
                        callsLog = callsLog,
                        callsState = callsState,
                        deviceSettings = environment.settings,
                        mediaFolder = environment.media,
                        postman = assembled.receiver.postman,
                        feedShelf = feedShelf,
                        callDevices = callEngine as? io.tima.core.call.CallDevices,
                        filterPreview = callEngine as? io.tima.core.call.FilterPreview,
                        loginStart = loginStart,
                        // Снимок считается ЗДЕСЬ и в момент открытия экрана: человек
                        // жалуется тогда, когда у него не работает, — это и есть нужный
                        // момент. Собрать его может только сборка: у неё есть и токен, и
                        // очередь, и платформа.
                        snapshot = {
                            Snapshot(
                                auth = network.tokenKeeper?.words() ?: "неизвестно",
                                queued = unsent[session.userId] ?: 0,
                                // Фон как есть сейчас (ВЗ0в): уведомления, канал «Звонки»,
                                // экономия батареи, сколько живёт служба канала.
                                permissions = io.tima.core.notify.BackgroundWatch.describe(),
                                links = ChannelHost.linksHeard().orEmpty(),
                                sessionFor = startedWords(),
                                events = EventQueue.describe(
                                    presence = eventPresence,
                                    memory = eventMemory,
                                    laterUntil = mapOf(
                                        EventKind.Notices to BackgroundTrouble.Notices,
                                        EventKind.Calls to BackgroundTrouble.Calls,
                                        EventKind.Battery to BackgroundTrouble.Battery,
                                    ).mapNotNull { (kind, trouble) ->
                                        bgLater?.get(bgLaterKey(trouble))?.toLongOrNull()?.let { kind to it }
                                    }.toMap(),
                                    now = msNow(),
                                ),
                            )
                        },
                    )
                }
            }

            is Where.Certify -> {
                {
                    val certifier = remember(askSecrets) {
                        io.tima.feature.auth.DevicesStore(
                            network.myFleet, scope,
                            trust = DeviceTrustActionsOverNetwork(
                                keys = network.keys,
                                users = network.directory,
                                sms = network.sms,
                                onPhrase = { w -> assembled.keyCopy?.onPhrase(w) },
                                keyCopy = assembled.keyCopy,
                                userId = assembled.session.userId,
                                identity = deviceIdentityFrom(deviceSecret),
                                asks = askSecrets,
                                phone = platform.server in io.tima.domain.account.PHONES,
                                // Заверенному по коду — ключи групп и история переписок (ИУ2).
                                onCertified = { id, pub ->
                                    scope.launch {
                                        runCatching { assembled.keyOrchestrator.handOver(id, pub) }
                                        HistoryHandover(network.history, assembled.session.deviceId, assembled.identity ?: deviceIdentityFrom(deviceSecret), network.keyCopy, assembled.keyCopy?.copyIdentity(), localKeys = io.tima.core.database.SqlMessageKeys(environment.db, environment.cipher)::of).handOver(id, pub)
                                    }
                                },
                            ),
                        )
                    }
                    val cs by certifier.state.collectAsState()
                    io.tima.feature.auth.CertifyScreen(
                        busy = cs.trusting,
                        notice = cs.trustNotice,
                        onCertify = { certifier.certifyByCode(current.code) },
                        onCancel = { where = Where.Nothing },
                    )
                }
            }

            is Where.Link -> {
                {
                    LinkConfirmation(
                        network = network,
                        deviceSecret = deviceSecret,
                        signingKey = askSecrets.get(),
                        code = current.code,
                        scope = scope,
                        onClose = { where = Where.Nothing },
                        // Ключи групп — новому устройству в том же нажатии (ЖУ8); история личных
                        // переписок — следом, в фоне: страниц может быть много (ИУ2).
                        onTrusted = { id, pub ->
                            assembled.keyOrchestrator.handOver(id, pub)
                            scope.launch {
                                HistoryHandover(network.history, assembled.session.deviceId, assembled.identity ?: deviceIdentityFrom(deviceSecret), network.keyCopy, assembled.keyCopy?.copyIdentity(), localKeys = io.tima.core.database.SqlMessageKeys(environment.db, environment.cipher)::of).handOver(id, pub)
                            }
                        },
                    )
                }
            }

            is Where.Chat -> {
                {
                    Chat(
                        desktop = platform == Platform.DESKTOP,
                        postman = assembled.receiver.postman,
                        voiceHub = voiceHub,
                        // Микрофон голосовых на ПК — выбранный для звонков (ПЛАН-(ВМ) Р42); имя — для Java Sound.
                        voiceMic = {
                            (callEngine as? io.tima.core.call.CallDevices)?.let { d ->
                                d.setup.microphone?.let { id -> runCatching { d.microphones() }.getOrNull()?.firstOrNull { it.id == id }?.name }
                            }
                        },
                        liveStates = assembled.liveStates,
                        circlesInitial = levelsShown["group:${current.chatId}"] == true,
                        onPullGroupNew = { id -> assembled.receiver.pullGroupNew(id) },
                        myDeviceId = assembled.session.deviceId,
                        reregWarn = reregOld,
                        notices = assembled.notices,
                        shelves = communityShelves,
                        currentShelf = listState.chats.firstOrNull { it.chatId == current.chatId }?.sectionId ?: "",
                        onMoveToShelf = { chatId, sectionId ->
                            scope.launch { environment.communitySections.moveTo(chatId, sectionId) }
                        },
                        heal = assembled.keyOrchestrator.heal,
                        environment = environment,
                        network = network,
                        people = people,
                        authorLook = communityView.look(),
                        // Владелец — из списка групп; список свежий: он сверяется при входе
                        // в Социум и при открытии группы ниже.
                        ownerId = socialState.mine.firstOrNull { it.groupId == current.chatId }?.ownerId?.ifBlank { null },
                        hues = peopleHues[current.chatId].orEmpty(),
                        kind = socialState.mine.firstOrNull { it.groupId == current.chatId }?.kind,
                        // Подборка — сообщества, если группа в нём (Решения §11.2).
                        community = socialState.mine.firstOrNull { it.groupId == current.chatId }?.communityId,
                        // Вид группы — из строки переписки (сверка групп пишет его в базу): сначала вид, потом ключ.
                        groupKind = listState.chats.firstOrNull { it.chatId == current.chatId }?.groupKind,
                        // Буфер переходов — сообщества, если группа в нём; иначе своей переписки (ПЛАН-(БП)).
                        // Шапка ветки — к её корню в этой же переписке: звено заменяется, цепочка не растёт.
                        onThreadRoot = { root ->
                            Journal.note(LogCode.NAV, "комментарии: шапка", "к" to "переписке")
                            where = Where.Chat(current.chatId, current.name, jumpTo = root)
                        },
                        jumpPlace = jumpBuffers?.let { buffers ->
                            val mineGroup = socialState.mine.firstOrNull { it.groupId == current.chatId }
                            val isGroup = mineGroup != null || listState.chats.firstOrNull { it.chatId == current.chatId }?.kind == ChatKind.Group
                            val home = mineGroup?.communityId?.ifBlank { null }
                            io.tima.feature.chat.JumpPlace(
                                buffers = buffers,
                                chatId = current.chatId,
                                key = io.tima.domain.chat.JumpBuffer.keyOf(current.chatId, isGroup, home),
                                sameBuffer = { other -> home != null && socialState.mine.any { it.groupId == other && it.communityId == home } },
                                // Ссылка в другую переписку — новое звено цепочки: «назад» вернёт сюда (ПЛАН-(МП) М7).
                                elsewhere = { other, number -> navigator.open(Where.Chat(other, null, jumpTo = number), Via.Link) },
                                pointers = {
                                    pointerOpened = io.tima.domain.chat.JumpBuffer.keyOf(current.chatId, isGroup, home)
                                    windowTabs.choose(Window.Activity, WindowTab.Pointers)
                                    navigator.enter(Window.Activity, Via.Pointer)
                                },
                                jumpTo = current.jumpTo,
                            )
                        },
                        myUserId = session.userId,
                        reopenUnreadable = { assembled.receiver.reopenUnreadable() },
                        // «Открыть через фразу» (план КК, КК4): ввод фразы заводит копию, если её нет (КК7 а), и
                        // открывает недоступное этой переписки из копии.
                        openByPhrase = { chat, words, isGroup ->
                            runCatching { assembled.keyCopy?.onPhrase(words) }
                            assembled.receiver.openFromCopy(chat, words, isGroup)
                        },
                        // «Сохранить на Стену» (ПЛАН-(ОЛ) §4): публичная группа — ссылкой; личная группа и своё личное —
                        // копией, своей записью (зашифрованы, а Стена — открытый канал); секретная — нельзя.
                        wallSave = run {
                            val g = socialState.mine.firstOrNull { it.groupId == current.chatId }
                            val isGroupChat = g != null || listState.chats.firstOrNull { it.chatId == current.chatId }?.kind == ChatKind.Group
                            val w = Tima.words.wall
                            when {
                                g?.secret == true -> null
                                isGroupChat && g?.kind == io.tima.domain.chat.GroupKind.Public -> WallSave(
                                    allowed = { l -> l.serverId > 0 && l.level in 0..2 },
                                    copy = false, note = w.saveRefAbout,
                                    save = { lines -> wallKit.saveRefs("group", current.chatId, lines) },
                                )
                                isGroupChat -> WallSave(
                                    allowed = { l -> l.serverId > 0 && !l.text.isNullOrBlank() },
                                    copy = true, note = w.saveCopyGroupAbout,
                                    save = { lines -> wallKit.saveCopies(lines) },
                                )
                                else -> WallSave(
                                    allowed = { l -> l.outgoing && l.serverId > 0 && !l.text.isNullOrBlank() },
                                    copy = true, note = w.saveCopyAbout,
                                    save = { lines -> wallKit.saveCopies(lines) },
                                )
                            }
                        },
                        fromPhoneMay = platform.server !in io.tima.domain.account.PHONES,
                        // Вид группы — один на сообщества (2026-10-07); нажатие на аватар — страница.
                        avatarLook = communityView.avatarLook,
                        onAuthor = { id -> where = Where.Person(id) },
                        myName = profileState.name.ifBlank { profileState.nickname.ifBlank { session.userId.take(2) } },
                        // Список групп (владелец) и участники (цвета) — при открытии группы,
                        // чтобы полосы стояли верно с первого кадра, а не после чьего-то сообщения.
                        onOpened = { chatId ->
                            social.refresh()
                            scope.launch {
                                (network.groups.members(chatId) as? MembersResult.Members)?.let { answer ->
                                    people.setHues(chatId, answer.members.mapNotNull { m -> m.hue?.let { m.userId to it } }.toMap())
                                }
                            }
                        },
                        onMyColor = { chatId, hue, done ->
                            // Слова — снаружи корутины: внутри неё @Composable недоступны.
                            val taken = wordsNow.chat.myColorTaken
                            val retry = wordsNow.trouble.retryIn(5)
                            scope.launch {
                                when (val outcome = network.groups.setMyHue(chatId, hue)) {
                                    MemberResult.Done -> {
                                        people.setHue(chatId, session.userId, hue)
                                        done(null)
                                    }
                                    is MemberResult.Refused -> done(if (outcome.code == "hue_taken") taken else outcome.code)
                                    is MemberResult.NoConnection -> done(retry)
                                    else -> done(outcome.toString())
                                }
                            }
                        },
                        // Личная переписка: раздел — у собеседника в книге (Р4), меню «•••»
                        // переносит его туда же (заказчик 2026-09-18).
                        bookSections = bookStateForChats.sections,
                        currentBookSection = listState.chats.firstOrNull { it.chatId == current.chatId }?.let(sectionOfChat) ?: "",
                        onMoveToBookSection = { chatId, sectionId ->
                            val peer = listState.chats.firstOrNull { it.chatId == chatId }?.peerId
                            val entry = bookStateForChats.all.firstOrNull { it.userId != null && it.userId == peer }
                            scope.launch {
                                if (entry != null) {
                                    environment.bookStorage.moveTo(entry.id, sectionId)
                                } else {
                                    // Собеседника в книге нет — раздел положить некуда. Номер
                                    // собеседника сервер отдаёт: заводим его в книге вручную,
                                    // сразу в выбранном разделе. Номера нет — перенос молчит.
                                    val phone = peer?.let { people.person(it).phone }
                                    if (phone != null) environment.bookStorage.addManually(phone, null, sectionId)
                                }
                            }
                        },
                        chatId = current.chatId,
                        // Нажатие на аватар с именем в шапке — личная страница собеседника.
                        // Только у личной переписки: за шапкой группы не один человек.
                        onPerson = listState.chats.firstOrNull { it.chatId == current.chatId }
                            ?.takeIf { it.kind == ChatKind.Personal }
                            ?.peerId
                            ?.let { peerId -> { where = Where.Person(peerId) } },
                        // Имя — тем же механизмом, что в списке (Д14): собеседник по «Виду»,
                        // иначе название переписки, иначе то, с чем её открыли. Иначе один
                        // человек звался бы в списке одним, а в шапке другим.
                        name = listState.chats.firstOrNull { it.chatId == current.chatId }
                            ?.let { chat ->
                                personOfChat(chat)?.line(bookStateForChats.view.look(), PERSON_FIRST_LINE)
                                    ?: chat.title
                            }
                            ?: current.name,
                        peerFace = listState.chats.firstOrNull { it.chatId == current.chatId }
                            ?.let(faceOfChat),
                        // Позвонить можно только человеку и только там, где есть чем:
                        // у группы собеседника нет, на ПК нет движка. Кнопки тогда нет.
                        // Видеозвонок — «три точки», а не шапка (решение заказчика
                        // 2026-09-20). Условие то же, что у голосового: личная переписка
                        // и есть чем звонить.
                        // Групповой звонок (ГЗ7): в личной — с этим человеком (решение 9), в
                        // группе — в ней самой (решение 1); полоса «Идёт звонок» и приглашения.
                        onGroupCall = if (!callHost.possible) null else listState.chats.firstOrNull { it.chatId == current.chatId }?.let { chat ->
                            if (chat.kind == ChatKind.Personal) {
                                chat.peerId?.let { peer -> { groupDesk.fromPerson(peer) } }
                            } else {
                                { groupDesk.fromGroup(current.chatId, groupTitleOf(current.chatId)) }
                            }
                        },
                        groupCall = groupDesk.live[current.chatId]?.call,
                        onWatchGroupCall = { groupDesk.watchGroup(current.chatId) },
                        onJoinGroupCall = { callId ->
                            groupDesk.join(callId, current.chatId, groupTitleOf(current.chatId))
                            showCall()
                        },
                        inCallHere = callHost.active && callHost.group?.groupId == current.chatId,
                        // Автору чата звонка — «Повторить звонок», пока звонок не идёт
                        // (заказчик 2026-10-08).
                        onRepeatGroupCall = if (callHost.possible && callOwnerOf(current.chatId) == session.userId) {
                            {
                                groupDesk.again(current.chatId, groupTitleOf(current.chatId), video = true, mine = true) {}
                            }
                        } else {
                            null
                        },
                        ttlUntilMs = callGroupsTtl[current.chatId],
                        callCreator = callCreatorName(current.chatId),
                        callCreatorFace = callCreatorFace(current.chatId),
                        inviteOf = { line ->
                            io.tima.feature.chat.CallInviteLink.groupOf(line.text)?.let { g -> groupDesk.inviteOf(g, groupTitleOf(g)) }
                        },
                        onInvite = { line ->
                            io.tima.feature.chat.CallInviteLink.groupOf(line.text)?.let { g ->
                                groupDesk.joinInvite(g, groupTitleOf(g))
                                showCall()
                            }
                        },
                        onVideoCall = listState.chats.firstOrNull { it.chatId == current.chatId }
                            ?.takeIf { it.kind == ChatKind.Personal && callHost.possible }
                            ?.peerId
                            ?.let { peerId ->
                                {
                                    val name = personOfChat(
                                        listState.chats.first { it.chatId == current.chatId },
                                    )?.line(bookStateForChats.view.look(), PERSON_FIRST_LINE).orEmpty()
                                    callPerson(peerId, name, true)
                                }
                            },
                        onCall = listState.chats.firstOrNull { it.chatId == current.chatId }
                            ?.takeIf { it.kind == ChatKind.Personal && callHost.possible }
                            ?.peerId
                            ?.let { peerId ->
                                {
                                    val name = personOfChat(
                                        listState.chats.first { it.chatId == current.chatId },
                                    )?.line(bookStateForChats.view.look(), PERSON_FIRST_LINE).orEmpty()
                                    callPerson(peerId, name, false)
                                }
                            },
                        scope = scope,
                        onBack = { where = Where.Nothing },
                        onMembers = { where = Where.Members(current.chatId, current.name) },
                        // Закреплённое (ПЛАН-(ЗО) ЗО3): личная — любой из двух, группа — модератор и выше.
                        pins = assembled.receiver.pins,
                        pinMay = socialState.mine.firstOrNull { it.groupId == current.chatId }?.myRole?.let {
                            it == io.tima.domain.chat.GroupRole.Owner || it == io.tima.domain.chat.GroupRole.Admin ||
                                it == io.tima.domain.chat.GroupRole.Moderator
                        } ?: (listState.chats.firstOrNull { it.chatId == current.chatId }?.kind == ChatKind.Personal),
                        // Текст шапки группы — «Описание» (ЗО4).
                        onShowcase = if (listState.chats.firstOrNull { it.chatId == current.chatId }?.kind == ChatKind.Group ||
                            socialState.mine.any { it.groupId == current.chatId }
                        ) {
                            { where = Where.Showcase("group", current.chatId, groupTitleOf(current.chatId)) }
                        } else {
                            null
                        },
                        // Суперсообщение ставят владелец, админ, модератор (ПЛАН-(СЦ) §1.10, 7).
                        setSuper = if (socialState.mine.firstOrNull { it.groupId == current.chatId }?.myRole.let {
                                it == io.tima.domain.chat.GroupRole.Owner || it == io.tima.domain.chat.GroupRole.Admin || it == io.tima.domain.chat.GroupRole.Moderator
                            }
                        ) {
                            { n -> assembled.receiver.showcase.setSuper(io.tima.domain.chat.ShowcaseOf("group", current.chatId), n) }
                        } else {
                            null
                        },
                        // Правка уровня 0 из «Управления» (СЦ18): новое ушло — прежнее удаляется.
                        dropShowcase = { n -> network.removal.delete(current.chatId, n, true) == io.tima.domain.chat.DeleteStep.Done },
                        superDraft = superDraft?.takeIf { it.first == current.chatId }?.second,
                        onSuperTaken = { superDraft = null },
                        finder = assembled.receiver.finder,
                        onOpenChat = { id -> where = Where.Chat(id, null) },
                        forwardTargets = listState.chats.filter { it.chatId != current.chatId }.map { it.chatId to (it.title ?: wordsNow.chat.nameless) },
                        onForward = { id, title, items ->
                            forwardItems = id to items
                            where = Where.Chat(id, title)
                        },
                        incoming = forwardItems?.takeIf { it.first == current.chatId }?.second,
                        onIncomingTaken = { forwardItems = null },
                        // «Сообщить о проблеме» из подокна неотправленного: отчёт с кодом
                        // причины уже в тексте — человеку не надо ничего пересказывать.
                        onReportFailed = { reason, waiting ->
                            val what = if (waiting) "Сообщение висит в очереди" else "Сообщение не отправилось"
                            problemDraft = "$what. Причина: ${reason ?: "не сохранена"}. Переписка ${current.chatId.take(8)}."
                            cameFrom = Origin(window, (if (waiting) "ждёт: " else "не отправилось: ") + (reason ?: "без причины"))
                            where = Where.Settings(SettingsItem.PROBLEM)
                        },
                    )
                }
            }

            is Where.Person -> {
                {
                    // Карточку спрашиваем при открытии: человек мог прийти сюда из шапки
                    // переписки, где мы знали только идентификатор.
                    LaunchedEffect(current.userId) {
                        people.want(listOf(current.userId))
                    }
                    // Дружит ли ОН со мной. Спрашивается чтением его ленты: сервер кладёт
                    // ответ полем `friend` туда же (Д1б). Отдельной ручки «дружим ли» нет,
                    // и заводить её ради заглушки рано — сначала решение по §1 плана.
                    var friend by remember(current.userId) { mutableStateOf<Boolean?>(null) }
                    // Стена человека (ПЛАН-(ОЛ) §8): доступ, подписка, число подписчиков — тем же чтением его Стены.
                    var wallPage by remember(current.userId) { mutableStateOf<PageStep.Page?>(null) }
                    var wallTick by remember(current.userId) { mutableStateOf(0) }
                    LaunchedEffect(current.userId, wallTick) {
                        val p = network.pages.page(current.userId) as? PageStep.Page
                        wallPage = p
                        friend = p?.friend
                    }
                    // Мой ли он друг — открыта ли ему моя Стена: для «Сделать другом» у контакта, убранного из друзей.
                    var myFriend by remember(current.userId) { mutableStateOf<Boolean?>(null) }
                    LaunchedEffect(current.userId, wallTick) {
                        myFriend = (network.walls?.friends() as? io.tima.domain.chat.WallStep.Ok)?.value?.any { it.userId == current.userId }
                    }
                    val entry = bookStateForChats.all.firstOrNull {
                        it.userId == current.userId ||
                            (peopleCards[current.userId]?.phone != null &&
                                it.phone == peopleCards[current.userId]?.phone)
                    }
                    val who = (peopleCards[current.userId] ?: ChatPerson())
                        .withBookName(entry?.name, entry?.phone)
                    GuestPageScreen(
                        person = who,
                        face = people.picture(current.userId),
                        inContacts = entry != null,
                        // Номера не знаем — заводить контакт не из чего: книга держит
                        // человека по номеру, и пустая строка завела бы пустого.
                        onAddToContacts = who.phone?.let { phone ->
                            {
                                contacts.changedPhone(phone)
                                newContact = true
                            }
                        },
                        look = bookStateForChats.view.look(),
                        friend = friend,
                        access = wallPage?.access,
                        following = wallPage?.following,
                        canFollow = wallPage?.canFollow ?: false,
                        followers = wallPage?.followers,
                        onFollow = { on ->
                            scope.launch {
                                val r = network.walls?.follow(current.userId, on)
                                Journal.note(LogCode.NAV, if (on) "подписаться на Стену" else "отписаться от Стены", "итог" to (r is io.tima.domain.chat.WallStep.Ok).toString())
                                wallTick++
                            }
                        },
                        onWholeWall = if (wallPage?.access == "open") ({
                            where = Where.PersonWall(current.userId, who.line(bookStateForChats.view.look(), PERSON_FIRST_LINE).orEmpty())
                        }) else null,
                        // В книге, но убран из друзей — «Сделать другом»: возвращает ему мою Стену, книгу не трогает.
                        onMakeFriend = if (entry != null && myFriend == false) ({
                            scope.launch {
                                network.friends.set(current.userId, true)
                                Journal.note(LogCode.NAV, "сделать другом")
                                wallTick++
                            }
                        }) else null,
                        onBack = { where = Where.Nothing },
                        // Наше имя человека — ✎ напротив «Имя» (заказчик 2026-09-26). Только у
                        // того, кто в книге: имя пишется в его строку, и синхронизируется
                        // вместе с ней.
                        ownName = entry?.nameOwn,
                        onRename = entry?.let { e ->
                            { name: String? -> scope.launch { environment.bookStorage.rename(e.id, name) } }
                        },
                        // Четыре действия (ЗВ7). Звонков нет на платформе без движка —
                        // тогда и кнопок нет, а не «есть, но отвергаются».
                        onCall = if (callHost.possible) {
                            {
                                callPerson(
                                    current.userId,
                                    who.line(bookStateForChats.view.look(), PERSON_FIRST_LINE).orEmpty(),
                                    false,
                                )
                            }
                        } else {
                            null
                        },
                        onVideoCall = if (callHost.possible) {
                            {
                                callPerson(
                                    current.userId,
                                    who.line(bookStateForChats.view.look(), PERSON_FIRST_LINE).orEmpty(),
                                    true,
                                )
                            }
                        } else {
                            null
                        },
                        // Групповой звонок с этим человеком — настройка, где он уже отмечен
                        // (ПЛАН-(ГЗ)-ГРУППОВЫХ-ЗВОНКОВ ГЗ7).
                        onGroupCall = if (callHost.possible) ({ groupDesk.fromPerson(current.userId) }) else null,
                        // «Написать» — переход в переписку с этим человеком. Тот же
                        // путь, что из книги: идентификатор переписки считается из пары.
                        onWrite = {
                            val chatId = PersonalChatIdsOverKodium.personalChatId(session.userId, current.userId)
                            where = Where.Chat(
                                chatId,
                                who.line(bookStateForChats.view.look(), PERSON_FIRST_LINE).orEmpty(),
                            )
                        },
                    )
                }
            }

            Where.WallFollowers -> {
                {
                    // Подписчики своей Стены (ПЛАН-(ОЛ) §3.5): новые отмечены, «Убрать» и «Запретить».
                    val state by page.state.collectAsState()
                    LaunchedEffect(state.followers) { state.followers?.let { list -> people.want(list.map { it.userId }) } }
                    io.tima.feature.chat.WallFollowersScreen(
                        followers = state.followers,
                        nameOf = { uid -> peopleCards[uid]?.line(PersonLook.DEFAULT, PERSON_FIRST_LINE)?.takeIf { it.isNotBlank() } ?: uid.take(8) },
                        onBack = { where = Where.Nothing },
                        onRemove = { uid, ban ->
                            page.removeFollower(uid, ban)
                            Journal.note(LogCode.NAV, if (ban) "запретить подписчика" else "убрать подписчика")
                        },
                        onPerson = { where = Where.Person(it) },
                    )
                }
            }

            is Where.PersonWall -> {
                {
                    // «Вся Стена» человека (ПЛАН-(ОЛ) §8): подокно стилем ленты канала; кнопок «Убрать» нет — Стена чужая.
                    val wall = remember(current.userId) {
                        PageStore(
                            network.pages, scope, userId = current.userId, walls = network.walls,
                            restore = { feedShelf.load(FeedShelf.wall(current.userId)) },
                            keep = { list -> feedShelf.keep(FeedShelf.wall(current.userId), list, replace = false) },
                            mergeKept = true,
                        )
                    }
                    val st by wall.state.collectAsState()
                    LaunchedEffect(current.userId) { wall.refresh() }
                    LaunchedEffect(st.entries) { people.want(st.entries.flatMap { listOf(it.authorId) }.filter { it.isNotBlank() }.distinct()) }
                    Column(Modifier.fillMaxSize()) {
                        io.tima.core.ui.SubwindowHeader(title = current.title, caption = Tima.words.tabs.wall, onBack = { where = Where.Nothing })
                        io.tima.feature.chat.WallScreen(
                            entries = st.entries,
                            loaded = st.loaded,
                            nameOf = { uid -> peopleCards[uid]?.line(PersonLook.DEFAULT, PERSON_FIRST_LINE)?.takeIf { it.isNotBlank() } ?: uid.take(8) },
                            trouble = st.trouble,
                            onCloseTrouble = wall::troubleDismissed,
                            onComments = if (st.commentsEnabled) ({ e -> if (st.channelId.isNotBlank()) where = Where.Comments(st.channelId, e.postId) }) else null,
                            onOpenOriginal = { e ->
                                where = if (e.refKind == "channel") Where.ChannelFeed(e.refContainerId, e.sourceTitle, jumpTo = e.refMessageId)
                                else Where.Chat(e.refContainerId, e.sourceTitle, jumpTo = e.refMessageId)
                            },
                            onOpenGroup = { e -> where = Where.Chat(e.eventGroupId, e.eventGroupTitle) },
                            onAsk = { e -> scope.launch { network.groups.askToJoin(e.eventGroupId) } },
                        )
                    }
                }
            }

            Where.NewGroup -> {
                {
                    NewGroup(
                        rotator = { groupId, reason ->
                            if (assembled.keyOrchestrator.rotate(groupId, reason)) RotateStep.Rotated else RotateStep.Refused("ротация не удалась")
                        },
                        environment = environment,
                        network = network,
                        social = network,
                        scope = scope,
                        onBack = { where = Where.Nothing },
                        onCreated = { groupId, title -> where = Where.Chat(groupId, title) },
                    )
                }
            }

            is Where.Subscribers -> {
                {
                    // Подписчики канала и сообщества (ПЛАН-(ВС) 16, СЦ19, СЦ21, СЦ23): команде — роли, «Исключить»,
                    // «Забанить», забаненные; участнику — только имена, если включено «Показывать участников».
                    val kind = io.tima.domain.chat.EntityKind.fromWire(current.kind) ?: io.tima.domain.chat.EntityKind.Channel
                    var got by remember(current) { mutableStateOf<io.tima.core.network.ChannelSubscribers?>(null) }
                    var loaded by remember(current) { mutableStateOf(false) }
                    var tick by remember(current) { mutableStateOf(0) }
                    LaunchedEffect(current, tick) {
                        got = network.invites.entitySubscribers(kind, current.channelId)
                        loaded = true
                        got?.let { people.want(it.subscribers + it.banned) }
                    }
                    val me = session.userId
                    val socialWords = Tima.words.social
                    val list = got
                    val youWord = Tima.words.socium.you
                    val nameOf: (String) -> String = { uid ->
                        if (uid == me) youWord else peopleCards[uid]?.line(PersonLook.DEFAULT, PERSON_FIRST_LINE)?.takeIf { it.isNotBlank() } ?: uid.take(8)
                    }
                    // Ранг для правила «ниже меня»: владелец 3, админ 2, модератор 1, подписчик 0 (то же на сервере).
                    fun rankIn(s: io.tima.core.network.ChannelSubscribers, uid: String): Int = when {
                        uid == s.ownerId -> 3
                        uid in s.admins -> 2
                        uid in s.moderators -> 1
                        else -> 0
                    }
                    val act: (String, suspend () -> Boolean) -> Unit = { what, call ->
                        scope.launch {
                            val ok = call()
                            Journal.note(LogCode.NAV, "подписчики: $what", "вид" to current.kind, "вышло" to ok)
                            tick++
                        }
                    }
                    io.tima.feature.group.SubscribersScreen(
                        title = current.title,
                        tabs = { pageTabBar(current.kind, current.channelId, current.title, io.tima.feature.group.PageTab.Members) },
                        people = if (!loaded) emptyList() else list?.let { s ->
                            val myRank = rankIn(s, me)
                            s.subscribers.map { uid ->
                                io.tima.feature.group.SubscriberLine(
                                    userId = uid,
                                    name = nameOf(uid),
                                    role = if (!s.team) "" else when (rankIn(s, uid)) {
                                        3 -> socialWords.owner
                                        2 -> Tima.words.socium.roleAdminShort
                                        1 -> socialWords.moderator
                                        else -> ""
                                    },
                                    excludable = s.team && uid != me && rankIn(s, uid) < myRank,
                                )
                            }.sortedBy { if (it.role.isEmpty()) 1 else 0 }
                        },
                        onExclude = { uid -> act("исключить") { network.invites.removeSubscriber(kind, current.channelId, uid) } },
                        onBan = { uid -> act("забанить") { network.invites.banSubscriber(kind, current.channelId, uid, true) } },
                        banned = list?.takeIf { it.team }?.banned.orEmpty().map { uid ->
                            io.tima.feature.group.SubscriberLine(uid, nameOf(uid), "", excludable = false)
                        },
                        onUnban = { uid -> act("снять бан") { network.invites.banSubscriber(kind, current.channelId, uid, false) } },
                        caption = Tima.words.socium.tabSubscribers,
                        onBack = { where = Where.Nothing },
                        // Нажатие на подписчика — его страница, как из переписки (2026-11-23).
                        onPerson = { uid -> where = Where.Person(uid) },
                        me = me,
                    )
                }
            }

            // «Содержимое» (СЦ20) и «Управление → Сообщения» (СЦ18) — следующими этапами; входов в них пока нет.
            is Where.EntityContent -> {
                {
                    // «Содержимое» (СЦ20): указатель на устройстве; первое открытие разбирает сохранённое (группа —
                    // переписку, канал — сохранённую ленту) под «Собирается…», дальше — только новее разобранного.
                    val key = "${current.kind}:${current.id}"
                    val cache = environment.socialCache
                    var items by remember(current) { mutableStateOf<List<io.tima.domain.chat.ContentItem>?>(null) }
                    var collecting by remember(current) { mutableStateOf(false) }
                    var section by remember(current) { mutableStateOf(io.tima.domain.chat.ContentSection.Photo) }
                    LaunchedEffect(current) {
                        val upTo = cache.scannedUpTo(key)
                        items = cache.items(key)
                        collecting = upTo < 0
                        val started = msNow()
                        val fresh = mutableListOf<io.tima.domain.chat.ContentItem>()
                        var top = upTo.coerceAtLeast(0)
                        if (current.kind == "group") {
                            val lines = environment.chatLines(current.id, if (upTo < 0) 100_000 else 2_000)
                            for (l in lines) {
                                if (l.serverId <= upTo.coerceAtLeast(0) || l.serverId <= 0) continue
                                fresh += io.tima.domain.chat.ContentIndex.of(l.serverId, l.atMs, l.rich, l.text, l.senderId.orEmpty())
                                top = maxOf(top, l.serverId)
                            }
                        } else {
                            for ((id, at, raw) in cache.postsAfter(current.id, upTo.coerceAtLeast(0))) {
                                val p = io.tima.core.network.channelPostOf(raw) ?: continue
                                fresh += io.tima.domain.chat.ContentIndex.of(id, at, channelRich(p), p.text, p.authorId)
                                top = maxOf(top, id)
                            }
                        }
                        cache.put(key, fresh, top)
                        items = cache.items(key)
                        collecting = false
                        Journal.note(LogCode.NAV, "содержимое", "вид" to current.kind, "первый раз" to (upTo < 0), "новых" to fresh.size, "мс" to (msNow() - started))
                    }
                    val uri = androidx.compose.ui.platform.LocalUriHandler.current
                    val showIt: (io.tima.domain.chat.ContentItem) -> Unit = { it ->
                        // Группа — переписка, канал — лента на месте записи (2026-11-23; прежде — комментарии без самой записи).
                        where = if (current.kind == "group") Where.Chat(current.id, current.title, jumpTo = it.messageId) else Where.ChannelFeed(current.id, current.title, jumpTo = it.messageId)
                    }
                    io.tima.feature.group.EntityContentScreen(
                        title = current.title,
                        tabs = { pageTabBar(current.kind, current.id, current.title, io.tima.feature.group.PageTab.Content) },
                        items = items,
                        collecting = collecting,
                        section = section,
                        onSection = { section = it },
                        onOpen = { it ->
                            if (it.section == io.tima.domain.chat.ContentSection.Link) runCatching { uri.openUri(it.url) } else showIt(it)
                        },
                        onShow = showIt,
                        time = { ms -> if (ms > 0) sociumTime(ms) else "" },
                        onBack = { where = Where.Nothing },
                        preview = { it ->
                            val rich = remember(it.messageId, it.index) {
                                val block = when (it.section) {
                                    io.tima.domain.chat.ContentSection.Photo -> io.tima.domain.chat.RichBlock.Image(0)
                                    io.tima.domain.chat.ContentSection.Voice -> io.tima.domain.chat.RichBlock.Voice(0)
                                    else -> io.tima.domain.chat.RichBlock.File(0)
                                }
                                io.tima.domain.chat.RichContent(blocks = listOf(block), media = listOf(it.media()))
                            }
                            io.tima.feature.chat.RichBody(rich)
                        },
                    )
                }
            }

            is Where.EntitySearch -> {
                {
                    // «Найти» (2026-11-23): что есть на этом телефоне — переписка группы, сохранённая лента канала — и
                    // сообщения уровня 0 страницы. Читается один раз при входе; набор сужает прочитанное, не спрашивая
                    // заново. Нажатие — к найденному: в переписке на его месте, у канала — запись с комментариями,
                    // уровень 0 — «Описание».
                    var found by remember(current) { mutableStateOf<List<io.tima.feature.group.FoundLine>?>(null) }
                    val queryKey = "${current.kind}:${current.id}"
                    LaunchedEffect(current) {
                        val started = msNow()
                        val got = mutableListOf<io.tima.feature.group.FoundLine>()
                        val inside = insideOf(current.kind, current.id)
                        if (current.kind == "group" && inside) {
                            for (l in environment.chatLines(current.id, 100_000)) {
                                val text = l.text?.takeIf { it.isNotBlank() } ?: continue
                                if (l.serverId > 0) got += io.tima.feature.group.FoundLine(io.tima.feature.group.FoundIn.Chat, l.serverId, l.atMs, text)
                            }
                        } else if (current.kind == "channel") {
                            for ((postId, at, raw) in environment.socialCache.posts(current.id, 100_000)) {
                                val post = io.tima.core.network.channelPostOf(raw) ?: continue
                                if (post.text.isNotBlank()) got += io.tima.feature.group.FoundLine(io.tima.feature.group.FoundIn.Post, postId, at, post.text)
                            }
                        }
                        val zero = runCatching { assembled.receiver.showcase.page(io.tima.domain.chat.ShowcaseOf(current.kind, current.id)) }.getOrNull()
                        val inChat = got.mapTo(HashSet()) { it.number }
                        zero?.lines.orEmpty().filterNot { it.onlyContinuation }.forEach { z ->
                            val text = z.line.text
                            // Уровень 0 группы и канала лежит и в переписке или ленте — один раз (живьём 278: запись канала дважды).
                            if (text.isNotBlank() && z.serverId !in inChat) {
                                got += io.tima.feature.group.FoundLine(io.tima.feature.group.FoundIn.Zero, z.serverId, z.atMs, text)
                            }
                        }
                        found = got.sortedByDescending { it.atMs }
                        Journal.note(LogCode.NAV, "найти: прочитано", "вид" to current.kind, "строк" to got.size, "мс" to (msNow() - started))
                    }
                    io.tima.feature.group.EntitySearchScreen(
                        title = current.title,
                        query = findQueries[queryKey].orEmpty(),
                        onQuery = { findQueries[queryKey] = it },
                        found = found,
                        time = { ms -> if (ms > 0) sociumTime(ms) else "" },
                        onOpen = { f ->
                            Journal.note(LogCode.NAV, "найти: открыть", "где" to f.place.name)
                            where = when (f.place) {
                                io.tima.feature.group.FoundIn.Chat -> Where.Chat(current.id, current.title, jumpTo = f.number)
                                // Запись канала — в ленте на её месте (живьём 278: комментарии саму запись не показывают).
                                io.tima.feature.group.FoundIn.Post -> Where.ChannelFeed(current.id, current.title, jumpTo = f.number)
                                io.tima.feature.group.FoundIn.Zero -> Where.Showcase(current.kind, current.id, current.title)
                            }
                        },
                        onBack = { where = Where.Nothing },
                    )
                }
            }

            is Where.ManageMessages -> {
                {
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
                    val role = roleOf(current.kind, current.id)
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
            }

            is Where.NotifySettings -> {
                {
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
                    val inside = insideOf(current.kind, current.id)
                    val muted = "${current.kind}:${current.id}" in mutedAll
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
                        entitySection = typeOf(current.kind, current.id).let { t -> Tima.words.socium.notifyIn(current.kind, t.reach != io.tima.domain.chat.EntityReach.Public, t.secret) },
                        threadSection = typeOf(current.kind, current.id).let { t -> Tima.words.socium.messagesFrom(current.kind, t.reach != io.tima.domain.chat.EntityReach.Public, t.secret) },
                        showLevels = if (inside && current.kind == "group") levelsShown["group:${current.id}"] == true else null,
                        onShowLevels = { on ->
                            levelsShown["group:${current.id}"] = on
                            scope.launch { runCatching { environment.settings.put(PAGE_LEVELS + "group:${current.id}", if (on) "1" else "0") } }
                        },
                    )
                }
            }

            is Where.Members -> {
                {
                    // Кандидаты из книги — кто в TIMa; «уже в группе» отмечает сам экран.
                    LaunchedEffect(bookStateForChats.all) { people.want(bookStateForChats.all.mapNotNull { it.userId }) }
                    Members(
                        environment = environment,
                        network = network,
                        session = session,
                        groupId = current.groupId,
                        scope = scope,
                        // «Назад» — закрыть звено (беда 2026-11-18, отчёт Q248): «Состав» открывают и из события
                        // «заявка новой личности», чата под ним тогда нет — «открыть чат» клал его сверху, а «назад»
                        // чата возвращал сюда же, по кругу.
                        onBack = { where = Where.Nothing },
                        onAccess = { where = Where.Access(current.groupId, current.name) },
                        groupKind = listState.chats.firstOrNull { it.chatId == current.groupId }?.groupKind,
                        people = people,
                        look = communityView.look(),
                        contacts = bookStateForChats.all.filter { it.inTima }.map { entry ->
                            InviteCandidate(entry.userId!!, (peopleCards[entry.userId!!] ?: ChatPerson()).withBookName(entry.name, entry.phone))
                        },
                        tabs = { pageTabBar("group", current.groupId, current.name.orEmpty(), io.tima.feature.group.PageTab.Members) },
                        // Нажатие на участника — его страница, как из переписки (2026-11-23).
                        onPerson = { uid -> where = Where.Person(uid) },
                        // Участник без роли — только список имён (СЦ19).
                        namesOnly = roleOf("group", current.groupId).let {
                            it != io.tima.domain.chat.GroupRole.Owner && it != io.tima.domain.chat.GroupRole.Admin && it != io.tima.domain.chat.GroupRole.Moderator
                        },
                        // Секретная (СЦ2): приглашение на сервере и черновик-карточка в личной переписке с приглашённым —
                        // отправляет её сам пригласивший; заблокировал его получатель — не дойдёт, как любое его сообщение.
                        onInviteCard = if (socialState.mine.firstOrNull { it.groupId == current.groupId }?.secret == true) {
                            { uid ->
                                scope.launch {
                                    val step = network.invites.invite(io.tima.domain.chat.EntityKind.Group, current.groupId, uid)
                                    Journal.note(LogCode.NAV, "приглашение", "итог" to (step::class.simpleName ?: "?"))
                                    if (step is io.tima.domain.chat.InviteStep.Sent) {
                                        val card = peopleCards[uid]
                                        val chatId = openPersonalChat(uid, card?.name, card?.phone, "invite")
                                        val title = current.name ?: step.invite.title
                                        runCatching {
                                            environment.drafts.save(chatId, wordsNowSocium.inviteCard(title) + "\n" +
                                                io.tima.domain.chat.EntityInvites.inviteLink(step.invite.inviteId))
                                        }
                                        where = Where.Chat(chatId, card?.name)
                                    }
                                }
                            }
                        } else {
                            null
                        },
                    )
                }
            }

            is Where.Access -> {
                {
                    // Store живёт столько, сколько открыто подокно, и ключ ему — группа:
                    // доступ у каждой группы свой, и остатки чужого состояния тут опасны.
                    val store = remember(current.groupId) {
                        AccessStore(
                            port = network.access,
                            groupId = current.groupId,
                            scope = scope,
                            epochAfter = ::epochAfter,
                        )
                    }
                    val state by store.state.collectAsState()
                    LaunchedEffect(current.groupId) { store.refresh() }
                    AccessScreen(
                        state = state,
                        onAsk = store::ask,
                        onDecide = store::decide,
                        onCloseTrouble = store::troubleDismissed,
                        // «Назад» — закрыть звено (беда 2026-11-18), а не открыть «Состав» по имени.
                        onBack = { where = Where.Nothing },
                    )
                }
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
        picture = { n -> people.picture(n.who) ?: entityAvatars[n.who]?.let { "tima-media://$it" } },
        edges = headerEdges,
        sub = where != Where.Nothing,
        onOpen = openInside,
    )
    // Часы — пока строится окно, в которое перешли (Э4).
    HourglassLayer(windowAwaited)
    // Замок пин-кода (ПЛАН-(ПН)) — поверх всего, но не поверх звонка: входящий принимается без
    // пина (Р11), а пин спрашивается, когда звонок кончился.
    if (locked && pin != null && lockWho != null && !callHost.active) {
        PinLockLayer(pin, lockWho, onUnlocked, onLockCancel, lockOthers, onSwitchAccount)
    }
    // Замок — верхнее подокно; под ним — подокна, о которых сообщили сами экраны (поиск, листы
    // переписки). Песочные часы — не подокно: они не закрываются, а уходят сами.
    ScreenMarks(
        place,
        when {
            locked && pin != null && lockWho != null && !callHost.active -> PopupCode.PIN_LOCK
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
private fun LinkConfirmation(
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

/** Сколько висит короткое слово во вкладке «Звонки» («Чат удалён»). */
private const val CALLS_NOTE_MS = 2_500L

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

/**
 * Что предлагает сервер этой платформе.
 *
 * Платформу называем в самом вопросе: пакеты у ПК и телефона разные, а сервер без этого
 * слова отвечает про Android — так он отвечал до 2026-09-06, и установленные клиенты на
 * это рассчитывают (О1).
 *
 * Ошибки связи здесь становятся исключением, а не пустым ответом: `null` означает «сервер
 * обновления не раздаёт», и подменять им «мы не дозвонились» значило бы сказать человеку,
 * что обновлений нет, когда мы этого не знаем.
 */
private suspend fun versionOffer(network: DevicePorts, platform: Platform): UpdateOffer? =
    when (val answer = network.appVersion.latest(platform.packageKind)) {
        is AppVersionResult.Version -> UpdateOffer(
            versionCode = answer.versionCode,
            versionName = answer.versionName,
            url = answer.url,
            notes = answer.notes,
            stream = answer.stream,
            sha256 = answer.sha256,
            size = answer.size,
            minClient = answer.minClient,
            important = answer.important,
        )
        AppVersionResult.NotConfigured -> null
        is AppVersionResult.NoConnection -> error("нет связи")
        is AppVersionResult.Refused -> error("отказ ${answer.status}")
    }

/**
 * Текст приглашения — один на все три способа.
 *
 * СМС и «поделиться» несут одну и ту же строку: разница только в том, чем её понесут.
 * Ссылки-приглашения с меткой пригласившего здесь нет — она отдельная работа, и без неё
 * нельзя узнать, кто кого привёл (развилка в ПЛАН-(Д)-КОНТАКТОВ.md).
 */
// Последняя фраза — куда идти ставить (заказчик 2026-10-08): адрес сайта, а не «ставится по
// номеру телефона». С `https://` — тогда мессенджеры и СМС делают его ссылкой.
private const val INVITE_TEXT =
    "Пишу из TIMa — это мессенджер, где переписка видна только собеседникам. " +
        "Установить: https://timadd.ru"

/** Где лежит «Позже» беды: время, до которого полоса молчит, мс. Пусто — не откладывали. */
private fun bgLaterKey(trouble: BackgroundTrouble): String = "bg.later." + trouble.name.lowercase()

/** Код журнала беды: уведомления и канал — `BG-NOTICES`, батарея — `BG-POWER`. */
/**
 * Где системный вопрос про уведомления (ВЗ0б) — для очереди событий: пока он не решён,
 * событие про уведомления — «не знаю» (заказчик 2026-09-27).
 */
private enum class NoticesAsk {
    /** Ещё не прочитали, спрашивали ли в прошлые запуски. */
    Deciding,

    /** Системное окно на экране. */
    Asking,

    /** Отказали только что — событие ждёт следующего запуска. */
    DeniedNow,

    /** Спрашивать нечего или ответ «разрешить»: событие по обычным правилам. */
    Settled,
}

/** «Позже» — неделя (решение заказчика 2026-09-26). */
private const val BG_LATER_MS = 7L * 24 * 60 * 60 * 1000

/** Не чаще раза в полминуты — повторная аттестация по требованию сервера (ЗБ1). */
private const val ATTEST_AGAIN_MS = 30_000L

/** Разрешение на уведомления спрошено само — один раз на установку (ВЗ0б). */
private const val NOTICES_AUTO_ASKED = "notices.autoAsked"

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

/** Как назвать выбранный звук в строке: имя мелодии или файла, «Без звука». */
private fun soundTitle(choice: SoundChoice, silent: String): String? = when (choice) {
    SoundChoice.Default -> null
    SoundChoice.Silent -> silent
    is SoundChoice.System -> choice.title
    is SoundChoice.File -> choice.title
}

/**
 * Мелодия звонка для выделенных в журнале контактов — ВЗ8.
 *
 * Своя мелодия есть только у тех, кто в TIMa: остальные не звонят через приложение, и
 * назначать им нечего. Выбор ложится каждому своим ключом; «Как в настройках» снимает
 * свою — звучит общая.
 */
@Composable
private fun ContactSoundSheet(
    settings: io.tima.domain.chat.Settings,
    targets: List<BookEntry>,
    onClose: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val words = Tima.words
    val users = targets.mapNotNull { it.userId }
    var trouble by remember { mutableStateOf<String?>(null) }
    val put: (String) -> Unit = { value ->
        scope.launch { users.forEach { settings.put(SoundKeys.ringOf(it), value) } }
        onClose()
    }
    val onPick: (SoundPick?) -> Unit = { pick ->
        when (pick) {
            null -> Unit
            SoundPick.Default -> put(SoundChoice.Default.wire())
            is SoundPick.System -> put(SoundChoice.System(pick.uri, pick.title).wire())
            is SoundPick.File -> put(SoundChoice.File(pick.path, pick.title).wire())
            SoundPick.TooBig -> trouble = words.settings2.soundTooBig
            SoundPick.BadType -> trouble = words.settings2.soundBadType
        }
    }
    val system = rememberSystemSoundPicker(SoundUse.Ring, onPick)
    // Имя файла у себя — своё на каждый выбор: общий файл нескольких людей не затирается
    // выбором одного из них.
    val file = rememberSoundFilePicker("ring_c" + msNow(), onPick)
    io.tima.core.ui.ProvidePlace(io.tima.core.ui.TextPlace.MENU) {
    Box(
        Modifier.fillMaxSize().background(Tima.colors.text.copy(alpha = 0.45f)).clickable(onClick = onClose),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Column(
            Modifier.fillMaxWidth().background(Tima.colors.surface).clickable(enabled = false) {}
                .padding(TimaSpacing.about4),
            verticalArrangement = Arrangement.spacedBy(TimaSpacing.about2),
        ) {
            Name(words.book.ledgerSoundTitle + " · " + users.size)
            if (users.size < targets.size) Tertiary(words.book.ledgerSoundOnlyTima)
            if (users.isNotEmpty()) {
                if (systemSoundsAvailable) Button(label = words.settings2.soundFromSystem, onClick = system, kind = ButtonKind.Quiet)
                Button(label = words.settings2.soundFromFile, onClick = file, kind = ButtonKind.Quiet)
                Button(label = words.settings2.soundSilent, onClick = { put(SoundChoice.Silent.wire()) }, kind = ButtonKind.Quiet)
                // «Как в настройках» — снять свою: звучит общая мелодия.
                Button(label = words.book.ledgerSoundAsSettings, onClick = { put("") }, kind = ButtonKind.Quiet)
            }
            trouble?.let { Secondary(it) }
        }
    }
    }
}

/** Кому уже уходило приглашение в группу звонка — ключ настроек устройства + номер группы. */
private const val INVITED_PREFIX = "call.group.invited."

/** Выбранный вид группового звонка — ключ настроек устройства. */
private const val GROUP_VIEW_KEY = "call.group.view"

/** Текст извещения о перерегистрации (ДУ9) — для этой стороны, тексты §2б. */
private fun reregNoticeText(
    e: io.tima.core.network.EventStreamProtocol.Decision.Rereg?,
    me: String,
    w: io.tima.core.words.AuthWords,
): String {
    if (e == null) return ""
    val isNew = e.newUserId == me
    val from = reregDate(e.windowFrom)
    val to = reregDate(e.windowTo)
    return when (e.kind) {
        // Смена номера (ДУ9): всем устройствам — «номер меняется», в окне — «пора подтвердить».
        "phone_started" -> w.phoneChangeOthers(e.phone)
        "phone_window" -> w.phoneChangeWindow(to)
        "phone_done" -> when (e.outcome) {
            "changed" -> w.phoneChangeDone(e.phone)
            "cancelled" -> w.phoneChangeCancelled
            else -> w.phoneChangeExpired
        }
        "started" -> w.reregOldAbout
        "disputed" -> if (isNew) w.reregDisputedNewAbout(from, to) else w.reregClaimedAbout(from, to)
        "window" -> if (isNew) w.reregWindowNew(to) else w.reregWindowOld(to)
        else -> when (e.outcome) {
            "extended" -> w.reregExtended(from, to)
            "new" -> if (isNew) w.reregNewWon else w.reregOldLost
            else -> if (isNew) w.reregNewLost("") else w.reregOldWon
        }
    }
}

/** Отметка «ключи переписки уже просили сами» — в настройках аккаунта, латиницей. */
internal const val CHAT_KEYS_ASKED = "chat.keys.asked."

/**
 * Номера сообщений переписки, к которым ключа не осталось ни у кого (ответ сервера на просьбу,
 * 2026-10-06): их не просят снова. Имя латиницей — то, что приложение кладёт на диск.
 */
internal const val CHAT_KEYS_LOST = "chat.keys.lost."

/** Просьба фразы, когда копии ключей нет, уже была (план КК, КК7 б) — больше не показывается. */
private const val NO_COPY_ASKED = "keycopy.asked.v1"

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

/** Снимок «как показывать звонок» на время одного звонка (ПЛАН-(ЗН)): вид, режим адаптации, увеличение с начала. */
private data class CallLookSnap(val adapt: Boolean, val preset: io.tima.core.call.CameraCrop)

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
