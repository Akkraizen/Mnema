package dev.akkraizen.mnema.infra.database

import kotlinx.coroutines.test.runTest
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class FileBackupFolderTest {
    @Test
    fun `files are written whole, listed and deleted inside the folder only`() = runTest {
        val root = Files.createTempDirectory("mnema-backups").toFile()
        try {
            val folder = FileBackupFolder(root.resolve("backups"))
            assertTrue(folder.list().isEmpty())
            folder.write("a.mnemabackup", byteArrayOf(1, 2))
            folder.write("a.mnemabackup", byteArrayOf(3))
            folder.write("b.mnemabackup", byteArrayOf(4))
            assertEquals(setOf("a.mnemabackup", "b.mnemabackup"), folder.list().toSet())
            assertContentEquals(byteArrayOf(3), root.resolve("backups/a.mnemabackup").readBytes())
            assertContentEquals(byteArrayOf(3), folder.read("a.mnemabackup"))
            assertEquals(null, folder.read("missing.mnemabackup"))
            assertFailsWith<IllegalArgumentException> { folder.read("../escape") }
            folder.delete("a.mnemabackup")
            assertEquals(listOf("b.mnemabackup"), folder.list())
            assertFailsWith<IllegalArgumentException> { folder.write("../escape", byteArrayOf(1)) }
            assertFailsWith<IllegalArgumentException> { folder.delete("..") }
        } finally {
            root.deleteRecursively()
        }
    }
}
