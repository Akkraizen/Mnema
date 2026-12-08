package dev.akkraizen.mnema.server.vault.data

import kotlinx.coroutines.test.runTest
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AttachmentsAdapterTest {
    private val database = TestDatabase.create()
    private val attachments = ExposedAttachmentRepository(database)
    private val id = "0123456789abcdef0123456789abcdef"

    @AfterTest
    fun tearDown() = database.close()

    @Test
    fun `blobs are stored, replaced and deleted`() = runTest {
        val large = ByteArray(1024 * 1024) { it.toByte() }
        attachments.put(id, large)
        assertContentEquals(large, attachments.read(id))
        attachments.put(id, byteArrayOf(5))
        assertContentEquals(byteArrayOf(5), attachments.read(id))
        assertEquals(listOf(id), attachments.ids())
        assertTrue(attachments.delete(id))
        assertFalse(attachments.delete(id))
        assertNull(attachments.read(id))
    }
}
