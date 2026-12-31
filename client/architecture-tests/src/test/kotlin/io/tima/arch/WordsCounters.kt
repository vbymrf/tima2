package io.tima.arch

import java.io.File

/**
 * **Счёт словаря по тексту** (ПЛАН-(РК) РК23): сколько в нём надписей и сколько из них переведено
 * у языков, лежащих поверх английского.
 *
 * ── ЗАЧЕМ ────────────────────────────────────────────────────────────────────
 *
 * Словарь — общее место: новая надпись правит интерфейс группы и три базовых языка. Отчёт о хабах
 * показывал его размер грубо — «строк `val` и `fun` на одном отступе по всем файлам модуля», — и в
 * счёт попадали параметры `data class`, свойства `Language` и строки помощников. Здесь считаются
 * ровно надписи: члены интерфейсов групп и два собственных свойства корня — тег и имя языка.
 *
 * То же число даёт обход словаря рефлексией (`WordsDumpTest` в `core-words`), и тот тест их
 * сверяет: разойдутся — значит, интерфейс написан так, что счёт по тексту его не видит.
 *
 * ── РАСКЛАДКА, НА КОТОРУЮ СЧЁТ ОПИРАЕТСЯ ─────────────────────────────────────
 *
 * ```
 * words/
 *   Words.kt      корневой интерфейс и перечень языков: `Xx("xx", "…", { XxWords }, base = …)`
 *   groups/       по интерфейсу группы на файл
 *   <тег>/        по объекту группы на файл и корневой объект языка
 * ```
 *
 * Каталог языка называется его тегом. Язык без `base = true` лежит поверх английского: его объекты
 * объявлены делегированием и перекрывают только переведённое — строки `override` в объектах групп и
 * есть переведённые надписи.
 */
object WordsCounters {

    /** Язык из перечня: тег, базовый ли, и сколько надписей перекрыто в его каталоге. */
    data class LanguageRow(val tag: String, val base: Boolean, val translated: Int)

    /** Каталог словаря под корнем клиента. */
    fun wordsDir(clientRoot: File): File =
        File(clientRoot, "core/core-words/src/commonMain/kotlin/io/tima/core/words")

    /** Надписей в словаре; `-1` — раскладка не та, на которую рассчитан счёт. */
    fun labels(words: File): Int {
        val groups = File(words, "groups").listFiles { file -> file.extension == "kt" } ?: return -1
        val root = File(words, "Words.kt").takeIf { it.isFile } ?: return -1
        val own = membersOf(root.readLines(), "Words").count { OWN_LABEL.containsMatchIn(it) }
        return own + groups.sumOf { file -> interfacesOf(file.readLines()).sumOf { it.size } }
    }

    /** Языки в порядке перечня. Пусто — перечень не найден. */
    fun languages(words: File): List<LanguageRow> {
        val root = File(words, "Words.kt").takeIf { it.isFile } ?: return emptyList()
        return root.readLines().mapNotNull { line ->
            val tag = ENTRY.find(line)?.groupValues?.get(1) ?: return@mapNotNull null
            LanguageRow(tag, base = line.contains("base = true"), translated = translatedIn(File(words, tag)))
        }
    }

    /**
     * Перекрытых надписей в каталоге языка.
     *
     * Корневой объект языка не считается: его `override` — это тег, имя и ссылки на объекты групп, а не
     * надписи. Тег и имя переведены у любого языка по определению.
     */
    private fun translatedIn(folder: File): Int {
        val files = folder.listFiles { file -> file.extension == "kt" } ?: return 0
        return files
            .filterNot { file -> file.readLines().any { ROOT_OBJECT.containsMatchIn(it) } }
            .sumOf { file -> file.readLines().count { OVERRIDE.containsMatchIn(it) } }
    }

    /** Члены каждого интерфейса файла — строки объявлений `val` и `fun` на отступе члена. */
    private fun interfacesOf(lines: List<String>): List<List<String>> {
        val out = ArrayList<List<String>>()
        var at = 0
        while (at < lines.size) {
            val name = INTERFACE.find(lines[at])?.groupValues?.get(1)
            if (name != null) out += membersOf(lines, name)
            at++
        }
        return out
    }

    private fun membersOf(lines: List<String>, name: String): List<String> {
        val start = lines.indexOf("interface $name {")
        if (start < 0) return emptyList()
        val end = (start until lines.size).firstOrNull { lines[it] == "}" } ?: lines.size
        return lines.subList(start + 1, end).filter { MEMBER.containsMatchIn(it) }
    }

    private val INTERFACE = Regex("""^interface (\w+) \{$""")
    private val MEMBER = Regex("""^    (val|fun) """)

    /** Собственная надпись корня: строка, а не ссылка на группу. */
    private val OWN_LABEL = Regex("""^    val \w+: String$""")
    private val OVERRIDE = Regex("""^    override (val|fun) """)
    private val ROOT_OBJECT = Regex("""^(internal )?object \w+ : Words( by \w+)? \{$""")

    /** Запись перечня языков: `    Russian("ru", "Русский", { RussianWords }, base = true),`. */
    private val ENTRY = Regex("""^    [A-Z]\w+\("([a-z]{2,3})", """)
}
