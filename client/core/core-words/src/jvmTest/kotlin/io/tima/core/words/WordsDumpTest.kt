package io.tima.core.words

import java.io.File
import java.lang.reflect.InvocationTargetException
import java.lang.reflect.Method
import java.lang.reflect.Modifier
import java.security.MessageDigest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * **Выгрузка словаря** (ПЛАН-(РК) РК20): все надписи каждого языка — одним текстовым файлом.
 *
 * ── ЗАЧЕМ ────────────────────────────────────────────────────────────────────
 *
 * Словарь перекладывают и будут перекладывать: группа — в свой файл, язык — в свой каталог,
 * новый язык — поверх английского. Перенос надписей обязан не менять ни одной из них, а глазами
 * две с половиной тысячи строк на трёх языках не сверить. Выгрузка сверяется побайтно: снял до
 * переноса, снял после, сравнил хеши.
 *
 * ── ЧТО В ФАЙЛЕ ──────────────────────────────────────────────────────────────
 *
 * Строка на значение: `группа.имя = "надпись"`. Надпись-функция вызывается на образцах —
 * `chat.thread(5) = "5 сообщений"`: числа от нуля до сотен ради форм числа, строки, оба значения
 * флага, все значения перечисления. У строки и у числа с вопросом пробуется и `null`.
 *
 * Обход идёт по **интерфейсам**, а не по классам словаря: что объект группы стал именованным
 * или переехал в другой файл, на выгрузку не влияет — на то она и нужна.
 *
 * ── ЧТО ПРОВЕРЯЕТСЯ ──────────────────────────────────────────────────────────
 *
 * Только устройство: у всех языков один и тот же набор строк выгрузки. Сами надписи тест не
 * замораживает — они меняются с каждой работой, и замороженный хеш пришлось бы править каждый раз.
 *
 * Файлы — `core-words/build/reports/words/<язык>.txt`, сводка с хешами — `summary.txt` там же.
 */
class WordsDumpTest {

    @Test
    fun выгрузка_пишется_и_набор_надписей_у_всех_языков_один() {
        val dumps = Language.entries.mapNotNull { language ->
            val words = language.words ?: return@mapNotNull null
            language.tag to Dump().also { it.walk(words, Words::class.java, "", 0) }
        }
        assertTrue(dumps.size >= 3, "языков со словарём меньше трёх: ${dumps.map { it.first }}")

        val folder = File("build/reports/words").apply { mkdirs() }
        val summary = StringBuilder()
        for ((tag, dump) in dumps) {
            val text = dump.lines.joinToString("\n", postfix = "\n")
            File(folder, "$tag.txt").writeText(text)
            summary.appendLine("$tag: надписей ${dump.labels}, строк ${dump.lines.size}, sha256 ${sha256(text)}")
        }
        File(folder, "summary.txt").writeText(summary.toString())
        println(summary)

        val (firstTag, first) = dumps.first()
        assertTrue(first.labels > 2000, "в словаре `$firstTag` найдено мало надписей (${first.labels}) — обход читает не то")
        val keys = first.lines.map(::keyOf)
        for ((tag, dump) in dumps.drop(1)) {
            assertEquals(first.labels, dump.labels, "у `$tag` другое число надписей, чем у `$firstTag`")
            val other = dump.lines.map(::keyOf)
            val at = keys.indices.firstOrNull { it >= other.size || keys[it] != other[it] }
            assertTrue(
                at == null && keys.size == other.size,
                "набор строк выгрузки у `$tag` расходится с `$firstTag`: " +
                    "строка ${at?.plus(1) ?: (keys.size + 1)} — `${at?.let { keys[it] }}` против `${at?.let { other.getOrNull(it) }}`",
            )
        }
    }

    /**
     * Пустая надпись — пропущенный перевод, который прошёл компилятор: имя есть, значения нет.
     *
     * `WordsTest` ловит это по срезу из сотни имён — весь словарь там руками не выписать. Здесь обход
     * видит все свойства до одного. Надписи-функции не проверяются: пустой ответ на незнакомый ключ законен.
     */
    @Test
    fun ни_одна_надпись_не_пуста() {
        for (language in Language.entries) {
            val words = language.words ?: continue
            val dump = Dump().also { it.walk(words, Words::class.java, "", 0) }
            val empty = dump.lines.filter { EMPTY.matches(it) }.map(::keyOf)
            assertTrue(empty.isEmpty(), "в словаре `${language.tag}` пустые надписи: $empty")
        }
    }

    /**
     * Счёт надписей по тексту и обход словаря дают одно число (ПЛАН-(РК) РК23).
     *
     * По тексту словарь считает отчёт о хабах (`WordsCounters` в `architecture-tests`): члены интерфейсов
     * групп и два собственных свойства корня. Здесь тот же счёт сверяется с тем, что видит рефлексия.
     * Разошлись — интерфейс написан так, что счёт по тексту его не видит (член не на своём отступе,
     * объявление в две строки), и число в отчёте перестало быть числом надписей.
     */
    @Test
    fun число_надписей_по_тексту_совпадает_с_обходом() {
        val words = File("src/commonMain/kotlin/io/tima/core/words")
        val groups = File(words, "groups").listFiles { file -> file.extension == "kt" }.orEmpty()
        assertTrue(groups.size >= 32, "интерфейсы групп не найдены в ${words.absolutePath}/groups")
        val own = membersOf(File(words, "Words.kt").readLines()).count { OWN_LABEL.matches(it) }
        val byText = own + groups.sumOf { membersOf(it.readLines()).size }

        val byWalk = Dump().also { it.walk(RussianWords, Words::class.java, "", 0) }.labels
        assertEquals(byWalk, byText, "надписей по тексту интерфейсов $byText, обход словаря видит $byWalk")
    }

    /** Члены интерфейсов файла: строки `val` и `fun` на отступе члена, от `interface X {` до закрывающей скобки. */
    private fun membersOf(lines: List<String>): List<String> {
        val out = ArrayList<String>()
        var inside = false
        for (line in lines) {
            when {
                INTERFACE.matches(line) -> inside = true
                inside && line == "}" -> inside = false
                inside && MEMBER.containsMatchIn(line) -> out += line
            }
        }
        return out
    }

    private fun keyOf(line: String): String = line.substringBefore(" = ")

    private fun sha256(text: String): String =
        MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }

    /** Обход одного языка: строки выгрузки и число надписей. */
    private class Dump {
        val lines = ArrayList<String>()
        var labels = 0

        fun walk(target: Any, type: Class<*>, path: String, depth: Int) {
            check(depth < 8) { "обход ушёл слишком глубоко на `$path` — группа ссылается сама на себя?" }
            val methods = type.methods
                .filter { !Modifier.isStatic(it.modifiers) && !it.isSynthetic && !it.isBridge && it.declaringClass != Any::class.java }
                .sortedWith(compareBy({ it.name }, { it.parameterTypes.joinToString(",") { p -> p.name } }))
            for (method in methods) {
                if (method.parameterCount == 0) {
                    val name = propertyName(method)
                    val value = call(method, target, emptyList()) ?: continue
                    val group = method.returnType.takeIf { it.isInterface && it.name.startsWith(PACKAGE) }
                    if (group != null && value !is Thrown && value !is Null) {
                        walk(value, group, "$path$name.", depth + 1)
                    } else {
                        labels++
                        lines += "$path$name = ${show(value)}"
                    }
                } else {
                    labels++
                    for (args in tuples(method)) {
                        val value = call(method, target, args) ?: continue
                        lines += "$path${method.name}(${args.joinToString(", ") { show(it ?: Null) }}) = ${show(value)}"
                    }
                }
            }
        }

        /** `getBack` — свойство `back`; остальное — функция без параметров, она так и пишется со скобками. */
        private fun propertyName(method: Method): String {
            val name = method.name
            return if (name.length > 3 && name.startsWith("get") && name[3].isUpperCase()) {
                name[3].lowercaseChar() + name.substring(4)
            } else {
                "$name()"
            }
        }

        /**
         * Вызов. `null` — строку писать не надо: образец `null` отдан параметру, который его не принимает.
         * Иное исключение — тоже ответ, он пишется именем класса: форма числа у месяца номер ноль и должна падать.
         */
        private fun call(method: Method, target: Any, args: List<Any?>): Any? = try {
            method.isAccessible = true
            method.invoke(target, *args.toTypedArray()) ?: Null
        } catch (e: InvocationTargetException) {
            val cause = e.targetException
            if (cause is NullPointerException && args.any { it == null }) null else Thrown(cause.javaClass.simpleName)
        }

        /** Наборы аргументов: у одного параметра образцов много, у нескольких — понемногу, иначе произведение огромно. */
        private fun tuples(method: Method): List<List<Any?>> {
            val alone = method.parameterCount == 1
            var out: List<List<Any?>> = listOf(emptyList())
            for (type in method.parameterTypes) {
                val samples = samplesOf(type, alone, method)
                out = out.flatMap { head -> samples.map { head + it } }
            }
            return out
        }

        private fun samplesOf(type: Class<*>, alone: Boolean, method: Method): List<Any?> = when {
            type == String::class.java -> (if (alone) STRINGS_ALONE else STRINGS_FEW) + null
            type == Int::class.javaPrimitiveType -> if (alone) INTS_ALONE else INTS_FEW
            type == Int::class.javaObjectType -> (if (alone) INTS_ALONE else INTS_FEW) + null
            type == Long::class.javaPrimitiveType -> if (alone) LONGS_ALONE else LONGS_FEW
            type == Long::class.javaObjectType -> (if (alone) LONGS_ALONE else LONGS_FEW) + null
            type == Boolean::class.javaPrimitiveType -> listOf(false, true)
            type == Boolean::class.javaObjectType -> listOf(false, true, null)
            type.isEnum -> type.enumConstants.toList() + null
            else -> error(
                "у `${method.declaringClass.simpleName}.${method.name}` параметр типа ${type.name} — образцов для него нет. " +
                    "Добавь их в WordsDumpTest.samplesOf: без образцов надпись в выгрузку не попадёт",
            )
        }

        private fun show(value: Any): String = when (value) {
            is Null -> "null"
            is Thrown -> "!${value.name}"
            is String -> quote(value)
            is Enum<*> -> value.name
            is Boolean, is Number -> value.toString()
            else -> quote(value.toString())
        }

        private fun quote(text: String): String =
            "\"" + text.replace("\\", "\\\\").replace("\n", "\\n").replace("\r", "\\r").replace("\t", "\\t") + "\""
    }

    private object Null

    private class Thrown(val name: String)

    private companion object {
        const val PACKAGE = "io.tima.core.words."

        val INTERFACE = Regex("""^interface \w+ \{$""")
        val MEMBER = Regex("""^    (val|fun) """)

        /** Собственная надпись корневого интерфейса: строка, а не ссылка на группу. */
        val OWN_LABEL = Regex("""^    val \w+: String$""")

        /** Строка выгрузки свойства (не функции) с пустым или пробельным значением. */
        val EMPTY = Regex("""^[\w.]+ = "\s*"$""")

        /** Строки одному параметру: пустая, имена, число словами и все коды отказа сервера — их переводит `trouble`. */
        val STRINGS_ALONE: List<String> =
            listOf("", "Анна", "Anna Smith", "42", "ok", "нет сети: timeout", "no_such_code") + ServerRefusals.ru.keys.sorted()

        val STRINGS_FEW: List<String> = listOf("", "Анна", "not_found")

        /** Числа одному параметру: подряд до 32 — месяцы, дни и все формы числа; дальше — границы сотен и тысяч. */
        val INTS_ALONE: List<Int> =
            (-1..32).toList() + listOf(45, 59, 60, 61, 99, 100, 101, 102, 104, 105, 111, 112, 121, 122, 125, 365, 1000, 1001, 2026, 100_000)

        val INTS_FEW: List<Int> = listOf(0, 1, 2, 5, 11, 12, 21, 100)

        /** Секунды, байты и время в миллисекундах. */
        val LONGS_ALONE: List<Long> = listOf(
            -1, 0, 1, 2, 5, 59, 60, 61, 119, 120, 3599, 3600, 3661, 86_399, 86_400, 90_061, 1_048_576, 1_073_741_824, 1_767_225_600_000,
        )

        val LONGS_FEW: List<Long> = listOf(0, 1, 61, 3661)
    }
}
