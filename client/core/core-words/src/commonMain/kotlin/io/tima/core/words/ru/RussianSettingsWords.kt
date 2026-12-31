package io.tima.core.words

/** Русские надписи группы [SettingsWords] — `RussianWords.settings`. */
internal object RussianSettingsWords : SettingsWords {
    override val settings = "Настройки"
    override val language = "Язык"
    override val languageAbout = "Язык приложения. Сообщения не переводятся"
    override val appLanguage = "Язык приложения"
    override val country = "Страна"
    override val countryAbout = "Ею сервер отбирает выдачу: своё, а не весь мир. Пусто — показывать всё"
    override val countryHint = "RU"
    override val writingLanguage = "Язык, на котором я пишу"
    override val writingLanguageAbout =
        "По нему вас находят в языковых лентах. Это не язык приложения — их можно " +
            "выбрать разными"
    override val writingLanguageHint = "ru, en, de — код языка"
    override val readingLanguages = "Какие языки читать"
    override val readingLanguagesAbout = "Через запятую. Пусто — только ваш язык"
    override val readingLanguagesHint = "ru, en, es"
    override val whatToShow = "Что показывать"
    override val onlyMyCountry = "Только моя страна"
    override val onlyMyLanguages = "Только мои языки"
    override val filterNotForChats = "Переписки и ленты друзей это не касается"
    override val on = "включено"
    override val off = "выключено"
    override val chosen = "выбран"
    override val localeNotRead = "Не удалось прочитать язык и страну"
    override val localeNotSaved = "Не удалось сохранить — попробуйте позже"
    override val soon = "скоро"
}
