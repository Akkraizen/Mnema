package dev.akkraizen.mnema.infra.database

import kotlinx.coroutines.test.runTest
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class FileAttachmentStoreTest {
    private val directory = Files.createTempDirectory("mnema-attachments").toFile()
    private val store = FileAttachmentStore(directory)
    private val id = "0123456789abcdef0123456789abcdef"

    @Test
    fun `blobs are written, listed, read and deleted by id`() = runTest {
        store.write(id, byteArrayOf(1, 2, 3))
        directory.resolve("notes.txt").writeText("not an attachment")
        assertEquals(setOf(id), store.ids())
        assertContentEquals(byteArrayOf(1, 2, 3), store.read(id))
        store.write(id, byteArrayOf(4))
        assertContentEquals(byteArrayOf(4), store.read(id))
        store.delete(id)
        assertNull(store.read(id))
        assertEquals(emptySet(), store.ids())
    }

    @Test
    fun `names that are not attachment ids are refused`() = runTest {
        assertFailsWith<IllegalArgumentException> { store.write("../escape", byteArrayOf(1)) }
        assertFailsWith<IllegalArgumentException> { store.read("..") }
    }
}
