package dev.akkraizen.mnema.server.vault.domain

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class RecordWriteTest {
    private fun write(base: Long, version: Long = 2) = RecordWrite("a", 1, version, base, false, byteArrayOf(1))

    private fun stored(revision: Long, version: Long = 1) = StoredRecord("a", 1, version, revision, false, byteArrayOf(1))

    @Test
    fun `a write must be based on the current revision`() {
        assertFalse(write(0).conflictsWith(null))
        assertTrue(write(3).conflictsWith(null))
        assertFalse(write(3).conflictsWith(stored(3)))
        assertTrue(write(2).conflictsWith(stored(3)))
        assertTrue(write(3, version = 0).conflictsWith(stored(3)))
    }

    @Test
    fun `deletions carry no payload`() {
        assertTrue(RecordWrite("a", 1, 1, 0, true, null).isValid())
        assertFalse(RecordWrite("a", 1, 1, 0, true, byteArrayOf(1)).isValid())
        assertFalse(RecordWrite("", 1, 1, 0, false, byteArrayOf(1)).isValid())
    }
}
