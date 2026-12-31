package io.tima.app

import java.io.File

/**
 * Падения ПК вне Java — отчётом при следующем запуске (заказчик 2026-12-31, «2а»).
 *
 * ── ЗАЧЕМ ────────────────────────────────────────────────────────────────────────
 *
 * Падение в нативной библиотеке (видеокарта, звонки) убивает машину Java целиком: обработчик падений не зовётся,
 * журнал не дописывается, отчёта нет. Остаётся только файл `hs_err_pid<номер>.log` — его пишет сама машина Java в
 * рабочий каталог процесса, а если туда нельзя — во временный. Так с 2026-12-19 по 2026-12-31 ПК заказчика падал при
 * каждом запуске, и на стенд не пришло ничего ([беда](doc_mig/БЕДЫ/2026-12-31-пк-падает-при-запуске.md)).
 *
 * Теперь запуск, доживший до этого места, смотрит, не оставили ли таких файлов прошлые запуски, и кладёт **один** отчёт
 * в очередь отчётов: последнее падение подробно, прежние — строкой на каждое. Уходит он сам, как любой отчёт о падении.
 *
 * ── ЧТО БЕРЁТСЯ ИЗ ФАЙЛА ────────────────────────────────────────────────────────
 *
 * Только наши файлы — в командной строке `io.tima.app.MainKt`; во временном каталоге лежат и чужие. Из файла —
 * ошибка, место, версия, время от запуска, поток, имена потоков и кадры стека. **Не берутся** командная строка (в ней
 * путь с именем пользователя Windows), переменные окружения, регистры и карта памяти: для разбора они не нужны, а
 * обещание «наружу лишнее не уходит» действует и здесь.
 *
 * Сами файлы не трогаются — они нужны и тому, кто разбирает руками. Прочитанное помнит отметка времени в каталоге
 * данных: один и тот же файл второй раз отчётом не уйдёт.
 */
internal object NativeCrashes {

    /** Выжимка одного файла падения. */
    data class Crash(
        val error: String,
        val frame: String,
        val version: String,
        val time: String,
        val elapsed: String,
        val thread: String,
        val threads: String,
        val javaFrames: List<String>,
        val nativeFrames: List<String>,
    )

    /** Найденное за этот запуск: строка отчёта, выжимка и сколько падений. */
    data class Found(val text: String, val details: String, val count: Int, val newest: Crash)

    private const val PREFIX = "hs_err_pid"
    private const val OURS = "io.tima.app.MainKt"
    private const val MAX_FILE_BYTES = 4L * 1024 * 1024
    private const val FIRST_LOOK_MS = 30L * 24 * 60 * 60 * 1000
    private const val FRAMES = 14
    private const val LISTED = 20

    /** Потоки самой машины Java: в списке имён они только мешают увидеть наши. */
    private val JVM_THREADS = setOf(
        "Reference Handler", "Finalizer", "Signal Dispatcher", "Attach Listener", "Service Thread",
        "Monitor Deflation Thread", "Sweeper thread", "Common-Cleaner", "Notification Thread",
    )

    /** Разобрать текст файла падения. Не наш (нет `io.tima.app.MainKt` в командной строке) — `null`. */
    fun parse(text: String): Crash? {
        val lines = text.lines()
        val command = lines.firstOrNull { it.startsWith("Command Line:") } ?: return null
        if (OURS !in command) return null
        val error = lines.firstOrNull { it.startsWith("#  ") && " at pc=" in it }
            ?.removePrefix("#")?.trim()?.substringBefore(", pid=").orEmpty()
        val frameAt = lines.indexOfFirst { it.startsWith("# Problematic frame:") }
        val frame = lines.getOrNull(frameAt + 1)?.takeIf { frameAt >= 0 }?.removePrefix("#")?.trim().orEmpty()
        val version = Regex("""-Djpackage\.app-version=(\S+)""").find(command)?.groupValues?.get(1).orEmpty()
        val timeLine = lines.firstOrNull { it.startsWith("Time:") }.orEmpty()
        val time = Regex("""^Time: (\w{3} \w{3} +\d+ [\d:]+ \d{4})""").find(timeLine)?.groupValues?.get(1).orEmpty()
        val elapsed = Regex("""elapsed time: ([\d.]+) seconds""").find(timeLine)?.groupValues?.get(1).orEmpty()
        val current = lines.firstOrNull { it.startsWith("Current thread") }.orEmpty()
        val thread = Regex("""JavaThread "([^"]+)"""").find(current)?.groupValues?.get(1)
            ?: Regex("""Current thread \([^)]*\):\s+(\S+)""").find(current)?.groupValues?.get(1).orEmpty()
        return Crash(
            error = error,
            frame = frame,
            version = version,
            time = time,
            elapsed = elapsed,
            thread = thread,
            threads = threadNames(section(lines, "Java Threads:")),
            javaFrames = section(lines, "Java frames:").take(FRAMES),
            nativeFrames = section(lines, "Native frames:").take(FRAMES),
        )
    }

    /** Строки после заголовка до пустой строки. */
    private fun section(lines: List<String>, title: String): List<String> {
        val at = lines.indexOfFirst { it.startsWith(title) }
        if (at < 0) return emptyList()
        return lines.drop(at + 1).takeWhile { it.isNotBlank() }.map { it.trim().take(200) }
    }

    /** «main, AWT-EventQueue-0, tima-gl ×2»: одинаковые имена сложены — два одинаковых потока и есть находка. */
    private fun threadNames(lines: List<String>): String {
        val names = lines.mapNotNull { Regex("""JavaThread "([^"]+)"""").find(it)?.groupValues?.get(1) }
            .filter { it !in JVM_THREADS && !it.startsWith("C1 CompilerThread") && !it.startsWith("C2 CompilerThread") }
        return names.groupingBy { it }.eachCount().entries.joinToString(", ") { (name, n) -> if (n > 1) "$name ×$n" else name }
    }

    /** Отчёт: [newest] подробно, [earlier] — строкой на каждое, от нового к старому. */
    fun describe(newest: Crash, earlier: List<Crash>): Found {
        val total = earlier.size + 1
        val text = buildString {
            append("Приложение закрылось само, вне Java: ").append(newest.frame.ifBlank { newest.error })
            if (newest.version.isNotBlank()) append(" · версия ").append(newest.version)
            if (total > 1) append(" · раз ").append(total)
        }
        val details = buildString {
            appendLine("Падение вне Java (файл hs_err машины Java): ${newest.error}")
            appendLine("место: ${newest.frame}")
            appendLine("версия: ${newest.version} · когда: ${newest.time} · от запуска: ${newest.elapsed} с")
            appendLine("поток: ${newest.thread}")
            appendLine("потоки: ${newest.threads}")
            if (newest.javaFrames.isNotEmpty()) {
                appendLine("кадры Java:")
                newest.javaFrames.forEach { appendLine("  $it") }
            }
            if (newest.nativeFrames.isNotEmpty()) {
                appendLine("кадры вне Java:")
                newest.nativeFrames.forEach { appendLine("  $it") }
            }
            if (earlier.isNotEmpty()) {
                appendLine("прежние падения (${earlier.size}):")
                earlier.take(LISTED).forEach { appendLine("  ${it.time} · ${it.version} · ${it.frame} · ${it.thread}") }
                if (earlier.size > LISTED) appendLine("  и ещё ${earlier.size - LISTED}")
            }
        }
        return Found(text, details, total, newest)
    }

    /**
     * Свежие файлы падения из [dirs] — новее отметки в [seen] (нет отметки — за последние 30 дней). Отметка
     * передвигается на самый новый просмотренный файл, наш он или чужой: чужие незачем перечитывать при каждом
     * запуске. `null` — наших падений не было.
     */
    fun find(dirs: Collection<File>, seen: File, now: Long = System.currentTimeMillis()): Found? {
        val since = runCatching { seen.readText().trim().toLong() }.getOrNull() ?: (now - FIRST_LOOK_MS)
        val files = dirs.map { it.absoluteFile.normalize() }.distinct().flatMap { dir ->
            dir.listFiles { f -> f.isFile && f.name.startsWith(PREFIX) && f.name.endsWith(".log") }.orEmpty().toList()
        }.filter { it.lastModified() > since && it.length() in 1..MAX_FILE_BYTES }
        if (files.isEmpty()) return null
        val crashes = files.sortedByDescending { it.lastModified() }.mapNotNull { runCatching { parse(it.readText()) }.getOrNull() }
        val found = crashes.firstOrNull()?.let { describe(it, crashes.drop(1)) }
        // Отметка — после разбора: не записалась — в худшем случае тот же отчёт уйдёт ещё раз, но не потеряется.
        runCatching {
            seen.parentFile?.mkdirs()
            seen.writeText(files.maxOf { it.lastModified() }.toString())
        }
        return found
    }

    /**
     * Где искать: рабочий каталог (туда машина Java пишет файл), каталог программы (у ярлыка рабочий каталог —
     * он; там лежали файлы заказчика) и временный (туда, если в рабочий нельзя — у автозагрузки он системный).
     */
    fun places(): List<File> = listOfNotNull(
        System.getProperty("user.dir")?.let(::File),
        System.getProperty("jpackage.app-path")?.let { File(it).parentFile },
        System.getProperty("java.io.tmpdir")?.let(::File),
    )
}
