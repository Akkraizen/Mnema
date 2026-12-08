package dev.akkraizen.mnema.core.crypto

import dev.akkraizen.mnema.core.common.SecretBytes

class P256KeyPair(val privateKey: SecretBytes, val publicKey: ByteArray) : AutoCloseable {
    fun wipe() = privateKey.wipe()

    override fun close() = wipe()

    override fun toString(): String = "P256KeyPair(***)"

    companion object {
        const val PRIVATE_KEY_SIZE = 32
        const val PUBLIC_KEY_SIZE = 65
        const val SIGNATURE_SIZE = 64
    }
}
