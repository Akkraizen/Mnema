package dev.akkraizen.mnema.core.crypto

class RecoveryKey private constructor(internal val key: SymmetricKey) : AutoCloseable {
    fun format(): CharArray = RecoveryKeyFormat.encode(key)

    fun wipe() = key.wipe()

    override fun close() = wipe()

    override fun toString(): String = "RecoveryKey(***)"

    companion object {
        fun generate(crypto: Crypto): RecoveryKey = RecoveryKey(crypto.generateKey())

        fun parse(input: CharArray): RecoveryKey = RecoveryKey(RecoveryKeyFormat.decode(input))
    }
}
