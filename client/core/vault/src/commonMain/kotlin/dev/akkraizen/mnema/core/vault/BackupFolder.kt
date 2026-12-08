package dev.akkraizen.mnema.core.vault

interface BackupFolder {
    val location: String

    suspend fun list(): List<String>

    suspend fun read(name: String): ByteArray?

    suspend fun write(name: String, content: ByteArray)

    suspend fun delete(name: String)
}
