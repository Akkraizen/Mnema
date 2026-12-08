package dev.akkraizen.mnema.core.crypto

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class VaultHeaderCodecTest {
    private val header = VaultHeader(
        formatVersion = 1,
        vaultId = RecordId.parse("0f0e0d0c-0b0a-4908-8706-050403020100"),
        passwordVersion = 3,
        recoveryVersion = 2,
        passwordHashParameters = PasswordHashParameters.DEFAULT,
        salt = ByteArray(CryptoSizes.SALT) { it.toByte() },
        wrappedByPassword = ByteArray(CryptoSizes.WRAPPED_KEY) { 0x11 },
        wrappedByRecovery = ByteArray(CryptoSizes.WRAPPED_KEY) { 0x22 },
    )

    @Test
    fun `encodes version 1 with the documented layout`() {
        val encoded = header.encode()
        assertEquals(215, encoded.size)
        val expectedPrefix = "4d4e5648" + "0001" + "0f0e0d0c0b0a49088706050403020100" + "0000000000000003" + "0000000000000002" +
            "02" + "0000000000000003" + "0000000004000000" + "000102030405060708090a0b0c0d0e0f"
        assertEquals(expectedPrefix, Hex.encode(encoded.copyOfRange(0, expectedPrefix.length / 2)))
    }

    @Test
    fun `round trips every field`() {
        val decoded = VaultHeader.decode(header.encode())
        assertEquals(header.formatVersion, decoded.formatVersion)
        assertEquals(header.vaultId, decoded.vaultId)
        assertEquals(header.passwordVersion, decoded.passwordVersion)
        assertEquals(header.recoveryVersion, decoded.recoveryVersion)
        assertEquals(header.passwordHashParameters, decoded.passwordHashParameters)
        assertContentEquals(header.salt, decoded.salt)
        assertContentEquals(header.wrappedByPassword, decoded.wrappedByPassword)
        assertContentEquals(header.wrappedByRecovery, decoded.wrappedByRecovery)
        assertEquals(5, decoded.version)
    }

    @Test
    fun `rejects foreign data`() {
        val encoded = header.encode()
        encoded[0] = 'X'.code.toByte()
        assertFailsWith<CryptoException.MalformedData> { VaultHeader.decode(encoded) }
    }

    @Test
    fun `rejects unknown format versions`() {
        val encoded = header.encode()
        encoded[5] = 2
        val error = assertFailsWith<CryptoException.UnsupportedFormat> { VaultHeader.decode(encoded) }
        assertEquals(2, error.formatVersion)
    }

    @Test
    fun `rejects truncated and extended headers`() {
        val encoded = header.encode()
        assertFailsWith<CryptoException.MalformedData> { VaultHeader.decode(encoded.copyOf(encoded.size - 1)) }
        assertFailsWith<CryptoException.MalformedData> { VaultHeader.decode(encoded + byteArrayOf(0)) }
        assertFailsWith<CryptoException.MalformedData> { VaultHeader.decode(encoded.copyOf(3)) }
    }

    @Test
    fun `rejects password hash parameters below the minimum or above the maximum`() {
        val weak = header.encode()
        weak[4 + 2 + 16 + 8 + 8 + 1 + 7] = 1
        assertFailsWith<CryptoException.MalformedData> { VaultHeader.decode(weak) }
        val huge = header.encode()
        huge[4 + 2 + 16 + 8 + 8 + 1 + 8 + 3] = 0x7F
        assertFailsWith<CryptoException.MalformedData> { VaultHeader.decode(huge) }
    }

    @Test
    fun `rejects slot versions of zero`() {
        val encoded = header.encode()
        encoded[4 + 2 + 16 + 7] = 0
        assertFailsWith<CryptoException.MalformedData> { VaultHeader.decode(encoded) }
    }
}
