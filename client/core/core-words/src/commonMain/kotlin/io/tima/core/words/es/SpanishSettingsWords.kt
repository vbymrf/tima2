package io.tima.core.words

/** Испанские надписи группы [SettingsWords] — `SpanishWords.settings`. */
internal object SpanishSettingsWords : SettingsWords {
    override val settings = "Ajustes"
    override val language = "Idioma"
    override val languageAbout = "Idioma de la aplicación. Los mensajes no se traducen"
    override val appLanguage = "Idioma de la aplicación"
    override val country = "País"
    override val countryAbout =
        "El servidor lo usa para elegir lo que verá: lo suyo, no el mundo entero. " +
            "Vacío significa mostrarlo todo"
    override val countryHint = "ES"
    override val writingLanguage = "El idioma en el que escribo"
    override val writingLanguageAbout =
        "Por él lo encuentran en las novedades por idioma. No es el idioma de la " +
            "aplicación: pueden ser distintos"
    override val writingLanguageHint = "ru, en, de — código de idioma"
    override val readingLanguages = "Qué idiomas leer"
    override val readingLanguagesAbout = "Separados por comas. Vacío significa solo su idioma"
    override val readingLanguagesHint = "ru, en, es"
    override val whatToShow = "Qué mostrar"
    override val onlyMyCountry = "Solo mi país"
    override val onlyMyLanguages = "Solo mis idiomas"
    override val filterNotForChats = "Esto no afecta a los chats ni a las novedades de amigos"
    override val on = "activado"
    override val off = "desactivado"
    override val chosen = "elegido"
    override val localeNotRead = "No se pudo leer el idioma y el país"
    override val localeNotSaved = "No se pudo guardar — inténtelo más tarde"
    override val soon = "pronto"
}
