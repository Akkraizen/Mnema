package dev.akkraizen.mnema.server.vault.domain

class SecondFactor(val secret: ByteArray, val enabled: Boolean, val lastUsedStep: Long) {
    override fun toString(): String = "SecondFactor(enabled=$enabled)"
}
