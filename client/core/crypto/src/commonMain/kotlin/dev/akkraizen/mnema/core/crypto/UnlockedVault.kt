package dev.akkraizen.mnema.core.crypto

class UnlockedVault(val vaultKey: SymmetricKey, val authKey: SymmetricKey) : AutoCloseable {
    fun wipe() {
        vaultKey.wipe()
        authKey.wipe()
    }

    override fun close() = wipe()

    override fun toString(): String = "UnlockedVault(***)"
}
