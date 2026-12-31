package io.tima.core.words

/** Русские надписи группы [StorageWords] — `RussianWords.storage`. */
internal object RussianStorageWords : StorageWords {
    override val weeks = "Недели"
    override val months = "Месяцы"
    override fun keepFor(count: Int, weeks: Boolean): String {
        val hundred = count % 100
        val ten = count % 10
        val form = when {
            hundred in 11..14 -> if (weeks) "недель" else "месяцев"
            ten == 1 -> if (weeks) "неделя" else "месяц"
            ten in 2..4 -> if (weeks) "недели" else "месяца"
            else -> if (weeks) "недель" else "месяцев"
        }
        return "$count $form"
    }
    override val mediaAndFiles = "Медиа и другие файлы"
    override val mediaAndFilesAbout =
        "Фото и файлы личных переписок лежат на устройстве закрытыми. Удалённое после срока " +
            "почтальона вернуть можно, только если его ещё держит другое устройство."
    override val mediaPhotos = "Фото"
    override val mediaFiles = "Файлы"
    override val mediaVoices = "Голосовые"
    override val mediaInline = "Картинки в сообщениях"
    override val mediaInlineAbout = "Кеш загрузчика: докачиваются сами, пока живо сообщение"
    override val linkCards = "Карточки ссылок"
    override val linkCardsAbout = "Название и картинку для карточки телефон берёт с сайта сам — сайт видит ваш адрес. Выключено — ссылка уходит кнопкой"
    override val linkCardsOn = "Включены"
    override val linkCardsOff = "Выключены"
    override val mobileFiles = "Качать файлы по мобильной сети"
    override val mobileFilesAbout = "Фото и файлы личных переписок скачиваются сами, сразу как пришли, — без входа в переписку. " +
        "Выключено — по мобильной сети ждут Wi-Fi; не дождались срока почтальона — пропадут"
    override val always = "Всегда"
    override val clearNow = "Очистить сейчас"
    override val messages = "Сообщения"
    override val messagesAbout =
        "Срок для переписки не заводим, пока не решено, что значит «удалить». Стереть " +
            "сообщение на устройстве — не то же, что освободить место: вернуть его можно " +
            "только у собеседника, и то если у него оно ещё есть."
    override val diary = "Журнал"
    override val diaryAbout =
        "Что приложение записывает о своей работе — то, что уходит в отчёт о проблеме. " +
            "Переписки в нём нет."
    override val occupies = "Занимает"
    override val keep = "Держать"
    override val butNoMore = "Но не больше"
    override fun olderThan(term: String) = "Записи старше $term удаляются сами, по дням."
    override val whicheverFirst = "Что наступит раньше. Лишнее убирается с самых старых дней."
    override val clearDiaryNow = "Очистить журнал сейчас"
    override val clearDiaryAbout =
        "Журнал нужен, когда что-то сломалось: очищенный придётся набирать заново, и " +
            "отчёт о проблеме до тех пор будет пустым."
    override fun megabytes(value: Int) = "$value МБ"
    override fun kilobytesOccupied(value: String) = "$value КБ"
    override fun megabytesOccupied(value: String) = "$value МБ"
}
