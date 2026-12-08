package dev.akkraizen.mnema.core.crypto

import dev.akkraizen.mnema.core.common.SecretBytes

class RsaPrivateKey(val modulus: ByteArray, val privateExponent: SecretBytes) : AutoCloseable {
    fun wipe() = privateExponent.wipe()

    override fun close() = wipe()

    override fun toString(): String = "RsaPrivateKey(***)"
}
