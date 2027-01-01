package io.tima.core.database

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Две транзакции двух потоков на настоящем файле базы (отчёт YDUU, 2027-01-01): сверка книги прочитала, другой поток
 * собрался записать группы — и запись сверки падала с `SQLITE_BUSY` сразу, закрывая приложение.
 *
 * Только с файлом: у базы в памяти соединение одно на всех, и спорить там некому.
 */
class ImmediateDriverTest {

    private val files = mutableListOf<File>()

    private fun newFile(): File = File.createTempFile("tima-immediate", ".db").also { it.delete(); files += it }

    @AfterTest
    fun remove() {
        files.forEach { it.delete() }
    }

    @Test
    fun прочитал_и_записал_пока_другой_поток_тоже_пишет() {
        val db = desktopDatabase(newFile())
        db.settingsQueries.put("книга", "до")
        val read = CountDownLatch(1)
        var other: Throwable? = null

        val second = thread {
            read.await(5, TimeUnit.SECONDS)
            other = runCatching { db.transaction { db.settingsQueries.put("группы", "записаны") } }.exceptionOrNull()
        }
        val first = runCatching {
            db.transaction {
                assertEquals("до", db.settingsQueries.read("книга").executeAsOne())
                read.countDown()
                // Второй поток за это время доходит до конца своей транзакции и ждёт, пока кончится чтение.
                Thread.sleep(400)
                db.settingsQueries.update("после", "книга")
            }
        }.exceptionOrNull()
        second.join(15_000)

        assertNull(first, "прочитал и не смог записать — приложение закрылось бы само")
        assertNull(other, "второй поток не дождался своей очереди")
        assertEquals("после", db.settingsQueries.read("книга").executeAsOne())
        assertEquals("записаны", db.settingsQueries.read("группы").executeAsOne())
    }

    /** Много потоков, каждый «прочитал — прибавил — записал»: ни отказа, ни потерянной записи. */
    @Test
    fun восемь_потоков_считают_вместе_и_ничего_не_теряют() {
        val db = desktopDatabase(newFile())
        db.settingsQueries.put("счёт", "0")
        val failures = java.util.Collections.synchronizedList(mutableListOf<Throwable>())

        (1..8).map {
            thread {
                repeat(10) {
                    runCatching {
                        db.transaction {
                            val now = db.settingsQueries.read("счёт").executeAsOne().toInt()
                            db.settingsQueries.update((now + 1).toString(), "счёт")
                        }
                    }.onFailure { failures += it }
                }
            }
        }.forEach { it.join(30_000) }

        assertTrue(failures.isEmpty(), "транзакций отказало: ${failures.size}, первая — ${failures.firstOrNull()}")
        assertEquals("80", db.settingsQueries.read("счёт").executeAsOne())
    }

    @Test
    fun откат_и_вложенная_транзакция_работают_как_прежде() {
        val db = desktopDatabase(newFile())
        db.transaction {
            db.settingsQueries.put("снаружи", "есть")
            db.transaction { db.settingsQueries.put("внутри", "есть") }
        }
        db.transaction {
            db.settingsQueries.put("лишнее", "есть")
            rollback()
        }

        assertEquals("есть", db.settingsQueries.read("снаружи").executeAsOne())
        assertEquals("есть", db.settingsQueries.read("внутри").executeAsOne())
        assertNull(db.settingsQueries.read("лишнее").executeAsOneOrNull(), "откат не откатил")
    }

    /** Права записи не дождались — поток остаётся рабочим: следующая транзакция настоящая, а не вложенная в несуществующую. */
    @Test
    fun не_дождались_очереди_следующая_транзакция_настоящая() {
        val file = newFile()
        desktopDatabase(file)
        val url = "jdbc:sqlite:${file.absolutePath}?secure_delete=true&foreign_keys=true&busy_timeout=50"
        val db = TimaDatabaseFactory.open(ImmediateDriver(JdbcSqliteDriver(url)), createSchema = false)
        val held = CountDownLatch(1)
        val letGo = CountDownLatch(1)
        val holder = thread {
            db.transaction {
                held.countDown()
                letGo.await(5, TimeUnit.SECONDS)
            }
        }
        held.await(5, TimeUnit.SECONDS)
        val refused = runCatching { db.transaction { db.settingsQueries.put("рано", "есть") } }.exceptionOrNull()
        letGo.countDown()
        holder.join(5_000)

        assertTrue(refused?.message.orEmpty().contains("SQLITE_BUSY"), "ожидался отказ по занятости, получено: $refused")
        db.transaction { db.settingsQueries.put("позже", "есть") }
        var seen: String? = null
        thread { seen = db.settingsQueries.read("позже").executeAsOneOrNull() }.join(5_000)
        assertEquals("есть", seen, "запись осталась в транзакции, которой нет")
    }
}
