package io.tima.core.ui

import androidx.compose.ui.graphics.Color
import io.tima.testui.capture
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Вопрос стоит и поверх ленты («Удалить запись?» на Стене): записи сквозь плашку не видны (заказчик 2027-01-01).
 * Одна и та же плашка на двух разных красках под ней — одинакова.
 */
class ConfirmPlateTest {

    private fun over(backdrop: Color, dark: Boolean, danger: Boolean) = capture("вопрос-поверх", 360, 200, dark, backdrop) {
        ConfirmPlate("Удалить запись?", "Другой копии нет", "Отмена", "Удалить", danger = danger, onCancel = {}, onAction = {})
    }

    @Test
    fun сквозь_плашку_ничего_не_видно() {
        for (dark in listOf(false, true)) for (danger in listOf(false, true)) {
            val a = over(Color(0xFFFF00FF), dark, danger)
            val b = over(Color(0xFF00FF00), dark, danger)
            // Поля плашки по бокам — 16, сверху — 8; скруглённые углы не в счёт.
            for (x in 30..330 step 4) for (y in 20..70 step 2) {
                assertEquals(a.color(x, y), b.color(x, y), "тёмная=$dark опасная=$danger точка $x,$y")
            }
        }
    }
}
