package dev.akkraizen.mnema.infra.telegram

import java.io.ByteArrayOutputStream
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse

class SessionArchiveTest {
    @Test
    fun `a session directory survives a round trip and is wiped afterwards`() {
        val source = Files.createTempDirectory("archive-source")
        Files.createDirectories(source.resolve("sub"))
        Files.write(source.resolve("td.binlog"), byteArrayOf(1, 2, 3))
        Files.write(source.resolve("sub/x"), byteArrayOf(4))
        val packed = SessionArchive.pack(source)
        SessionArchive.wipe(source)
        assertFalse(Files.exists(source))

        val target = Files.createTempDirectory("archive-target")
        SessionArchive.unpack(packed, target)
        assertContentEquals(byteArrayOf(1, 2, 3), Files.readAllBytes(target.resolve("td.binlog")))
        assertContentEquals(byteArrayOf(4), Files.readAllBytes(target.resolve("sub/x")))
        SessionArchive.wipe(target)
    }

    @Test
    fun `entries that escape the directory are refused`() {
        val output = ByteArrayOutputStream()
        ZipOutputStream(output).use { zip ->
            zip.putNextEntry(ZipEntry("../escape"))
            zip.write(1)
            zip.closeEntry()
        }
        val target = Files.createTempDirectory("archive-evil")
        assertFailsWith<IllegalArgumentException> { SessionArchive.unpack(output.toByteArray(), target) }
        SessionArchive.wipe(target)
    }
}
