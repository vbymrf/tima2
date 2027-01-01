package io.tima.shared

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.Density
import io.tima.core.ui.LocalFontFamily
import io.tima.core.ui.TimaColors
import io.tima.core.ui.TimaTheme
import io.tima.testui.ReferenceFont
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * «Подписки»: нажатый подраздел выделен и его название у верха, даже когда под ним пусто (заказчик 2027-01-01).
 */
@OptIn(ExperimentalComposeUiApi::class)
class SubscriptionsTabTest {

    private fun rows(kind: String, count: Int) = (1..count).map { SubscriptionRow("$kind:$it", kind, "$it", "$kind $it", "о нём", "подписан") }

    private companion object { const val WIDTH = 600 }

    private var at = 0L
    private fun ImageComposeScene.settle(frames: Int = 90) = repeat(frames) { at += 16_000_000; render(at) }

    private fun withTab(people: Int, channels: Int = 14, width: Int = WIDTH, check: (ImageComposeScene) -> Unit) {
        val scene = ImageComposeScene(width, 700, Density(1f)) {
            CompositionLocalProvider(LocalFontFamily provides ReferenceFont.family) {
                TimaTheme(colors = TimaColors.light) {
                    SubscriptionsTab(
                        channels = rows("channel", channels), groups = rows("group", 1), communities = emptyList(), friends = rows("friend", 2),
                        people = rows("person", people), loaded = true,
                        onAvatar = {}, onOpen = {}, onMute = { _, _ -> }, onUnsubscribe = {}, onLeaveGroup = {}, onRemoveFriend = {},
                    )
                }
            }
        }
        try {
            scene.settle(4)
            check(scene)
        } finally {
            scene.close()
        }
    }

    private fun ImageComposeScene.node(tag: String): SemanticsNode? {
        fun find(n: SemanticsNode): SemanticsNode? =
            if (n.config.getOrNull(SemanticsProperties.TestTag) == tag) n else n.children.firstNotNullOfOrNull(::find)
        return semanticsOwners.firstNotNullOfOrNull { find(it.unmergedRootSemanticsNode) }
    }

    private fun ImageComposeScene.place(tag: String): Rect? = node(tag)?.boundsInRoot

    /** Видимая ширина подраздела против полной: меньше — обрезан краем окна. */
    private fun ImageComposeScene.cut(key: String): Float =
        requireNotNull(node(SubscriptionTags.section(key))).let { it.size.width - it.boundsInRoot.width }

    private fun ImageComposeScene.press(key: String) {
        val tab = requireNotNull(place(SubscriptionTags.section(key))) { "нет подраздела $key" }
        sendPointerEvent(PointerEventType.Press, tab.center)
        sendPointerEvent(PointerEventType.Release, tab.center)
    }

    /** Какие подразделы выделены: фон ближе к цвету навигации, чем к поверхности, — у нажатого мышью он чуть темнее. */
    private fun ImageComposeScene.marked(): List<String> {
        at += 16_000_000
        val map = render(at).toComposeImageBitmap().toPixelMap()
        return listOf("channels", "groups", "communities", "friends", "people").filter { key ->
            val tab = place(SubscriptionTags.section(key)) ?: return@filter false
            val x = (tab.left + 6).toInt()
            x < WIDTH && map[x, tab.center.y.toInt()].let { it far TimaColors.light.navigation < it far TimaColors.light.surface }
        }
    }

    private infix fun Color.far(o: Color) = kotlin.math.abs(red - o.red) + kotlin.math.abs(green - o.green) + kotlin.math.abs(blue - o.blue)

    private fun ImageComposeScene.listTop() = requireNotNull(place(SubscriptionTags.SECTIONS)).bottom

    @Test
    fun нажатый_подраздел_встаёт_к_верху_и_тогда_когда_под_ним_мало_строк() = withTab(people = 1) { scene ->
        for (key in listOf("people", "friends", "groups", "people", "channels")) {
            scene.press(key)
            scene.settle()
            assertEquals(scene.listTop(), scene.place(SubscriptionTags.header(key))?.top, "название «$key» — у верха списка")
            assertEquals(listOf(key), scene.marked())
        }
    }

    @Test
    fun пустой_последний_подраздел_тоже() = withTab(people = 0, channels = 2) { scene ->
        scene.press("people")
        scene.settle()
        assertEquals(scene.listTop(), scene.place(SubscriptionTags.header("people"))?.top)
        assertEquals(listOf("people"), scene.marked())
    }

    @Test
    fun на_узком_экране_выделенный_подраздел_виден_целиком() = withTab(people = 0, width = 370) { scene ->
        assertTrue(scene.cut("people") > 0f, "ряд длиннее окна — иначе проверять нечего")
        scene.press("people")
        scene.settle()
        assertEquals(0f, scene.cut("people"))
        // И обратно — когда раздел сменился прокруткой списка, а не нажатием.
        repeat(60) {
            scene.sendPointerEvent(PointerEventType.Scroll, Offset(200f, 400f), scrollDelta = Offset(0f, -10f))
            scene.settle(2)
        }
        scene.settle()
        assertEquals(0f, scene.cut("channels"))
    }

    @Test
    fun выделение_сразу_на_нажатом_а_не_бежит_по_промежуточным() = withTab(people = 1) { scene ->
        scene.press("people")
        repeat(40) { assertEquals(listOf("people"), scene.marked(), "кадр $it") }
    }

    @Test
    fun рукой_дальше_названия_последнего_не_утянуть() = withTab(people = 1) { scene ->
        repeat(60) {
            scene.sendPointerEvent(PointerEventType.Scroll, Offset(200f, 400f), scrollDelta = Offset(0f, 10f))
            scene.settle(2)
        }
        scene.settle()
        val header = scene.place(SubscriptionTags.header("people"))
        assertEquals(scene.listTop(), header?.top, "список остановился на названии, а не ушёл в пустоту")
        assertEquals(listOf("people"), scene.marked())
    }

    @Test
    fun подразделу_длиннее_экрана_пустого_места_не_добавлено() = withTab(people = 30) { scene ->
        repeat(120) {
            scene.sendPointerEvent(PointerEventType.Scroll, Offset(200f, 400f), scrollDelta = Offset(0f, 10f))
            scene.settle(2)
        }
        scene.settle()
        val rows = mutableListOf<Rect>()
        fun walk(n: SemanticsNode) {
            if (n.config.getOrNull(SemanticsProperties.TestTag) == SubscriptionTags.ROW) rows += n.boundsInRoot
            n.children.forEach(::walk)
        }
        scene.semanticsOwners.forEach { walk(it.unmergedRootSemanticsNode) }
        assertTrue(rows.maxOf { it.bottom } >= 699f, "последняя строка — у нижнего края: ${rows.maxOf { it.bottom }}")
    }
}
