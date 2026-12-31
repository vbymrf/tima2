package io.tima.core.words

/**
 * Русский словарь.
 *
 * Он же образец для остальных: перевод — тот же список имён с другими значениями, и ни
 * одно имя не пропадает. Пропадёт — не соберётся.
 */
object RussianWords : Words {
    override val tag = "ru"
    override val ownName = "Русский"

    override val common: CommonWords = RussianCommonWords
    override val settings: SettingsWords = RussianSettingsWords
    override val appearance: AppearanceWords = RussianAppearanceWords
    override val comments: CommentWords = RussianCommentWords
    override val trouble: TroubleWords = RussianTroubleWords
    override val problem: ProblemWords = RussianProblemWords
    override val notices: NoticeWords = RussianNoticeWords
    override val switching: SwitchingWords = RussianSwitchingWords
    override val bench: BenchWords = RussianBenchWords
    override val windows: WindowWords = RussianWindowWords
    override val settings2: SettingsListWords = RussianSettingsListWords
    override val update: UpdateWords = RussianUpdateWords
    override val callLog: CallLogWords = RussianCallLogWords
    override val storage: StorageWords = RussianStorageWords
    override val social: SocialWords = RussianSocialWords
    override val book: BookWords = RussianBookWords
    override val page: PageWords = RussianPageWords
    override val groupCall: GroupCallWords = RussianGroupCall
    override val call: CallWords = RussianCallWords
    override val chat: ChatWords = RussianChatWords
    override val pin: PinWords = RussianPinWords
    override val wall: WallWords = RussianWallWords
    override val editor: EditorWords = RussianEditorWords
    override val showcase: ShowcaseWords = RussianShowcaseWords
    override val groupLook: GroupLookWords = RussianGroupLookWords
    override val socium: SociumWords = RussianSociumWords
    override val suggest: SuggestWords = RussianSuggestWords
    override val accountList: AccountListWords = RussianAccountListWords
    override val auth: AuthWords = RussianAuthWords
    override val wizard: WizardWords = RussianWizardWords
    override val tabs: TabWords = RussianTabWords
    override val communities: CommunityWords = RussianCommunityWords
}

/** Месяцы в родительном падеже — «29 октября». */
internal val RU_MONTHS = listOf(
    "января", "февраля", "марта", "апреля", "мая", "июня",
    "июля", "августа", "сентября", "октября", "ноября", "декабря",
)

/** Русское число: 1 комментарий, 2 комментария, 5 комментариев (11–14 — как 5). */
internal fun ruPlural(n: Int, one: String, few: String, many: String): String {
    val tens = n % 100
    if (tens in 11..14) return many
    return when (n % 10) {
        1 -> one
        2, 3, 4 -> few
        else -> many
    }
}
