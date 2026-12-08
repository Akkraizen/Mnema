package dev.akkraizen.mnema.core.sync

import dev.akkraizen.mnema.core.crypto.RecordId

interface SyncStore {
    suspend fun cursor(): SyncCursor

    suspend fun saveCursor(cursor: SyncCursor)

    suspend fun pending(): List<PendingRecord>

    suspend fun serverRevision(id: RecordId): Long

    suspend fun markSynced(id: RecordId, revision: Long)

    suspend fun forget(id: RecordId)

    suspend fun reset()
}
