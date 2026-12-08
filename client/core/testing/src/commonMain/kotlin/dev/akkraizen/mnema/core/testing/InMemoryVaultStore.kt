package dev.akkraizen.mnema.core.testing

import dev.akkraizen.mnema.core.crypto.EncryptedRecord
import dev.akkraizen.mnema.core.crypto.RecordId
import dev.akkraizen.mnema.core.crypto.VaultHeader
import dev.akkraizen.mnema.core.sync.PendingRecord
import dev.akkraizen.mnema.core.sync.SyncCursor
import dev.akkraizen.mnema.core.sync.SyncStore
import dev.akkraizen.mnema.core.vault.SeenVersions
import dev.akkraizen.mnema.core.vault.VaultChange
import dev.akkraizen.mnema.core.vault.VaultStore

class InMemoryVaultStore : VaultStore, SyncStore {
    private var header: ByteArray? = null
    private val records = LinkedHashMap<RecordId, EncryptedRecord>()
    private var seen = SeenVersions.NONE
    private var deviceUnlock: ByteArray? = null
    private var localSecret: EncryptedRecord? = null
    private val tracked = LinkedHashMap<RecordId, PendingRecord>()
    private val dirty = mutableSetOf<RecordId>()
    private var cursor = SyncCursor()

    var commits: Int = 0
        private set

    var failNextCommit: Boolean = false

    override suspend fun loadHeader(): VaultHeader? = header?.let(VaultHeader::decode)

    override suspend fun loadRecords(): List<EncryptedRecord> = records.values.toList()

    override suspend fun seenVersions(): SeenVersions = seen

    override suspend fun commit(change: VaultChange) {
        if (failNextCommit) {
            failNextCommit = false
            throw IllegalStateException("Simulated storage failure")
        }
        commits++
        change.header?.let {
            header = it.encode()
            seen = seen.copy(
                passwordVersion = maxOf(seen.passwordVersion, it.passwordVersion),
                recoveryVersion = maxOf(seen.recoveryVersion, it.recoveryVersion),
            )
            if (!change.remote) cursor = cursor.copy(headerDirty = true)
        }
        val versions = seen.records.toMutableMap()
        change.upserts.forEach { record ->
            records[record.id] = record
            versions[record.id] = maxOf(versions[record.id] ?: 0, record.version)
            if (!change.remote) {
                tracked[record.id] = PendingRecord(record.id, record.kind, tracked[record.id]?.serverRevision ?: 0, deleted = false)
                dirty += record.id
            }
        }
        change.deletions.forEach { id ->
            val removed = records.remove(id)
            val existing = tracked[id]
            if (!change.remote) {
                val revision = existing?.serverRevision ?: 0
                val kind = removed?.kind ?: existing?.kind
                if (revision == 0L || kind == null) {
                    tracked.remove(id)
                    dirty -= id
                } else {
                    tracked[id] = PendingRecord(id, kind, revision, deleted = true)
                    dirty += id
                }
            }
        }
        seen = seen.copy(records = versions)
    }

    override suspend fun loadDeviceUnlock(): ByteArray? = deviceUnlock?.copyOf()

    override suspend fun saveDeviceUnlock(sealedVaultKey: ByteArray?) {
        deviceUnlock = sealedVaultKey?.copyOf()
    }

    override suspend fun loadLocalSecret(): EncryptedRecord? = localSecret

    override suspend fun saveLocalSecret(record: EncryptedRecord?) {
        localSecret = record
    }

    override suspend fun cursor(): SyncCursor = cursor

    override suspend fun saveCursor(cursor: SyncCursor) {
        this.cursor = cursor
    }

    override suspend fun pending(): List<PendingRecord> = dirty.mapNotNull { tracked[it] }

    override suspend fun serverRevision(id: RecordId): Long = tracked[id]?.serverRevision ?: 0

    override suspend fun markSynced(id: RecordId, revision: Long) {
        dirty -= id
        val current = tracked[id]
        val record = records[id]
        if (current?.deleted == true || record == null) tracked.remove(id) else tracked[id] = PendingRecord(id, record.kind, revision, deleted = false)
    }

    override suspend fun forget(id: RecordId) {
        dirty -= id
        tracked.remove(id)
    }

    override suspend fun reset() {
        tracked.clear()
        dirty.clear()
        records.values.forEach { record ->
            tracked[record.id] = PendingRecord(record.id, record.kind, 0, deleted = false)
            dirty += record.id
        }
        cursor = SyncCursor(headerDirty = header != null)
    }

    fun replaceRecordWithoutTracking(record: EncryptedRecord) {
        records[record.id] = record
    }

    fun rawRecord(id: RecordId): EncryptedRecord? = records[id]
}
