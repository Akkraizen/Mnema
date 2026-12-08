package dev.akkraizen.mnema.core.crypto

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class RecordCipherTest {
    private val cipher = RecordCipher(testCrypto)
    private val key = testCrypto.generateKey()
    private val id = RecordId.random(testCrypto)

    private fun sealItem(version: Long = 4, text: String = "login: owner@example.test") =
        cipher.seal(key, RecordKind.ITEM, id, version, secretOf(text))

    @Test
    fun `opens what it sealed`() {
        val record = sealItem()
        assertEquals("login: owner@example.test", cipher.open(key, record).text())
        assertEquals(24 + 25 + 16, record.payloadSize)
    }

    @Test
    fun `every flipped bit in nonce, ciphertext or tag fails authentication`() {
        val record = sealItem()
        val payload = record.payload
        for (bit in 0 until payload.size * 8) {
            val tampered = payload.copyOf()
            tampered[bit / 8] = (tampered[bit / 8].toInt() xor (1 shl (bit % 8))).toByte()
            assertFailsWith<CryptoException.AuthenticationFailed>("bit $bit") {
                cipher.open(key, EncryptedRecord(record.kind, record.id, record.version, tampered))
            }
        }
    }

    @Test
    fun `every flipped bit in the associated data fails authentication`() {
        val record = sealItem()
        val aad = RecordAad.build(VaultFormat.CURRENT_VERSION, record.kind, record.id, record.version)
        assertEquals("login: owner@example.test", testCrypto.decrypt(key, record.payload, aad).text())
        for (bit in 0 until aad.size * 8) {
            val tampered = aad.copyOf()
            tampered[bit / 8] = (tampered[bit / 8].toInt() xor (1 shl (bit % 8))).toByte()
            assertFailsWith<CryptoException.AuthenticationFailed>("bit $bit") { testCrypto.decrypt(key, record.payload, tampered) }
        }
    }

    @Test
    fun `a record moved to another kind or id fails authentication`() {
        val record = sealItem()
        assertFailsWith<CryptoException.AuthenticationFailed> {
            cipher.open(key, EncryptedRecord(RecordKind.GRAPH, record.id, record.version, record.payload))
        }
        assertFailsWith<CryptoException.AuthenticationFailed> {
            cipher.open(key, EncryptedRecord(record.kind, RecordId.random(testCrypto), record.version, record.payload))
        }
    }

    @Test
    fun `a record replayed with a lower version is rejected`() {
        val older = sealItem(version = 3, text = "old")
        val error = assertFailsWith<CryptoException.RollbackDetected> { cipher.open(key, older, highestSeenVersion = 4) }
        assertEquals(3, error.version)
        assertEquals(4, error.highestSeenVersion)
    }

    @Test
    fun `an old record relabelled with a higher version fails authentication`() {
        val older = sealItem(version = 3, text = "old")
        assertFailsWith<CryptoException.AuthenticationFailed> {
            cipher.open(key, EncryptedRecord(older.kind, older.id, 5, older.payload), highestSeenVersion = 4)
        }
    }

    @Test
    fun `the same or a newer version is accepted`() {
        assertEquals("same", cipher.open(key, sealItem(version = 4, text = "same"), highestSeenVersion = 4).text())
        assertEquals("newer", cipher.open(key, sealItem(version = 9, text = "newer"), highestSeenVersion = 4).text())
    }

    @Test
    fun `a different key fails authentication`() {
        assertFailsWith<CryptoException.AuthenticationFailed> { cipher.open(testCrypto.generateKey(), sealItem()) }
    }

    @Test
    fun `unsupported format versions are refused`() {
        assertFailsWith<CryptoException.UnsupportedFormat> { RecordCipher(testCrypto, formatVersion = 2) }
    }
}
