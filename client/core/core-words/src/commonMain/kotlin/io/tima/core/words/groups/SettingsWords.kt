package io.tima.core.words

interface SettingsWords {
    val settings: String
    val language: String
    val languageAbout: String
    val appLanguage: String
    val country: String
    val countryAbout: String
    val countryHint: String

    /**
     * **Язык, на котором человек пишет, — не язык приложения** (Я12).
     *
     * Списком из наших трёх словарей он не выражается: сервер держит `lang` свободным
     * текстом, и человек вправе писать по-немецки, хотя немецкого интерфейса у нас нет.
     * Поэтому поле, а не список.
     */
    val writingLanguage: String
    val writingLanguageAbout: String
    val writingLanguageHint: String

    /** Какие языки человек читает. Пусто — только его собственный. */
    val readingLanguages: String
    val readingLanguagesAbout: String
    val readingLanguagesHint: String

    val whatToShow: String
    val onlyMyCountry: String
    val onlyMyLanguages: String
    val filterNotForChats: String
    val on: String
    val off: String
    val chosen: String
    val soon: String

    // Беды настроек языка и страны.
    val localeNotRead: String
    val localeNotSaved: String
}
