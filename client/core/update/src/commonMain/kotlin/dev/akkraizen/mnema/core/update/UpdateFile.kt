package dev.akkraizen.mnema.core.update

interface UpdateFile {
    val name: String

    fun append(bytes: ByteArray, length: Int)

    fun read(consumer: (chunk: ByteArray, length: Int) -> Unit)

    fun delete()
}
