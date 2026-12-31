package io.tima.arch

import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Счёт словаря (ПЛАН-(РК) РК23) считает то, что обещает.
 *
 * Счётчик, который ни разу не проверяли, однажды уже показывал в отчёте о хабах не то: свойства сети
 * искались по прежнему имени класса, и строка семь недель стояла на −1. Поэтому здесь два доказательства:
 * образец словаря, на котором ответ известен, и настоящий словарь, у которого базовые языки по
 * определению переведены целиком.
 */
class WordsCountersTest {

    private val clientRoot = File(requireNotNull(System.getProperty("client.root")) {
        "не передан client.root — смотри build.gradle.kts этого модуля"
    })

    @Test
    fun на_образце_считаются_надписи_и_переведённое() {
        val words = Files.createTempDirectory("words-sample").toFile()
        try {
            write(
                words, "Words.kt",
                """
                |package io.tima.core.words
                |
                |interface Words {
                |    val tag: String
                |    val ownName: String
                |    val chat: ChatWords
                |}
                |
                |enum class Language(
                |    val tag: String,
                |    val ownName: String,
                |    private val dictionary: (() -> Words)?,
                |    val base: Boolean,
                |) {
                |    Russian("ru", "Русский", { RussianWords }, base = true),
                |    English("en", "English", { EnglishWords }, base = true),
                |    Probe("xx", "Probe", { XxWords }, base = false);
                |}
                """,
            )
            write(
                words, "groups/ChatWords.kt",
                """
                |package io.tima.core.words
                |
                |interface ChatWords {
                |    /** Пояснение надписью не считается. */
                |    val write: String
                |    val send: String
                |    fun thread(count: Int): String
                |}
                |
                |data class Shape(
                |    val name: String,
                |)
                """,
            )
            write(
                words, "xx/XxWords.kt",
                """
                |package io.tima.core.words
                |
                |object XxWords : Words by EnglishWords {
                |    override val tag = "xx"
                |    override val ownName = "Probe"
                |    override val chat: ChatWords = XxChatWords
                |}
                """,
            )
            write(
                words, "xx/XxChatWords.kt",
                """
                |package io.tima.core.words
                |
                |internal object XxChatWords : ChatWords by EnglishChatWords {
                |    override val write = "Rakstīt"
                |    override fun thread(count: Int) = "atbildes: ${'$'}count"
                |
                |    private fun helper() = 1
                |}
                """,
            )

            // Три надписи группы и две собственные у корня; параметр `Shape` и ссылка на группу — не надписи.
            assertEquals(5, WordsCounters.labels(words))
            val rows = WordsCounters.languages(words)
            assertEquals(listOf("ru", "en", "xx"), rows.map { it.tag })
            assertEquals(listOf(true, true, false), rows.map { it.base })
            // У пробного языка переведены две надписи из трёх; корневой объект языка в счёт не идёт.
            assertEquals(2, rows.single { it.tag == "xx" }.translated)
        } finally {
            words.deleteRecursively()
        }
    }

    @Test
    fun у_базового_языка_переведены_все_надписи() {
        val words = WordsCounters.wordsDir(clientRoot)
        val labels = WordsCounters.labels(words)
        assertTrue(labels > 2000, "надписей найдено мало ($labels) — раскладка словаря не та, на которую рассчитан счёт")

        val base = WordsCounters.languages(words).filter { it.base }
        assertEquals(listOf("ru", "en", "es"), base.map { it.tag })
        for (language in base) {
            // Тег и имя языка лежат в корневом объекте и в счёт объектов групп не входят.
            assertEquals(
                labels - ROOT_OWN, language.translated,
                "у базового языка `${language.tag}` счёт перекрытых надписей расходится с числом надписей — " +
                    "счёт по тексту не видит часть объявлений",
            )
        }
    }

    private fun write(root: File, path: String, text: String) {
        val file = File(root, path)
        file.parentFile.mkdirs()
        file.writeText(text.trimMargin().trim() + "\n")
    }

    private companion object {
        /** Собственные надписи корневого интерфейса: тег и имя языка. */
        const val ROOT_OWN = 2
    }
}
