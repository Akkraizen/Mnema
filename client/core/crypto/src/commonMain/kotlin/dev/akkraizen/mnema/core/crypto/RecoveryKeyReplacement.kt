package dev.akkraizen.mnema.core.crypto

class RecoveryKeyReplacement(val header: VaultHeader, val recoveryKey: RecoveryKey) : AutoCloseable {
    override fun close() = recoveryKey.wipe()

    override fun toString(): String = "RecoveryKeyReplacement(header=$header)"
}
