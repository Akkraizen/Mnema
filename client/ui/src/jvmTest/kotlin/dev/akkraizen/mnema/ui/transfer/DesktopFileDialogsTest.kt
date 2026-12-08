package dev.akkraizen.mnema.ui.transfer

import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking

class DesktopFileDialogsTest {
    private val directory = createTempDirectory("mnema-file-dialogs").toFile()

    @AfterTest
    fun cleanUp() {
        directory.deleteRecursively()
    }

    @Test
    fun `reads a file within the size limit`() = runBlocking {
        val file = File(directory, "items.csv").apply { writeBytes(byteArrayOf(1, 2, 3)) }
        assertContentEquals(byteArrayOf(1, 2, 3), DesktopFileDialogs.read(file, 3))
    }

    @Test
    fun `refuses a file over the size limit`() = runBlocking {
        val file = File(directory, "large.bin").apply { writeBytes(ByteArray(4)) }
        assertNull(DesktopFileDialogs.read(file, 3))
    }

    @Test
    fun `refuses a directory or a missing file`() = runBlocking {
        assertNull(DesktopFileDialogs.read(directory, Long.MAX_VALUE))
        assertNull(DesktopFileDialogs.read(File(directory, "missing.csv"), Long.MAX_VALUE))
    }

    @Test
    fun `writes the content and reports success`() = runBlocking {
        val file = File(directory, "backup.mnemabackup")
        assertTrue(DesktopFileDialogs.write(file, byteArrayOf(7, 8)))
        assertContentEquals(byteArrayOf(7, 8), file.readBytes())
    }

    @Test
    fun `reports a failed write`() = runBlocking {
        assertFalse(DesktopFileDialogs.write(File(directory, "missing/backup.mnemabackup"), byteArrayOf(1)))
    }
}
