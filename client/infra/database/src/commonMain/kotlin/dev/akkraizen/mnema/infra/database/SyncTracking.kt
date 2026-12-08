package dev.akkraizen.mnema.infra.database

import dev.akkraizen.mnema.core.crypto.RecordId
import dev.akkraizen.mnema.core.crypto.RecordKind

internal class SyncTracking(database: MnemaDatabase) {
    private val rows = database.syncRecordQueries
    private val state = database.syncStateQueries

    fun markChanged(id: RecordId, kind: RecordKind) {
        val bytes = id.toByteArray()
        val revision = rows.selectSyncRecord(bytes).executeAsOneOrNull()?.server_revision ?: 0
        rows.replaceSyncRecord(bytes, kind.code.toLong(), revision, DIRTY, ALIVE)
    }

    fun markDeleted(id: RecordId, kind: RecordKind?) {
        val bytes = id.toByteArray()
        val existing = rows.selectSyncRecord(bytes).executeAsOneOrNull()
        val revision = existing?.server_revision ?: 0
        val knownKind = kind?.code?.toLong() ?: existing?.kind
        if (revision == 0L || knownKind == null) {
            rows.deleteSyncRecord(bytes)
        } else {
            rows.replaceSyncRecord(bytes, knownKind, revision, DIRTY, DELETED)
        }
    }

    fun markHeaderDirty() {
        val current = state.selectSyncState().executeAsOneOrNull()
        state.replaceSyncState(current?.revision ?: 0, current?.header_revision ?: 0, DIRTY)
    }

    companion object {
        const val DIRTY = 1L
        const val CLEAN = 0L
        const val ALIVE = 0L
        const val DELETED = 1L
    }
}
