package dev.akkraizen.mnema.core.common

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SecretBytesTest {
    @Test
    fun `toString never shows the content`() {
        val secret = SecretBytes.copyOf(byteArrayOf(0x41, 0x42))
        assertEquals("SecretBytes(***)", secret.toString())
    }

    @Test
    fun `wipe zeroes the owned array`() {
        val array = byteArrayOf(1, 2, 3)
        val secret = SecretBytes.takeOwnership(array)
        secret.wipe()
        assertContentEquals(byteArrayOf(0, 0, 0), array)
        assertTrue(secret.isWiped)
    }

    @Test
    fun `reading a wiped secret fails`() {
        val secret = SecretBytes.copyOf(byteArrayOf(1))
        secret.close()
        assertFailsWith<IllegalStateException> { secret.read { it.size } }
    }

    @Test
    fun `copyOf does not share the source array`() {
        val array = byteArrayOf(7, 7)
        val secret = SecretBytes.copyOf(array)
        secret.wipe()
        assertContentEquals(byteArrayOf(7, 7), array)
    }

    @Test
    fun `copy survives wiping the original`() {
        val original = SecretBytes.copyOf(byteArrayOf(5, 6))
        val copy = original.copy()
        original.wipe()
        assertFalse(copy.isWiped)
        assertContentEquals(byteArrayOf(5, 6), copy.read { it.copyOf() })
    }
}
