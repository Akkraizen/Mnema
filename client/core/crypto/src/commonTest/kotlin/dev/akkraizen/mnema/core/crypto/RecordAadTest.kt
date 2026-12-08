package dev.akkraizen.mnema.core.crypto

import kotlin.test.Test
import kotlin.test.assertEquals

class RecordAadTest {
    @Test
    fun `aad layout is prefix, format version, kind, id and version in big endian`() {
        val id = RecordId.parse("00112233-4455-6677-8899-aabbccddeeff")
        val aad = RecordAad.build(formatVersion = 1, kind = RecordKind.GRAPH, id = id, version = 0x0102030405060708)
        assertEquals(
            "6d6e656d61" + "0001" + "02" + "00112233445566778899aabbccddeeff" + "0102030405060708",
            Hex.encode(aad),
        )
        assertEquals(RecordAad.SIZE, aad.size)
    }

    @Test
    fun `record ids print as canonical uuids`() {
        val text = "00112233-4455-6677-8899-aabbccddeeff"
        assertEquals(text, RecordId.parse(text).toString())
        assertEquals(RecordId.parse(text), RecordId.parse(text.uppercase()))
    }
}
