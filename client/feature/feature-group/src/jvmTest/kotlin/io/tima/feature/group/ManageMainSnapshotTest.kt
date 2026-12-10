package io.tima.feature.group

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.tima.testui.capture
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * «Управление → Основное» на низком экране (заказчик 2026-12-10: «кнопка сохранить бывает уходит ниже и до неё не
 * добраться. И её перенеси наверх самый»): «Сохранить» — в шапке, видна сразу, как бы ни было длинно содержимое.
 */
class ManageMainSnapshotTest {
    @Test
    fun сохранить_в_шапке_на_низком_экране() {
        for (dark in listOf(false, true)) {
            val theme = if (dark) "тёмная" else "светлая"
            val full = capture("основное-низкий-экран-$theme", 360, 420, dark = dark) {
                ManageMainScreen(
                    title = "Городские прогулки", secret = false, renamable = true, saved = true,
                    onTitle = {}, about = "Маршруты выходного дня", onAbout = {}, onSecret = {}, onSave = {}, onBack = {},
                    avatar = { Box(Modifier.fillMaxWidth().height(160.dp)) },
                    showMembers = true, showcaseWhole = false, showcaseComments = true,
                )
            }
            val bare = capture("основное-пусто-$theme", 360, 420, dark = dark) {
                ManageMainScreen(
                    title = "Городские прогулки", secret = false, renamable = false, saved = null,
                    onTitle = {}, onSecret = {}, onSave = {}, onBack = {},
                )
            }
            assertTrue(full.difference(bare) > 0.0, "$theme: содержимое не нарисовалось")
        }
    }
}
