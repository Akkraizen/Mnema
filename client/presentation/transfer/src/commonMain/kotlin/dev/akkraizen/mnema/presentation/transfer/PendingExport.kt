package dev.akkraizen.mnema.presentation.transfer

class PendingExport(val fileName: String, content: ByteArray) {
    private val bytes = content.copyOf()

    val content: ByteArray
        get() = bytes.copyOf()

    override fun toString(): String = "PendingExport(fileName=$fileName, size=${bytes.size})"
}
