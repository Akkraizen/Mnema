package dev.akkraizen.mnema.core.common

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SecretCharsTest {
    @Test
    fun `utf8 encoding matches the standard library for valid text`() {
        val samples = listOf("", "correct horse", "пароль", "密码", "naïve café", "emoji 🔐 key", "\u007F\u0080߿ࠀ￿")
        for (sample in samples) {
            val encoded = SecretChars.copyOf(sample.toCharArray()).encodeToUtf8().read { it.copyOf() }
            assertContentEquals(sample.encodeToByteArray(), encoded, sample)
        }
    }

    @Test
    fun `lone surrogates become the replacement character`() {
        val encoded = SecretChars.copyOf(charArrayOf('a', '\uD800', 'b', '\uDC00')).encodeToUtf8().read { it.copyOf() }
        val replacement = byteArrayOf(0xEF.toByte(), 0xBF.toByte(), 0xBD.toByte())
        assertContentEquals(byteArrayOf('a'.code.toByte()) + replacement + byteArrayOf('b'.code.toByte()) + replacement, encoded)
    }

    @Test
    fun `decomposed and composed text encode to the same nfc bytes`() {
        val composed = "café Ångström"
        val decomposed = "café Ångström"
        val fromComposed = SecretChars.copyOf(composed.toCharArray()).encodeToNfcUtf8().read { it.copyOf() }
        val fromDecomposed = SecretChars.copyOf(decomposed.toCharArray()).encodeToNfcUtf8().read { it.copyOf() }
        assertContentEquals(composed.encodeToByteArray(), fromComposed)
        assertContentEquals(fromComposed, fromDecomposed)
    }

    @Test
    fun `nfc encoding leaves compatibility characters alone`() {
        val ligature = "ﬁx"
        val encoded = SecretChars.copyOf(ligature.toCharArray()).encodeToNfcUtf8().read { it.copyOf() }
        assertContentEquals(ligature.encodeToByteArray(), encoded)
    }

    @Test
    fun `nfc encoding does not modify the secret`() {
        val decomposed = "é"
        val secret = SecretChars.copyOf(decomposed.toCharArray())
        secret.encodeToNfcUtf8()
        assertEquals(decomposed, secret.read { it.concatToString() })
    }

    @Test
    fun `wipe clears the owned array`() {
        val chars = "secret".toCharArray()
        val secret = SecretChars.takeOwnership(chars)
        secret.wipe()
        assertTrue(chars.all { it == '\u0000' })
        assertEquals("SecretChars(***)", secret.toString())
    }
}
