package io.tima.feature.group

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.unit.Density
import io.tima.core.ui.LocalFontFamily
import io.tima.core.ui.TimaColors
import io.tima.core.ui.TimaTheme
import io.tima.domain.chat.GroupMember
import io.tima.domain.chat.GroupRole
import io.tima.testui.ReferenceFont
import io.tima.testui.capture
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** «Заявки» в «Участниках» (СЦ5): принять и отклонить нажимаются, имя ведёт на страницу, без права блока нет. */
class JoinAsksBlockTest {
    private val done = mutableListOf<String>()
    private val asks = listOf(JoinAskLine("u-9", "Анна Петрова"))

    /** Нажать во все точки сетки: что где стоит, зависит от шрифта, а важно — что нажимается и что выходит. */
    private fun tapEverywhere(content: @Composable () -> Unit): Set<String> {
        val scene = ImageComposeScene(360, 220, Density(1f)) {
            CompositionLocalProvider(LocalFontFamily provides ReferenceFont.family) {
                TimaTheme(colors = TimaColors.light) { Column { content() } }
            }
        }
        var at = 0L
        try {
            scene.render(at)
            for (y in 4 until 220 step 12) for (x in 8 until 360 step 24) {
                scene.sendPointerEvent(PointerEventType.Press, Offset(x.toFloat(), y.toFloat()))
                scene.sendPointerEvent(PointerEventType.Release, Offset(x.toFloat(), y.toFloat()))
                at += 16_000_000
                scene.render(at)
            }
        } finally {
            scene.close()
        }
        return done.toSet()
    }

    @Test
    fun имя_принять_и_отклонить_нажимаются() {
        val got = tapEverywhere {
            JoinAsksBlock(asks, onPerson = { done += "страница $it" }, onAnswer = { id, accept -> done += "$id принять=$accept" })
        }
        assertEquals(setOf("страница u-9", "u-9 принять=true", "u-9 принять=false"), got)
    }

    @Test
    fun заявок_нет_сказано_словами_и_нажимать_нечего() {
        val got = tapEverywhere { JoinAsksBlock(emptyList(), onPerson = { done += it }, onAnswer = { id, _ -> done += id }) }
        assertEquals(emptySet(), got)
    }

    @Test
    fun блок_видит_команда_а_не_участник() {
        val none = capture("заявки-нет-права", 380, 600, dark = false) { screen(null, namesOnly = false) }
        val empty = capture("заявки-пусто", 380, 600, dark = false) { screen(emptyList(), namesOnly = false) }
        val some = capture("заявки-есть", 380, 600, dark = false) { screen(asks, namesOnly = false) }
        assertTrue(empty.difference(none) > 0.0, "«Заявок нет» не видно")
        assertTrue(some.difference(empty) > 0.0, "заявки не видно")
        val member = capture("заявки-участнику", 380, 600, dark = false) { screen(asks, namesOnly = true) }
        val memberNone = capture("заявки-участнику-нет", 380, 600, dark = false) { screen(null, namesOnly = true) }
        assertEquals(0.0, member.difference(memberNone), "участник без роли видит заявки")
    }

    @Composable
    private fun screen(asks: List<JoinAskLine>?, namesOnly: Boolean) = MemberScreen(
        state = MembersState(members = listOf(GroupMember("u-1", GroupRole.Owner, bannedUntil = null)), myRole = GroupRole.Owner),
        onNumber = {}, onInvite = {}, onRemove = {}, onBack = {}, asks = asks, namesOnly = namesOnly,
    )
}
