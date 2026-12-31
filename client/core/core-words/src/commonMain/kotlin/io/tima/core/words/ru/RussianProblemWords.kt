package io.tima.core.words

/** Русские надписи группы [ProblemWords] — `RussianWords.problem`. */
internal object RussianProblemWords : ProblemWords {
    override val whatHappened = "Что случилось"
    override val describeHint = "Опишите словами: что делали и что пошло не так"
    override val onlyYouKnow =
        "Журнал покажет, что происходило, но не то, чего вы ждали, — " +
            "это можете сказать только вы."
    override val whenBegan = "Когда это началось"
    override val today = "Сегодня"
    override val thisWeek = "На этой неделе"
    override val earlier = "Раньше"
    override val whatAbout = "О чём это"
    override val kindMessages = "Не приходят / не уходят сообщения"
    override val kindCalls = "Проблемы с звонком"
    override val kindLooks = "Отображение в приложении"
    override val kindOther = "Другое"
    override val whatGoes = "Что приложится"
    override val whatGoesAbout =
        "Переписка и файлы НЕ отправляются. В журнал попадают действия и ошибки — " +
            "что нажимали и что ответил сервер, — а не содержимое сообщений."
    override val crashesSentThemselves =
        "Отчёты о внезапном закрытии приложение отправляет само, тем же составом."
    override val watch = "Смотреть"
    override val stateNow = "Состояние сейчас"
    override val whatHappenedLog = "Что происходило"
    override val emptyDiary = "Журнал пуст"
    override val reportSent = "Отчёт отправлен"
    override val sending = "Отправляем…"
    override val send = "Отправить"
    override val writeAgainHow =
        "Чтобы написать ещё раз, выйдите и снова откройте «Сообщить о проблеме»."
    override val reportNumber = "Отчёт получен, номер:"
    override val nameItToSupport = "Назовите его, если будете общаться с технической поддержкой."
    override val willSendWhenOnline = "Отправим, когда появится связь"
    override val willSendWhenOnlineAbout =
        "Сети сейчас нет, отчёт сохранён на устройстве и уйдёт сам. Приложение " +
            "можно закрыть."
    override val couldNotSend = "Не удалось отправить — попробуйте ещё раз"
    override val writeWhatHappened = "Напишите, что случилось — без этого отчёт не отправить."
    override val photos = "Фото"
    override val photosAbout = "Снимок экрана или фото того, что видно: полосы, рябь, криво нарисованное. До трёх."
    override val addPhoto = "Приложить фото"
    override val removePhoto = "Убрать"
    override val photoNotImage = "Это не картинка — приложить нельзя"
    override val callFrame = "Кадр собеседника из звонка — уходит с отчётом"
    override fun photosGo(count: Int) = "Уйдёт фото: $count."
}
