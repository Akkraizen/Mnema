package dev.akkraizen.mnema.infra.crypto.sodium

import dev.akkraizen.mnema.core.common.SecretBytes
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse

class GenericHashTest {
    private val crypto = runBlocking { SodiumCrypto.initialize() }

    @Test
    fun `blake2b 512 matches the rfc 7693 example`() {
        val expected = "ba80a53f981c4d0d6a2797b69f12f6e94c212f14685ac4b74b12bb6fdbffa2d1" +
            "7d87c5392aab792dc252d5de4533cc9518d38aa8dbf1925ab92386edd4009923"
        val digest = crypto.hash(SecretBytes.copyOf("abc".encodeToByteArray()), 64).read { it.copyOf() }
        assertContentEquals(hex(expected), digest)
    }

    @Test
    fun `output length selects a different digest`() {
        val short = crypto.hash(SecretBytes.copyOf("abc".encodeToByteArray()), 32).read { it.copyOf() }
        assertEquals(32, short.size)
        assertFalse(short.contentEquals(hex("ba80a53f981c4d0d6a2797b69f12f6e94c212f14685ac4b74b12bb6fdbffa2d1")))
        assertFailsWith<IllegalArgumentException> { crypto.hash(SecretBytes.copyOf(byteArrayOf(1)), 8) }
    }

    private fun hex(text: String): ByteArray = ByteArray(text.length / 2) { text.substring(2 * it, 2 * it + 2).toInt(16).toByte() }
}
