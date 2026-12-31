package io.tima.core.words

/**
 * Книга контактов и подокно «Вид».
 *
 * Пустых состояний здесь четыре, и они разные: нет разрешения, нет книги у платформы,
 * поиск ничего не нашёл, книга прочитана и пуста. Одно слово на все четыре — это
 * «ничего нет» вместо ответа, что делать дальше.
 */
interface BookWords {
    /** Под именем карточки: сколько в ней контактов (заказчик 2026-09-25). */
    fun inCard(count: Int): String
    /** Подсказка поиска по книге. Короткая: строка поиска однострочная (2026-09-19). */
    val search: String

    /** Подсказка поиска по перепискам: ищется имя в шапке и первая строка последнего. */
    val searchChats: String
    val notRead: String

    /**
     * Надпись кнопки разрешения, когда система ещё спросит (Л1).
     *
     * Когда спрашивать уже нечего, там стоит «Открыть настройки» из `problem` — и это
     * **другая надпись**, потому что действие другое: человек уйдёт из приложения.
     */
    val allow: String

    /**
     * «Отказаться» рядом с «Разрешить» (заказчик 2026-10-08): просьба и кнопка уходят, книга
     * показывает то, что в ней уже записано. Спросить снова — «Обновить».
     */
    val refuse: String

    /**
     * Надпись той же кнопки, когда система спрашивать больше не станет.
     *
     * Своя, а не взятая у звонка: `CallWords.openSettings` про микрофон, и правка там
     * молча меняла бы надпись здесь. Один и тот же текст в двух словарях — не
     * дублирование, а независимость экранов.
     */
    val openSettings: String
    val notReadAbout: String
    val addByHand: String
    val noBookHere: String
    val nobodyFound: String
    fun nothingMatches(search: String): String
    val bookEmpty: String
    val bookEmptyAbout: String
    val nameless: String
    val everyone: String
    val commonSection: String
    val phoneSection: String

    // Подокно «Вид».
    val view: String
    /** Пункт «Вид разделов» — вход в подокно с образцом (заказчик 2026-09-18). */
    val sectionsLook: String
    /** Заголовок над образцом в подокнах «Вида»: как будет выглядеть. */
    val lookSample: String
    /** Выдуманные образцы на подокнах вида: разделы, человек, группа, реплика. */
    val sampleSectionWork: String
    val sampleSectionHome: String
    val samplePerson: String
    val samplePersonShort: String
    val sampleGroup: String
    val sampleGroupAbout: String
    val sampleMessage: String
    val subsections: String
    val folders: String
    val foldersAbout: String
    val menu: String
    val menuAbout: String

    // Второй тумблер «Вида»: ярлычки или имена (разделы.md, четыре исполнения).
    val labelsTitle: String
    val labelsIcons: String
    val labelsIconsAbout: String
    val labelsNames: String
    val labelsNamesAbout: String

    // Размер ярлычков в плитке.
    val tileSizeTitle: String
    val tileSmall: String
    val tileNormal: String
    val tileLarge: String

    // «Вид разделов и списка»: строки и отступы списка «Чатов» и «Каталога» (заказчик 2026-11-20).
    val sectionsListLook: String
    val listTitle: String
    val listTwo: String
    val listThree: String
    val listTwoChats: String
    val listThreeChats: String
    val listTwoCatalog: String
    val listThreeCatalog: String
    val padStartTitle: String
    val padEndTitle: String
    val listLook: String
    val pauseTitle: String
    val pauseAbout: String
    val pauseOff: String
    val callsTitle: String
    val mergeCalls: String
    val mergeCallsAbout: String
    val sampleMessageLong: String

    // Пункт «Разделы» и экран управления набором.
    /** Пояснение к «Общему» в управлении разделами (заказчик 2026-09-19). */
    val commonSectionAbout: String
    val sectionsItem: String
    val sectionsItemAbout: String
    val sectionsScreen: String
    val addSection: String
    val newSectionName: String
    val sectionIcon: String
    val noIcon: String
    val removeSection: String
    val removeSectionAbout: String
    val sectionsEmpty: String
    val sectionsEmptyAbout: String
    fun peopleInSection(count: Int): String

    // Тот же экран управления разделами, но для набора СООБЩЕСТВ: там на полках не люди,
    // а группы и каналы, и называть их «человеками» — врать в самом видном месте
    // (заказчик 2026-09-19: механизм один, слова по сущности).
    val sectionsScreenCommunity: String
    val sectionsEmptyAboutCommunity: String
    val removeSectionAboutCommunity: String
    fun groupsInSection(count: Int): String

    // Разделы указателей (ПЛАН-(УК) УК2) и подтверждение «Убрать раздел» — у всех наборов.
    val sectionsScreenPointers: String
    val sectionsEmptyAboutPointers: String
    val removeSectionAboutPointers: String
    fun pointersInSection(count: Int): String
    val removeSectionAsk: String
    val pointersLedgerTitle: String
    val pointersLedgerAbout: String

    // Вкладка «Указатели» окна «Общение» (ПЛАН-(УК) УК3–УК5).
    val pointersEmpty: String
    val pointersEmptyAbout: String
    val pointerKindChat: String
    val pointerKindGroupOpen: String
    val pointerKindGroupClosed: String
    val pointerKindCommunity: String
    val pointerKindChannel: String
    val pointerToSection: String
    val pointerRemove: String
    val pointerOpen: String
    fun pointerRemoveEntityAsk(title: String): String
    val pointerRemoveEntityAbout: String
    val pointerWhereTo: String
    val pointerUnavailable: String
    val pointerLoading: String
    val pointerSearch: String
    val pointerAllKinds: String
    val pointerKindsChats: String
    val pointerKindsGroups: String
    val pointerKindsCommunities: String
    fun pointerChosen(count: Int): String
    val pointerRepeat: String
    val moveUp: String
    val moveDown: String
    val save: String
    val showPersonAs: String

    /** Раздел галочек имени на странице «Отображать пользователя как» (заказчик 2026-10-08). */
    val whichName: String

    /** «Незнакомых показывать как» — раскрывающийся пункт в конце той же страницы. */
    val strangerTitle: String
    val strangerAbout: String
    val strangerWord: String
    val strangerWordAbout: String
    val strangerTinted: String
    val strangerTintedAbout: String
    val strangerPlain: String
    val strangerPlainAbout: String
    val name: String
    val nameAbout: String
    val userName: String
    val userNameAbout: String
    val nickname: String
    val nicknameAbout: String
    val phone: String
    val phoneAbout: String
    val whatToShow: String
    val showOutsiders: String
    val showOutsidersAbout: String

    // ── Четыре списка книги (Л5) ────────────────────────────────────────────
    //
    // Внизу «Вида», а не разделами в самом списке: разделы **группируют показ**, а
    // списки **меняют поведение** — убирают из контактов, рвут дружбу, прячут переписки.
    // Одинаковый вид у двух разных вещей и есть самый дорогой способ их перепутать.

    val listsTitle: String
    val listBook: String
    val listBookAbout: String
    val listTima: String
    val listTimaAbout: String
    val listRemoved: String
    val listRemovedAbout: String
    val listBlocked: String
    val listBlockedAbout: String

    /** Пусто в подокне списка. Не ошибка: «Заблокированных» у большинства нет вовсе. */
    val listEmpty: String

    // Журнал контактов — ВЗ8 (заказчик 2026-09-26).
    val ledgerTitle: String
    val ledgerAbout: String
    val ledgerAll: String
    /** «?» журнала контактов — что делают кнопки (заказчик 2026-10-01). */
    val ledgerHelpTitle: String
    val ledgerHelpToSection: String
    val ledgerHelpRemove: String
    val ledgerHelpBlock: String
    val ledgerHelpRestore: String
    val ledgerHelpSound: String
    val ledgerHelpSelectTitle: String
    val ledgerHelpSelect: String
    val ledgerHelpFiltersTitle: String
    val ledgerHelpFilters: String
    val ledgerOwnSound: String
    val ledgerAllSections: String
    val ledgerSelectAll: String
    val ledgerSelectNone: String
    val ledgerSearch: String
    val ledgerToSection: String
    val ledgerRemove: String
    val ledgerBlock: String
    val ledgerRestore: String
    val ledgerSound: String
    val ledgerPickSection: String
    val ledgerSoundTitle: String
    val ledgerSoundAsSettings: String
    val ledgerSoundOnlyTima: String
    /** Сколько выделено — над полосой действий. */
    fun ledgerSelected(count: Int): String

    /** Подсказка над галками в подокнах «Убранных» и «Заблокированных» (Л6). */
    val listPick: String

    /** Сколько человек в списке — строкой под его именем. */
    fun peopleInList(count: Int): String
}
