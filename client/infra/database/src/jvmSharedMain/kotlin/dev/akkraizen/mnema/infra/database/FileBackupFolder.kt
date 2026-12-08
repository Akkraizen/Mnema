package dev.akkraizen.mnema.infra.database

import dev.akkraizen.mnema.core.vault.BackupFolder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

class FileBackupFolder(private val directory: File) : BackupFolder {
    override val location: String
        get() = directory.absolutePath

    override suspend fun list(): List<String> = withContext(Dispatchers.IO) {
        directory.listFiles()?.filter { it.isFile }?.map { it.name }.orEmpty()
    }

    override suspend fun read(name: String): ByteArray? = withContext(Dispatchers.IO) {
        File(directory, checked(name)).takeIf { it.isFile }?.readBytes()
    }

    override suspend fun write(name: String, content: ByteArray) {
        withContext(Dispatchers.IO) { AtomicFileWriter.write(directory, checked(name), content) }
    }

    override suspend fun delete(name: String) {
        withContext(Dispatchers.IO) { File(directory, checked(name)).delete() }
    }

    private fun checked(name: String): String {
        require(name.isNotEmpty() && name.none { it == '/' || it == '\\' } && name != "." && name != "..")
        return name
    }
}
