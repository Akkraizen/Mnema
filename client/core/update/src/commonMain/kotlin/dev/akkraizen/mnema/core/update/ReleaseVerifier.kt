package dev.akkraizen.mnema.core.update

import dev.akkraizen.mnema.core.crypto.Crypto

class ReleaseVerifier(private val crypto: Crypto, private val signer: ReleaseSigner) {
    fun verify(message: ByteArray, armoredSignature: String): Boolean {
        val signature = try {
            SshSignature.parse(armoredSignature)
        } catch (error: MalformedSignatureException) {
            return false
        }
        if (signature.namespace != NAMESPACE) return false
        if (!signer.matchesWireKey(signature.publicKey)) return false
        val digest = when (signature.hashAlgorithm) {
            "sha512" -> crypto.sha512(message)
            "sha256" -> crypto.sha256(message)
            else -> return false
        }
        val raw = rawSignature(signature.signature) ?: return false
        return crypto.ed25519Verify(signer.publicKey, signature.signedData(digest), raw)
    }

    private fun rawSignature(wire: ByteArray): ByteArray? = try {
        val reader = SshWireReader(wire)
        val type = reader.string().decodeToString()
        val raw = reader.string()
        if (type != ReleaseSigner.KEY_TYPE || !reader.exhausted) null else raw
    } catch (error: MalformedSignatureException) {
        null
    }

    companion object {
        const val NAMESPACE = "mnema-release"
    }
}
