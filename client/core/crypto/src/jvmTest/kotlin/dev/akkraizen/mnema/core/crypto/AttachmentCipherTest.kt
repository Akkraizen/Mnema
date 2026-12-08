package dev.akkraizen.mnema.core.crypto

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class AttachmentCipherTest {
    private val cipher = AttachmentCipher(testCrypto)
    private val key = cipher.newKey()
    private val id = cipher.newId()

    @Test
    fun `opens what it sealed and adds a fixed overhead`() {
        val blob = cipher.seal(key, id, secretOf("scan of a passport"))
        assertEquals("scan of a passport", cipher.open(key, id, blob).text())
        assertEquals(18 + AttachmentCipher.OVERHEAD, blob.size)
        assertContentEquals("MNAB".encodeToByteArray() + byteArrayOf(1), blob.copyOfRange(0, 5))
    }

    @Test
    fun `every flipped bit after the header fails authentication`() {
        val blob = cipher.seal(key, id, secretOf("key file"))
        for (bit in 5 * 8 until blob.size * 8) {
            val tampered = blob.copyOf()
            tampered[bit / 8] = (tampered[bit / 8].toInt() xor (1 shl (bit % 8))).toByte()
            assertFailsWith<CryptoException.AuthenticationFailed>("bit $bit") { cipher.open(key, id, tampered) }
        }
    }

    @Test
    fun `a blob does not open under another id, another key or a changed header`() {
        val blob = cipher.seal(key, id, secretOf("document"))
        assertFailsWith<CryptoException.AuthenticationFailed> { cipher.open(key, cipher.newId(), blob) }
        assertFailsWith<CryptoException.AuthenticationFailed> { cipher.open(cipher.newKey(), id, blob) }
        val otherVersion = blob.copyOf().also { it[4] = 2 }
        assertFailsWith<CryptoException.MalformedData> { cipher.open(key, id, otherVersion) }
        val otherMagic = blob.copyOf().also { it[0] = 'X'.code.toByte() }
        assertFailsWith<CryptoException.MalformedData> { cipher.open(key, id, otherMagic) }
        assertFailsWith<CryptoException.MalformedData> { cipher.open(key, id, blob.copyOfRange(0, 20)) }
    }

    @Test
    fun `a key survives its hex form`() {
        val hex = AttachmentCipher.encodeKey(key)
        assertEquals(64, hex.size)
        assertContentEquals(key.bytes(), AttachmentCipher.decodeKey(hex).bytes())
        assertFailsWith<IllegalArgumentException> { AttachmentCipher.decodeKey(CharArray(63) { '0' }) }
    }
}
