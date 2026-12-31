package io.tima.core.words

/**
 * «Предложить изменения» — пункт «Помощи» (заказчик 2026-10-07): сообщение и фото, как в
 * «Сообщить о проблеме», без журнала и без «О чём». Уходят версия, модель, система и ник.
 */
interface SuggestWords {
    val whatToChange: String
    val hint: String
    val photosAbout: String
    val whatGoes: String
    val whatGoesAbout: String
    val writeSomething: String
    val sent: String
    val number: String
    val writeAgainHow: String
    val queuedAbout: String
    fun refused(status: Int): String
}
