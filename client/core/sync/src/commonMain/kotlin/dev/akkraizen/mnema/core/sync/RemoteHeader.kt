package dev.akkraizen.mnema.core.sync

class RemoteHeader(content: ByteArray, val revision: Long) {
    private val bytes = content.copyOf()

    val content: ByteArray
        get() = bytes.copyOf()
}
