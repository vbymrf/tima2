package io.tima.core.call

import java.awt.image.BufferedImage
import java.io.File
import java.nio.ByteBuffer
import java.util.concurrent.CyclicBarrier
import java.util.concurrent.Executors
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/**
 * Фильтры ПК на видеокарте (ПЛАН-(ФЗ) ФЗ15): кадр проходит те же шейдеры, что на телефоне, и выходит другим.
 *
 * Нужен OpenGL 3.0: на машине без видеокарты (сервер сборки, виртуальная машина) проверка **пишет «пропуск»** и
 * ничего не утверждает — это не зелёный результат, а его отсутствие. Лицо — `TIMA_FACE` (картинка с лицом) и
 * `TIMA_NATIVES` (каталог с VNN и `face_pc`, по умолчанию — раскладка `callNatives`); итог — `build/снимки/фильтры-пк.png`.
 */
class DesktopFiltersTest {

    @Test
    fun фильтры_пк_собирают_кадр_на_видеокарте() {
        val natives = System.getenv("TIMA_NATIVES")?.let(::File)
            ?: File("../core-call-desktop/build/livekit-ffi/windows").takeIf { it.isDirectory }
        val studio = DesktopFilters(natives)
        if (!studio.available) {
            println("пропуск: на этой машине нет OpenGL 3.0 — фильтры ПК не проверены")
            return
        }
        val face = System.getenv("TIMA_FACE")?.let { ImageIO.read(File(it)) }
        val picture = face?.let { scaled(it, 640, 480) } ?: gradient(640, 480)
        val w = picture.width
        val h = picture.height
        val rgb = ByteBuffer.allocateDirect(w * h * 3)
        for (y in 0 until h) for (x in 0 until w) {
            val px = picture.getRGB(x, y)
            rgb.put((px shr 16).toByte()).put((px shr 8).toByte()).put(px.toByte())
        }
        rgb.flip()
        val f = CallFilters(
            on = true, smooth = 80, whiten = 30, brightness = 20, warmth = 30, look = ColorLook.Light, lookStrength = 60,
            thin = 60, eyes = 50, lipstick = 90, lipColor = LipColor.Berry, blush = 60, forehead = 80, eyeCorners = 80,
        )
        var out: ByteBuffer? = null
        // Поиск лица — раз в три кадра на своём потоке: дать ему найти и прийти в шейдеры.
        repeat(30) {
            rgb.rewind()
            out = studio.process(rgb, w, h, w, f)
            Thread.sleep(40)
        }
        if (face != null) assertTrue(studio.faceFound(), "лицо на картинке не нашлось: ${natives?.absolutePath}")
        val made = assertNotNull(out, "кадр не собрался: ${if (studio.broken) "сборка упала" else "нет ответа"}")
        rgb.rewind()
        var differ = 0L
        for (i in 0 until w * h * 3) if (made.get(i) != rgb.get(i)) differ++
        assertTrue(differ > w * h, "фильтры кадр не изменили")
        val shot = BufferedImage(w, h, BufferedImage.TYPE_INT_RGB)
        for (y in 0 until h) for (x in 0 until w) {
            val i = (y * w + x) * 3
            shot.setRGB(x, y, (made.get(i).toInt() and 255 shl 16) or (made.get(i + 1).toInt() and 255 shl 8) or (made.get(i + 2).toInt() and 255))
        }
        File("build/снимки").mkdirs()
        ImageIO.write(shot, "png", File("build/снимки/фильтры-пк.png"))
        // Только помада — меняется только рот: проверка, что сетка лица и картинка помады на ПК встают на губы.
        if (face != null) {
            val lips = CallFilters(on = true, lipstick = 100, lipColor = LipColor.Cherry)
            var only: ByteBuffer? = null
            repeat(12) {
                rgb.rewind()
                only = studio.process(rgb, w, h, w, lips)
                Thread.sleep(40)
            }
            val lipsShot = assertNotNull(only)
            var changed = 0
            var top = h
            var bottom = 0
            rgb.rewind()
            for (y in 0 until h) for (x in 0 until w) {
                val i = (y * w + x) * 3
                if (kotlin.math.abs((lipsShot.get(i + 1).toInt() and 255) - (rgb.get(i + 1).toInt() and 255)) > 20) {
                    changed++
                    top = minOf(top, y)
                    bottom = maxOf(bottom, y)
                }
            }
            println("помада: изменено точек $changed, строки $top…$bottom из $h")
            assertTrue(changed > 50, "помада не легла")
            assertTrue(top > h / 2, "помада легла выше рта: строка $top")
            val lipImg = BufferedImage(w, h, BufferedImage.TYPE_INT_RGB)
            for (y in 0 until h) for (x in 0 until w) {
                val i = (y * w + x) * 3
                lipImg.setRGB(x, y, (lipsShot.get(i).toInt() and 255 shl 16) or (lipsShot.get(i + 1).toInt() and 255 shl 8) or (lipsShot.get(i + 2).toInt() and 255))
            }
            ImageIO.write(lipImg, "png", File("build/снимки/фильтры-пк-помада.png"))
        }
        studio.close()
    }

    @Test
    fun фильтры_пк_замер_времени_на_кадр() {
        // Замер, а не проверка: печатает мс на кадр 1280×720 (как камера ПК в звонке) — только сглаживание и тяжёлый
        // набор (морщины, лицо, глаза, помада). Лицо — `TIMA_FACE`, иначе лицевые проходы не рисуются.
        val natives = System.getenv("TIMA_NATIVES")?.let(::File)
            ?: File("../core-call-desktop/build/livekit-ffi/windows").takeIf { it.isDirectory }
        val studio = DesktopFilters(natives)
        if (!studio.available) {
            println("пропуск: на этой машине нет OpenGL 3.0")
            return
        }
        val w = 1280
        val h = 720
        val picture = System.getenv("TIMA_FACE")?.let { scaled(ImageIO.read(File(it)), w, h) } ?: gradient(w, h)
        val rgb = ByteBuffer.allocateDirect(w * h * 3)
        for (y in 0 until h) for (x in 0 until w) {
            val px = picture.getRGB(x, y)
            rgb.put((px shr 16).toByte()).put((px shr 8).toByte()).put(px.toByte())
        }
        rgb.flip()
        fun measure(name: String, f: CallFilters) {
            repeat(20) { rgb.rewind(); studio.process(rgb, w, h, w, f); Thread.sleep(5) }
            val times = (0 until 100).map {
                rgb.rewind()
                val t = System.nanoTime()
                studio.process(rgb, w, h, w, f)
                ((System.nanoTime() - t) / 10_000) / 100.0
            }.sorted()
            println("замер ПК $name: кадр ${w}×$h, мс на кадр — середина ${times[50]}, 90 % ${times[90]}, лицо ${studio.faceFound()}")
        }
        measure("сглаживание 50", CallFilters(on = true, smooth = 50))
        measure(
            "тяжёлый набор",
            CallFilters(on = true, smooth = 50, forehead = 80, underEyes = 80, eyeCorners = 80, nasolabial = 80, thin = 50, eyes = 40, lipstick = 80),
        )
        studio.close()
    }

    @Test
    fun румяна_стили_и_цвета_образцы() {
        // Заказчик 2026-11-12: «яркий центрированный, аниме румянец, разные цвета». Образцы — по снимку лица (`TIMA_FACE`):
        // четыре стиля розовым и пять цветов «Ярких», лист — `build/снимки/румяна-образцы.png`. Без лица — пропуск.
        val face = System.getenv("TIMA_FACE")?.let { ImageIO.read(File(it)) } ?: return println("пропуск: нет TIMA_FACE")
        val natives = System.getenv("TIMA_NATIVES")?.let(::File)
            ?: File("../core-call-desktop/build/livekit-ffi/windows").takeIf { it.isDirectory }
        val studio = DesktopFilters(natives)
        if (!studio.available) return println("пропуск: нет OpenGL")
        val w = 640
        val h = 480
        val picture = scaled(face, w, h)
        val rgb = ByteBuffer.allocateDirect(w * h * 3)
        for (y in 0 until h) for (x in 0 until w) {
            val px = picture.getRGB(x, y)
            rgb.put((px shr 16).toByte()).put((px shr 8).toByte()).put(px.toByte())
        }
        rgb.flip()
        val sets = BlushStyle.entries.map { it to BlushColor.Pink } + BlushColor.entries.filter { it != BlushColor.Pink }.map { BlushStyle.Bright to it } +
            BlushColor.entries.filter { it != BlushColor.Pink }.map { BlushStyle.Anime to it }
        // Вырез — лицо по середине кадра (на снимке оно внизу посередине).
        val cx = 230
        val cy = 250
        val cw = 180
        val ch = 150
        val sheet = BufferedImage(cw * sets.size, ch, BufferedImage.TYPE_INT_RGB)
        sets.forEachIndexed { n, (style, color) ->
            val f = CallFilters(on = true, blush = 80, blushStyle = style, blushColor = color)
            var out: ByteBuffer? = null
            repeat(14) { rgb.rewind(); out = studio.process(rgb, w, h, w, f); Thread.sleep(40) }
            val made = assertNotNull(out)
            for (y in 0 until ch) for (x in 0 until cw) {
                val i = ((cy + y) * w + cx + x) * 3
                sheet.setRGB(n * cw + x, y, (made.get(i).toInt() and 255 shl 16) or (made.get(i + 1).toInt() and 255 shl 8) or (made.get(i + 2).toInt() and 255))
            }
        }
        File("build/снимки").mkdirs()
        // Вдвое крупнее — разглядеть штрихи и блик.
        val big = BufferedImage(sheet.width * 2, sheet.height * 2, BufferedImage.TYPE_INT_RGB)
        big.createGraphics().apply {
            setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION, java.awt.RenderingHints.VALUE_INTERPOLATION_BILINEAR)
            drawImage(sheet, 0, 0, big.width, big.height, null)
            dispose()
        }
        ImageIO.write(big, "png", File("build/снимки/румяна-образцы.png"))
        assertTrue(studio.faceFound(), "лицо не нашлось — румяна не легли")
        studio.close()
    }

    @Test
    fun фильтры_одни_на_процесс() {
        // Звонковый движок и движок звукового чата сообщества берут одни и те же: свои у каждого роняли ПК при запуске.
        assertSame(DesktopFilters.shared(null), DesktopFilters.shared(File("другой")))
    }

    @Test
    fun два_первых_подъёма_opengl_разом_не_роняют_программу() {
        // 2026-12-31: два движка при запуске поднимали OpenGL одновременно, и процесс падал в glfw.dll — без журнала и
        // без отчёта. Гонка — только у ПЕРВОГО подъёма GLFW в процессе (дальше `glfwInit` ничего не делает), а в этой
        // машине проверок его уже поднял соседний тест. Поэтому — свежий процесс, как программа при запуске, трижды.
        // Без замка на машине с OpenGL процесс падает; без OpenGL оба честно отвечают «нет», и это тоже не падение.
        val java = File(System.getProperty("java.home"), "bin/java").path
        repeat(3) { n ->
            val run = ProcessBuilder(
                java, "-cp", System.getProperty("java.class.path"), "-XX:ErrorFile=build/hs_err_gl_race_%p.log",
                FirstGlRace::class.java.name,
            ).redirectErrorStream(true).start()
            val said = run.inputStream.bufferedReader().readText()
            val code = run.waitFor()
            println("гонка подъёма OpenGL, процесс ${n + 1}: код $code, ${said.lines().lastOrNull { it.startsWith("answers") }}")
            assertEquals(0, code, "процесс с двумя подъёмами OpenGL упал или ответы разошлись:\n${said.take(2000)}")
        }
    }

    private fun scaled(src: BufferedImage, w: Int, h: Int): BufferedImage {
        // По высоте, с полями по бокам: лицо не сплющивается.
        val out = BufferedImage(w, h, BufferedImage.TYPE_INT_RGB)
        val g = out.createGraphics()
        val k = h.toDouble() / src.height
        val sw = (src.width * k).toInt()
        g.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION, java.awt.RenderingHints.VALUE_INTERPOLATION_BILINEAR)
        g.drawImage(src, (w - sw) / 2, 0, sw, h, null)
        g.dispose()
        return out
    }

    private fun gradient(w: Int, h: Int) = BufferedImage(w, h, BufferedImage.TYPE_INT_RGB).also { img ->
        for (y in 0 until h) for (x in 0 until w) img.setRGB(x, y, (x * 255 / w shl 16) or (y * 255 / h shl 8) or 128)
    }
}

/**
 * Свежий процесс для гонки первого подъёма OpenGL: два экземпляра фильтров спрашивают `available` в один миг, как
 * звонковый движок и движок звукового чата при запуске ПК. Код 0 — оба ответили одинаково; упал — код не 0.
 */
internal object FirstGlRace {
    @JvmStatic
    fun main(args: Array<String>) {
        val pool = Executors.newFixedThreadPool(2)
        val pair = List(2) { DesktopFilters(null) }
        val gate = CyclicBarrier(2)
        val answers = pair.map { studio -> pool.submit<Boolean> { gate.await(); studio.available } }.map { it.get() }
        println("answers $answers")
        pair.forEach { it.close() }
        pool.shutdown()
        kotlin.system.exitProcess(if (answers[0] == answers[1]) 0 else 2)
    }
}
