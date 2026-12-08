package dev.akkraizen.mnema.core.crypto

import dev.akkraizen.mnema.core.common.SecretBytes

class SymmetricKey private constructor(internal val material: SecretBytes) : AutoCloseable {
    val isWiped: Boolean
        get() = material.isWiped

    fun <T> read(block: (ByteArray) -> T): T = material.read(block)

    fun copy(): SymmetricKey = SymmetricKey(material.copy())

    fun wipe() = material.wipe()

    override fun close() = wipe()

    override fun toString(): String = "SymmetricKey(***)"

    companion object {
        fun takeOwnership(material: SecretBytes): SymmetricKey {
            if (material.size != CryptoSizes.KEY) {
                material.wipe()
                throw IllegalArgumentException("A symmetric key must be ${CryptoSizes.KEY} bytes")
            }
            return SymmetricKey(material)
        }
    }
}
