package dev.akkraizen.mnema.core.crypto

import dev.akkraizen.mnema.core.common.SecretBytes
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class RecoveryKeyFormatTest {
    private fun key(bytes: ByteArray) = SymmetricKey.takeOwnership(SecretBytes.copyOf(bytes))

    private fun bytesOf(key: SymmetricKey) = key.read { it.copyOf() }

    @Test
    fun `formats 32 bytes as 13 groups of four base32 symbols`() {
        val formatted = RecoveryKeyFormat.encode(key(ByteArray(32))).concatToString()
        assertEquals(List(13) { "AAAA" }.joinToString("-"), formatted)
    }

    @Test
    fun `formats known bytes as rfc 4648 base32`() {
        val bytes = ByteArray(32) { 0xFF.toByte() }
        val formatted = RecoveryKeyFormat.encode(key(bytes)).concatToString()
        assertEquals(List(12) { "7777" }.joinToString("-") + "-777Q", formatted)
    }

    @Test
    fun `round trips arbitrary keys`() {
        val bytes = ByteArray(32) { (it * 37 + 11).toByte() }
        val decoded = RecoveryKeyFormat.decode(RecoveryKeyFormat.encode(key(bytes)))
        assertContentEquals(bytes, bytesOf(decoded))
    }

    @Test
    fun `parsing ignores case separators and whitespace and maps look-alike digits`() {
        val bytes = ByteArray(32) { (255 - it).toByte() }
        val canonical = RecoveryKeyFormat.encode(key(bytes)).concatToString()
        val sloppy = canonical.lowercase().replace("-", " ").replace('o', '0').replace('i', '1').replace('b', '8')
        assertContentEquals(bytes, bytesOf(RecoveryKeyFormat.decode(("  $sloppy\n").toCharArray())))
    }

    @Test
    fun `rejects keys of the wrong length`() {
        val canonical = RecoveryKeyFormat.encode(key(ByteArray(32))).concatToString()
        assertFailsWith<CryptoException.MalformedData> { RecoveryKeyFormat.decode(canonical.dropLast(1).toCharArray()) }
        assertFailsWith<CryptoException.MalformedData> { RecoveryKeyFormat.decode((canonical + "A").toCharArray()) }
    }

    @Test
    fun `rejects characters outside the alphabet`() {
        val canonical = RecoveryKeyFormat.encode(key(ByteArray(32))).concatToString()
        assertFailsWith<CryptoException.MalformedData> { RecoveryKeyFormat.decode(canonical.replaceFirst('A', '9').toCharArray()) }
    }

    @Test
    fun `rejects non zero trailing bits`() {
        val canonical = RecoveryKeyFormat.encode(key(ByteArray(32))).concatToString()
        assertFailsWith<CryptoException.MalformedData> { RecoveryKeyFormat.decode((canonical.dropLast(1) + "B").toCharArray()) }
    }
}
