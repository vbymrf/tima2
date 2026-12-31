package io.tima.core.words

object RussianShowcaseWords : ShowcaseWords {
    override val menuPin = "Закрепить"
    override val menuUnpin = "Открепить"
    override val pinnedStub = "Сообщение закреплено"
    override val pinnedCaption = "Закреплено"
    override fun pinLine(who: String?, on: Boolean) = when {
        who == null && on -> "Вы закрепили сообщение"
        who == null -> "Вы открепили сообщение"
        on -> "$who закрепил(а) сообщение"
        else -> "$who открепил(а) сообщение"
    }
    override fun pinsUpdated(who: String?) = if (who == null) "Вы обновили закреплённые" else "$who обновил(а) закреплённые"
    override fun pinRefused(code: String) = when (code) {
        "not_moderator" -> "Закрепляет модератор и выше"
        "message_not_pinnable" -> "Это сообщение закрепить нельзя: его нет или оно удалено"
        "offline" -> "Нет связи — закрепление не изменилось"
        else -> "Закрепление не изменилось: $code"
    }
    override val title = "Описание"
    override val loading = "Загружаю описание…"
    override val failed = "Описание не загрузилось — проверьте связь"
    override val join = "Вступить"
    override val subscribe = "Подписаться"
    override val makeSuper = "Создать суперсообщение"
    override val changeSuper = "Изменить суперсообщение"
    override val superSet = "Суперсообщение поставлено"
    override val superFailed = "Суперсообщение не поставлено — проверьте связь"
    override val sentToShowcase = "Ушло в описание: в переписке его нет, оно в окне «Описание»"
    override val single = "Сообщение описания"
    override val peekTitle = "Сообщение"
    override val peekOffline = "Нет связи — сообщение не получено"
    override val peekOpenChat = "Открыть переписку"
    override fun peekUnavailable(reason: String, level: Int?) = when (reason) {
        "missing" -> "Сообщения нет: оно удалено"
        "level" -> "Недоступно: оно для круга ${level ?: "выше"}, а вам этот круг не открыт — попросите доступ у админа"
        else -> "Недоступно: это закрытая переписка или группа, где вас нет"
    }
}
