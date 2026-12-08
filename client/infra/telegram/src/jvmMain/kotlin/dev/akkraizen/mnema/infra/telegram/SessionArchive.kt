package dev.akkraizen.mnema.infra.telegram

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.file.Files
import java.nio.file.Path
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlin.io.path.isRegularFile
import kotlin.io.path.relativeTo

internal object SessionArchive {
    private const val MAX_ENTRY_BYTES = 64L * 1024 * 1024

    fun pack(directory: Path): ByteArray {
        val output = ByteArrayOutputStream()
        ZipOutputStream(output).use { zip ->
            Files.walk(directory).use { paths ->
                paths.filter { it.isRegularFile() }.sorted().forEach { file ->
                    zip.putNextEntry(ZipEntry(file.relativeTo(directory).joinToString("/")))
                    Files.copy(file, zip)
                    zip.closeEntry()
                }
            }
        }
        return output.toByteArray()
    }

    fun unpack(bytes: ByteArray, directory: Path) {
        if (bytes.isEmpty()) return
        val root = directory.toAbsolutePath().normalize()
        ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                val target = root.resolve(entry.name).normalize()
                require(target.startsWith(root) && target != root) { "A session archive entry points outside its directory" }
                if (entry.isDirectory) {
                    Files.createDirectories(target)
                    continue
                }
                Files.createDirectories(target.parent)
                Files.newOutputStream(target).use { output ->
                    val buffer = ByteArray(8192)
                    var total = 0L
                    while (true) {
                        val read = zip.read(buffer)
                        if (read < 0) break
                        total += read
                        require(total <= MAX_ENTRY_BYTES) { "A session archive entry is too large" }
                        output.write(buffer, 0, read)
                    }
                }
            }
        }
    }

    fun wipe(directory: Path) {
        if (!Files.exists(directory)) return
        Files.walk(directory).use { paths ->
            paths.sorted(Comparator.reverseOrder()).forEach { path ->
                if (path.isRegularFile()) {
                    val size = Files.size(path)
                    Files.newOutputStream(path).use { output -> output.write(ByteArray(size.coerceAtMost(MAX_ENTRY_BYTES).toInt())) }
                }
                Files.deleteIfExists(path)
            }
        }
    }
}
