package io.tima.core.words

/** Русские надписи группы [AuthWords] — `RussianWords.auth`. */
internal object RussianAuthWords : AuthWords {
    override fun build(version: String) = "сборка $version"

    override val welcome = "Добро пожаловать"
    override val enterPhone = "Введите номер телефона — пришлём код"
    override val sending = "Отправляем…"
    override val getCode = "Получить код"
    override val alreadyHaveAccount =
        "Аккаунт уже есть на телефоне? Это устройство можно подключить к нему — " +
            "код подтвердите телефоном."
    override val connectToAccount = "Подключить к аккаунту"
    override val confirmation = "Подтверждение"
    override fun codeSentTo(phone: String) = "Код отправлен на $phone"
    override fun standSentCode(code: String) = "Стенд прислал код в ответе: $code"
    override val checking = "Проверяем…"
    override val confirm = "Подтвердить"
    override val changeNumber = "Изменить номер"

    override val connectingDevice = "Подключение устройства"
    override val connectingDeviceAbout =
        "Откройте камеру на телефоне, где вы уже вошли, и наведите её на этот код. " +
            "Телефон спросит подтверждение — код действует пять минут."
    override val askingCode = "Просим код у сервера…"
    override val oldChatsWontMove =
        "Прежняя переписка на это устройство не переедет: ключи старых сообщений " +
            "оборачивались на другие устройства. Новые письма будут приходить на оба."
    override val newCode = "Новый код"

    override val secretPhrase = "Секретная фраза"
    override val secretPhraseAbout =
        "Двенадцать слов — единственный способ вернуться в аккаунт, если телефон " +
            "потерян. Запишите их по порядку и держите отдельно от телефона."
    override val wroteDown = "Записал"
    override val phraseHint = "слово слово слово…"
    override val phraseEntry = "Вход по фразе"
    override fun accountExistsFor(phone: String) =
        "У номера $phone уже есть аккаунт. Введите его секретную фразу — " +
            "двенадцать слов через пробел."
    override val enter = "Войти"
    override val otherNumber = "Другой номер"
    override val noPhrase =
        "Фразы нет? Можно начать заново: прежняя переписка не вернётся, а собеседники " +
            "увидят предупреждение о смене ключа личности."
    override val startAnew = "Начать заново"

    override val virtualAccount = "Виртуальный аккаунт"
    override val newNickname = "Ник нового аккаунта"
    override val newNicknameAbout =
        "Это отдельный пользователь: своя переписка, свои ключи, своя секретная фраза. " +
            "Телефона у него нет — находят его только по нику, поэтому ник обязателен."
    override val further = "Дальше"
    override val fiveAtMost =
        "Виртуальных аккаунтов на один номер — не больше пяти. Занятый ник не " +
            "освобождается никогда."
    override val linkNotHiddenFromUs =
        "Собеседники не увидят связи с вашим основным аккаунтом. От нас она не скрыта: " +
            "привязка хранится на сервере."
    override val yourSecretPhrase = "Ваша секретная фраза"
    override val yourSecretPhraseAbout =
        "Новый аккаунт заводится вашей подписью: телефона у него нет, и код на него не " +
            "придёт. Введите двенадцать слов вашего основного аккаунта — через пробел."
    override val creating = "Заводим…"
    override fun createAccount(nickname: String) = "Завести аккаунт «$nickname»"
    override val wordsGoNowhere =
        "Слова никуда не отправляются: из них считается подпись, и на этом они забываются."
    override fun phraseOf(nickname: String) = "Фраза аккаунта «$nickname»"
    override val virtualPhraseSaved =
        "Аккаунт заведён. Эти двенадцать слов — единственный способ вернуться в него. " +
            "Запишите их по порядку: показать второй раз будет нечем."
    override val virtualEntryFromYourNumber =
        "Войти в этот аккаунт заново можно только с вашего номера: своего телефона у " +
            "него нет, и код придёт вам."

    override val giveAccount = "Передать аккаунт"
    override val takeAccount = "Принять аккаунт"
    override val whatHappens = "Что произойдёт"
    override val transferTakesAll =
        "Аккаунт уйдёт целиком: переписка, группы, каналы, роли и владение. Ваши " +
            "устройства в нём будут отключены, и войти в него вы больше не сможете — " +
            "код на вход приходит владельцу, а владельцем станет другой человек."
    override val transferCutsFuture =
        "Передача отрезает будущее, а не прошлое: всё, что вы уже прочитали, осталось " +
            "на вашем телефоне, и передача этого не стирает."
    override val othersWontNotice =
        "Собеседники ничего не заметят: у аккаунта нет телефона, и они с самого начала " +
            "разговаривают с ником, а не с номером."
    override val preparingCode = "Готовим код…"
    override val issueTransferCode = "Выдать код передачи"
    override val transferCode = "Код передачи"
    override fun codeLives(minutes: Int) =
        "Покажите его тому, кому передаёте: он наведёт камеру. Код живёт " +
            "$minutes минут и годится один раз."
    override val phraseSeparately =
        "Фразу аккаунта передайте ОТДЕЛЬНО и другим путём — не тем сообщением, что код. " +
            "Вместе они и есть аккаунт: перехвативший одну переписку получит оба."
    override val wrongPhraseCosts =
        "Неверная фраза тратит попытку: после третьей код сгорит, и придётся выдать новый."
    override val transferCancelled = "Передача отменена — код больше не действует"
    override val cancelTransfer = "Отменить передачу"
    override val takeAccountAbout =
        "Нужны две вещи, и обе от того, кто передаёт: код и секретная фраза аккаунта. " +
            "Одного кода мало — он ничего не открывает без фразы."
    override val accountPhrase = "Секретная фраза аккаунта"
    override val bringCodeHint = "наведите камеру или вставьте код"
    override val entryFromYourNumber =
        "Дальше входить в этот аккаунт вы будете со своего номера: своего телефона у " +
            "него нет, и код придёт вам."
    override val accountYours = "Аккаунт ваш"
    override val accountYoursAbout =
        "Устройства прежнего владельца отключены, и вход в аккаунт теперь ваш. " +
            "Фразу смените: прежнюю знает тот, кто вам её дал."
    override val rotateGroupKeys =
        "В группах этого аккаунта нужно сменить ключ: до этого прежний владелец " +
            "продолжит читать в них новое. Откройте состав группы и смените ключ."
    override val enterAccount = "Войти в аккаунт"

    override val deviceConnected = "Устройство подключено"
    override val deviceConnectedAbout =
        "Новые сообщения будут приходить и на него. Прежняя переписка туда не " +
            "переедет: ключи старых сообщений оборачивались на другие устройства."
    override val notConnectionCode = "Это не код подключения"
    override val notConnectionCodeAbout =
        "Отсканирован другой код. Откройте на компьютере «Подключить к аккаунту» " +
            "и наведите камеру на код оттуда."
    override val confirmConnection = "Подтвердить подключение?"
    override fun deviceNamed(name: String) = "Устройство: $name"
    override val deviceUnnamed = "Устройство себя не назвало"
    override val connectedDeviceCan =
        "Подключённое устройство сможет читать новые сообщения этого аккаунта и писать " +
            "от вашего имени. Отключить его можно в списке устройств."
    override val connecting = "Подключаем…"
    override val trust = "Доверить"
    override val reject = "Отклонить"

    override val watching = "Смотрим…"
    override val listNotCame = "Список не пришёл"
    override val noDevices = "Устройств нет"
    override val reasonAbove = "Причина выше. Это не значит, что устройств нет"
    override val emptyListIsOurs =
        "Сервер пустой список не отдаёт — значит дело на этой стороне"
    override val nameless = "Без имени"
    override val thisDevice = "это устройство"
    override val disconnect = "Отключить"
    override val disconnectDevice = "Отключить устройство?"
    override val disconnectAbout =
        "Оно перестанет получать сообщения и потеряет доступ к аккаунту. Вернуть его " +
            "нельзя — на нём придётся подключаться заново."
    override val keep = "Оставить"
    override val signOut = "Выйти из аккаунта на этом устройстве"
    override val keyMissingTitle = "Ключ копии контактов не получен"
    override val keyMissingAbout =
        "Без него контакты и разделы с других ваших устройств сюда не придут. Ключ отдаст любое " +
            "ваше устройство, которое сейчас на связи, — подпишите просьбу секретной фразой."
    override val requestKey = "Запросить ключ"
    override val requestKeySend = "Отправить просьбу"
    override val requestKeySending = "Отправляем…"
    override fun requestKeyAsked(devices: Int) =
        "Просьба ушла, ждём ответа ваших устройств на связи: $devices. Это до трёх минут."
    override val requestKeyNoHelpers =
        "Ответить некому: других ваших устройств на связи нет. Откройте приложение на телефоне и попробуйте снова."
    override val requestKeyGot = "Ключ получен — контакты подтягиваются."
    override val requestKeyNoAnswer =
        "Ключ за три минуты не пришёл. Откройте приложение на телефоне и попробуйте снова."
    override fun requestKeyFailed(reason: String) =
        if (ServerRefusals.isCode(reason)) "Просьба не ушла. " + RussianTroubleWords.reason(reason) else "Просьба не ушла: $reason"
    override val scanCode = "Сканировать код"
    override val scanCodeAbout = "Подключить компьютер или телефон: код показан на его экране"
    override val scanTitle = "Код подключения"
    override val scanHint = "Наведите камеру на код с экрана нового устройства"
    override val scanNotOurs = "Это не код подключения TIMA"
    override val scanNoCamera = "Нет доступа к камере — разрешите его в настройках телефона"
    override val scanClose = "Закрыть"
    override val signOutAbout = "Аккаунт будет отложен: переписка и ключи останутся на устройстве. Вернуться — кнопкой «Вернуть прежний аккаунт» на экране входа"
    override val signOutLast = "Это последнее устройство аккаунта. Войти в него снова можно и по номеру телефона с секретной фразой"
    override val signOutYes = "Выйти"
    override val revokedTitle = "Это устройство отключено от аккаунта"
    override val revokedAbout = "Сервер больше не признаёт это устройство. Войдите снова: по QR-коду с телефона, где вы уже вошли, или по номеру телефона"
    override val signInAgain = "Войти снова"
    override fun identityGone(date: String) =
        "Личность этого аккаунта удалена" + (if (date.isNotBlank()) " $date" else "") +
            ". Восстановить нельзя, можно войти заново по номеру — это будет новая личность"
    override val signInByPhone = "Войти заново по номеру"
    override val readChats = "Читать переписки"
    override val readOnlyNote = "Только чтение — вход потерян"
    override val forgetHere = "Удалить с телефона"
    override val forgetHereAsk = "Удалить аккаунт с этого телефона? Его переписки и ключи на телефоне сотрутся"
    override val lostShort = "вход потерян"
    override val otherAccount = "Другой аккаунт"
    override val returnTitle = "Вернуть прежний аккаунт"
    override fun returnTo(name: String) = "Вернуть: $name"
    override val listTimedOut = "Список не пришёл за 20 секунд"
    override val retryList = "Повторить"

    override fun badPhone(reason: String) = "Номер не тот: $reason"
    override val wrongCode = "Код неверен или просрочен"
    override val codeExpired = "Код просрочен — запросите новый"
    override val timeIsUp = "Время истекло — запросите код заново"
    override val wrongPhrase = "Фраза не та — проверьте запись"
    override val identityRefused = "Сервер отказал в смене ключа личности"
    override val identityClosed =
        "Это фраза прежнего ключа личности: с этого номера начали заново. Вернуть её можно отменой " +
            "нового ключа личности с прежнего устройства или перерегистрацией."
    override val codeTermOver = "Срок кода вышел — попросите новый"
    override val notYourVirtual = "Это не ваш виртуальный аккаунт"
    override val cancelDidNotReach =
        "Отмена не дошла до сервера. Код ещё действует — попробуйте ещё раз"
    override val notTransferCode = "Это не код передачи — проверьте, что вставили целиком"
    override val needAccountPhrase =
        "Нужна фраза передаваемого аккаунта — её даёт тот, кто передаёт"
    override val phraseDoesNotFit =
        "Фраза не подходит. Осталось меньше попыток — после третьей код придётся выдать заново"
    override val threeTriesBurned = "Три неверные попытки — код сгорел. Попросите новый"
    override val codeNotValid = "Код не действует: он погашен, отменён или ему больше получаса"
    override val phraseNotMain =
        "Фраза не подошла. Это фраза вашего основного аккаунта — двенадцать слов через пробел"
    override val nicknameTaken = "Этот ник уже занят — придумайте другой"
    override val nicknameRules = "Ник — от 10 до 20 знаков: латиница, цифры, подчёркивание"
    override val nicknameRulesShort = "10…20 знаков: латиница, цифры, подчёркивание"
    override val fiveIsLimit = "Больше пяти виртуальных аккаунтов на номер нельзя"
    override val virtualHasNoVirtuals = "Виртуальный аккаунт не заводит виртуальных"
    override val nicknameFree = "Свободен"
    override val nicknameBusy = "Занят"
    override val onlyPhoneConfirms =
        "Подтвердить подключение может только телефон — на компьютере это не работает"
    override val phoneUnproven =
        "Сначала подтвердите этот телефон секретной фразой: «Настройки» → «Устройства» → «Подтвердить фразой»"
    override val deviceCertified = "заверено"
    override val deviceUncertified = "не заверено"
    override val confirmWithPhrase = "Подтвердить фразой"
    override val confirmWithPhraseAbout = "Это устройство ещё не заверено. Введите секретную фразу — тогда собеседники будут знать, что оно ваше. На телефоне фраза нужна один раз: дальше он сам заверяет ваши новые устройства."
    override val confirmWithPhraseSend = "Подтвердить"
    override val certifyDevice = "Заверить"
    override val trustDone = "Готово: устройство заверено"
    override val trustNoKey = "Сначала подтвердите этот телефон фразой"
    override fun trustFailed(reason: String) =
        if (ServerRefusals.isCode(reason)) RussianTroubleWords.reason(reason) else "Не получилось: $reason"
    override val uncertifiedTitle = "Это устройство не заверено"
    override val uncertifiedText =
        "Собеседники не могут прочитать сообщения с него, а их сообщения сюда не приходят. " +
            "Введите секретную фразу — один раз: после обновлений просить больше не будем. " +
            "Компьютер можно заверить и с телефона: «Показать код заверения» и сканировать его телефоном."
    override val uncertifiedConfirm = "Подтвердить фразой"
    override fun phraseCount(got: Int, need: Int) =
        "Введено слов: $got, а во фразе их $need. Проверьте, не слились ли два слова и не пропущено ли одно."
    override fun phraseUnknown(list: String) =
        "Таких слов нет в списке фраз: $list. Проверьте написание: только латинские буквы."
    override val phraseChecksum =
        "Все слова из списка, но фраза не сходится. Проверьте порядок и каждое слово: одна буква меняет слово."
    override val phraseOtherIdentity =
        "Фраза настоящая, но не от этого аккаунта. Возможно, в одном слове опечатка, которая дала другое " +
            "слово из списка, — сверьте с записью по буквам. Если с номера начинали заново, прежняя фраза не подходит."
    override fun returnSince(date: String) = "с $date"
    override val returnChecking = "Проверяю аккаунт…"
    override val returnGone = "Этого аккаунта на сервере больше нет: устройство отключено или аккаунт удалён."
    override val forgetAccount = "Забыть"
    override val replacedTitle = "С вашего номера начали заново"
    override val replacedAbout = "На другом устройстве завели новый ключ личности вашего аккаунта — так бывает, когда теряют телефон и фразу или перевыпускают SIM-карту. Собеседники пишут теперь ей, а не вам. Если это не вы — отмените: понадобится секретная фраза."
    override val replacedCancel = "Отменить новый ключ личности"
    override val replacedCancelSend = "Отменить"
    override val replacedItsMe = "Это я"
    override val replacedCancelled = "Новый ключ личности отменён: его устройства отключены, вы снова главный"
    override val banTitle = "Запретить «Начать заново без фразы»"
    override val banAbout =
        "Тогда войти в аккаунт без секретной фразы будет нельзя — даже с SIM-картой этого номера. " +
            "Запрет навсегда: снять его нельзя."
    override val banSendCode = "Получить код"
    override val banCodeHint = "Код из SMS"
    override val banConfirm = "Запретить навсегда"
    override val bannedTitle = "«Начать заново» запрещено"
    override val copyRotateTitle = "Сменить ключ копии"
    override val copyRotateAbout =
        "Вы отключили устройство — оно могло унести ключ копии вашей переписки. Введите секретную фразу: " +
            "копия перейдёт на новый ключ, и отключённое устройство её больше не откроет."
    override val copyRotateSend = "Сменить ключ"
    override val copyRotated = "Копия переведена на новый ключ"
    override val copyStartTitle = "Завести копию переписки"
    override val copyStartAbout =
        "Копия ключей хранит вашу переписку зашифрованной на сервере: новый телефон с секретной фразой поднимет её сам. " +
            "Введите фразу один раз — дальше копия пополняется сама."
    override val copyStartSend = "Завести копию"
    override val copyStarted = "Копия переписки заведена"
    override val reregTitle = "Перерегистрация"
    override val reregAbout =
        "Если доступ к аккаунту есть у кого-то ещё: прежняя фраза и код из SMS заведут новый ключ личности с новой фразой. " +
            "Прежние заверения снимутся, затем откроется окно подтверждения."
    override val reregStart = "Перерегистрировать"
    override val reregEntryTitle = "Перерегистрация аккаунта"
    override val reregEntryAbout = "Подтвердите номер аккаунта кодом из SMS — заведётся новый ключ личности с новой секретной фразой."
    override val reregPhraseAbout =
        "Аккаунт перерегистрирован на новый ключ личности. Прежние заверения сняты: работают только телефоны с секретной фразой. " +
            "В окне подтверждения — его даты в «Секретная фраза и устройства» — подтвердите перерегистрацию: прежняя фраза, " +
            "новая фраза и код из SMS. Не подтвердите — новый ключ личности будет удалён."
    override val reregOpen = "Идёт перерегистрация аккаунта: новый ключ личности до её исхода завести нельзя."
    override val reregStale = "Прежняя фраза не подтвердилась — начните перерегистрацию заново в «Секретная фраза и устройства»."
    override fun reregNewAbout(from: String, to: String) =
        "Аккаунт перерегистрирован на новый ключ личности. Прежние заверения сняты: работают только телефоны с секретной фразой. " +
            "С $from по $to подтвердите перерегистрацию — прежняя фраза, новая фраза и код из SMS. " +
            "Не подтвердите — новый ключ личности будет удалён."
    override val reregOldAbout =
        "С вашего аккаунта запущена перерегистрация на новый ключ личности. Если это не вы — подайте заявку «Аккаунт украден»: " +
            "нужны фраза и код из SMS. Если это вы — ничего делать не нужно."
    override val reregClaim = "Аккаунт украден"
    override val reregClaimed = "Заявка принята"
    override fun reregClaimedAbout(from: String, to: String) =
        "Заявка принята. Идёт спор за аккаунт до $to: заверять устройства и заводить новый ключ личности сейчас нельзя никому. " +
            "С $from по $to подтвердите заявку фразой и кодом из SMS."
    override fun reregDisputedNewAbout(from: String, to: String) =
        "Идёт спор за аккаунт до $to: подана заявка «Аккаунт украден». Заверять устройства сейчас нельзя. " +
            "С $from по $to подтвердите перерегистрацию — две фразы и код из SMS."
    override fun reregWindowNew(to: String) =
        "Пора подтвердить перерегистрацию: до $to введите прежнюю и новую фразы и код из SMS. Не подтвердите — новый ключ личности будет удалён."
    override fun reregWindowOld(to: String) = "Пора подтвердить заявку «Аккаунт украден»: до $to введите фразу и код из SMS."
    override val reregConfirm = "Подтвердить"
    override val reregConfirmed = "Подтверждение принято"
    override val reregSenderWarn = "Идёт перерегистрация аккаунта: собеседники пишут новому ключу личности — ответ на ваше сообщение придёт не сюда."
    override val tooManyCodes = "На этот номер уже отправили несколько кодов подряд — подождите немного и попробуйте снова."
    override fun reregConfirmedWait(to: String) = "Ваше подтверждение принято. Исход — после $to, когда закроется окно подтверждения."
    override val reregOldPhrase = "прежняя фраза"
    override val reregNewPhrase = "новая фраза"
    override val reregNotInWindow = "Подтверждение принимается только в окне подтверждения."
    override val phoneChangeTitle = "Смена номера"
    override val phoneChangeAbout =
        "Новый телефон или SIM-карта. Заявка — фраза и код на прежний номер. Через 3 месяца подтвердите её фразой и кодом на новый номер — тогда номер аккаунта сменится."
    override val phoneChangeNewHint = "новый номер, +79991234567"
    override val phoneChangeSendOld = "Отправить код на прежний номер"
    override val phoneChangeSendNew = "Отправить код на новый номер"
    override val phoneChangeStart = "Подать заявку"
    override fun phoneChangeFiled(from: String, to: String) =
        "Заявка на смену номера принята. С $from по $to подтвердите её фразой и кодом из SMS на новый номер."
    override fun phoneChangeOthers(phone: String) =
        "Номер аккаунта меняется на $phone. Если это не вы, у кого-то тоже есть доступ к вашему аккаунту: для защиты запустите перерегистрацию в «Секретная фраза и устройства» — код придёт на прежний номер."
    override fun phoneChangeWindow(to: String) =
        "Пора подтвердить смену номера: до $to введите фразу и код из SMS на новый номер. Не подтвердите — номер останется прежним."
    override val phoneChangeConfirm = "Подтвердить смену номера"
    override fun phoneChangeDone(phone: String) = "Номер аккаунта сменён на $phone."
    override val phoneChangeExpired = "Смена номера не подтверждена — номер аккаунта остаётся прежним."
    override val phoneChangeCancelled =
        "Заявка на смену номера отменена: запущена перерегистрация. Подать её заново можно, когда спор за аккаунт кончится."
    override val phoneChangeTaken = "Этот номер уже привязан к другому аккаунту."
    override val phoneChangeReregOpen = "Идёт перерегистрация аккаунта: сменить номер можно, когда спор кончится."
    override val phoneChangeNotMine = "Подтвердить смену номера может только ключ личности, подавший заявку."
    override val phoneRequired = "Новый аккаунт и новый ключ личности заводятся только на телефоне Android с приложением TIMA."
    override val reregNewWon = "Перерегистрация подтверждена. Прежний ключ личности удалён, ограничения сняты — заверяйте свои устройства как обычно."
    override val reregOldLost =
        "Ваш ключ личности удалён: перерегистрация подтверждена. Можно бороться за аккаунт — подать заявку заново — или завести новый аккаунт на другой номер."
    override fun reregNewLost(date: String) =
        "Перерегистрация не подтверждена. Ваш ключ личности будет удалён $date, аккаунт остаётся за прежним. " +
            "Можно повторить процедуру или завести новый аккаунт на другой номер."
    override val reregOldWon = "Перерегистрация отменена: аккаунт снова ваш, ограничения сняты."
    override fun reregExtended(from: String, to: String) =
        "Подтверждения пришли от обеих сторон. Спор продлён: новое окно подтверждения — с $from по $to."
    override val revokedReregistered = "Это устройство отключено: аккаунт перерегистрирован. Заверьте его заново с телефона по QR."
    override val revokedDisputed = "Это устройство отключено: подана заявка «Аккаунт украден». Заверять устройства до конца спора нельзя."
    override val reregFight = "Бороться за аккаунт"
    override val reregNewAccount = "Новый аккаунт"
    override val peerReregistered =
        "Собеседник перерегистрировал аккаунт: ключ личности сменился. Прежние сообщения у вас остались. Если сомневаетесь, что это он, — уточните."
    override fun peerDisputed(to: String) = "Аккаунт собеседника оспаривается до $to: подана заявка о краже."
    override val peerDisputeOver = "Спор за аккаунт собеседника завершён."
    override val peerBackToOld = "Собеседник вернулся к прежнему ключу личности — переписка снова с ним."
    override val deviceAddedTitle = "Добавлено новое устройство"
    override fun deviceAddedText(platform: String): String {
        val what = when (platform) {
            "android" -> "телефон Android"
            "ios" -> "iPhone"
            "desktop" -> "компьютер"
            else -> "устройство"
        }
        return "К вашему аккаунту подключили $what. Обычно это смена телефона. Если это не вы — отключите его в «Секретная фраза и устройства»."
    }
    override val deviceAddedOpen = "Открыть устройства"
    override val bannedAbout = "Войти в аккаунт можно только по секретной фразе. Снять запрет нельзя."
    override val banDone = "Запрет поставлен"
    override val startAnewBanned = "Владелец запретил «Начать заново» на этом аккаунте. Войти можно только по секретной фразе."
    override val nothingToCancel = "Отменять нечего"
    override val showCertifyCode = "Показать код заверения"
    override val identityChangedLine = "Собеседник сменил ключ личности: начал заново с того же номера. Прежние сообщения у вас остались, у него — нет. Если сомневаетесь, что это он, — уточните."
    override val identityRestoredLine = "Новый ключ личности собеседника отменён владельцем — переписка снова с прежним."
    override val identityCancelledMark = "ключ личности отменён владельцем"
    override val certifyCodeAbout = "Откройте на своём телефоне «Секретная фраза и устройства» → «Сканировать код» и наведите камеру на этот код"
    override val certifyTitle = "Заверить устройство"
    override val certifyAsk = "Устройство перед камерой станет доверенным: собеседники начнут писать и ему. Заверяйте только своё."
    override val certifyYes = "Заверить"
    override val codeNoLongerValid = "Код больше не действует — попросите на том устройстве новый"
    override val codeReadWrong = "Код прочитан неверно — отсканируйте заново"
    override val deviceHasNoKey = "Это устройство не может подтверждать: у него нет своего ключа"
    override val tryAgain = "Нет связи — попробуйте ещё раз"
    override val listHasNothing = "Нет связи — список показать не из чего"
    override val lastDevice = "Это единственное устройство аккаунта — отключить его нельзя"
    override val deviceNotDisconnected = "Нет связи — устройство не отключено"
    override val listDidNotCome = "Список не дошёл — нет связи с сервером"

    override val virtualAboutShort =
        "Виртуальный аккаунт — отдельный пользователь: своя переписка, свои ключи, " +
            "своя секретная фраза. Телефона у него нет, находят его по нику."
    override val yourAccounts = "Ваши аккаунты"
    override val noPhoneFoundByNickname = "нет телефона · находят по нику"
    override val give = "Передать"
    override val noVirtualsYet = "Виртуальных аккаунтов пока нет."
    override val actions = "Действия"
    override val createVirtual = "Завести виртуальный аккаунт"
    override val fiveAtMostShort = "не больше пяти на номер"
    override val takeNeedsCodeAndPhrase = "нужны код и фраза от того, кто передаёт"
    override val linkNotHiddenLong =
        "Связь с вашим основным аккаунтом не видна собеседникам. От нас она не " +
            "скрыта: привязка хранится на сервере — иначе её нечем было бы проверять."
}
