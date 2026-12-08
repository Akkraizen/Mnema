package dev.akkraizen.mnema.server.vault.domain

import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class AttachmentServiceTest {
    private val repository = InMemoryAttachments()
    private val service = AttachmentService(repository)
    private val id = "0123456789abcdef0123456789abcdef"

    @Test
    fun `blobs are stored, read, replaced and deleted`() = runTest {
        service.put(id, byteArrayOf(1, 2))
        service.put(id, byteArrayOf(3))
        assertEquals(listOf(id), service.ids())
        assertContentEquals(byteArrayOf(3), service.read(id))
        service.delete(id)
        assertFailsWith<AppError.NotFound> { service.read(id) }
        assertFailsWith<AppError.NotFound> { service.delete(id) }
    }

    @Test
    fun `ids, sizes and the number of blobs are limited`() = runTest {
        assertFailsWith<AppError.Invalid> { service.put("../header", byteArrayOf(1)) }
        assertFailsWith<AppError.Invalid> { service.put(id.uppercase(), byteArrayOf(1)) }
        assertFailsWith<AppError.Invalid> { service.put(id, ByteArray(0)) }
        assertFailsWith<AppError.Invalid> { service.put(id, ByteArray(AttachmentService.MAX_BYTES + 1)) }
        repeat(AttachmentService.MAX_ATTACHMENTS) { repository.blobs[it.toString(16).padStart(32, '0')] = byteArrayOf(1) }
        assertFailsWith<AppError.Invalid> { service.put(id, byteArrayOf(1)) }
        service.put("0".repeat(32), byteArrayOf(2))
    }
}
