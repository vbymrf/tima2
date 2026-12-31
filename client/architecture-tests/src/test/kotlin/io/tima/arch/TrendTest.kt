package io.tima.arch

import java.io.File
import kotlin.test.Test

/**
 * **Отчёт о росте хабов. Не падает никогда.**
 *
 * Числа ниже — размер общих мест, в которые упирается каждая новая функция:
 * маршруты сервера, методы общих receiver-ов, публичные свойства `Network`, размер
 * `Root.kt` и самой длинной функции `shared`, размер словаря.
 *
 * **Счётчик обязан мерить то, что растёт** (беда 2026-12-31-корень-упёрся-в-предел-метода).
 * По `Root.kt` здесь стояли одни строки `import` — а код корня обращается по полным именам,
 * и за семь недель, пока функция `App` выросла с 3870 строк до 6829 и упёрлась в предел
 * размера метода, число импортов почти не менялось. Счётчик свойств сети искал класс по
 * прежнему, кириллическому имени и показывал −1; словарь считался по одному `Words.kt`.
 * С ПЛАН-(РК) РК0 счётчики меряют сами размеры. Жёсткие пределы сторожит уже не этот
 * отчёт, а `MethodSizeTest` в `shared` — он падает.
 *
 * Словарь с РК23 считает `WordsCounters`: ровно надписи — члены интерфейсов групп и тег с
 * именем языка, — а по каждому языку поверх английского — сколько из них переведено.
 *
 * Словарь попал сюда с опозданием (Я-D): он вырос до самого свежего хаба проекта — новый
 * экран правит четыре файла в `core-words`, которых не касается ничья другая работа, — и
 * всё это время был невидим отчёту, заведённому считать ровно такое. Программа архитектурных изменений ставит целью «функция = файл»:
 * новый раздел добавляет свой файл, а эти счётчики не растут.
 *
 * Порог здесь намеренно не задан. Счётчик, который валит сборку, обходят
 * исключением; счётчик, который лежит в отчёте, обсуждают на ревью — и именно
 * обсуждение здесь и нужно: рост на единицу законен, рост на десять означает,
 * что шов снова обходят.
 *
 * Отчёт пишется в `client/architecture-tests/build/reports/trend.md`.
 */
class TrendTest {

    private val clientRoot = File(requireNotNull(System.getProperty("client.root")) {
        "не передан client.root — смотри build.gradle.kts этого модуля"
    })

    @Test
    fun отчёт_о_хабах() {
        val server = File(clientRoot.parentFile, "server")

        // Словарь считается по тексту своей раскладки — `WordsCounters` (ПЛАН-(РК) РК23).
        val words = WordsCounters.wordsDir(clientRoot)
        val labels = WordsCounters.labels(words)
        val overEnglish = WordsCounters.languages(words).filterNot { it.base }

        val lines = listOf(
            Counter(
                "Маршруты сервера",
                "`mux.HandleFunc` в server/internal/api/server.go",
                countInFile(File(server, "internal/api/server.go"), Regex("""mux\.HandleFunc""")),
            ),
            Counter(
                "Методы `Server`",
                "`func (s *Server)` в server/internal/api/*.go",
                countInCatalog(File(server, "internal/api"), "go", Regex("""^func \(s \*Server\)""")),
            ),
            Counter(
                "Методы `Store`",
                "`func (s *Store)` в server/internal/store/*.go",
                countInCatalog(File(server, "internal/store"), "go", Regex("""^func \(s \*Store\)""")),
            ),
            Counter(
                "Публичные `val` `Network`",
                "свойства класса Network в shared/Environment.kt",
                publicPropertyNetwork(),
            ),
            Counter(
                "Импорты `Root.kt`",
                "строки import — косвенный признак: рост корня в нём не виден",
                countInFile(root(), Regex("""^import """)),
            ),
            Counter(
                "Строк в `Root.kt`",
                "все строки файла",
                if (root().isFile) root().readLines().size else -1,
            ),
            Counter(
                "Самая длинная функция `shared`",
                "строк в самой длинной функции верхнего уровня production-файлов shared: ${longestFunction().first}",
                longestFunction().second,
            ),
            Counter(
                "Байт в самом большом методе",
                "из отчёта сторожа `MethodSizeTest` (shared/build/reports/method-size.md); -1 — сторож не запускался",
                biggestMethod(),
            ),
            Counter(
                "Чужих модулей видит `shared`",
                "различные io.tima.* модули в импортах production-файлов shared",
                spreadShared(),
            ),
            Counter(
                "Надписей в словаре",
                "члены интерфейсов групп (core-words, `groups/`) и тег с именем языка; то же число даёт " +
                    "обход словаря в `WordsDumpTest`",
                labels,
            ),
            Counter(
                "Групп в словаре",
                "свойства корневого интерфейса Words",
                groupsInDictionary(),
            ),
            Counter(
                "Классов `*Api` в core-network",
                "объявления class …Api",
                countInCatalog(
                    File(clientRoot, "core/core-network/src/commonMain"), "kt",
                    // Скобка обязательна: без неё в счёт попадал LinkApiTest —
                    // тестовый класс, к размеру поверхности отношения не имеющий.
                    Regex("""^(internal )?class [A-Za-z0-9_]+Api\("""),
                ),
            ),
            Counter(
                "Языков поверх английского",
                "записи `Language` без `base = true`: перекрывают переведённое, остальное отвечает по-английски",
                overEnglish.size,
            ),
        ) + overEnglish.map {
            Counter(
                "Переведено на `${it.tag}`",
                "строки `override` в объектах групп каталога языка — из $labels надписей",
                it.translated,
            )
        }

        val report = buildString {
            appendLine("# Хабы: сколько мест правит новая функция")
            appendLine()
            appendLine("Отчёт, а не проверка: тест не падает ни при каком значении.")
            appendLine("Рост любого числа при добавлении функции — предмет ревью.")
            appendLine()
            appendLine("| Счётчик | Как считается | Сейчас |")
            appendLine("|---|---|---:|")
            lines.forEach { appendLine("| ${it.name} | ${it.asValue} | ${it.howMany} |") }
        }

        val file = File(clientRoot, "architecture-tests/build/reports/trend.md")
        file.parentFile.mkdirs()
        file.writeText(report)
        println(report)
    }

    private data class Counter(val name: String, val asValue: String, val howMany: Int)

    /**
     * Сколько чужих модулей видит композиция.
     *
     * Растёт ровно тогда, когда новая функция врастает в общий контур вместо своего
     * модуля: каждый новый импорт из чужого пакета — это ещё одна связь, которую
     * потом придётся распутывать при разделении работы.
     */
    private fun spreadShared(): Int {
        val src = File(clientRoot, "shared/src")
        if (!src.isDirectory) return -1
        return src.listFiles().orEmpty()
            .filter { it.isDirectory && (it.name.endsWith("Main") || it.name == "jvmCommon") }
            .flatMap { setValue ->
                setValue.walkTopDown().filter { it.isFile && it.extension == "kt" }.toList()
            }
            .flatMap { file -> file.readLines() }
            .map { it.trim() }
            .filter { it.startsWith("import io.tima.") }
            .mapNotNull { line ->
                // io.tima.core.network.KeysApi → io.tima.core.network
                line.removePrefix("import ").split('.').take(4).joinToString(".")
            }
            .filter { !it.startsWith("io.tima.shared") }
            .distinct()
            .size
    }

    private fun root(): File =
        File(clientRoot, "shared/src/commonMain/kotlin/io/tima/shared/Root.kt")

    /**
     * Групп в корневом интерфейсе `Words` — считая только его собственные свойства.
     *
     * Без границ интерфейса счёт вышел бы вдвое больше: тип `…Words` носят и вложенные
     * свойства групп — семнадцать цветовых мест объявлены как `ColorSlotWords`.
     */
    private fun groupsInDictionary(): Int {
        val file = File(
            clientRoot,
            "core/core-words/src/commonMain/kotlin/io/tima/core/words/Words.kt",
        )
        if (!file.isFile) return -1
        var inside = false
        var count = 0
        for (line in file.readLines()) {
            if (line == "interface Words {") { inside = true; continue }
            if (!inside) continue
            if (line == "}") break
            if (Regex("""^    val \w+: \w+Words$""").containsMatchIn(line)) count++
        }
        return count
    }

    private fun countInFile(file: File, what: Regex): Int =
        if (!file.isFile) -1 else file.readLines().count { what.containsMatchIn(it.trim()) }

    private fun countInCatalog(catalog: File, extension: String, what: Regex): Int {
        if (!catalog.isDirectory) return -1
        return catalog.walkTopDown()
            .filter { it.isFile && it.extension == extension && !it.name.endsWith("_test.go") }
            .sumOf { file -> file.readLines().count { what.containsMatchIn(it) } }
    }

    /**
     * Самая длинная функция верхнего уровня в рабочем коде `shared`: имя и число строк.
     *
     * Считается по тексту: от строки с `fun` в первой колонке до закрывающей скобки в первой
     * колонке. Вложенные и методы классов не считаются — великанами в корне бывают именно
     * функции верхнего уровня: `App`, `Chat`.
     */
    private fun longestFunction(): Pair<String, Int> {
        val src = File(clientRoot, "shared/src")
        if (!src.isDirectory) return "нет каталога" to -1
        val start = Regex("""^(?:@\w+\s+)*(?:(?:private|internal|public|suspend|inline|actual)\s+)*fun\s+(?:<[^>]+>\s*)?(?:[\w.<>?, ]+\.)?(\w+)\s*\(""")
        var best = "нет функций" to 0
        src.listFiles().orEmpty()
            .filter { it.isDirectory && (it.name.endsWith("Main") || it.name == "jvmCommon") }
            .flatMap { set -> set.walkTopDown().filter { it.isFile && it.extension == "kt" }.toList() }
            .forEach { file ->
                val lines = file.readLines()
                var at = 0
                while (at < lines.size) {
                    val name = start.find(lines[at])?.groupValues?.get(1)
                    if (name == null) { at++; continue }
                    var end = at
                    while (end < lines.size && lines[end] != "}") end++
                    // Функция-выражение в одну строку закрывающей скобки не имеет — она не великан.
                    if (end < lines.size && end - at + 1 > best.second) best = "$name в ${file.name}" to end - at + 1
                    at++
                }
            }
        return best
    }

    /** Самый большой метод клиента в байтах — из отчёта `MethodSizeTest`; `-1` — отчёта нет. */
    private fun biggestMethod(): Int {
        val file = File(clientRoot, "shared/build/reports/method-size.md")
        if (!file.isFile) return -1
        return file.readLines()
            .firstNotNullOfOrNull { Regex("""самый большой метод, байт: (\d+)""").find(it)?.groupValues?.get(1) }
            ?.toIntOrNull() ?: -1
    }

    /**
     * Публичные свойства `Network` — и в конструкторе, и в теле класса.
     *
     * Считается по тексту: `val` без `private`, между `class Network(` и концом класса.
     * Это оценка, а не разбор синтаксиса, — для отчёта о росте её достаточно.
     */
    private fun publicPropertyNetwork(): Int {
        val file = File(clientRoot, "shared/src/commonMain/kotlin/io/tima/shared/Environment.kt")
        if (!file.isFile) return -1
        val text = file.readText()
        val start = text.indexOf("class Network(")
        if (start < 0) return -1
        var count = 0
        for (line in text.substring(start).lineSequence().drop(1)) {
            // Класс кончается закрывающей скобкой в первой колонке: дальше идут
            // соседние объявления файла, и их свойства к Сеть отношения не имеют.
            if (line == "}") break
            // Только собственные свойства класса: отступ ровно четыре пробела.
            // `val` внутри метода стоит глубже и хабом не является.
            // override val считается наравне с val: свойство остаётся публичным.
            // Разница в другом — теперь его объявляет ПОРТ, а не сам класс.
            if (!line.startsWith("    val ") && !line.startsWith("    override val ")) continue
            if (line.startsWith("    private") || line.startsWith("    internal")) continue
            count++
        }
        return count
    }
}
