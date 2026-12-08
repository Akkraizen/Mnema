package dev.akkraizen.mnema.core.testing

import dev.akkraizen.mnema.core.common.SecretBytes
import dev.akkraizen.mnema.core.vault.DeviceKeyException
import dev.akkraizen.mnema.core.vault.DeviceKeyStore

class FakeDeviceKeyStore(var available: Boolean = true) : DeviceKeyStore {
    private val sealedSecrets = mutableMapOf<Int, ByteArray>()
    private var nextHandle = 0

    var nextOpen: DeviceKeyException? = null
    var deletions: Int = 0
        private set

    override suspend fun isAvailable(): Boolean = available

    override suspend fun seal(secret: SecretBytes): ByteArray {
        val handle = nextHandle++
        sealedSecrets[handle] = secret.read { it.copyOf() }
        return byteArrayOf(handle.toByte())
    }

    override suspend fun open(sealed: ByteArray): SecretBytes {
        nextOpen?.let {
            nextOpen = null
            throw it
        }
        val secret = sealedSecrets[sealed.single().toInt()] ?: throw DeviceKeyException.Invalidated()
        return SecretBytes.copyOf(secret)
    }

    override suspend fun delete() {
        deletions++
        sealedSecrets.clear()
    }
}
