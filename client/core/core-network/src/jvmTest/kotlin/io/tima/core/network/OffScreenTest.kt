package io.tima.core.network

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.runBlocking
import java.io.File
import java.util.concurrent.Executors
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Запросы не исполняются на потоке окна (беда 2026-12-31 «запуск Redmi шесть секунд»). */
class OffScreenTest {

    private val seen = mutableListOf<String>()
    private val client = HttpClient(
        MockEngine {
            respond("""{"a":1}""", HttpStatusCode.OK)
        },
    ) { timaDefaults() }

    /** Имя потока, на котором строится запрос и откуда потом продолжает тот, кто спрашивал. */
    private fun ask(thread: String) = Executors.newSingleThreadExecutor { Thread(it, thread) }.let { pool ->
        try {
            runBlocking(pool.asCoroutineDispatcher()) {
                val response = client.get("https://x.test/api/v1/me") { seen += Thread.currentThread().name }
                assertEquals("1", response.jsonBody()?.str("a"))
                seen += Thread.currentThread().name
            }
        } finally {
            pool.shutdown()
        }
    }

    @Test
    fun с_потока_окна_запрос_уходит_на_фоновый_а_ответ_возвращается_на_него() {
        ask("AWT-EventQueue-0")
        assertTrue(seen[0].startsWith("DefaultDispatcher"), "запрос строился на «${seen[0]}»")
        assertTrue(seen[1].startsWith("AWT-EventQueue-0"), "продолжение на «${seen[1]}»")
    }

    @Test
    fun с_фонового_потока_лишнего_перехода_нет() {
        ask("работа")
        assertTrue(seen[0].startsWith("работа"), "запрос строился на «${seen[0]}»")
    }

    /** Импорт из Ktor перекрыл бы наши `get` и `post` молча: собралось бы, а запрос вернулся бы на поток окна. */
    @Test
    fun ручки_не_берут_запрос_прямо_у_Ktor() {
        val sources = File("src/commonMain/kotlin/io/tima/core/network")
        assertTrue(sources.isDirectory, "не найден каталог ${sources.absolutePath}")
        val direct = Regex("""import io\.ktor\.client\.request\.(get|post|put|patch|delete|request|\*)\s*$""", RegexOption.MULTILINE)
        val wrong = sources.walk().filter { it.extension == "kt" && direct.containsMatchIn(it.readText()) }.map { it.name }.toList()
        assertEquals(emptyList(), wrong, "запросы берутся из OffScreen.kt — без импорта из Ktor")
    }
}
