package io.tima.core.words

/** Английские надписи группы [SettingsWords] — `EnglishWords.settings`. */
internal object EnglishSettingsWords : SettingsWords {
    override val settings = "Settings"
    override val language = "Language"
    override val languageAbout = "Language of the app. Messages are not translated"
    override val appLanguage = "App language"
    override val country = "Country"
    override val countryAbout =
        "The server uses it to pick what you see: your own, not the whole world. " +
            "Empty means show everything"
    override val countryHint = "GB"
    override val writingLanguage = "The language I write in"
    override val writingLanguageAbout =
        "Language feeds find you by it. This is not the app language — the two can " +
            "be different"
    override val writingLanguageHint = "ru, en, de — language code"
    override val readingLanguages = "Languages to read"
    override val readingLanguagesAbout = "Comma separated. Empty means your language only"
    override val readingLanguagesHint = "ru, en, es"
    override val whatToShow = "What to show"
    override val onlyMyCountry = "Only my country"
    override val onlyMyLanguages = "Only my languages"
    override val filterNotForChats = "This does not touch chats or friends' feeds"
    override val on = "on"
    override val off = "off"
    override val chosen = "selected"
    override val localeNotRead = "Could not read the language and country"
    override val localeNotSaved = "Could not save — try again later"
    override val soon = "soon"
}
