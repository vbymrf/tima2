package io.tima.core.words

/**
 * Экран «Сообщить о проблеме» — то, что читает жалующийся.
 *
 * **Тело отчёта сюда не входит и не войдёт.** Факты об устройстве, снимок состояния и
 * журнал остаются по-русски всегда: их читает чинящий, а не тот, кто прислал отчёт
 * (ПЛАН-(Я)-ЯЗЫКА §4). Переведённый отчёт пришлось бы переводить обратно.
 */
interface ProblemWords {
    val whatHappened: String
    val describeHint: String
    val onlyYouKnow: String
    val whenBegan: String
    val today: String
    val thisWeek: String
    val earlier: String
    val whatAbout: String
    val kindMessages: String
    val kindCalls: String
    val kindLooks: String
    val kindOther: String
    val whatGoes: String
    val whatGoesAbout: String
    val crashesSentThemselves: String
    val watch: String
    val stateNow: String
    val whatHappenedLog: String
    val emptyDiary: String
    val reportSent: String
    val sending: String
    val send: String
    val writeAgainHow: String
    val reportNumber: String
    val nameItToSupport: String
    val willSendWhenOnline: String
    val willSendWhenOnlineAbout: String
    val couldNotSend: String
    val writeWhatHappened: String

    // ── Фото к отчёту (ПЛАН-(В)-ВИДЕО.md В6, В8) ────────────────────────────────
    val photos: String
    val photosAbout: String
    val addPhoto: String
    val removePhoto: String
    val photoNotImage: String
    /** Подпись под кадром собеседника, приложенным из окна 0. */
    val callFrame: String
    fun photosGo(count: Int): String
}
