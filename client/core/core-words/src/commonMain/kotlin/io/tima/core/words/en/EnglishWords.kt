package io.tima.core.words

/**
 * Английский словарь (ПЛАН-(Я)-ЯЗЫКА Я9).
 *
 * ── ЧТО ЗДЕСЬ ПЕРЕВЕДЕНО, А ЧТО НАПИСАНО ЗАНОВО ─────────────────────────────
 *
 * Дословный перевод русских фраз дал бы английский, на котором никто не говорит. Поэтому
 * длинные объяснения — а их тут половина — **написаны заново по смыслу**: та же мысль,
 * тот же порядок «что случилось → чем это грозит → что делать», но своими словами языка.
 *
 * Где смысл держится на слове, а не на фразе, слово выбрано и закреплено:
 *
 * | Русское | Английское | Почему не иначе |
 * |---|---|---|
 * | секретная фраза | recovery phrase | «secret phrase» звучит как пароль, а это ключ восстановления |
 * | круг (сообщения) | audience | «circle» занято соцсетями и значит другое |
 * | сузить круг | narrow the audience | действие, а не свойство |
 * | беда | trouble/problem по месту | у русского одно слово на оба случая |
 * | журнал | log | «diary» здесь неверно: это техническая запись |
 * | лента | feed | |
 * | сообщество | community | |
 * | внести/вынуть (в сообщество) | link/unlink | «add/remove» смешалось бы с участниками |
 *
 * ── ФОРМЫ ЧИСЛА ─────────────────────────────────────────────────────────────
 *
 * У английского их две против русских трёх, и это единственная причина, по которой
 * [keepFor], [thread] и [waiting] написаны здесь заново, а не унаследованы. Правило языка
 * живёт вместе со словами языка — так и задумано (ПЛАН-(Я)-ЯЗЫКА Я3).
 *
 * ── ЧЕГО ЗДЕСЬ НЕТ ──────────────────────────────────────────────────────────
 *
 * Тела отчёта о проблеме и журнала: они остаются русскими всегда — их читает тот, кто
 * чинит (ПЛАН-(Я)-ЯЗЫКА §4).
 */
object EnglishWords : Words {
    override val tag = "en"
    override val ownName = "English"

    override val common: CommonWords = EnglishCommonWords
    override val settings: SettingsWords = EnglishSettingsWords
    override val appearance: AppearanceWords = EnglishAppearanceWords
    override val comments: CommentWords = EnglishCommentWords
    override val trouble: TroubleWords = EnglishTroubleWords
    override val problem: ProblemWords = EnglishProblemWords
    override val notices: NoticeWords = EnglishNoticeWords
    override val switching: SwitchingWords = EnglishSwitchingWords
    override val bench: BenchWords = EnglishBenchWords
    override val windows: WindowWords = EnglishWindowWords
    override val settings2: SettingsListWords = EnglishSettingsListWords
    override val update: UpdateWords = EnglishUpdateWords
    override val callLog: CallLogWords = EnglishCallLogWords
    override val storage: StorageWords = EnglishStorageWords
    override val social: SocialWords = EnglishSocialWords
    override val book: BookWords = EnglishBookWords
    override val page: PageWords = EnglishPageWords
    override val groupCall: GroupCallWords = EnglishGroupCall
    override val call: CallWords = EnglishCallWords
    override val chat: ChatWords = EnglishChatWords
    override val pin: PinWords = EnglishPinWords
    override val wall: WallWords = EnglishWallWords
    override val editor: EditorWords = EnglishEditorWords
    override val showcase: ShowcaseWords = EnglishShowcaseWords
    override val groupLook: GroupLookWords = EnglishGroupLookWords
    override val socium: SociumWords = EnglishSociumWords
    override val suggest: SuggestWords = EnglishSuggestWords
    override val accountList: AccountListWords = EnglishAccountListWords
    override val auth: AuthWords = EnglishAuthWords
    override val wizard: WizardWords = EnglishWizardWords
    override val tabs: TabWords = EnglishTabWords
    override val communities: CommunityWords = EnglishCommunityWords
}

internal val EN_MONTHS = listOf(
    "January", "February", "March", "April", "May", "June",
    "July", "August", "September", "October", "November", "December",
)
