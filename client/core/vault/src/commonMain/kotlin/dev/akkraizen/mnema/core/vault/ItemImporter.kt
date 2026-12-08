package dev.akkraizen.mnema.core.vault

interface ItemImporter {
    fun parse(format: ImportFormat, content: ByteArray): ImportResult
}
