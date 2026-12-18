package io.tima.shared

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import io.tima.feature.shell.Window
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

/** Окно звонка, которого уже нет (отчёт 3TFA, 2026-12-07): окно ПК в трее не перерисовывается, а звонки в нём идут. */
class LeaveEndedCallTest {

    private var active by mutableStateOf(false)
    private val nav = Navigator(mutableStateOf(Window.Social))

    @Test
    fun звонок_начался_и_кончился_пока_никто_не_рисовал_окно_уходит() = runTest {
        val watch = launch { leaveEndedCall(nav) { active } }
        runCurrent()
        // Вызов пришёл в спрятанное окно.
        active = true
        nav.toCall()
        step()
        assertEquals(Window.Call, nav.window, "звонят — окно звонка на месте")
        // Ответили на телефоне. Ни одной перерисовки между «звонят» и «кончился» не было.
        active = false
        step()
        assertEquals(Window.Social, nav.window)
        watch.cancel()
    }

    private fun kotlinx.coroutines.test.TestScope.step() {
        Snapshot.sendApplyNotifications()
        runCurrent()
    }
}
