package io.tima.core.words

/**
 * Испанский словарь (ПЛАН-(Я)-ЯЗЫКА Я10).
 *
 * Написан по русскому оригиналу и сверен с английским: там, где английский пришлось
 * писать заново по смыслу, испанский написан по той же мысли, а не по английской фразе —
 * перевод перевода уводит дважды.
 *
 * ── ЧТО ЗАКРЕПЛЕНО ──────────────────────────────────────────────────────────
 *
 * | Русское | Испанское | Почему |
 * |---|---|---|
 * | секретная фраза | frase de recuperación | как и в английском: это ключ восстановления |
 * | круг сообщения | audiencia | «círculo» здесь ничего не значит |
 * | сузить | restringir | не «reducir»: речь о правах, а не о размере |
 * | внести / вынуть | vincular / desvincular | «añadir» смешалось бы с участниками |
 * | журнал | registro | техническая запись, не дневник |
 * | лента | novedades | «feed» в интерфейсе испанцы читают как англицизм |
 *
 * Обращение — **usted**, а не «tú». Мессенджер говорит с незнакомым человеком, и в
 * половине испаноязычных стран «tú» от приложения читается как развязность.
 *
 * ── ФОРМЫ ЧИСЛА ─────────────────────────────────────────────────────────────
 *
 * Как у английского, две: «1 mes» / «3 meses». Правило написано здесь же — там, где
 * живут слова языка.
 *
 * ── ДЛИНА ───────────────────────────────────────────────────────────────────
 *
 * Испанский длиннее русского почти везде, и это ловится не глазами, а `RailWidthTest` и
 * `RowFitTest`: они меряют каждый заведённый словарь.
 */
object SpanishWords : Words {
    override val tag = "es"
    override val ownName = "Español"

    override val common: CommonWords = SpanishCommonWords
    override val settings: SettingsWords = SpanishSettingsWords
    override val appearance: AppearanceWords = SpanishAppearanceWords
    override val comments: CommentWords = SpanishCommentWords
    override val trouble: TroubleWords = SpanishTroubleWords
    override val problem: ProblemWords = SpanishProblemWords
    override val notices: NoticeWords = SpanishNoticeWords
    override val switching: SwitchingWords = SpanishSwitchingWords
    override val bench: BenchWords = SpanishBenchWords
    override val windows: WindowWords = SpanishWindowWords
    override val settings2: SettingsListWords = SpanishSettingsListWords
    override val update: UpdateWords = SpanishUpdateWords
    override val callLog: CallLogWords = SpanishCallLogWords
    override val storage: StorageWords = SpanishStorageWords
    override val social: SocialWords = SpanishSocialWords
    override val book: BookWords = SpanishBookWords
    override val page: PageWords = SpanishPageWords
    override val groupCall: GroupCallWords = SpanishGroupCall
    override val call: CallWords = SpanishCallWords
    override val chat: ChatWords = SpanishChatWords
    override val pin: PinWords = SpanishPinWords
    override val wall: WallWords = SpanishWallWords
    override val editor: EditorWords = SpanishEditorWords
    override val showcase: ShowcaseWords = SpanishShowcaseWords
    override val groupLook: GroupLookWords = SpanishGroupLookWords
    override val socium: SociumWords = SpanishSociumWords
    override val suggest: SuggestWords = SpanishSuggestWords
    override val accountList: AccountListWords = SpanishAccountListWords
    override val auth: AuthWords = SpanishAuthWords
    override val wizard: WizardWords = SpanishWizardWords
    override val tabs: TabWords = SpanishTabWords
    override val communities: CommunityWords = SpanishCommunityWords
}

internal val ES_MONTHS = listOf(
    "enero", "febrero", "marzo", "abril", "mayo", "junio",
    "julio", "agosto", "septiembre", "octubre", "noviembre", "diciembre",
)
