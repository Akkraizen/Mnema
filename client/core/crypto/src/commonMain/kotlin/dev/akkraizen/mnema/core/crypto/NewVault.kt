package dev.akkraizen.mnema.core.crypto

class NewVault(
    val header: VaultHeader,
    val vaultKey: SymmetricKey,
    val recoveryKey: RecoveryKey,
    val authKey: SymmetricKey,
) : AutoCloseable {
    fun wipe() {
        vaultKey.wipe()
        recoveryKey.wipe()
        authKey.wipe()
    }

    override fun close() = wipe()

    override fun toString(): String = "NewVault(header=$header)"
}
