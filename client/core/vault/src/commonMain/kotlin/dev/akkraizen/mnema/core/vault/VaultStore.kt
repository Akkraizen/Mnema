package dev.akkraizen.mnema.core.vault

import dev.akkraizen.mnema.core.crypto.EncryptedRecord
import dev.akkraizen.mnema.core.crypto.VaultHeader

interface VaultStore {
    suspend fun loadHeader(): VaultHeader?

    suspend fun loadRecords(): List<EncryptedRecord>

    suspend fun seenVersions(): SeenVersions

    suspend fun commit(change: VaultChange)

    suspend fun loadDeviceUnlock(): ByteArray?

    suspend fun saveDeviceUnlock(sealedVaultKey: ByteArray?)

    suspend fun loadLocalSecret(): EncryptedRecord?

    suspend fun saveLocalSecret(record: EncryptedRecord?)
}
