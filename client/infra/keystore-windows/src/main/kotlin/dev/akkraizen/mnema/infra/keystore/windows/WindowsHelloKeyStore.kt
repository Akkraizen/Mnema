package dev.akkraizen.mnema.infra.keystore.windows

import dev.akkraizen.mnema.core.common.SecretBytes
import dev.akkraizen.mnema.core.crypto.Crypto
import dev.akkraizen.mnema.core.crypto.CryptoException
import dev.akkraizen.mnema.core.crypto.CryptoSizes
import dev.akkraizen.mnema.core.crypto.SymmetricKey
import dev.akkraizen.mnema.core.vault.DeviceKeyException
import dev.akkraizen.mnema.core.vault.DeviceKeyStore

class WindowsHelloKeyStore(private val crypto: Crypto, private val hello: WindowsHello) : DeviceKeyStore {
    override suspend fun isAvailable(): Boolean = hello.isAvailable()

    override suspend fun seal(secret: SecretBytes): ByteArray {
        hello.createCredential()
        val challenge = crypto.randomBytes(CHALLENGE_BYTES)
        val sealed = wrappingKey(challenge).use { key -> crypto.encrypt(key, secret, ASSOCIATED_DATA) }
        return byteArrayOf(FORMAT_VERSION) + challenge + sealed
    }

    override suspend fun open(sealed: ByteArray): SecretBytes {
        if (sealed.size < HEADER_BYTES + CryptoSizes.SEALED_OVERHEAD || sealed[0] != FORMAT_VERSION) throw DeviceKeyException.Invalidated()
        val challenge = sealed.copyOfRange(1, HEADER_BYTES)
        val body = sealed.copyOfRange(HEADER_BYTES, sealed.size)
        return wrappingKey(challenge).use { key ->
            try {
                crypto.decrypt(key, body, ASSOCIATED_DATA)
            } catch (error: CryptoException.AuthenticationFailed) {
                throw DeviceKeyException.Invalidated()
            }
        }
    }

    override suspend fun delete() = hello.deleteCredential()

    private suspend fun wrappingKey(challenge: ByteArray): SymmetricKey = hello.sign(challenge).use { signature ->
        val input = signature.read { bytes -> DOMAIN + bytes }
        SecretBytes.takeOwnership(input).use { SymmetricKey.takeOwnership(crypto.hash(it, CryptoSizes.KEY)) }
    }

    override fun toString(): String = "WindowsHelloKeyStore"

    private companion object {
        const val FORMAT_VERSION: Byte = 1
        const val CHALLENGE_BYTES = 32
        const val HEADER_BYTES = 1 + CHALLENGE_BYTES
        val DOMAIN = "mnema-windows-hello-v1".encodeToByteArray()
        val ASSOCIATED_DATA = "mnema-device-unlock-v1".encodeToByteArray()
    }
}
