package io.tima.core.words

/** Русские надписи группы [CommunityWords] — `RussianWords.communities`. */
internal object RussianCommunityWords : CommunityWords {
    override val community = "Сообщество"
    override val communities = "Сообщества"
    override val subscribe = "Подписаться"
    override val unsubscribe = "Отписаться"
    override val bring = "Внести"
    override val takeOut = "Вынуть"
    override val bringOwn = "Внести своё"
    override val bringingKeepsEverything =
        "Переписка, участники и ключи не меняются — меняется одна ссылка"
    override val noDescription = "Описания пока нет"
    override val emptyInside = "В сообществе пока ничего нет"
    override val opening = "Открываем сообщество…"
    override val channel = "канал"
    override val group = "группа"
    override val personalGroup = "личная группа"
    override val yourCommunity = "ваше сообщество"
    override val youSubscribed = "вы подписаны"
    override val youOwner = "вы владелец"
    override val youAdmin = "вы админ"
    override val youNotSubscribed = "вы не подписаны"
    override fun inside(howMany: Int, role: String) = "$howMany внутри · $role"
}
