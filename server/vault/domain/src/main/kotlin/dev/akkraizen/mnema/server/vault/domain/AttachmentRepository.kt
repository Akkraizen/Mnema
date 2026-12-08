package dev.akkraizen.mnema.server.vault.domain

interface AttachmentRepository {
    suspend fun ids(): List<String>

    suspend fun read(id: String): ByteArray?

    suspend fun put(id: String, content: ByteArray)

    suspend fun delete(id: String): Boolean
}
