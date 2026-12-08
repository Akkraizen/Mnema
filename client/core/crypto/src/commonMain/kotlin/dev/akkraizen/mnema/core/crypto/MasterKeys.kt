package dev.akkraizen.mnema.core.crypto

class MasterKeys(val wrapKey: SymmetricKey, val authKey: SymmetricKey) : AutoCloseable {
    fun wipe() {
        wrapKey.wipe()
        authKey.wipe()
    }

    override fun close() = wipe()

    override fun toString(): String = "MasterKeys(***)"
}
