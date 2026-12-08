package dev.akkraizen.mnema.core.sync

import dev.akkraizen.mnema.core.common.SecretBytes

class RemoteSecondFactor(val secret: SecretBytes, val algorithm: String, val digits: Int, val periodSeconds: Int) : AutoCloseable {
    override fun close() = secret.wipe()

    override fun toString(): String = "RemoteSecondFactor(algorithm=$algorithm, digits=$digits, periodSeconds=$periodSeconds)"
}
