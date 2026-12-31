package io.tima.core.words

private fun wallPlural(n: Int, one: String, few: String, many: String): String {
    val m10 = n % 10
    val m100 = n % 100
    return when {
        m10 == 1 && m100 != 11 -> one
        m10 in 2..4 && m100 !in 12..14 -> few
        else -> many
    }
}

object RussianWallWords : WallWords {
    override val sheetTitle = "На вашей ленте:"
    override val addToWall = "Добавить на стену"
    override fun followers(count: Int) = "Подписчики · $count"
    override fun followersNew(count: Int) = "новых — $count, у них «Убрать» и «Запретить»"
    override fun showLabel(choice: Int) = "Показывать: " + when (choice) {
        0 -> "никому"
        2 -> "друзьям и подписчикам"
        else -> "друзьям"
    }
    override val showTitle = "Показывать"
    override val showNobody = "Никому"
    override val showNobodyAbout = "Стену не видит никто, даже друзья"
    override val showFriends = "Друзьям"
    override val showFriendsAbout = "тем, кого вы добавили в контакты; по умолчанию"
    override val showSubscribers = "Друзьям и подписчикам"
    override val showSubscribersAbout = "подписаться может кто угодно — со страницы человека"
    override val showAbout = "Доступ — у всей Стены, а не у отдельной записи. Событие о личной группе — всегда только друзьям."
    override val comments = "Обсуждение записей"
    override val commentsAbout = "комментарии под вашими записями — все, кто видит Стену"

    override val followersTitle = "Подписчики"
    override val followersNone = "Подписчиков пока нет. Подписаться можно, когда «Показывать» — «друзьям и подписчикам»."
    override val followerNew = "новый"
    override fun followerSince(date: String) = "подписан(а) с $date"
    override val removeFollower = "Убрать"
    override val banFollower = "Запретить"
    override val removeAbout = "«Убрать» — сможет подписаться снова. «Запретить» — не сможет."

    override val wallLooking = "Смотрим Стену…"
    override val wallEmpty = "На Стене пока пусто"
    override val wallEmptyAbout = "«Стена» справа от вкладки → «Добавить на стену». Сюда же сохраняют из переписок: «Сохранить на Стену» в меню сообщения."
    override val pinned = "Закреплено"
    override val pin = "Закрепить"
    override val unpin = "Открепить"
    override val removeFromWall = "Убрать со Стены"
    override val deleteOwnSure = "Удалить запись?"
    override val deleteOwnAbout = "Другой копии нет: запись уйдёт со Стены совсем. У тех, кто её уже получил, она останется."
    override val delete = "Удалить"
    override val openOriginal = "Открыть оригинал"
    override val openGroup = "Открыть группу"
    override fun fromGroup(title: String) = "из группы «$title»"
    override fun fromChannel(title: String) = "из канала «$title»"
    override val youJoined = "Вы вступили в группу"
    override val youCreated = "Вы создали группу"
    override val friendsOnly = "только друзьям"
    override fun members(count: Int) = "$count " + wallPlural(count, "участник", "участника", "участников")
    override val privateGroup = "личная группа"
    override val publicGroup = "публичная группа"
    override val open = "Открыть"
    override val ask = "Попроситься"
    override val asked = "просьба ушла"

    override val wrote = "написал(а)"
    override val saved = "сохранил(а)"
    override val joined = "вступил(а) в группу"
    override val created = "создал(а) группу"
    override val viaFollow = "подписка"
    override val friendsEmpty = "Здесь пока пусто"
    override val friendsEmptyAbout = "Здесь будут Стены друзей — тех, кто добавил вас в контакты, — и тех, на кого вы подписались. Подписаться можно на странице человека: нажмите на его аватар."
    override val friendsLooking = "Смотрим, что у друзей…"
    override val worldTitle = "Мир"
    override val worldAbout = "Здесь будет лента от незнакомых — то, что открыто всем. Её устройство обсуждается после «Стены» и «Друзей»."

    override val statusFriend = "Друг — добавил(а) вас"
    override val statusFriendAbout = "Стена вам открыта и лежит в «Друзьях»"
    override val statusFollowing = "Вы подписаны"
    override val statusFollowingAbout = "Стена — в ваших «Друзьях»"
    override val statusNotFollowing = "Не подписаны"
    override val statusNotFollowingAbout = "подписка положит Стену в ваши «Друзья»"
    override val statusFriendsOnly = "Стена открыта только друзьям"
    override val statusFriendsOnlyAbout = "подписку владелец не разрешил"
    override val statusHidden = "Стена скрыта"
    override val statusHiddenAbout = "владелец скрыл её ото всех"
    override val wholeWall = "Вся Стена"
    override fun followersOf(count: Int) = "$count " + wallPlural(count, "подписчик", "подписчика", "подписчиков")
    override val makeFriend = "Сделать другом"
    override val inContactsNotFriend = "В контактах, не друг: ваша Стена ему закрыта"

    override val subscribed = "подписан"
    override val subscription = "подписка"
    override val friend = "друг"
    override val mutual = "взаимно"
    override val inContacts = "в контактах"
    override val unsubscribe = "Отписаться"
    override val notifyOn = "Включить уведомления"
    override val leaveGroup = "Выйти из группы"
    override val removeFriend = "Убрать из друзей"
    override val removeFriendAbout = "ваша Стена для него закроется; из контактов не удаляется"
    override val subscriptionsEmpty = "Подписок пока нет"
    override val subscriptionsEmptyAbout = "Здесь будут друзья, люди, на чьи Стены вы подписались, и каналы, сообщества, группы, где вы состоите."
    override val ownerRole = "владелец"
    override val memberRole = "участник"

    override val saveToWall = "Сохранить на Стену"
    override val saveRefAbout = "ссылкой на источник"
    override val saveCopyAbout = "копией, как ваша запись — сообщение увидят другие"
    override val saveCopyGroupAbout = "копией, как ваша запись, без ссылки на группу — сообщение увидят другие"
    override val savedToWall = "Сохранено на Стену"
    override val alreadyOnWall = "Уже на Стене"
    override val chipToWall = "На Стену"

    override val tellOnWall = "Рассказать на Стене"
    override val tellCreateAbout = "друзья увидят «Создал(а) группу»"
    override val tellJoinAbout = "друзья увидят «Вступил(а) в группу»"

    override val feedsSection = "Ленты"
    override val feedsAbout = "Стена и «Друзья» лежат на устройстве и при открытии заново не качаются. Удалённое у источника у вас остаётся."
    override val clearFeedsNow = "Очистить ленты сейчас"
}
