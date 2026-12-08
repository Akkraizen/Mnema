package dev.akkraizen.mnema.server.vault.data

import dev.akkraizen.mnema.server.vault.domain.PullResult
import dev.akkraizen.mnema.server.vault.domain.PushResult
import dev.akkraizen.mnema.server.vault.domain.RecordRepository
import dev.akkraizen.mnema.server.vault.domain.RecordWrite
import dev.akkraizen.mnema.server.vault.domain.StoredRecord
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.greater
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.core.less
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.update

class ExposedRecordRepository(private val database: VaultDatabase) : RecordRepository {
    override suspend fun pull(since: Long, limit: Int): PullResult = database.transact {
        val account = AccountTable.selectAll().singleOrNull()
        val current = account?.get(AccountTable.revision) ?: 0
        val purged = account?.get(AccountTable.purgedThrough) ?: 0
        val complete = since in 1 until purged
        val query = if (complete) {
            RecordTable.selectAll().where { RecordTable.deleted eq false }
        } else {
            RecordTable.selectAll().where { RecordTable.revision greater since }
        }
        val rows = query.orderBy(RecordTable.revision to SortOrder.ASC).let { if (complete) it else it.limit(limit) }.map { it.toRecord() }
        val revision = if (complete || rows.size < limit) current else rows.last().revision
        PullResult(rows, revision, complete)
    }

    override suspend fun push(writes: List<RecordWrite>, nowMillis: Long): PushResult = database.transact {
        val account = AccountTable.selectAll().forUpdate().single()
        var revision = account[AccountTable.revision]
        val stored = existing(writes.map { it.id })
        val applied = linkedMapOf<String, Long>()
        val conflicts = mutableListOf<StoredRecord>()
        for (write in writes) {
            val current = stored[write.id]
            if (write.conflictsWith(current)) {
                current?.let(conflicts::add)
                continue
            }
            revision += 1
            store(write, revision, nowMillis, exists = current != null)
            applied[write.id] = revision
        }
        AccountTable.update({ AccountTable.id eq ExposedAccountRepository.SINGLE_ROW }) { it[AccountTable.revision] = revision }
        PushResult(applied, conflicts, revision)
    }

    override suspend fun purgeTombstones(olderThanMillis: Long): Int = database.transact {
        val account = AccountTable.selectAll().forUpdate().singleOrNull() ?: return@transact 0
        val condition = (RecordTable.deleted eq true) and (RecordTable.updatedAt less olderThanMillis)
        val highest = RecordTable.selectAll().where { condition }.maxOfOrNull { it[RecordTable.revision] } ?: return@transact 0
        val removed = RecordTable.deleteWhere { condition }
        if (highest > account[AccountTable.purgedThrough]) {
            AccountTable.update({ AccountTable.id eq ExposedAccountRepository.SINGLE_ROW }) { it[purgedThrough] = highest }
        }
        removed
    }

    private fun JdbcTransaction.existing(ids: List<String>): Map<String, StoredRecord> =
        if (ids.isEmpty()) emptyMap() else RecordTable.selectAll().where { RecordTable.id inList ids }.forUpdate().associate { it[RecordTable.id] to it.toRecord() }

    private fun JdbcTransaction.store(write: RecordWrite, revision: Long, nowMillis: Long, exists: Boolean) {
        if (exists) {
            RecordTable.update({ RecordTable.id eq write.id }) {
                it[version] = write.version
                it[RecordTable.revision] = revision
                it[deleted] = write.deleted
                it[payload] = write.payload
                it[updatedAt] = nowMillis
            }
        } else {
            RecordTable.insert {
                it[id] = write.id
                it[kind] = write.kind
                it[version] = write.version
                it[RecordTable.revision] = revision
                it[deleted] = write.deleted
                it[payload] = write.payload
                it[updatedAt] = nowMillis
            }
        }
    }

    private fun ResultRow.toRecord() = StoredRecord(
        id = this[RecordTable.id],
        kind = this[RecordTable.kind],
        version = this[RecordTable.version],
        revision = this[RecordTable.revision],
        deleted = this[RecordTable.deleted],
        payload = this[RecordTable.payload],
    )
}
