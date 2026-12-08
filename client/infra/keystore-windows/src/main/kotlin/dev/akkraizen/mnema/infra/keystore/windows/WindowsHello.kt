package dev.akkraizen.mnema.infra.keystore.windows

import dev.akkraizen.mnema.core.common.SecretBytes

interface WindowsHello {
    suspend fun isAvailable(): Boolean

    suspend fun createCredential()

    suspend fun sign(challenge: ByteArray): SecretBytes

    suspend fun deleteCredential()
}
