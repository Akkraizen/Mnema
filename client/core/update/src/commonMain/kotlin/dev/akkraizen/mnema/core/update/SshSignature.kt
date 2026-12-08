package dev.akkraizen.mnema.core.update

import kotlin.io.encoding.Base64

internal class SshSignature(
    val publicKey: ByteArray,
    val namespace: String,
    val reserved: ByteArray,
    val hashAlgorithm: String,
    val signature: ByteArray,
) {
    fun signedData(messageDigest: ByteArray): ByteArray =
        MAGIC +
            SshWireReader.encodeString(namespace.encodeToByteArray()) +
            SshWireReader.encodeString(reserved) +
            SshWireReader.encodeString(hashAlgorithm.encodeToByteArray()) +
            SshWireReader.encodeString(messageDigest)

    companion object {
        private const val BEGIN = "-----BEGIN SSH SIGNATURE-----"
        private const val END = "-----END SSH SIGNATURE-----"
        private const val VERSION = 1L
        private const val MAX_ARMORED_LENGTH = 16 * 1024
        private val MAGIC = "SSHSIG".encodeToByteArray()

        fun parse(armored: String): SshSignature {
            if (armored.length > MAX_ARMORED_LENGTH) throw MalformedSignatureException()
            val text = armored.trim()
            if (!text.startsWith(BEGIN) || !text.endsWith(END)) throw MalformedSignatureException()
            val body = text.removePrefix(BEGIN).removeSuffix(END).filterNot(Char::isWhitespace)
            val blob = try {
                Base64.Default.decode(body)
            } catch (error: IllegalArgumentException) {
                throw MalformedSignatureException()
            }
            val reader = SshWireReader(blob)
            if (!reader.fixed(MAGIC.size).contentEquals(MAGIC)) throw MalformedSignatureException()
            if (reader.uint32() != VERSION) throw MalformedSignatureException()
            val publicKey = reader.string()
            val namespace = reader.string().decodeToString()
            val reserved = reader.string()
            val hashAlgorithm = reader.string().decodeToString()
            val signature = reader.string()
            if (!reader.exhausted) throw MalformedSignatureException()
            return SshSignature(publicKey, namespace, reserved, hashAlgorithm, signature)
        }
    }
}
