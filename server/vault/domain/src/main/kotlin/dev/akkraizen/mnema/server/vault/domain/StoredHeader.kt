package dev.akkraizen.mnema.server.vault.domain

class StoredHeader(content: ByteArray, val revision: Long) {
    private val bytes = content.copyOf()

    val content: ByteArray
        get() = bytes.copyOf()
}
