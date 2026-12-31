package io.tima.arch

import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * **Корень приложения остаётся маршрутизатором** (ПЛАН-(РК) §8, числа приёмки части 1).
 *
 * ── ЗАЧЕМ ────────────────────────────────────────────────────────────────────
 *
 * Функция `App` в `Root.kt` за семь недель выросла с 3870 строк до 6829 и упёрлась в предел
 * размера метода Java — сборка клиента 323 упала (беда
 * `doc_mig/БЕДЫ/2026-12-31-корень-упёрся-в-предел-метода.md`). Росла она потому, что каждая
 * новая функция клала в неё своё состояние, свои эффекты и своё окно: там всё под рукой.
 *
 * После разбора в `App` остаётся одна строка на тему: создать держатель, вызвать его эффекты,
 * спросить его полноэкранное окно. Сам код темы лежит в её файле — `…Desk.kt`, маршруты
 * подокон — в `…Routes.kt`, окна — в `WindowRoutes.kt`, каркас экрана — в `RootFrame.kt`.
 *
 * Байты метода сторожит `MethodSizeTest` в `shared`; этот тест сторожит строки — их видно
 * раньше и без сборки.
 *
 * ── КАК ЧИТАТЬ ПАДЕНИЕ ───────────────────────────────────────────────────────
 *
 * **«`App` длиннее…»** — в корень снова положили код темы. Вынести в держатель темы:
 * состояние — полем, эффект — функцией `Тема.Effects()`, окно — функцией
 * `Тема.SomethingOverlay(): Boolean`. Правило и образец — `doc_mig/ПРАВИЛА-РАБОТЫ.md`,
 * «Новая функция клиента приносит свой файл».
 *
 * **«`Root.kt` длиннее…»** — рядом с `App` завели то, чему место в файле своей темы.
 *
 * Поднимать числа нельзя: это числа приёмки плана, а не замер текущего состояния.
 */
class RootSizeTest {

    private val client = File(requireNotNull(System.getProperty("client.root")) {
        "не передан client.root — смотри build.gradle.kts этого модуля"
    })

    private val root = File(client, "shared/src/commonMain/kotlin/io/tima/shared/Root.kt")

    @Test
    fun файл_корня_не_длиннее_числа_приёмки() {
        val lines = root.readLines().size
        assertTrue(
            lines <= ROOT_LINES,
            "`Root.kt` длиннее числа приёмки: $lines строк при $ROOT_LINES. Новая функция приносит свой файл — " +
                "doc_mig/ПРАВИЛА-РАБОТЫ.md, «Новая функция клиента приносит свой файл».",
        )
    }

    @Test
    fun функция_App_не_длиннее_числа_приёмки() {
        val lines = root.readLines()
        val start = lines.indexOfFirst { it.startsWith("private fun App(") }
        assertTrue(start >= 0, "в `Root.kt` не найдена `private fun App(` — тест читает корень не так")
        val end = (start until lines.size).first { lines[it] == "}" }
        val length = end - start + 1
        assertTrue(
            length <= APP_LINES,
            "`App` длиннее числа приёмки: $length строк при $APP_LINES. В `App` — одна строка на тему; код темы — " +
                "в её держатель (doc_mig/ПРАВИЛА-РАБОТЫ.md, «Новая функция клиента приносит свой файл»).",
        )
    }

    private companion object {
        /** `Root.kt` целиком: на начало разбора — 8180 строк, после — 1213. */
        const val ROOT_LINES = 1500

        /** Функция `App`: на начало разбора — 6829 строк, после — 291. */
        const val APP_LINES = 400
    }
}
