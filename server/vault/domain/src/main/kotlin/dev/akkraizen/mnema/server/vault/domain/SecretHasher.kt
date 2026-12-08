package dev.akkraizen.mnema.server.vault.domain

interface SecretHasher {
    fun hash(secret: ByteArray): String

    fun verify(hash: String, secret: ByteArray): Boolean
}
