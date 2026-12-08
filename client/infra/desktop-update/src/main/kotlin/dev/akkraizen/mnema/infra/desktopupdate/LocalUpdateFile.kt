package dev.akkraizen.mnema.infra.desktopupdate

import dev.akkraizen.mnema.core.update.UpdateFile
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardOpenOption
import kotlin.io.path.deleteIfExists

class LocalUpdateFile(override val name: String, val path: Path) : UpdateFile {
    override fun append(bytes: ByteArray, length: Int) {
        Files.newOutputStream(path, StandardOpenOption.CREATE, StandardOpenOption.APPEND, StandardOpenOption.WRITE).use { it.write(bytes, 0, length) }
    }

    override fun read(consumer: (chunk: ByteArray, length: Int) -> Unit) {
        Files.newInputStream(path).use { input ->
            val buffer = ByteArray(BUFFER_BYTES)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                if (read > 0) consumer(buffer, read)
            }
        }
    }

    override fun delete() {
        path.deleteIfExists()
    }

    private companion object {
        const val BUFFER_BYTES = 64 * 1024
    }
}
