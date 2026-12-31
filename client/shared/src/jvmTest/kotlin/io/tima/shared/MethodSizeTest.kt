package io.tima.shared

import java.io.ByteArrayInputStream
import java.io.DataInputStream
import java.io.File
import java.util.zip.ZipFile
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * **Сторож размера метода** (ПЛАН-(РК) §8, решение заказчика 2026-12-31 «Р2а»).
 *
 * ── ЗАЧЕМ ────────────────────────────────────────────────────────────────────
 *
 * У метода Java два жёстких предела: 65 535 байт кода и 255 ячеек параметров. Оба срабатывают
 * на последнем байте и заранее не предупреждают: сборка просто падает с «Method too large».
 * Так упала сборка клиента 323 — функция `App` в `Root.kt` набрала 64 398 байт (беда
 * `doc_mig/БЕДЫ/2026-12-31-корень-упёрся-в-предел-метода.md`).
 *
 * Сторож переносит падение раньше и объясняет его: любой метод клиента, перешедший
 * [SHARE] процентов предела, роняет этот тест и назван в сообщении по имени.
 *
 * ── ЧТО ПРОВЕРЯЕТСЯ ──────────────────────────────────────────────────────────
 *
 * Все классы `io.tima.*` на пути классов этого теста — общий код и код ПК всех модулей, от
 * которых зависит `shared`. Сюда не попадают код только для Android и движок звонка ПК
 * (`core-call-desktop`, его подключает само приложение ПК): там самые большие методы на
 * 2026-12-31 — 4989 байт (8 % предела) и 20 084 байта (31 %, порождённый код обмена с движком).
 *
 * ── КАК ЧИТАТЬ ПАДЕНИЕ ───────────────────────────────────────────────────────
 *
 * **«Метод подошёл к пределу»** — функцию пора делить: состояние темы — в свой держатель,
 * лист — в свою функцию, подокно — в свой маршрут (ПЛАН-(РК) §3). Поднять потолок нельзя:
 * при 100 % сборка не пройдёт всё равно.
 *
 * **«Потолок отстал»** — метод из [OWN] стал меньше своего потолка больше чем на
 * [SLACK] байт. Число понижается тем же коммитом, что и метод: потолок, который не идёт за
 * кодом, перестаёт что-либо сторожить.
 *
 * **Метод из [OWN] дошёл до своего потолка** — это `App`: в корень снова положили код темы.
 * В `App` — одна строка на тему, сам код — в держателе темы (`doc_mig/ПРАВИЛА-РАБОТЫ.md`,
 * «Новая функция клиента приносит свой файл»). Потолок при этом не поднимается.
 *
 * Отчёт о самых больших методах пишется в `shared/build/reports/method-size.md`.
 */
class MethodSizeTest {

    @Test
    fun ни_один_метод_не_подходит_к_пределу_размера() {
        val methods = scan()
        assertTrue(methods.size > 10_000, "просмотрено мало методов (${methods.size}) — путь классов прочитан не так")
        report(methods)

        val general = LIMIT * SHARE / 100
        val over = methods
            .filter { it.code > (OWN[it.key] ?: general) }
            .sortedByDescending { it.code }
        assertTrue(
            over.isEmpty(),
            "Метод подошёл к пределу размера (предел JVM — $LIMIT байт, потолок — $SHARE %):\n" +
                over.joinToString("\n") { "  ${it.key} — ${it.code} байт, ${it.code * 100 / LIMIT} %" } +
                "\nДелить, а не поднимать потолок: ПЛАН-(РК) §3.",
        )

        for ((key, ceiling) in OWN) {
            val actual = methods.filter { it.key == key }.maxOfOrNull { it.code }
            assertTrue(actual != null, "У сторожа свой потолок для метода $key, а метода больше нет — убери строку из OWN")
            assertTrue(
                actual >= ceiling - SLACK,
                "Потолок отстал: $key теперь $actual байт, а разрешено $ceiling. Опусти число в OWN — не выше " +
                    "${actual + SLACK}",
            )
        }
    }

    @Test
    fun ни_у_одного_метода_список_параметров_не_подходит_к_пределу() {
        val methods = scan()
        val widest = methods.maxBy { it.slots }
        assertTrue(
            widest.slots <= SLOTS_CEILING,
            "У метода ${widest.key} ${widest.slots} ячеек параметров при потолке $SLOTS_CEILING (предел JVM — " +
                "$SLOTS_LIMIT). Лямбда берёт слишком много переменных снаружи: передать держатель темы, а не её " +
                "переменные по одной (ПЛАН-(РК) §3).",
        )
        assertTrue(
            widest.slots >= SLOTS_CEILING - SLOTS_SLACK,
            "Потолок параметров отстал: самый длинный список теперь ${widest.slots} (${widest.key}), а разрешено " +
                "$SLOTS_CEILING. Опусти SLOTS_CEILING до ${widest.slots}",
        )
    }

    private class Method(val key: String, val code: Int, val slots: Int)

    /** Все методы классов `io.tima.*` рабочего кода на пути классов теста. */
    private fun scan(): List<Method> {
        val out = ArrayList<Method>()
        val entries = System.getProperty("java.class.path").split(File.pathSeparator).map(::File)
        for (entry in entries) {
            when {
                entry.isDirectory -> {
                    // Свои же тесты — не код приложения: в них кириллические имена и нет предела по смыслу.
                    val path = entry.invariantSeparatorsPath
                    if (path.endsWith("/test") || path.contains("/jvmTest") || path.contains("/test-classes")) continue
                    val base = File(entry, "io/tima")
                    if (!base.isDirectory) continue
                    base.walkTopDown().filter { it.isFile && it.extension == "class" }.forEach { file ->
                        out += methodsOf(file.readBytes())
                    }
                }
                entry.isFile && entry.extension == "jar" -> ZipFile(entry).use { zip ->
                    val classes = zip.entries().asSequence()
                        .filter { it.name.startsWith("io/tima/") && it.name.endsWith(".class") }
                        .toList()
                    for (item in classes) out += methodsOf(zip.getInputStream(item).use { it.readBytes() })
                }
            }
        }
        return out
    }

    /**
     * Методы одного class-файла: длина атрибута `Code` и число ячеек параметров по дескриптору.
     *
     * Разбор свой и короткий: нужны только пул констант, список методов и один атрибут. Библиотека
     * разбора байт-кода ради трёх чисел — лишняя зависимость у теста, который обязан работать всегда.
     */
    private fun methodsOf(bytes: ByteArray): List<Method> {
        val input = DataInputStream(ByteArrayInputStream(bytes))
        if (input.readInt() != CLASS_MAGIC) return emptyList()
        input.skipBytes(4)
        val count = input.readUnsignedShort()
        val texts = arrayOfNulls<String>(count)
        val classNames = IntArray(count)
        var index = 1
        while (index < count) {
            when (val tag = input.readUnsignedByte()) {
                1 -> texts[index] = input.readUTF()
                3, 4 -> input.skipBytes(4)
                5, 6 -> { input.skipBytes(8); index++ }
                7 -> classNames[index] = input.readUnsignedShort()
                8, 16, 19, 20 -> input.skipBytes(2)
                9, 10, 11, 12, 17, 18 -> input.skipBytes(4)
                15 -> input.skipBytes(3)
                else -> error("незнакомая запись пула констант: $tag")
            }
            index++
        }
        input.skipBytes(2)
        val owner = texts[classNames[input.readUnsignedShort()]].orEmpty()
        input.skipBytes(2)
        input.skipBytes(input.readUnsignedShort() * 2)
        repeat(input.readUnsignedShort()) {
            input.skipBytes(6)
            repeat(input.readUnsignedShort()) { input.skipBytes(2); input.skipBytes(input.readInt()) }
        }
        val out = ArrayList<Method>()
        repeat(input.readUnsignedShort()) {
            val access = input.readUnsignedShort()
            val name = texts[input.readUnsignedShort()].orEmpty()
            val descriptor = texts[input.readUnsignedShort()].orEmpty()
            var code = 0
            repeat(input.readUnsignedShort()) {
                val attribute = texts[input.readUnsignedShort()]
                val length = input.readInt()
                if (attribute == "Code") {
                    input.skipBytes(4)
                    code = input.readInt()
                    input.skipBytes(length - 8)
                } else {
                    input.skipBytes(length)
                }
            }
            val own = if (access and ACC_STATIC == 0) 1 else 0
            out += Method("$owner.$name", code, slotsOf(descriptor) + own)
        }
        return out
    }

    /** Ячейки параметров по дескриптору: `long` и `double` занимают две. */
    private fun slotsOf(descriptor: String): Int {
        var at = descriptor.indexOf('(') + 1
        var slots = 0
        while (descriptor[at] != ')') {
            when (descriptor[at]) {
                'J', 'D' -> { slots += 2; at++ }
                'L' -> { slots++; at = descriptor.indexOf(';', at) + 1 }
                '[' -> {
                    while (descriptor[at] == '[') at++
                    at = if (descriptor[at] == 'L') descriptor.indexOf(';', at) + 1 else at + 1
                    slots++
                }
                else -> { slots++; at++ }
            }
        }
        return slots
    }

    private fun report(methods: List<Method>) {
        val top = methods.sortedByDescending { it.code }.take(TOP)
        val text = buildString {
            appendLine("# Самые большие методы клиента")
            appendLine()
            appendLine("Пишет `MethodSizeTest`. Предел JVM — $LIMIT байт кода на метод; потолок сторожа — $SHARE %.")
            appendLine()
            appendLine("- методов просмотрено: ${methods.size}")
            appendLine("- самый большой метод, байт: ${top.first().code}")
            appendLine("- методов длиннее $JIT_LIMIT байт (на ПК не переводятся в машинный код): " +
                "${methods.count { it.code > JIT_LIMIT }}")
            appendLine("- самый длинный список параметров, ячеек: ${methods.maxOf { it.slots }} из $SLOTS_LIMIT")
            appendLine()
            appendLine("| Метод | Байт | Доля предела | Ячеек параметров |")
            appendLine("|---|---:|---:|---:|")
            top.forEach { appendLine("| `${it.key}` | ${it.code} | ${it.code * 100 / LIMIT} % | ${it.slots} |") }
        }
        val file = File("build/reports/method-size.md")
        file.parentFile.mkdirs()
        file.writeText(text)
        println(text)
    }

    private companion object {
        const val CLASS_MAGIC = 0xCAFEBABE.toInt()
        const val ACC_STATIC = 0x0008

        /** Предел JVM на код одного метода, байт. */
        const val LIMIT = 65_535

        /**
         * Общий потолок сторожа, процентов предела.
         *
         * На начало разбора — 85: `Chat` в `ChatRoute.kt` занимала 58 %, и ниже потолок поставить было нельзя.
         * После ПЛАН-(РК) РК10 она — 21 %, самый большой метод клиента — 23 % (`PhotoViewer`), и потолок опущен
         * до числа приёмки плана. **Число можно только уменьшать**: метод, дошедший до трети предела, делят.
         */
        const val SHARE = 35

        /** Предел JVM на параметры метода, ячеек. */
        const val SLOTS_LIMIT = 255

        /** Порог HotSpot: метод длиннее не переводится в машинный код (`DontCompileHugeMethods`). */
        const val JIT_LIMIT = 8_000

        /** Сколько строк в отчёте. */
        const val TOP = 12

        /** На сколько байт метод из [OWN] может стать меньше потолка, прежде чем потолок обязан опуститься. */
        const val SLACK = 2_000

        /**
         * Свои потолки: метод и число байт, больше которого ему быть нельзя, — вместо общего потолка.
         *
         * **Число можно только уменьшать.** `App` здесь потому, что её разобрали по ПЛАН-(РК): на начало
         * разбора она была у самого предела (64 398 байт), каждый срез опускал её потолок, и разбор
         * закончился на 7 388 байтах (11 % предела). Без своей строки она могла бы снова дорасти до общего
         * потолка, и никто бы этого не заметил.
         *
         * Итоговое число (РК9) — [JIT_LIMIT]: метод длиннее на ПК не переводится в машинный код, а `App`
         * исполняется при каждой перерисовке корня. Запас — около шестисот байт: строки новых тем, по строке
         * на тему. Число приёмки плана было мягче — не выше 13 000. Дошло до потолка — выносить код из
         * `App`, а не поднимать число.
         */
        val OWN = mapOf(
            "io/tima/shared/RootKt.App" to JIT_LIMIT,
        )

        /**
         * Потолок на самый длинный список параметров, ячеек.
         *
         * На начало разбора — 192: содержимое окон брало из `App` около 190 переменных. После разбора
         * самый длинный список в файлах корня — 59 ячеек (каркас `Frame`), во всём клиенте — 85 (`ChatScreen`).
         * Итоговое число (РК9) — число приёмки части 1 ПЛАН-(РК): не больше 100.
         */
        const val SLOTS_CEILING = 100

        /** На сколько ячеек самый длинный список может стать короче потолка, прежде чем потолок обязан опуститься. */
        const val SLOTS_SLACK = 20
    }
}
