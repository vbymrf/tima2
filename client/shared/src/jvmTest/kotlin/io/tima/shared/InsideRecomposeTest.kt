package io.tima.shared

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Density
import io.tima.core.network.ServerClock
import io.tima.core.ui.HeaderEdges
import io.tima.core.ui.LocalFontFamily
import io.tima.core.ui.LocalHeaderEdges
import io.tima.core.ui.LocalHeaderEmblem
import io.tima.core.ui.TimaColors
import io.tima.core.ui.TimaTheme
import io.tima.core.ui.WindowHeader
import io.tima.domain.chat.InAppMove
import io.tima.domain.chat.InAppNotices
import io.tima.domain.chat.Settings
import io.tima.feature.shell.InsideItem
import io.tima.feature.shell.InsideLook
import io.tima.feature.shell.InsideNotice
import io.tima.feature.shell.InsideSign
import io.tima.feature.shell.Window
import io.tima.testui.ReferenceFont
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/**
 * Уведомления внутри приложения не перестраивают корень (заказчик 2026-12-17: «приложение стало долго грузить списки»).
 *
 * Их состояние меняется на **каждом** переходе. Прочитай его корень — и всё приложение строится второй раз на каждую
 * смену окна: так было в первой 311. Тест считает перестройки того, кто слой зовёт.
 */
class InsideRecomposeTest {

    private val inside = InAppNotices(now = { ServerClock.now() }).apply { visible(true) }
    private val now = InsideNow()
    private var window by mutableStateOf(Window.Social)
    private var roots = 0
    private var headers = 0

    private val settings = object : Settings {
        override fun all() = flowOf(emptyMap<String, String>())
        override fun now() = emptyMap<String, String>()
        override suspend fun put(name: String, value: String) = Unit
    }

    private var clock = 0L
    @Test
    fun войдя_в_чат_шапка_сразу_без_эмблемы_а_в_настройках_сразу_с_ней() {
        var where: Where by mutableStateOf(Where.Settings())
        now.notice = InsideNotice(
            listOf(InsideItem("k", InsideSign.Letter, "Аня", "Привет", "А")), oneFace = false, open = false, look = InsideLook.Two, spinning = false,
            onToggle = {}, onClose = {}, onOpen = {},
        )
        var emblem: io.tima.core.ui.SubwindowEmblem? = null
        val scene = ImageComposeScene(width = 10, height = 10, density = Density(1f)) { emblem = rememberInsideSubEmblem(now) { where } }
        try {
            scene.frames(1)
            val shown = { assertNotNull(emblem).shown() }
            assertEquals(true, shown())
            // Не дожидаясь кадра: отвечает то место, куда уже перешли.
            where = Where.Chat("c", null)
            assertEquals(false, shown(), "в чате — карточка")
            where = Where.Showcase("group", "g", "Г")
            assertEquals(true, shown())
            where = Where.Chat("c", null)
            now.notice = now.notice?.let { InsideNotice(it.items, false, false, InsideLook.Face, false, {}, {}, {}) }
            assertEquals(true, shown(), "вид «Только аватар» — и в чате в шапке")
            now.notice = null
            assertEquals(false, shown())
        } finally {
            scene.close()
        }
    }

    private fun ImageComposeScene.frames(n: Int = 6) = repeat(n) {
        clock += 16_000_000
        render(clock)
        Thread.sleep(5)
    }

    @Test
    fun переход_перестраивает_корень_один_раз_а_приход_ни_разу() {
        val edges = HeaderEdges()
        val scene = ImageComposeScene(width = 360, height = 700, density = Density(1f)) {
            val current = window
            SideEffect { roots++ }
            val emblem = rememberInsideEmblem(now)
            CompositionLocalProvider(
                LocalFontFamily provides ReferenceFont.family, LocalHeaderEdges provides edges, LocalHeaderEmblem provides emblem,
            ) {
                TimaTheme(colors = TimaColors.light) {
                    Box(Modifier.fillMaxSize()) {
                        WindowHeader(current.name, logo = "Т")
                        SideEffect { headers++ }
                        InsideLayer(
                            inside = inside, now = now, settings = settings, place = insidePlace(current, Where.Nothing), talk = false, move = { InAppMove.Other },
                            covered = { false }, cards = remember { MutableStateFlow(emptyMap<String, Any>()) }, want = {}, picture = { null },
                            edges = edges, sub = false, onOpen = {},
                        )
                    }
                }
            }
        }
        try {
            scene.frames()
            val still = roots
            window = Window.Activity
            scene.frames()
            assertEquals(setOf("window:activity"), inside.state.value.place, "место запомнено")
            assertEquals(still + 1, roots, "переход — одна перестройка корня, а не две")

            val before = roots
            inside.arrive(insideMessage("c-1", 1, "u-1", "Борис", "Привет", ServerClock.now()))
            scene.frames()
            assertNotNull(now.notice, "эмблеме есть что показать")
            inside.toggle()
            scene.frames()
            assertEquals(before, roots, "приход и раскрытие корень не трогают")
        } finally {
            scene.close()
        }
    }
}
