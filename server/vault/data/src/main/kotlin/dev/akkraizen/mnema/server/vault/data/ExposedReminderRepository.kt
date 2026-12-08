package dev.akkraizen.mnema.server.vault.data

import dev.akkraizen.mnema.server.vault.domain.ReminderRepository
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.isNotNull
import org.jetbrains.exposed.v1.core.isNull
import org.jetbrains.exposed.v1.core.less
import org.jetbrains.exposed.v1.core.lessEq
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.update

class ExposedReminderRepository(private val database: VaultDatabase) : ReminderRepository {
    override suspend fun ids(): List<String> = database.transact { ReminderTable.selectAll().map { it[ReminderTable.id] } }

    override suspend fun put(id: String, dueAtMillis: Long) {
        database.transact {
            val updated = ReminderTable.update({ ReminderTable.id eq id }) {
                it[dueAt] = dueAtMillis
                it[sentAt] = null
            }
            if (updated == 0) {
                ReminderTable.insert {
                    it[ReminderTable.id] = id
                    it[dueAt] = dueAtMillis
                    it[sentAt] = null
                }
            }
        }
    }

    override suspend fun delete(id: String): Boolean = database.transact { ReminderTable.deleteWhere { ReminderTable.id eq id } > 0 }

    override suspend fun due(nowMillis: Long): List<String> = database.transact {
        ReminderTable.selectAll().where { (ReminderTable.dueAt lessEq nowMillis) and ReminderTable.sentAt.isNull() }.map { it[ReminderTable.id] }
    }

    override suspend fun markSent(id: String) {
        database.transact { ReminderTable.update({ ReminderTable.id eq id }) { it[sentAt] = System.currentTimeMillis() } }
    }

    override suspend fun purgeSent(beforeMillis: Long): Int = database.transact {
        ReminderTable.deleteWhere { ReminderTable.sentAt.isNotNull() and (ReminderTable.dueAt less beforeMillis) }
    }
}
