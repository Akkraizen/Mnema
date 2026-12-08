package dev.akkraizen.mnema.infra.desktopupdate

import dev.akkraizen.mnema.core.update.UpdateFile
import dev.akkraizen.mnema.core.update.UpdateStaging
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardOpenOption
import kotlin.io.path.deleteIfExists
import kotlin.io.path.isRegularFile
import kotlin.io.path.listDirectoryEntries

class FileUpdateStaging(private val directory: Path) : UpdateStaging {
    override fun create(name: String): UpdateFile {
        val path = pathOf(name)
        Files.createDirectories(directory)
        Files.newOutputStream(path, StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE).close()
        return LocalUpdateFile(name, path)
    }

    override fun existing(name: String): UpdateFile? = pathOf(name).takeIf { it.isRegularFile() }?.let { LocalUpdateFile(name, it) }

    override fun clear() {
        if (!Files.isDirectory(directory)) return
        directory.listDirectoryEntries().filter { it.isRegularFile() }.forEach { it.deleteIfExists() }
    }

    private fun pathOf(name: String): Path {
        require(NAME.matches(name)) { "Unexpected update file name" }
        return directory.resolve(name)
    }

    private companion object {
        val NAME = Regex("""[A-Za-z0-9][A-Za-z0-9._-]{0,127}""")
    }
}
