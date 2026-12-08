package dev.akkraizen.mnema.core.crypto

class PasswordChange(val header: VaultHeader, val authKey: SymmetricKey) : AutoCloseable {
    override fun close() = authKey.wipe()

    override fun toString(): String = "PasswordChange(header=$header)"
}
