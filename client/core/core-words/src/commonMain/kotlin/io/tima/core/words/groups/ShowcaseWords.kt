package io.tima.core.words

/**
 * Закреплённое сообщение и окно «Описание» (doc_mig/ПЛАН-(ЗО)-ЗАКРЕПЛЕНИЯ-И-ОПИСАНИЯ.md, ЗО3–ЗО5).
 */
interface ShowcaseWords {
    val menuPin: String
    val menuUnpin: String
    /** Полоса под шапкой: закреплённое не загружено — заглушка. */
    val pinnedStub: String
    val pinnedCaption: String
    /**
     * Служебная строка в ленте — словами читающего, без уведомления. [who] `null` — это я.
     * [on] — закрепили; иначе сняли.
     */
    fun pinLine(who: String?, on: Boolean): String
    /** Служебная строка: список закреплённых изменён (СЦ12); `who == null` — я сам. */
    fun pinsUpdated(who: String?): String
    /** Отказ сервера: `not_moderator`, `message_not_pinnable` и прочие; `offline` — нет сети. */
    fun pinRefused(code: String): String

    val title: String
    val loading: String
    val failed: String
    val join: String
    val subscribe: String
    val makeSuper: String
    val changeSuper: String
    val superSet: String
    val superFailed: String
    /** Сообщение уровня 0 ушло из переписки в описание — в ленте его не будет. */
    val sentToShowcase: String
    /** Окно одного сообщения описания — «без ничего». */
    val single: String

    // ── Сообщение по ссылке, которого нет в ленте (Решения §11.4) ──
    val peekTitle: String
    val peekOffline: String
    val peekOpenChat: String
    /** Недоступно: `level` (уровень назван), `closed`, `missing`. */
    fun peekUnavailable(reason: String, level: Int?): String
}
