package io.tima.app

import io.tima.shared.ReportQueue
import io.tima.shared.ReportsStore
import io.tima.shared.rememberNativeCrash
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Падения вне Java — отчётом при следующем запуске (заказчик 2026-12-31, «2а»). Образец файла — по устройству файлов с
 * ПК заказчика (беда 2026-12-31), имя пользователя и адреса выдуманы.
 */
class NativeCrashesTest {

    @Test
    fun файл_падения_разбирается_в_выжимку() {
        val crash = assertNotNull(NativeCrashes.parse(sample()))
        assertEquals("EXCEPTION_ACCESS_VIOLATION (0xc0000005) at pc=0x0000000000000000", crash.error)
        assertEquals("C  [glfw.dll+0xf4a1]", crash.frame)
        assertEquals("2.0.317", crash.version)
        assertEquals("Thu Dec 31 10:49:31 2026", crash.time)
        assertEquals("0.901961", crash.elapsed)
        assertEquals("tima-gl", crash.thread)
        // Два одинаковых потока — и есть находка беды 2026-12-31; потоки самой машины Java не мешают.
        assertEquals("main, AWT-EventQueue-0, tima-gl ×2", crash.threads)
        assertTrue(crash.javaFrames.any { "DesktopFilters.start" in it }, crash.javaFrames.toString())
    }

    @Test
    fun чужой_файл_падения_не_наш() {
        assertNull(NativeCrashes.parse(sample().replace("io.tima.app.MainKt", "com.example.Other")))
    }

    @Test
    fun в_отчёт_не_уходит_имя_пользователя_и_окружение() {
        val found = NativeCrashes.describe(assertNotNull(NativeCrashes.parse(sample())), emptyList())
        assertFalse("Ivanov" in found.details + found.text, found.details)
        assertFalse("USERNAME" in found.details, found.details)
        assertEquals("Приложение закрылось само, вне Java: C  [glfw.dll+0xf4a1] · версия 2.0.317", found.text)
    }

    @Test
    fun свежие_падения_одним_отчётом_и_второй_раз_не_уходят() {
        val dir = kotlin.io.path.createTempDirectory("tima-native").toFile()
        val seen = File(dir, "data/seen.txt")
        val now = System.currentTimeMillis()
        File(dir, "hs_err_pid1.log").apply { writeText(sample()); setLastModified(now - 60_000) }
        File(dir, "hs_err_pid2.log").apply { writeText(sample().replace("glfw.dll+0xf4a1", "glfw.dll+0x1e36")); setLastModified(now - 30_000) }
        File(dir, "hs_err_pid3.log").apply { writeText(sample().replace("io.tima.app.MainKt", "com.example.Other")); setLastModified(now - 10_000) }

        val found = assertNotNull(NativeCrashes.find(listOf(dir, dir), seen, now))
        assertEquals(2, found.count, "чужой файл не засчитан, каталог дважды — не вдвое")
        assertEquals("C  [glfw.dll+0x1e36]", found.newest.frame, "подробно — последнее")
        assertTrue("раз 2" in found.text, found.text)
        assertTrue("прежние падения (1)" in found.details, found.details)

        assertNull(NativeCrashes.find(listOf(dir), seen, now), "прочитанное второй раз не уходит")

        File(dir, "hs_err_pid4.log").apply { writeText(sample()); setLastModified(now + 5_000) }
        assertEquals(1, NativeCrashes.find(listOf(dir), seen, now + 10_000)?.count, "новое после отметки — уходит")
    }

    @Test
    fun старые_файлы_без_отметки_не_поднимаются() {
        val dir = kotlin.io.path.createTempDirectory("tima-native-old").toFile()
        val now = System.currentTimeMillis()
        File(dir, "hs_err_pid9.log").apply { writeText(sample()); setLastModified(now - 40L * 24 * 60 * 60 * 1000) }
        assertNull(NativeCrashes.find(listOf(dir), File(dir, "seen.txt"), now), "за 30 дней до первой проверки — не старше")
    }

    @Test
    fun падение_вне_java_ложится_в_очередь_отчётов() {
        var kept: String? = null
        val store = ReportsStore(load = { kept }, save = { kept = it })
        val found = NativeCrashes.describe(assertNotNull(NativeCrashes.parse(sample())), emptyList())
        rememberNativeCrash(store, "windows", "Windows 10", "Windows 10 10.0", "2.0.321-dev", "v2", found.text, found.details, "строка журнала")
        val post = ReportQueue(store).waiting().single()
        assertEquals("crash", post.kind)
        assertEquals(found.text, post.text)
        assertTrue("glfw.dll+0xf4a1" in post.log && "строка журнала" in post.log, post.log)
    }

    private fun sample(): String = """
        #
        # A fatal error has been detected by the Java Runtime Environment:
        #
        #  EXCEPTION_ACCESS_VIOLATION (0xc0000005) at pc=0x0000000000000000, pid=24336, tid=24380
        #
        # JRE version: OpenJDK Runtime Environment Temurin-17.0.19+10 (17.0.19+10) (build 17.0.19+10)
        # Problematic frame:
        # C  [glfw.dll+0xf4a1]
        #

        ---------------  S U M M A R Y ------------

        Command Line: -Djpackage.app-version=2.0.317 -Dskiko.library.path=C:\Users\Ivanov\AppData\Local\TIMA-app\app -Djpackage.app-path=C:\Users\Ivanov\AppData\Local\TIMA-app\TIMA.exe io.tima.app.MainKt

        Host: Intel(R) Core(TM) Ultra 9 275HX, 24 cores, 31G,  Windows 10 , 64 bit Build 19041 (10.0.19041.4955)
        Time: Thu Dec 31 10:49:31 2026 RTZ 2 (s 10 , 64 bit Build 19041 (10.0.19041.4955) elapsed time: 0.901961 seconds (0d 0h 0m 0s)

        ---------------  T H R E A D  ---------------

        Current thread (0x0000022b19b493f0):  JavaThread "tima-gl" daemon [_thread_in_native, id=24380]

        Native frames: (J=compiled Java code, j=interpreted, Vv=VM code, C=native code)

        Java frames: (J=compiled Java code, j=interpreted, Vv=VM code)
        j  org.lwjgl.system.JNI.invokePPPP(IIJJJJ)J+0
        j  org.lwjgl.glfw.GLFW.glfwCreateWindow(IILjava/lang/CharSequence;JJ)J+34
        j  io.tima.core.call.DesktopFilters.start()Z+88
        j  java.lang.Thread.run()V+11 java.base@17.0.19

        siginfo: EXCEPTION_ACCESS_VIOLATION (0xc0000005), data execution prevention violation at address 0x0000000000000000

        ---------------  P R O C E S S  ---------------

        Java Threads: ( => current thread )
          0x0000022b6bcbec40 JavaThread "main" [_thread_blocked, id=24328]
          0x0000022b14a43730 JavaThread "Reference Handler" daemon [_thread_blocked, id=6380]
          0x0000022b14a907a0 JavaThread "C2 CompilerThread0" daemon [_thread_blocked, id=22636]
          0x0000022b19b484c0 JavaThread "AWT-EventQueue-0" [_thread_in_Java, id=11936]
          0x0000022b19b49900 JavaThread "tima-gl" daemon [_thread_blocked, id=7712]
        =>0x0000022b19b493f0 JavaThread "tima-gl" daemon [_thread_in_native, id=24380]

        Other Threads:

        Environment Variables:
        USERNAME=Ivanov
    """.trimIndent()
}
