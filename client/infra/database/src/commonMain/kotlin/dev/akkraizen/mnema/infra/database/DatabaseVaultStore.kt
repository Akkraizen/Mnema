package dev.akkraizen.mnema.infra.database

import dev.akkraizen.mnema.core.crypto.EncryptedRecord
import dev.akkraizen.mnema.core.crypto.RecordId
import dev.akkraizen.mnema.core.crypto.RecordKind
import dev.akkraizen.mnema.core.crypto.VaultHeader
import dev.akkraizen.mnema.core.vault.SeenVersions
import dev.akkraizen.mnema.core.vault.VaultChange
import dev.akkraizen.mnema.core.vault.VaultStore
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext

class DatabaseVaultStore(
    private val database: MnemaDatabase,
    private val dispatcher: CoroutineDispatcher,
) : VaultStore {
    private val headers = database.vaultHeaderRowQueries
    private val records = database.encryptedRecordRowQueries
    private val seen = database.seenVersionQueries
    private val deviceUnlock = database.deviceUnlockQueries
    private val localSecrets = database.localSecretQueries
    private val tracking = SyncTracking(database)

    override suspend fun loadHeader(): VaultHeader? = withContext(dispatcher) {
        headers.selectHeader().executeAsOneOrNull()?.let(VaultHeader::decode)
    }

    override suspend fun loadRecords(): List<EncryptedRecord> = withContext(dispatcher) {
        records.selectAll().executeAsList().map { row ->
            EncryptedRecord(RecordKind.fromCode(row.kind.toInt()), RecordId.fromBytes(row.id), row.version, row.payload)
        }
    }

    override suspend fun seenVersions(): SeenVersions = withContext(dispatcher) {
        val header = seen.selectHeaderVersions().executeAsOneOrNull()
        SeenVersions(
            records = seen.selectRecordVersions().executeAsList().associate { RecordId.fromBytes(it.id) to it.version },
            passwordVersion = header?.password_version ?: 0,
            recoveryVersion = header?.recovery_version ?: 0,
        )
    }

    override suspend fun commit(change: VaultChange) = withContext(dispatcher) {
        database.transaction {
            change.header?.let(::writeHeader)
            change.upserts.forEach(::writeRecord)
            if (!change.remote) {
                if (change.header != null) tracking.markHeaderDirty()
                change.upserts.forEach { tracking.markChanged(it.id, it.kind) }
                change.deletions.forEach { tracking.markDeleted(it, kindOf(it)) }
            }
            change.deletions.forEach { records.deleteRecord(it.toByteArray()) }
        }
    }

    override suspend fun loadDeviceUnlock(): ByteArray? = withContext(dispatcher) {
        deviceUnlock.selectSealedVaultKey().executeAsOneOrNull()
    }

    override suspend fun saveDeviceUnlock(sealedVaultKey: ByteArray?) {
        withContext(dispatcher) {
            if (sealedVaultKey == null) deviceUnlock.deleteSealedVaultKey() else deviceUnlock.replaceSealedVaultKey(sealedVaultKey)
        }
    }

    override suspend fun loadLocalSecret(): EncryptedRecord? = withContext(dispatcher) {
        localSecrets.selectLocalSecret().executeAsOneOrNull()?.let { row ->
            EncryptedRecord(RecordKind.fromCode(row.kind.toInt()), RecordId.fromBytes(row.id), row.version, row.payload)
        }
    }

    override suspend fun saveLocalSecret(record: EncryptedRecord?) {
        withContext(dispatcher) {
            if (record == null) {
                localSecrets.deleteLocalSecret()
            } else {
                localSecrets.replaceLocalSecret(record.id.toByteArray(), record.kind.code.toLong(), record.version, record.payload)
            }
        }
    }

    private fun kindOf(id: RecordId): RecordKind? =
        records.selectKind(id.toByteArray()).executeAsOneOrNull()?.let { RecordKind.fromCode(it.toInt()) }

    private fun writeHeader(header: VaultHeader) {
        headers.replaceHeader(header.encode())
        val current = seen.selectHeaderVersions().executeAsOneOrNull()
        seen.replaceHeaderVersions(
            password_version = maxOf(current?.password_version ?: 0, header.passwordVersion),
            recovery_version = maxOf(current?.recovery_version ?: 0, header.recoveryVersion),
        )
    }

    private fun writeRecord(record: EncryptedRecord) {
        val id = record.id.toByteArray()
        records.replaceRecord(id = id, kind = record.kind.code.toLong(), version = record.version, payload = record.payload)
        val highest = seen.selectRecordVersion(id).executeAsOneOrNull() ?: 0
        seen.replaceRecordVersion(id = id, version = maxOf(highest, record.version))
    }
}
