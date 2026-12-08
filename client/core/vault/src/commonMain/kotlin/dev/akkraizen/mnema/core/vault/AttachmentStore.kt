package dev.akkraizen.mnema.core.vault

interface AttachmentStore {
    suspend fun ids(): Set<String>

    suspend fun read(id: String): ByteArray?

    suspend fun write(id: String, blob: ByteArray)

    suspend fun delete(id: String)
}
