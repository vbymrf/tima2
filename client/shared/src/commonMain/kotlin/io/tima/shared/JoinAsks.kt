package io.tima.shared

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.tima.core.diag.Journal
import io.tima.core.diag.LogCode
import io.tima.feature.group.JoinAskLine

/**
 * Просьбы вступить в группу — для «Участников» владельца и админа (ПЛАН-(СЦ) СЦ5).
 *
 * До 2027-01-01 «Управление» → «Заявки» открывали «Участников», а просьб там не было: принять человека, который
 * нажал «Вступить» или «Попроситься», было нечем.
 */
internal class JoinAsks(
    private val list: suspend () -> List<String>?,
    /** Ответ серверу: `null` — принят, иначе код отказа. */
    private val answer: suspend (userId: String, accept: Boolean) -> String?,
    private val nameOf: suspend (String) -> String,
) {
    /** `null` — прав нет или ещё не прочитано: блока на экране нет. */
    var lines by mutableStateOf<List<JoinAskLine>?>(null)
        private set

    /** Код отказа на последний ответ. */
    var refusal by mutableStateOf<String?>(null)
        private set
    private var busy = false

    suspend fun refresh() {
        lines = list()?.map { id -> JoinAskLine(id, nameOf(id)) }
    }

    /** Ответить; `true` — человек принят, состав пора перечитать. Второе нажатие, пока первое в пути, не уходит. */
    suspend fun answerTo(userId: String, accept: Boolean): Boolean {
        if (busy) return false
        busy = true
        try {
            refusal = answer(userId, accept)
            Journal.note(LogCode.NAV, "ответ на заявку", "принять" to accept, "вышло" to (refusal == null), "код" to refusal)
            refresh()
            return accept && refusal == null
        } finally {
            busy = false
        }
    }
}
