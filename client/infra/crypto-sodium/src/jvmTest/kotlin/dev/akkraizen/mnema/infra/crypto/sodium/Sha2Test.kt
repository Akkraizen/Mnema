package dev.akkraizen.mnema.infra.crypto.sodium

import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertFailsWith

class Sha2Test {
    private val crypto = runBlocking { SodiumCrypto.initialize() }

    private fun hexOf(text: String): ByteArray = text.chunked(2).map { it.toInt(16).toByte() }.toByteArray()

    @Test
    fun `sha512 matches the FIPS 180-2 vectors`() {
        assertContentEquals(
            hexOf("ddaf35a193617abacc417349ae20413112e6fa4e89a97ea20a9eeee64b55d39a2192992a274fc1a836ba3c23a3feebbd454d4423643ce80e2a9ac94fa54ca49f"),
            crypto.sha512("abc".encodeToByteArray()),
        )
        assertContentEquals(
            hexOf("cf83e1357eefb8bdf1542850d66d8007d620e4050b5715dc83f4a921d36ce9ce47d0d13c5d85f2b0ff8318d2877eec2f63b931bd47417a81a538327af927da3e"),
            crypto.sha512(ByteArray(0)),
        )
    }

    @Test
    fun `streamed sha256 matches the one-shot hash for any split`() {
        val message = "abcdbcdecdefdefgefghfghighijhijkijkljklmklmnlmnomnopnopq".encodeToByteArray()
        val expected = hexOf("248d6a61d20638b8e5c026930c3e6039a33ce45964ff2167f6ecedd419db06c1")
        assertContentEquals(expected, crypto.sha256(message))
        for (split in listOf(0, 1, 13, message.size)) {
            val stream = crypto.sha256Stream()
            stream.update(message.copyOfRange(0, split))
            val buffer = ByteArray(message.size + 7)
            message.copyInto(buffer, 0, split)
            stream.update(buffer, message.size - split)
            assertContentEquals(expected, stream.finish())
        }
    }

    @Test
    fun `a finished stream cannot be reused`() {
        val stream = crypto.sha256Stream()
        stream.finish()
        assertFailsWith<IllegalStateException> { stream.update(byteArrayOf(1)) }
        assertFailsWith<IllegalStateException> { stream.finish() }
    }
}
