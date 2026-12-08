package dev.akkraizen.mnema.core.testing

import dev.akkraizen.mnema.core.vault.BackupFolder

class InMemoryBackupFolder : BackupFolder {
    val files = mutableMapOf<String, ByteArray>()
    var failing = false

    override val location: String = "memory"

    override suspend fun list(): List<String> = files.keys.toList()

    override suspend fun read(name: String): ByteArray? = files[name]?.copyOf()

    override suspend fun write(name: String, content: ByteArray) {
        if (failing) throw IllegalStateException("write failed")
        files[name] = content
    }

    override suspend fun delete(name: String) {
        files.remove(name)
    }
}
