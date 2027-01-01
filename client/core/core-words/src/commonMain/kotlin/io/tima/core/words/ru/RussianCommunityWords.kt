package io.tima.core.words

/** Русские надписи группы [CommunityWords] — `RussianWords.communities`. */
internal object RussianCommunityWords : CommunityWords {
    override val community = "Сообщество"
    override val communities = "Сообщества"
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
    override fun inside(howMany: Int, people: Int) = "$howMany внутри · подписчиков: $people"
    override val personalNameShown =
        "Название и аватар личной группы увидят все, кто откроет сообщество. Вступают в неё по просьбе"
    override val joinAnyInside = "Вступите в любую группу или канал — и сообщество появится в «Каталоге»"
    override val wholeAtOnce = "Пригласить, исключить и забанить здесь — сразу во всех группах и каналах сообщества"
    override val inviteEnters = "Вы вступите сразу во все его группы и каналы"
    override val alreadyEverywhere = "Человек уже во всех группах и каналах сообщества"
}
