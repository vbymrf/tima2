package io.tima.core.words

/**
 * Стена, лента друзей, страница человека, «Подписки», «Сохранить на Стену» (ПЛАН-(ОЛ)-ЛЕНТ, макеты
 * `doc/Layout-UI-light/пробы-ленты/`, решения заказчика 2026-12-31).
 *
 * Род у имени человека неизвестен — глаголы с «(а)»: «вступил(а) в группу».
 */
interface WallWords {
    // Лист Стены («⚙ Стена»).
    /** Заглавие листа — строка заказчика слово в слово. */
    val sheetTitle: String
    val addToWall: String
    fun followers(count: Int): String
    fun followersNew(count: Int): String
    fun showLabel(choice: Int): String
    val showTitle: String
    val showNobody: String
    val showNobodyAbout: String
    val showFriends: String
    val showFriendsAbout: String
    val showSubscribers: String
    val showSubscribersAbout: String
    val showAbout: String
    val comments: String
    val commentsAbout: String

    // Подписчики.
    val followersTitle: String
    val followersNone: String
    val followerNew: String
    fun followerSince(date: String): String
    val removeFollower: String
    val banFollower: String
    val removeAbout: String

    // Записи Стены.
    val wallLooking: String
    val wallEmpty: String
    val wallEmptyAbout: String
    val pinned: String
    val pin: String
    val unpin: String
    val removeFromWall: String
    val deleteOwnSure: String
    val deleteOwnAbout: String
    val delete: String
    val openOriginal: String
    val openGroup: String
    fun fromGroup(title: String): String
    fun fromChannel(title: String): String
    val youJoined: String
    val youCreated: String
    val friendsOnly: String
    fun members(count: Int): String
    val privateGroup: String
    val publicGroup: String
    val open: String
    val ask: String
    /** «Вступить» — у публичной группы; просьбу так же принимает админ. */
    val join: String
    val asked: String
    /** Под кнопками «Описания»: просьба ушла, что дальше. */
    val askedAbout: String
    /** Вопрос перед просьбой — с выключателем «Рассказать на Стене» (ОЛ15). */
    val askSure: String
    val joinSure: String

    // Догрузка и поиск (ОЛ20, Р27).
    val olderLooking: String
    val wallSearchHint: String
    val friendsSearchHint: String
    val searchNothing: String
    val searchNothingAbout: String

    // Комментарии к моим записям — в «Общение → Ответы» (Р23).
    val yourWall: String
    val commentToYours: String
    val commentsToYours: String
    fun commentsTimes(count: Int): String

    // Выбор нескольких.
    fun deleteManySure(count: Int): String
    val deleteManyAbout: String

    // Лента друзей.
    val wrote: String
    val saved: String
    val joined: String
    val created: String
    val viaFollow: String
    val friendsEmpty: String
    val friendsEmptyAbout: String
    val friendsLooking: String
    val worldTitle: String
    val worldAbout: String

    // Страница человека.
    val statusFriend: String
    val statusFriendAbout: String
    val statusFollowing: String
    val statusFollowingAbout: String
    val statusNotFollowing: String
    val statusNotFollowingAbout: String
    val statusFriendsOnly: String
    val statusFriendsOnlyAbout: String
    val statusHidden: String
    val statusHiddenAbout: String
    val wholeWall: String
    fun followersOf(count: Int): String
    val makeFriend: String
    val inContactsNotFriend: String

    // «Подписки».
    val subscribed: String
    val subscription: String
    val friend: String
    val mutual: String
    val inContacts: String
    val unsubscribe: String
    val notifyOn: String
    val leaveGroup: String
    val removeFriend: String
    val removeFriendAbout: String
    val subscriptionsEmpty: String
    val subscriptionsEmptyAbout: String
    val ownerRole: String
    val memberRole: String

    // «Сохранить на Стену».
    val saveToWall: String
    val saveRefAbout: String
    val saveCopyAbout: String
    val saveCopyGroupAbout: String
    val savedToWall: String
    val alreadyOnWall: String
    val chipToWall: String

    // «Рассказать на Стене».
    val tellOnWall: String
    val tellCreateAbout: String
    val tellJoinAbout: String
    /** У просьбы: событие появится, когда её примут. */
    val tellAskAbout: String

    // «Память и трафик» → «Ленты».
    val feedsSection: String
    val feedsAbout: String
    val clearFeedsNow: String
}
