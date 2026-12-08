package dev.akkraizen.mnema.infra.database

import dev.akkraizen.mnema.core.crypto.RecordId
import dev.akkraizen.mnema.core.crypto.RecordKind
import dev.akkraizen.mnema.core.sync.PendingRecord
import dev.akkraizen.mnema.core.sync.SyncCursor
import dev.akkraizen.mnema.core.sync.SyncStore
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext

class DatabaseSyncStore(
    private val database: MnemaDatabase,
    private val dispatcher: CoroutineDispatcher,
) : SyncStore {
    private val rows = database.syncRecordQueries
    private val state = database.syncStateQueries
    private val headers = database.vaultHeaderRowQueries

    override suspend fun cursor(): SyncCursor = withContext(dispatcher) {
        state.selectSyncState().executeAsOneOrNull()?.let {
            SyncCursor(it.revision, it.header_revision, it.header_dirty == SyncTracking.DIRTY)
        } ?: SyncCursor()
    }

    override suspend fun saveCursor(cursor: SyncCursor) {
        withContext(dispatcher) {
            state.replaceSyncState(cursor.revision, cursor.headerRevision, if (cursor.headerDirty) SyncTracking.DIRTY else SyncTracking.CLEAN)
        }
    }

    override suspend fun pending(): List<PendingRecord> = withContext(dispatcher) {
        rows.selectDirty().executeAsList().map {
            PendingRecord(RecordId.fromBytes(it.id), RecordKind.fromCode(it.kind.toInt()), it.server_revision, it.deleted == SyncTracking.DELETED)
        }
    }

    override suspend fun serverRevision(id: RecordId): Long = withContext(dispatcher) {
        rows.selectSyncRecord(id.toByteArray()).executeAsOneOrNull()?.server_revision ?: 0
    }

    override suspend fun markSynced(id: RecordId, revision: Long) {
        withContext(dispatcher) {
            database.transaction {
                val bytes = id.toByteArray()
                val existing = rows.selectSyncRecord(bytes).executeAsOneOrNull()
                val kind = database.encryptedRecordRowQueries.selectKind(bytes).executeAsOneOrNull()
                if (existing?.deleted == SyncTracking.DELETED || kind == null) {
                    rows.deleteSyncRecord(bytes)
                } else {
                    rows.replaceSyncRecord(bytes, kind, revision, SyncTracking.CLEAN, SyncTracking.ALIVE)
                }
            }
        }
    }

    override suspend fun forget(id: RecordId) {
        withContext(dispatcher) { rows.deleteSyncRecord(id.toByteArray()) }
    }

    override suspend fun reset() {
        withContext(dispatcher) {
            database.transaction {
                rows.deleteAllSyncRecords()
                rows.markAllRecordsDirty()
                val dirty = if (headers.selectHeader().executeAsOneOrNull() != null) SyncTracking.DIRTY else SyncTracking.CLEAN
                state.replaceSyncState(0, 0, dirty)
            }
        }
    }
}
