package dev.akkraizen.mnema.server.vault.domain

class Prelogin(salt: ByteArray, val opsLimit: Long, val memLimitBytes: Long) {
    private val saltBytes = salt.copyOf()

    val salt: ByteArray
        get() = saltBytes.copyOf()
}
