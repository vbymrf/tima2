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
    val asked: String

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

    // «Память и трафик» → «Ленты».
    val feedsSection: String
    val feedsAbout: String
    val clearFeedsNow: String
}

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

object EnglishWallWords : WallWords {
    override val sheetTitle = "On your wall:"
    override val addToWall = "Add to wall"
    override fun followers(count: Int) = "Followers · $count"
    override fun followersNew(count: Int) = "new — $count, each with «Remove» and «Ban»"
    override fun showLabel(choice: Int) = "Show to: " + when (choice) {
        0 -> "nobody"
        2 -> "friends and followers"
        else -> "friends"
    }
    override val showTitle = "Show to"
    override val showNobody = "Nobody"
    override val showNobodyAbout = "Nobody sees the wall, not even friends"
    override val showFriends = "Friends"
    override val showFriendsAbout = "people you added to contacts; default"
    override val showSubscribers = "Friends and followers"
    override val showSubscribersAbout = "anyone can follow — from your page"
    override val showAbout = "Access is for the whole wall, not a single post. A private group event is always friends only."
    override val comments = "Comments on posts"
    override val commentsAbout = "comments under your posts — everyone who sees the wall"

    override val followersTitle = "Followers"
    override val followersNone = "No followers yet. Following is possible when «Show to» is «friends and followers»."
    override val followerNew = "new"
    override fun followerSince(date: String) = "following since $date"
    override val removeFollower = "Remove"
    override val banFollower = "Ban"
    override val removeAbout = "«Remove» — can follow again. «Ban» — cannot."

    override val wallLooking = "Looking at the wall…"
    override val wallEmpty = "The wall is empty"
    override val wallEmptyAbout = "«Wall» next to the tab → «Add to wall». You can also save here from chats: «Save to wall» in the message menu."
    override val pinned = "Pinned"
    override val pin = "Pin"
    override val unpin = "Unpin"
    override val removeFromWall = "Remove from wall"
    override val deleteOwnSure = "Delete the post?"
    override val deleteOwnAbout = "There is no other copy: the post leaves the wall for good. Those who already got it keep it."
    override val delete = "Delete"
    override val openOriginal = "Open original"
    override val openGroup = "Open group"
    override fun fromGroup(title: String) = "from group «$title»"
    override fun fromChannel(title: String) = "from channel «$title»"
    override val youJoined = "You joined a group"
    override val youCreated = "You created a group"
    override val friendsOnly = "friends only"
    override fun members(count: Int) = "$count " + if (count == 1) "member" else "members"
    override val privateGroup = "private group"
    override val publicGroup = "public group"
    override val open = "Open"
    override val ask = "Ask to join"
    override val asked = "request sent"

    override val wrote = "wrote"
    override val saved = "saved"
    override val joined = "joined a group"
    override val created = "created a group"
    override val viaFollow = "following"
    override val friendsEmpty = "Nothing here yet"
    override val friendsEmptyAbout = "Walls of friends — those who added you to contacts — and of people you follow will be here. Follow from a person's page: tap their avatar."
    override val friendsLooking = "Looking at friends…"
    override val worldTitle = "World"
    override val worldAbout = "A feed from strangers — what is open to everyone — will be here. It is discussed after «Wall» and «Friends»."

    override val statusFriend = "Friend — added you"
    override val statusFriendAbout = "the wall is open to you and is in «Friends»"
    override val statusFollowing = "You follow"
    override val statusFollowingAbout = "the wall is in your «Friends»"
    override val statusNotFollowing = "Not following"
    override val statusNotFollowingAbout = "following puts the wall into your «Friends»"
    override val statusFriendsOnly = "Wall is friends only"
    override val statusFriendsOnlyAbout = "the owner did not allow following"
    override val statusHidden = "Wall is hidden"
    override val statusHiddenAbout = "the owner hid it from everyone"
    override val wholeWall = "Whole wall"
    override fun followersOf(count: Int) = "$count " + if (count == 1) "follower" else "followers"
    override val makeFriend = "Make a friend"
    override val inContactsNotFriend = "In contacts, not a friend: your wall is closed to them"

    override val subscribed = "subscribed"
    override val subscription = "following"
    override val friend = "friend"
    override val mutual = "mutual"
    override val inContacts = "in contacts"
    override val unsubscribe = "Unfollow"
    override val notifyOn = "Turn on notifications"
    override val leaveGroup = "Leave group"
    override val removeFriend = "Remove from friends"
    override val removeFriendAbout = "your wall closes to them; they stay in contacts"
    override val subscriptionsEmpty = "No subscriptions yet"
    override val subscriptionsEmptyAbout = "Friends, people whose walls you follow, and channels, communities, groups you are in will be here."
    override val ownerRole = "owner"
    override val memberRole = "member"

    override val saveToWall = "Save to wall"
    override val saveRefAbout = "as a link to the source"
    override val saveCopyAbout = "as your own post — others will see the message"
    override val saveCopyGroupAbout = "as your own post, without a link to the group — others will see the message"
    override val savedToWall = "Saved to wall"
    override val alreadyOnWall = "Already on the wall"
    override val chipToWall = "To wall"

    override val tellOnWall = "Tell on the wall"
    override val tellCreateAbout = "friends will see «Created a group»"
    override val tellJoinAbout = "friends will see «Joined a group»"

    override val feedsSection = "Feeds"
    override val feedsAbout = "Wall and «Friends» are kept on the device and are not downloaded again on opening. What the source deleted stays with you."
    override val clearFeedsNow = "Clear feeds now"
}

object SpanishWallWords : WallWords {
    override val sheetTitle = "En tu muro:"
    override val addToWall = "Añadir al muro"
    override fun followers(count: Int) = "Seguidores · $count"
    override fun followersNew(count: Int) = "nuevos — $count, con «Quitar» y «Prohibir»"
    override fun showLabel(choice: Int) = "Mostrar a: " + when (choice) {
        0 -> "nadie"
        2 -> "amigos y seguidores"
        else -> "amigos"
    }
    override val showTitle = "Mostrar a"
    override val showNobody = "Nadie"
    override val showNobodyAbout = "Nadie ve el muro, ni los amigos"
    override val showFriends = "Amigos"
    override val showFriendsAbout = "quienes añadiste a contactos; por defecto"
    override val showSubscribers = "Amigos y seguidores"
    override val showSubscribersAbout = "cualquiera puede seguir — desde tu página"
    override val showAbout = "El acceso es de todo el muro, no de una entrada. Un evento de grupo personal es siempre solo para amigos."
    override val comments = "Comentarios"
    override val commentsAbout = "comentarios bajo tus entradas — todos los que ven el muro"

    override val followersTitle = "Seguidores"
    override val followersNone = "Aún no hay seguidores. Se puede seguir cuando «Mostrar a» es «amigos y seguidores»."
    override val followerNew = "nuevo"
    override fun followerSince(date: String) = "sigue desde $date"
    override val removeFollower = "Quitar"
    override val banFollower = "Prohibir"
    override val removeAbout = "«Quitar» — puede volver a seguir. «Prohibir» — no puede."

    override val wallLooking = "Mirando el muro…"
    override val wallEmpty = "El muro está vacío"
    override val wallEmptyAbout = "«Muro» junto a la pestaña → «Añadir al muro». También se guarda desde los chats: «Guardar en el muro» en el menú del mensaje."
    override val pinned = "Fijado"
    override val pin = "Fijar"
    override val unpin = "Desfijar"
    override val removeFromWall = "Quitar del muro"
    override val deleteOwnSure = "¿Eliminar la entrada?"
    override val deleteOwnAbout = "No hay otra copia: la entrada sale del muro del todo. Quien ya la recibió la conserva."
    override val delete = "Eliminar"
    override val openOriginal = "Abrir original"
    override val openGroup = "Abrir grupo"
    override fun fromGroup(title: String) = "del grupo «$title»"
    override fun fromChannel(title: String) = "del canal «$title»"
    override val youJoined = "Te uniste a un grupo"
    override val youCreated = "Creaste un grupo"
    override val friendsOnly = "solo amigos"
    override fun members(count: Int) = "$count " + if (count == 1) "miembro" else "miembros"
    override val privateGroup = "grupo personal"
    override val publicGroup = "grupo público"
    override val open = "Abrir"
    override val ask = "Pedir entrar"
    override val asked = "solicitud enviada"

    override val wrote = "escribió"
    override val saved = "guardó"
    override val joined = "se unió a un grupo"
    override val created = "creó un grupo"
    override val viaFollow = "siguiendo"
    override val friendsEmpty = "Aún no hay nada"
    override val friendsEmptyAbout = "Aquí estarán los muros de amigos — quienes te añadieron a contactos — y de quienes sigues. Seguir desde la página de la persona: toca su avatar."
    override val friendsLooking = "Mirando a los amigos…"
    override val worldTitle = "Mundo"
    override val worldAbout = "Aquí estará el muro de desconocidos — lo que está abierto a todos. Se discute después de «Muro» y «Amigos»."

    override val statusFriend = "Amigo — te añadió"
    override val statusFriendAbout = "el muro está abierto para ti y está en «Amigos»"
    override val statusFollowing = "Sigues"
    override val statusFollowingAbout = "el muro está en tus «Amigos»"
    override val statusNotFollowing = "No sigues"
    override val statusNotFollowingAbout = "seguir pone el muro en tus «Amigos»"
    override val statusFriendsOnly = "Muro solo para amigos"
    override val statusFriendsOnlyAbout = "el dueño no permitió seguir"
    override val statusHidden = "Muro oculto"
    override val statusHiddenAbout = "el dueño lo ocultó a todos"
    override val wholeWall = "Todo el muro"
    override fun followersOf(count: Int) = "$count " + if (count == 1) "seguidor" else "seguidores"
    override val makeFriend = "Hacer amigo"
    override val inContactsNotFriend = "En contactos, no amigo: tu muro está cerrado para él"

    override val subscribed = "suscrito"
    override val subscription = "siguiendo"
    override val friend = "amigo"
    override val mutual = "mutuo"
    override val inContacts = "en contactos"
    override val unsubscribe = "Dejar de seguir"
    override val notifyOn = "Activar notificaciones"
    override val leaveGroup = "Salir del grupo"
    override val removeFriend = "Quitar de amigos"
    override val removeFriendAbout = "tu muro se cierra para él; sigue en contactos"
    override val subscriptionsEmpty = "Aún no hay suscripciones"
    override val subscriptionsEmptyAbout = "Aquí estarán amigos, personas cuyos muros sigues, y canales, comunidades, grupos donde estás."
    override val ownerRole = "dueño"
    override val memberRole = "miembro"

    override val saveToWall = "Guardar en el muro"
    override val saveRefAbout = "como enlace a la fuente"
    override val saveCopyAbout = "como tu entrada — otros verán el mensaje"
    override val saveCopyGroupAbout = "como tu entrada, sin enlace al grupo — otros verán el mensaje"
    override val savedToWall = "Guardado en el muro"
    override val alreadyOnWall = "Ya está en el muro"
    override val chipToWall = "Al muro"

    override val tellOnWall = "Contar en el muro"
    override val tellCreateAbout = "los amigos verán «Creó un grupo»"
    override val tellJoinAbout = "los amigos verán «Se unió a un grupo»"

    override val feedsSection = "Muros"
    override val feedsAbout = "El muro y «Amigos» se guardan en el dispositivo y no se descargan de nuevo al abrir. Lo que la fuente eliminó se queda contigo."
    override val clearFeedsNow = "Vaciar muros ahora"
}
