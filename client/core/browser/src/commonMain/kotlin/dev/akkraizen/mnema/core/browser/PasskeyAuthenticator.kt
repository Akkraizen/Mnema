package dev.akkraizen.mnema.core.browser

import dev.akkraizen.mnema.core.common.SecretBytes
import dev.akkraizen.mnema.core.crypto.Crypto
import dev.akkraizen.mnema.core.model.Passkey
import dev.akkraizen.mnema.core.model.Secret

class PasskeyAuthenticator(private val crypto: Crypto) {
    class Registration(val passkey: Passkey, val response: BrowserResponse.PasskeyCreated) {
        override fun toString(): String = "Registration(***)"
    }

    fun register(origin: PasskeyOrigin, rpId: String, userHandle: ByteArray, userName: String, challenge: ByteArray, nowMillis: Long): Registration {
        val credentialId = crypto.randomBytes(CREDENTIAL_ID_BYTES)
        crypto.p256Generate().use { pair ->
            val attested = WebAuthnEncoding.bigEndian(credentialId.size.toLong(), 2).let { length ->
                ByteArray(AAGUID_BYTES) + length + credentialId + WebAuthnEncoding.coseKey(pair.publicKey)
            }
            val authenticatorData = crypto.sha256(rpId.encodeToByteArray()) + byteArrayOf(CREATE_FLAGS) + ByteArray(COUNTER_BYTES) + attested
            val clientData = WebAuthnEncoding.clientData(CREATE_TYPE, challenge, origin.origin)
            val privateKey = pair.privateKey.read { bytes -> Secret.takeOwnership(hexChars(bytes)) }
            val passkey = Passkey(
                credentialId = WebAuthnEncoding.encode(credentialId),
                rpId = rpId,
                userHandle = WebAuthnEncoding.encode(userHandle),
                userName = userName,
                privateKey = privateKey,
                createdAtMillis = nowMillis,
            )
            val response = BrowserResponse.PasskeyCreated(
                credentialId = passkey.credentialId,
                clientDataJson = WebAuthnEncoding.encode(clientData),
                attestationObject = WebAuthnEncoding.encode(WebAuthnEncoding.noneAttestation(authenticatorData)),
                authenticatorData = WebAuthnEncoding.encode(authenticatorData),
                publicKey = WebAuthnEncoding.encode(WebAuthnEncoding.spki(pair.publicKey)),
                algorithm = WebAuthnEncoding.ES256,
            )
            return Registration(passkey, response)
        }
    }

    fun assert(passkey: Passkey, origin: PasskeyOrigin, challenge: ByteArray): BrowserResponse.PasskeyAssertion {
        val authenticatorData = crypto.sha256(passkey.rpId.encodeToByteArray()) + byteArrayOf(GET_FLAGS) + ByteArray(COUNTER_BYTES)
        val clientData = WebAuthnEncoding.clientData(GET_TYPE, challenge, origin.origin)
        val signature = privateKey(passkey).use { key -> crypto.p256Sign(key, authenticatorData + crypto.sha256(clientData)) }
        return BrowserResponse.PasskeyAssertion(
            credentialId = passkey.credentialId,
            clientDataJson = WebAuthnEncoding.encode(clientData),
            authenticatorData = WebAuthnEncoding.encode(authenticatorData),
            signature = WebAuthnEncoding.encode(WebAuthnEncoding.derSignature(signature)),
            userHandle = passkey.userHandle,
        )
    }

    private fun privateKey(passkey: Passkey): SecretBytes = passkey.privateKey.read { chars ->
        require(chars.size == 2 * PRIVATE_KEY_BYTES && chars.all { it in '0'..'9' || it in 'a'..'f' }) { "The passkey is damaged" }
        SecretBytes.takeOwnership(ByteArray(PRIVATE_KEY_BYTES) { index -> ((nibble(chars[2 * index]) shl 4) or nibble(chars[2 * index + 1])).toByte() })
    }

    private fun nibble(char: Char): Int = if (char in '0'..'9') char - '0' else char - 'a' + 10

    private fun hexChars(bytes: ByteArray): CharArray = CharArray(bytes.size * 2) { index ->
        val value = (bytes[index / 2].toInt() shr (if (index % 2 == 0) 4 else 0)) and 0xF
        HEX[value]
    }

    companion object {
        private const val HEX = "0123456789abcdef"
        private const val CREDENTIAL_ID_BYTES = 16
        private const val PRIVATE_KEY_BYTES = 32
        private const val AAGUID_BYTES = 16
        private const val COUNTER_BYTES = 4
        private const val CREATE_FLAGS: Byte = 0x5D
        private const val GET_FLAGS: Byte = 0x1D
        private const val CREATE_TYPE = "webauthn.create"
        private const val GET_TYPE = "webauthn.get"
    }
}
