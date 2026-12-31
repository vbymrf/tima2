package io.tima.core.words

/**
 * Беды, общие всему приложению (ПЛАН-(Я)-ЯЗЫКА, Я2-беды).
 *
 * «Нет связи» и «сервер отказал» приходят из десятка разных мест и обязаны звучать
 * одинаково: разные слова об одном и том же человек читает как разные поломки.
 *
 * `refused` подставляет причину **как она пришла с сервера** — она не переводится и
 * переводиться не может: это его слова, а не наши.
 */
interface TroubleWords {
    val offline: String
    /** Отказ сервера; код отказа (`device_unproven`) — словами, текст — как есть. */
    fun refused(reason: String): String
    /** Код отказа сервера словами (`ServerRefusals`); незнакомый — общими словами и с кодом. */
    fun reason(code: String): String
    val didNotReach: String
    fun retryIn(seconds: Int): String
    val noConnection: String
}
