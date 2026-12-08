package dev.akkraizen.mnema.core.crypto

class KeyRotation(
    val header: VaultHeader,
    val previousVaultKey: SymmetricKey,
    val vaultKey: SymmetricKey,
    val recoveryKey: RecoveryKey,
    val authKey: SymmetricKey,
) : AutoCloseable {
    fun wipe() {
        previousVaultKey.wipe()
        vaultKey.wipe()
        recoveryKey.wipe()
        authKey.wipe()
    }

    override fun close() = wipe()

    override fun toString(): String = "KeyRotation(header=$header)"
}
