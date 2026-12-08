package dev.akkraizen.mnema.core.vault

import dev.akkraizen.mnema.core.common.SecretBytes

interface DeviceKeyStore {
    suspend fun isAvailable(): Boolean

    suspend fun seal(secret: SecretBytes): ByteArray

    suspend fun open(sealed: ByteArray): SecretBytes

    suspend fun delete()
}
