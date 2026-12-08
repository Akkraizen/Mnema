package dev.akkraizen.mnema.core.browser

import kotlin.io.encoding.Base64

internal object WebAuthnEncoding {
    private val base64Url = Base64.UrlSafe.withPadding(Base64.PaddingOption.ABSENT_OPTIONAL)
    private val spkiPrefix = byteArrayOf(
        0x30, 0x59, 0x30, 0x13, 0x06, 0x07, 0x2A, 0x86.toByte(), 0x48, 0xCE.toByte(), 0x3D, 0x02, 0x01,
        0x06, 0x08, 0x2A, 0x86.toByte(), 0x48, 0xCE.toByte(), 0x3D, 0x03, 0x01, 0x07, 0x03, 0x42, 0x00,
    )

    const val ES256 = -7
    private const val COORDINATE_SIZE = 32
    private const val CBOR_UNSIGNED = 0
    private const val CBOR_NEGATIVE = 1
    private const val CBOR_BYTES = 2
    private const val CBOR_TEXT = 3
    private const val CBOR_MAP = 5

    fun encode(bytes: ByteArray): String = base64Url.encode(bytes).trimEnd('=')

    fun decode(text: String): ByteArray? = try {
        base64Url.decode(text)
    } catch (error: IllegalArgumentException) {
        null
    }

    fun spki(publicKey: ByteArray): ByteArray = spkiPrefix + publicKey

    fun coseKey(publicKey: ByteArray): ByteArray {
        val x = publicKey.copyOfRange(1, 1 + COORDINATE_SIZE)
        val y = publicKey.copyOfRange(1 + COORDINATE_SIZE, 1 + 2 * COORDINATE_SIZE)
        return header(CBOR_MAP, 5) +
            integer(1) + integer(2) +
            integer(3) + integer(ES256.toLong()) +
            integer(-1) + integer(1) +
            integer(-2) + bytes(x) +
            integer(-3) + bytes(y)
    }

    fun noneAttestation(authenticatorData: ByteArray): ByteArray =
        header(CBOR_MAP, 3) + text("fmt") + text("none") + text("attStmt") + header(CBOR_MAP, 0) + text("authData") + bytes(authenticatorData)

    fun derSignature(raw: ByteArray): ByteArray {
        val body = derInteger(raw.copyOfRange(0, COORDINATE_SIZE)) + derInteger(raw.copyOfRange(COORDINATE_SIZE, 2 * COORDINATE_SIZE))
        return byteArrayOf(0x30, body.size.toByte()) + body
    }

    fun clientData(type: String, challenge: ByteArray, origin: String): ByteArray =
        "{\"type\":\"$type\",\"challenge\":\"${encode(challenge)}\",\"origin\":\"$origin\",\"crossOrigin\":false}".encodeToByteArray()

    fun bigEndian(value: Long, size: Int): ByteArray = ByteArray(size) { index -> (value shr (8 * (size - 1 - index))).toByte() }

    private fun derInteger(value: ByteArray): ByteArray {
        val significant = value.dropWhile { it == 0.toByte() }.toByteArray()
        val trimmed = if (significant.isEmpty()) byteArrayOf(0) else significant
        val positive = if (trimmed[0] < 0) byteArrayOf(0) + trimmed else trimmed
        return byteArrayOf(0x02, positive.size.toByte()) + positive
    }

    private fun integer(value: Long): ByteArray = if (value >= 0) header(CBOR_UNSIGNED, value) else header(CBOR_NEGATIVE, -1 - value)

    private fun integer(value: Int): ByteArray = integer(value.toLong())

    private fun bytes(value: ByteArray): ByteArray = header(CBOR_BYTES, value.size.toLong()) + value

    private fun text(value: String): ByteArray = value.encodeToByteArray().let { header(CBOR_TEXT, it.size.toLong()) + it }

    private fun header(major: Int, value: Int): ByteArray = header(major, value.toLong())

    private fun header(major: Int, value: Long): ByteArray {
        val type = major shl 5
        return when {
            value < 24 -> byteArrayOf((type or value.toInt()).toByte())
            value < 0x100 -> byteArrayOf((type or 24).toByte(), value.toByte())
            value < 0x10000 -> byteArrayOf((type or 25).toByte()) + bigEndian(value, 2)
            else -> byteArrayOf((type or 26).toByte()) + bigEndian(value, 4)
        }
    }
}
