package io.tima.core.words

/**
 * Мастер создания: разделы, шаги и их пояснения (ПЛАН-(СО)-СООБЩЕСТВ С5).
 *
 * Названия разделов и способов вступления лежат здесь, а не в перечислениях `Section` и
 * `Joining`: то же решение, что у тем и цветовых мест — перечисление остаётся ключом.
 */
interface WizardWords {
    val create: String
    val creating: String

    // Шаг раздела (ПЛАН-(РЗ)-РАЗДЕЛОВ Р5): в какой раздел набора сообществ положить созданное.
    val shelf: String
    val shelfAbout: String
    val shelfCommon: String
    val newShelfHint: String
    val createShelf: String

    /**
     * Кнопка «Перейти в группу» после создания.
     *
     * Нужна ровно в одном случае: часть номеров не нашлась, экран остался показывать
     * непозванных — и уйти с него было НЕЧЕМ. Кнопка при этом оставалась «Создать», и
     * нажатие на неё заводило ещё одну группу. Без предела. Найдено заказчиком 2026-09-17.
     */
    val goToCreated: String
    val next: String
    val gotIt: String

    // Шаги.
    val whatCreate: String
    val whichGroup: String
    val howJoin: String
    val howFound: String
    val discussable: String
    val naming: String
    val bringing: String

    // Разделы.
    val sectionGroup: String
    val sectionGroupAbout: String
    val sectionChannel: String
    val sectionChannelAbout: String
    val sectionCommunity: String
    val sectionCommunityAbout: String
    val sectionVoice: String
    val sectionVoiceAbout: String

    /** Подпись у раздела, которого ещё нет. Не «скоро»: это решение, а не очередь. */
    val waitsImplementation: String

    // Вид группы.
    val personal: String
    val personalAbout: String
    val personalExplain: String
    val public: String
    val publicAbout: String
    val publicExplain: String
    val kindIsFinal: String

    // Вступление.
    val openJoining: String
    val openJoiningAbout: String
    val closedJoining: String
    val closedJoiningAbout: String
    val noneForPersonal: String
    val openExplain: String
    val closedExplain: String
    val personalAlwaysClosed: String

    // Канал.
    val inCatalogue: String
    val inCatalogueAbout: String
    val inCatalogueExplain: String
    val byLink: String
    val byLinkAbout: String
    val byLinkExplain: String
    val commentsAllowed: String
    val commentsAllowedAbout: String
    val commentsAllowedExplain: String
    val commentsForbidden: String
    val commentsForbiddenAbout: String
    val commentsForbiddenExplain: String

    // Название и приглашения.
    val groupName: String
    val descriptionAbout: String
    val whomInvite: String
    val add: String
    val remove: String
    val numberAlreadyListed: String
    val groupCreatedNotInvited: String
    val communityCreatedNotLinked: String
    val nothingFreeToBring: String
}
