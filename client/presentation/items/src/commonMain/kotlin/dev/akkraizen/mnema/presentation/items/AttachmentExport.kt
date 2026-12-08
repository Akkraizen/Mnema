package dev.akkraizen.mnema.presentation.items

class AttachmentExport(val name: String, val content: ByteArray) {
    fun wipe() = content.fill(0)

    override fun toString(): String = "AttachmentExport(***)"
}
