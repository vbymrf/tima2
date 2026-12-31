package io.tima.core.words

/** Русские надписи группы [WizardWords] — `RussianWords.wizard`. */
internal object RussianWizardWords : WizardWords {
    override val create = "Создать"
    override val creating = "Создаём…"
    override val goToCreated = "Перейти в группу"
    override val shelf = "Раздел"
    override val shelfAbout = "куда положить: перенести можно потом через «•••»"
    override val shelfCommon = "Общий"
    override val newShelfHint = "новый раздел"
    override val createShelf = "Создать"
    override val next = "Далее"
    override val gotIt = "Понятно"

    override val whatCreate = "Что создаём?"
    override val whichGroup = "Какая группа?"
    override val howJoin = "Как вступают?"
    override val howFound = "Как находят канал?"
    override val discussable = "Записи можно обсуждать?"
    override val naming = "Название и описание"
    override val bringing = "Что вносим?"

    override val sectionGroup = "Группа"
    override val sectionGroupAbout = "Общение нескольких участников. Личная или публичная"
    override val sectionChannel = "Канал"
    override val sectionChannelAbout = "Публикации для подписчиков"
    override val sectionCommunity = "Сообщество"
    override val sectionCommunityAbout =
        "Контейнер: группы и каналы. Связывает готовое, а не создаёт новое"
    override val sectionVoice = "Звуковой чат"
    override val sectionVoiceAbout = "Голосовая комната. Ждёт реализации"
    override val waitsImplementation = "ждёт реализации"

    override val personal = "Личная"
    override val personalAbout = "Сообщения зашифрованы. Поиском не находится — зовут по знакомству"
    override val personalExplain =
        "Личная группа: сквозное шифрование, сервер переписки не видит. " +
            "Поиском не находится — о ней узнают по цепочке знакомств."
    override val public = "Публичная"
    override val publicAbout = "Находится поиском. Открытый и закрытый доступ участников"
    override val publicExplain =
        "Публичная группа: открытое общение, находится поиском и каталогом. " +
            "Шифрования переписки нет."
    override val kindIsFinal = "Вид не меняется после создания: от него зависит шифрование"

    override val openJoining = "Открытая"
    override val openJoiningAbout = "Нашёл и вступил сам"
    override val closedJoining = "Закрытая"
    override val closedJoiningAbout = "Подал заявку, админ разрешил"
    override val noneForPersonal = "у личной нет"
    override val openExplain = "Открытая: человек находит группу и вступает сам."
    override val closedExplain = "Закрытая: человек подаёт заявку, админ разрешает."
    override val personalAlwaysClosed =
        "Личная группа всегда закрытая: её не находят поиском, и вступить самому некуда"

    override val inCatalogue = "Открытый"
    override val inCatalogueAbout = "Виден в каталоге, подписаться может любой"
    override val inCatalogueExplain = "Открытый канал. Виден в каталоге, подписаться может любой"
    override val byLink = "По подписке"
    override val byLinkAbout = "В каталоге не показывается — находят по ссылке"
    override val byLinkExplain = "По подписке. Канала нет в каталоге, его находят по ссылке"
    override val commentsAllowed = "Можно"
    override val commentsAllowedAbout =
        "Под записью открывается разговор. Комментирует тот, кто видит запись"
    override val commentsAllowedExplain =
        "Комментирует тот, кто видит запись: отдельного права нет"
    override val commentsForbidden = "Нельзя"
    override val commentsForbiddenAbout = "Канал без обсуждений. Это можно поменять потом"
    override val commentsForbiddenExplain =
        "Выключено значит «новых не принимаем»: написанное раньше остаётся"

    override val groupName = "Название группы"
    override val descriptionAbout = "Описание — его видят все, кому открыта карточка"
    override val whomInvite = "Кого позвать"
    override val add = "Добавить"
    override val remove = "убрать"
    override val numberAlreadyListed = "Этот номер уже в списке"
    override val groupCreatedNotInvited =
        "Группа создана. Этих номеров в TIMA нет — позовите людей:"
    override val communityCreatedNotLinked =
        "Сообщество создано. Это внести не удалось — они уже в другом:"
    override val nothingFreeToBring =
        "Своих групп и каналов, свободных для внесения, нет. Сообщество можно создать пустым"
}
