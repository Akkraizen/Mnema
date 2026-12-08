package dev.akkraizen.mnema.server.vault.data

import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.flywaydb.core.Flyway
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import java.sql.Connection
import javax.sql.DataSource

class VaultDatabase private constructor(private val dataSource: HikariDataSource) : AutoCloseable {
    private val database = Database.connect(dataSource as DataSource)

    internal suspend fun <T> transact(block: JdbcTransaction.() -> T): T = withContext(Dispatchers.IO) {
        transaction(database, transactionIsolation = Connection.TRANSACTION_READ_COMMITTED) { block() }
    }

    override fun close() = dataSource.close()

    companion object {
        fun connect(url: String, user: String, password: String, maxPoolSize: Int = 8): VaultDatabase {
            val config = HikariConfig().apply {
                jdbcUrl = url
                username = user
                this.password = password
                maximumPoolSize = maxPoolSize
                isAutoCommit = false
            }
            val dataSource = HikariDataSource(config)
            Flyway.configure().dataSource(dataSource).load().migrate()
            return VaultDatabase(dataSource)
        }
    }
}
