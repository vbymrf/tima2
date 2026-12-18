package io.tima.shared

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.github.panpf.sketch.PlatformContext
import io.tima.core.media.mediaUri
import io.tima.core.media.timaSketch
import io.tima.core.ui.LocalLinkBack
import io.tima.core.ui.LocalSketch
import io.tima.core.ui.MessagePicture
import io.tima.core.ui.PhotoTile
import io.tima.core.ui.TimaTheme
import kotlinx.coroutines.flow.MutableSharedFlow
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.util.concurrent.atomic.AtomicInteger
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Картинка не загрузилась — «Повторить»; связь вернулась — берётся сама (ПЛАН-(СВ) §4, заказчик 2026-12-18). */
class PictureAgainTest {

    private val png = ByteArrayOutputStream().also { ImageIO.write(BufferedImage(8, 8, BufferedImage.TYPE_INT_RGB), "png", it) }.toByteArray()
    private val asked = AtomicInteger()
    private val back = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    private var frame = 0L

    /** Первые [failures] запросов — ничего, дальше файл есть. */
    private fun scene(failures: Int, content: @Composable () -> Unit): ImageComposeScene {
        val sketch = timaSketch(PlatformContext.INSTANCE, source = { _, _ -> if (asked.incrementAndGet() <= failures) null else png })
        return ImageComposeScene(126, 252, Density(1f)) {
            TimaTheme { CompositionLocalProvider(LocalSketch provides sketch, LocalLinkBack provides back, content = content) }
        }
    }

    /** Рисовать, пока не спросят [count] раз, и ещё треть секунды — чтобы лишний запрос себя выдал. */
    private fun ImageComposeScene.untilAsked(count: Int) {
        val end = System.currentTimeMillis() + 5_000
        while (asked.get() < count && System.currentTimeMillis() < end) step()
        repeat(20) { step() }
        assertEquals(count, asked.get())
    }

    private fun ImageComposeScene.step() {
        frame += 16_000_000
        render(frame)
        Thread.sleep(16)
    }

    private fun ImageComposeScene.click() {
        val middle = Offset(63f, 63f)
        sendPointerEvent(PointerEventType.Press, middle)
        sendPointerEvent(PointerEventType.Release, middle)
    }

    @Test
    fun фото_ленты_берётся_по_кнопке_а_загрузилось_кнопки_нет() {
        val scene = scene(failures = 2) { PhotoTile(mediaUri("a"), Modifier.size(126.dp)) }
        scene.untilAsked(1)
        scene.click()
        scene.untilAsked(2)
        scene.click()
        scene.untilAsked(3)
        scene.click()
        scene.untilAsked(3)
        scene.close()
    }

    @Test
    fun связь_вернулась_берётся_без_нажатия_и_в_ленте_и_в_сообщении() {
        val scene = scene(failures = 2) {
            Column {
                PhotoTile(mediaUri("a"), Modifier.size(126.dp))
                MessagePicture(mediaUri("b"), 1f, "нет", Modifier.size(126.dp))
            }
        }
        scene.untilAsked(2)
        assertTrue(back.tryEmit(Unit))
        scene.untilAsked(4)
        back.tryEmit(Unit)
        scene.untilAsked(4)
        scene.close()
    }
}
