package io.tima.shared

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest

/**
 * Опрос, которому место только на экране (ПЛАН-(ДС) §6): «Друзья», звуковые чаты сообщества. Свернули — молчит: смотреть
 * на число некому, а телефон просыпался бы раз в минуту. Вернулись — спрашивает сразу и дальше по сроку [everyMs].
 */
internal suspend fun whileShown(shown: Flow<Boolean>, everyMs: Long, job: suspend () -> Unit) =
    shown.collectLatest { on ->
        while (on) {
            job()
            delay(everyMs)
        }
    }

/** То же — по экрану самого приложения. */
internal suspend fun CoreNames.whileShown(everyMs: Long, job: suspend () -> Unit) = whileShown(assembled.notices.shown, everyMs, job)
