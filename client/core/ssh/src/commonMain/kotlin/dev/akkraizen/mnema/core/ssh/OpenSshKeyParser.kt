package dev.akkraizen.mnema.core.ssh

import dev.akkraizen.mnema.core.common.SecretBytes
import kotlin.io.encoding.Base64

object OpenSshKeyParser {
    private const val BEGIN = "-----BEGIN OPENSSH PRIVATE KEY-----"
    private const val END = "-----END OPENSSH PRIVATE KEY-----"
    private val MAGIC = "openssh-key-v1".encodeToByteArray() + byte(0)

    fun parse(text: CharArray): SshKey {
        val body = armoredBody(text)
        val decoded = try {
            Base64.Default.decode(CharArrayView(body))
        } catch (error: IllegalArgumentException) {
            throw SshKeyException.Malformed()
        } finally {
            body.fill(' ')
        }
        try {
            return decode(decoded)
        } finally {
            decoded.fill(0)
        }
    }

    private fun decode(bytes: ByteArray): SshKey {
        if (bytes.size < MAGIC.size || !bytes.copyOfRange(0, MAGIC.size).contentEquals(MAGIC)) throw SshKeyException.Malformed()
        val reader = SshReader(bytes, MAGIC.size)
        val cipher = reader.text()
        val kdf = reader.text()
        reader.string()
        if (cipher != "none" || kdf != "none") throw SshKeyException.Encrypted()
        if (reader.uint32() != 1L) throw SshKeyException.Unsupported()
        reader.string()
        val private = reader.string()
        try {
            return decodePrivate(SshReader(private))
        } finally {
            private.fill(0)
        }
    }

    private fun decodePrivate(reader: SshReader): SshKey {
        if (reader.uint32() != reader.uint32()) throw SshKeyException.Malformed()
        return when (reader.text()) {
            SshKey.Ed25519.TYPE -> {
                val publicKey = reader.string()
                val secret = reader.string()
                if (publicKey.size != 32 || secret.size != 64) throw SshKeyException.Malformed()
                val seed = SecretBytes.takeOwnership(secret.copyOfRange(0, 32))
                secret.fill(0)
                SshKey.Ed25519(publicKey, seed, reader.text())
            }
            SshKey.EcdsaP256.TYPE -> {
                if (reader.text() != SshKey.EcdsaP256.CURVE) throw SshKeyException.Unsupported()
                val point = reader.string()
                val scalar = reader.mpint()
                if (point.size != 65 || scalar.size > 32) throw SshKeyException.Malformed()
                val padded = ByteArray(32 - scalar.size) + scalar
                scalar.fill(0)
                SshKey.EcdsaP256(point, SecretBytes.takeOwnership(padded), reader.text())
            }
            SshKey.Rsa.TYPE -> {
                val modulus = reader.mpint()
                val exponent = reader.mpint()
                val privateExponent = SecretBytes.takeOwnership(reader.mpint())
                listOf(reader.mpint(), reader.mpint(), reader.mpint()).forEach { it.fill(0) }
                SshKey.Rsa(exponent, modulus, privateExponent, reader.text())
            }
            else -> throw SshKeyException.Unsupported()
        }
    }

    private fun armoredBody(text: CharArray): CharArray {
        val start = indexOf(text, BEGIN, 0).takeIf { it >= 0 } ?: throw SshKeyException.Malformed()
        val end = indexOf(text, END, start + BEGIN.length).takeIf { it >= 0 } ?: throw SshKeyException.Malformed()
        var count = 0
        for (index in start + BEGIN.length until end) if (!text[index].isWhitespace()) count++
        val body = CharArray(count)
        var position = 0
        for (index in start + BEGIN.length until end) if (!text[index].isWhitespace()) body[position++] = text[index]
        return body
    }

    private fun indexOf(text: CharArray, marker: String, from: Int): Int {
        for (index in from..text.size - marker.length) {
            if (marker.indices.all { text[index + it] == marker[it] }) return index
        }
        return -1
    }

    private fun byte(value: Int): ByteArray = byteArrayOf(value.toByte())

    private class CharArrayView(private val chars: CharArray, private val start: Int = 0, private val end: Int = chars.size) : CharSequence {
        override val length: Int
            get() = end - start

        override fun get(index: Int): Char = chars[start + index]

        override fun subSequence(startIndex: Int, endIndex: Int): CharSequence = CharArrayView(chars, start + startIndex, start + endIndex)
    }
}
