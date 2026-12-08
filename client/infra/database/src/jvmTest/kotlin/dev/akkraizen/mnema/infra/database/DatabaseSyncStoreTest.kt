package dev.akkraizen.mnema.infra.database

import dev.akkraizen.mnema.core.crypto.EncryptedRecord
import dev.akkraizen.mnema.core.crypto.RecordId
import dev.akkraizen.mnema.core.crypto.RecordKind
import dev.akkraizen.mnema.core.sync.SyncCursor
import dev.akkraizen.mnema.core.vault.VaultChange
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DatabaseSyncStoreTest {
    private val database = createJvmVaultDatabase(null)
    private val vault = DatabaseVaultStore(database, Dispatchers.Unconfined)
    private val sync = DatabaseSyncStore(database, Dispatchers.Unconfined)

    private fun record(id: RecordId, version: Long) = EncryptedRecord(RecordKind.ITEM, id, version, ByteArray(48) { version.toByte() })

    @Test
    fun `local changes are pending until synced and remote ones are not`() = runTest {
        val local = RecordId.fromBytes(ByteArray(16) { 1 })
        val remote = RecordId.fromBytes(ByteArray(16) { 2 })
        vault.commit(VaultChange(upserts = listOf(record(local, 1))))
        vault.commit(VaultChange(upserts = listOf(record(remote, 1)), remote = true))
        assertEquals(listOf(local), sync.pending().map { it.id })

        sync.markSynced(local, 7)
        assertTrue(sync.pending().isEmpty())
        assertEquals(7, sync.serverRevision(local))

        vault.commit(VaultChange(deletions = listOf(local)))
        val deletion = sync.pending().single()
        assertTrue(deletion.deleted)
        assertEquals(RecordKind.ITEM, deletion.kind)
        assertEquals(7, deletion.serverRevision)
        sync.markSynced(local, 8)
        assertTrue(sync.pending().isEmpty())
        assertEquals(0, sync.serverRevision(local))
    }

    @Test
    fun `a never synced record that is deleted leaves nothing to push`() = runTest {
        val id = RecordId.fromBytes(ByteArray(16) { 3 })
        vault.commit(VaultChange(upserts = listOf(record(id, 1))))
        vault.commit(VaultChange(deletions = listOf(id)))
        assertTrue(sync.pending().isEmpty())
    }

    @Test
    fun `reset marks everything for upload and the cursor survives`() = runTest {
        val id = RecordId.fromBytes(ByteArray(16) { 4 })
        vault.commit(VaultChange(upserts = listOf(record(id, 1)), remote = true))
        sync.reset()
        assertEquals(listOf(id), sync.pending().map { it.id })
        sync.saveCursor(SyncCursor(5, 2, headerDirty = true))
        assertEquals(SyncCursor(5, 2, headerDirty = true), sync.cursor())
    }

    @Test
    fun `the local secret is stored apart from synced records`() = runTest {
        assertNull(vault.loadLocalSecret())
        val secret = EncryptedRecord(RecordKind.WORKFLOW, RecordId.fromBytes(ByteArray(16) { 5 }), 2, ByteArray(48) { 9 })
        vault.saveLocalSecret(secret)
        assertContentEquals(secret.payload, vault.loadLocalSecret()?.payload)
        assertTrue(vault.loadRecords().isEmpty())
        assertTrue(sync.pending().isEmpty())
        vault.saveLocalSecret(null)
        assertNull(vault.loadLocalSecret())
    }
}
