package io.tima.core.words

/** Страница человека: принесённые записи и обсуждения под ними. */
interface PageWords {
    /**
     * Четыре действия на личной странице — ЗВ7.
     *
     * [groupCall] ведёт к **объяснению, а не к звонку**: групповых звонков в проекте нет.
     * Надпись поэтому обычная, а не «скоро»: обещание живёт в тексте, который она
     * открывает, а не в самой кнопке.
     */
    val call: String
    val videoCall: String
    val groupCall: String
    val write: String

    /** Почему групповой звонок не начинается. Открывается нажатием на [groupCall]. */

    val commentsOn: String
    val commentsOff: String
    val turnCommentsOff: String
    val turnCommentsOn: String
    val emptyHere: String
    val emptyMine: String
    val emptyTheirs: String
    val loading: String
    val yourEntry: String
    val carriedByYou: String
    val entryUnavailable: String
    val openDiscussion: String
    val closeDiscussion: String
    val remove: String

    // Личная страница человека — заглушка (заказчик 2026-09-19).
    val guestPage: String
    val whatWeKnow: String
    val subscribe: String
    val unsubscribe: String
    /** Почему «Подписаться» не работает: у ленты человека нет читательской подписки. */
    val subscribeNotYet: String
    val alreadyInContacts: String
    val contactMeansFriend: String
    val nothingKnown: String

    // Дружба: добавил ли ОН меня к себе (заказчик 2026-09-19).
    val theyAddedYou: String
    val theyDidNotAddYou: String
    val friendshipUnknown: String
    val subscribeAsks: String

    // Беды страницы.
    val cannotCarry: String
    val entryGone: String
    val couldNotRemove: String
    val ownerSwitchesPage: String
    val pageGone: String
    val ownerOrModeratorCloses: String

    // Страница «Я» — своя страница (заказчик 2026-09-25).
    val myPage: String
    val account: String
    /**
     * Что аккаунт временный и удаляется через срок после создания — так реализовано на
     * сервере (заказчик 2026-09-25: «так и написать»). Срок — 3 месяца, строка
     * `account_inactive_days` на сервере; сервер об этом клиент не спрашивает.
     */
    val accountTemporary: String
    val editProfile: String

    /**
     * Пояснения в скобках к двум именам на странице человека (заказчик 2026-09-26):
     * «Имя (мной задано)» и «Имя пользователя (как себя назвал)» — чтобы было понятно,
     * какое из двух чьё.
     */
    val nameSetByMe: String
    val nameSelfChosen: String
}
