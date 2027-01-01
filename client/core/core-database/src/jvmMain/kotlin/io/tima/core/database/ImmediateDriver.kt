package io.tima.core.database

import app.cash.sqldelight.Query
import app.cash.sqldelight.driver.jdbc.ConnectionManager
import app.cash.sqldelight.driver.jdbc.JdbcDriver
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import java.sql.Connection

/**
 * Драйвер ПК, у которого транзакция занимает право записи **с начала**, а не с первой записи.
 *
 * ── ЗАЧЕМ (отчёты YDUU 2027-01-01; 9GP9, TY98, SG9S 2026-10) ────────────────
 *
 * SQLDelight начинает транзакцию словами `BEGIN TRANSACTION` — отложенной: блокировка берётся по мере надобности. На ПК у
 * каждого потока своё соединение, и транзакция «прочитал — потом записал» попадала в тупик: она держит чтение, другой
 * поток уже готов записать и ждёт, пока чтение кончится, а ей самой нужна запись. SQLite этот тупик видит и отвечает
 * `SQLITE_BUSY` **сразу**, `busy_timeout` в нём не участвует, — и приложение закрывалось само.
 *
 * `BEGIN IMMEDIATE` тупика не допускает: очередь — на входе в транзакцию, там ожидание действует. Так же начинает
 * транзакцию драйвер Android.
 *
 * Соединения, их время жизни и конец транзакции — от [inner], своего здесь только начало.
 */
internal class ImmediateDriver(private val inner: JdbcSqliteDriver) : JdbcDriver() {

    override fun Connection.beginTransaction() {
        try {
            prepareStatement("BEGIN IMMEDIATE TRANSACTION").use { it.execute() }
        } catch (e: Throwable) {
            // Право записи не дождались: библиотека уже записала транзакцию за потоком, а её нет. Не снять — всё,
            // что поток сделает дальше, считалось бы вложенным в неё.
            transaction = null
            throw e
        }
    }

    override fun Connection.endTransaction() = with(inner) { endTransaction() }

    override fun Connection.rollbackTransaction() = with(inner) { rollbackTransaction() }

    override var transaction: ConnectionManager.Transaction?
        get() = inner.transaction
        set(value) {
            inner.transaction = value
        }

    override fun getConnection(): Connection = inner.getConnection()

    override fun closeConnection(connection: Connection) = inner.closeConnection(connection)

    override fun addListener(vararg queryKeys: String, listener: Query.Listener) =
        inner.addListener(queryKeys = queryKeys, listener = listener)

    override fun removeListener(vararg queryKeys: String, listener: Query.Listener) =
        inner.removeListener(queryKeys = queryKeys, listener = listener)

    override fun notifyListeners(vararg queryKeys: String) = inner.notifyListeners(queryKeys = queryKeys)

    override fun close() = inner.close()
}
