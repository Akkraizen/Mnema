package dev.akkraizen.mnema.infra.database

import dev.akkraizen.mnema.core.vault.AttachmentStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

class FileAttachmentStore(private val directory: File) : AttachmentStore {
    override suspend fun ids(): Set<String> = withContext(Dispatchers.IO) {
        directory.listFiles()?.filter { it.isFile }?.map { it.name }?.filter { ID.matches(it) }?.toSet().orEmpty()
    }

    override suspend fun read(id: String): ByteArray? = withContext(Dispatchers.IO) {
        File(directory, checked(id)).takeIf { it.isFile }?.readBytes()
    }

    override suspend fun write(id: String, blob: ByteArray) {
        withContext(Dispatchers.IO) { AtomicFileWriter.write(directory, checked(id), blob) }
    }

    override suspend fun delete(id: String) {
        withContext(Dispatchers.IO) { File(directory, checked(id)).delete() }
    }

    private fun checked(id: String): String {
        require(ID.matches(id)) { "an attachment id is 32 lowercase hex digits" }
        return id
    }

    private companion object {
        val ID = Regex("[0-9a-f]{32}")
    }
}
