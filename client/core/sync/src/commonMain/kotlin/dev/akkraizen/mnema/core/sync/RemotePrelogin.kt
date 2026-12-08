package dev.akkraizen.mnema.core.sync

class RemotePrelogin(salt: ByteArray, val opsLimit: Long, val memLimitBytes: Long) {
    private val bytes = salt.copyOf()

    val salt: ByteArray
        get() = bytes.copyOf()
}
