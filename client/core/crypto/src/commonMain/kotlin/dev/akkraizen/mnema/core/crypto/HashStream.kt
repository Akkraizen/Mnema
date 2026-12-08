package dev.akkraizen.mnema.core.crypto

interface HashStream {
    fun update(chunk: ByteArray, length: Int = chunk.size)

    fun finish(): ByteArray
}
