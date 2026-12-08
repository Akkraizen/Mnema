package dev.akkraizen.mnema.core.common

import kotlin.test.Test
import kotlin.test.assertEquals

class Utf8Test {
    @Test
    fun `decoding matches the standard library for valid text`() {
        val samples = listOf("", "plain", "пароль", "密码", "emoji 🔐 key", "\u007F\u0080߿ࠀ￿")
        for (sample in samples) {
            assertEquals(sample, Utf8.decode(sample.encodeToByteArray()).concatToString(), sample)
            assertEquals(sample, Utf8.decode(Utf8.encode(sample.toCharArray())).concatToString(), sample)
        }
    }

    @Test
    fun `malformed sequences become replacement characters`() {
        val bytes = byteArrayOf(0x61, 0xC0.toByte(), 0x80.toByte(), 0x62, 0xE2.toByte(), 0x82.toByte(), 0xED.toByte(), 0xA0.toByte(), 0x80.toByte())
        assertEquals("a��b�����", Utf8.decode(bytes).concatToString())
    }
}
