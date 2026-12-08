package dev.akkraizen.mnema.infra.crypto.sodium

import dev.akkraizen.mnema.core.common.SecretBytes
import dev.akkraizen.mnema.core.crypto.HmacAlgorithm
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertContentEquals

class HmacTest {
    private val crypto = runBlocking { SodiumCrypto.initialize() }
    private val largeKey = ByteArray(131) { 0xAA.toByte() }
    private val largeKeyData = "Test Using Larger Than Block-Size Key - Hash Key First".encodeToByteArray()

    @Test
    fun `hmac sha1 matches rfc 2202 test case 1`() {
        val mac = crypto.hmac(HmacAlgorithm.SHA1, SecretBytes.copyOf(ByteArray(20) { 0x0B }), "Hi There".encodeToByteArray())
        assertContentEquals(hex("b617318655057264e28bc0b6fb378c8ef146be00"), mac)
    }

    @Test
    fun `hmac sha256 with a key longer than the block matches rfc 4231 test case 6`() {
        val mac = crypto.hmac(HmacAlgorithm.SHA256, SecretBytes.copyOf(largeKey), largeKeyData)
        assertContentEquals(hex("60e431591ee0b67f0d8a26aacbf5b77f8e0bc6213728c5140546040f0ee37f54"), mac)
    }

    @Test
    fun `hmac sha512 with a key longer than the block matches rfc 4231 test case 6`() {
        val mac = crypto.hmac(HmacAlgorithm.SHA512, SecretBytes.copyOf(largeKey), largeKeyData)
        val expected = "80b24263c7c1a3ebb71493c1dd7be8b49b46d1f41b4aeec1121b013783f8f352" +
            "6b56d037e05f2598bd0fd2215d6a1e5295e64f73f63f0aec8b915a985d786598"
        assertContentEquals(hex(expected), mac)
    }

    private fun hex(text: String): ByteArray = ByteArray(text.length / 2) { text.substring(2 * it, 2 * it + 2).toInt(16).toByte() }

    @Test
    fun `sha1 matches the fips 180 example`() {
        assertContentEquals(hex("a9993e364706816aba3e25717850c26c9cd0d89d"), crypto.sha1(SecretBytes.copyOf("abc".encodeToByteArray())))
    }

    @Test
    fun `sha256 matches the fips 180 example`() {
        assertContentEquals(hex("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad"), crypto.sha256("abc".encodeToByteArray()))
    }
}
