package dev.akkraizen.mnema.infra.database

import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption

internal object AtomicFileWriter {
    fun write(directory: File, name: String, content: ByteArray) {
        directory.mkdirs()
        val partial = File(directory, "$name.partial")
        partial.writeBytes(content)
        Files.move(partial.toPath(), File(directory, name).toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
    }
}
