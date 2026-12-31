package io.tima.core.words

/** Русские надписи группы [UpdateWords] — `RussianWords.update`. */
internal object RussianUpdateWords : UpdateWords {
    override val installed = "Обновление установлено"
    override fun runningVersion(version: String) = "Работает версия $version."
    override fun whatChanged(notes: String) = "Что изменилось: $notes"
    override val broken = "Обновление не завершилось"
    override fun brokenText(wanted: String, current: String) =
        "Вы начали ставить $wanted, но установка не дошла до конца — " +
            "работает прежняя $current."
    override val version = "версия"
    override val chatsUntouched = "Переписка и аккаунт не пострадали: установщик их не трогает."
    override val importantOut = "Вышло важное обновление"
    override fun availableVersion(version: String) = "Доступна $version."
    override val oldMayMisbehave = "Старая версия может работать неправильно."

    override fun installedVersion(version: String) = "Установлена $version"
    override val streamNotDeclared = "поток не объявлен"
    override val askingServer = "Спрашиваем сервер…"
    override val notConfigured = "Сервер обновлений не раздаёт"
    override fun download(megabytes: String) = "Скачать $megabytes МБ"
    override val install = "Обновить"
    override val notSelfUpdating =
        "Эта сборка обновляется не сама: поставьте новую версию обычным способом."
    override fun alienStream(version: String) =
        "Сервер предлагает $version — это другая сборка, не для этой версии"
    override val latestInstalled = "Установлена последняя версия"
    override val checkAgain = "Проверить ещё раз"

    override val mustUpdate = "Нужно обновиться"
    override val mustUpdateAbout =
        "Сервер больше не работает с этой версией приложения. Переписка и аккаунт на " +
            "месте — их ничто не трогает, — но отправлять и получать до обновления не выйдет."
    override val notSelfUpdatingLong =
        "Эта сборка обновляется не сама: поставьте новую версию обычным способом — " +
            "тем же, каким ставили эту."

    override fun downloading(percent: Int) = "Скачиваем $percent%"
    override val dontCloseApp = "Не закрывайте приложение, пока идёт скачивание"
    override fun installVersion(version: String) = "Установить $version"
    override val installNow = "Установить"
    override val downloadAndInstall = "Скачать и установить"
    override val installCancelled = "Установка отменена — окно системы закрылось"
    override val installCancelledAbout = "Пакет уже скачан: нажмите «Установить», и окно системы откроется снова."
    override val appWillClose = "Приложение закроется, и запустится установщик. Это займёт минуту."
    override val confirmSystemAsk = "Если система спросит разрешение на установку — подтвердите."
    override val comeBackAfter =
        "Когда установщик запустится, приложение автоматически закроется — войдите заново."
    override val dataStays =
        "Переписка, аккаунт и настройки останутся: они лежат отдельно от программы, и " +
            "установщик их не трогает. Неотправленное дойдёт после запуска новой версии."
    override val notNow = "Не сейчас"
    override val installerStarted = "Установщик запущен"
    override val waitSystemWindow = "Ждём окно системы — на медленных телефонах до минуты."
    override val confirmInSystem = "Подтвердите установку в окне системы."
    override val pressAgain = "Если окно закрылось или вы отказались — нажмите ещё раз."
    override val notDownloaded = "Обновление не скачалось"
    override val notDownloadedAbout = "Связь оборвалась. Попробуйте ещё раз."
    override val badPackage = "Скачанное не совпало с тем, что объявил сервер"
    override val badPackageAbout =
        "Ставить это нельзя: файл либо не докачался, либо подменён. Попробуйте ещё раз."
    override val noHash = "Сервер не объявил, что именно он раздаёт"
    override val noHashAbout =
        "Без этого проверить скачанное нечем, и мы не ставим. Это чинится на сервере."
    override val installNotStarted = "Установка не началась"
    override val tryAgain = "Попробовать ещё раз"
    override val installerDidNotStart = "установщик не запустился"
    override val cannotAskServer = "Не удалось спросить сервер — проверьте связь"
}
