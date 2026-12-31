package io.tima.core.words

/** Русские надписи группы [CallLogWords] — `RussianWords.callLog`. */
internal object RussianCallLogWords : CallLogWords {
    override val outgoing = "исходящий"
    override val incoming = "входящий"
    // «Не дозвонился», а не «пропущенный»: пропустил не я, и поступают тут иначе —
    // перезванивают сразу, а не извиняясь.
    override val notAnswered = "не дозвонился"
    override val missed = "пропущенный"
    override val cancelled = "отменён"
    override val declined = "отклонён"
    override val busy = "занято"
    override val lost = "оборвался"
    override val ringing = "звонит"
    override val video = "видео"
    override val voice = "голос"
    override val today = "сегодня"
    override val yesterday = "вчера"
    override val nothingYet = "Звонков пока нет"
    override val nothingYetAbout =
        "Здесь будут входящие, исходящие и пропущенные — направление стрелкой, вид " +
            "значком. Повтор звонит тем же видом, каким звонили тогда."
    override val noConnection =
        "Журнал живёт на сервере — связи сейчас нет, и показать нечего. Что уже " +
            "приходило, осталось бы здесь; значит, до этого телефона журнал ещё не доезжал."
    override val journal = "Журнал звонков"
    override val journalAbout =
        "Журнал хранится на сервере и не удаляется. Здесь — копия, чтобы вкладка " +
            "открывалась без сети; убранное отсюда всегда доспрашивается заново."
    override fun rows(count: Int): String {
        val hundred = count % 100
        val ten = count % 10
        val form = when {
            hundred in 11..14 -> "строк"
            ten == 1 -> "строка"
            ten in 2..4 -> "строки"
            else -> "строк"
        }
        return "$count $form"
    }
    override fun occupied(rows: String) = "Занимает $rows"
}
