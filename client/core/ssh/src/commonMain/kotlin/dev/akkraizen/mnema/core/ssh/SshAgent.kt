package dev.akkraizen.mnema.core.ssh

import dev.akkraizen.mnema.core.crypto.Crypto
import dev.akkraizen.mnema.core.model.Server
import dev.akkraizen.mnema.core.vault.VaultSession
import dev.akkraizen.mnema.core.vault.VaultState
import kotlin.io.encoding.Base64

class SshAgent(private val session: VaultSession, private val crypto: Crypto, private val approvals: SshApprovals) {
    fun identities(): List<SshIdentity> = servers().mapNotNull { (item, server) ->
        val privateKey = server.privateKey ?: return@mapNotNull null
        if (privateKey.isWiped || privateKey.isEmpty) return@mapNotNull null
        try {
            privateKey.read { OpenSshKeyParser.parse(it) }.use { key -> SshIdentity(item, server.title, fingerprint(key.publicBlob), key.publicBlob) }
        } catch (error: SshKeyException) {
            null
        }
    }

    suspend fun handle(message: ByteArray): ByteArray {
        if (message.isEmpty()) return FAILURE
        return try {
            when (message[0].toInt()) {
                REQUEST_IDENTITIES -> identitiesAnswer()
                SIGN_REQUEST -> sign(SshReader(message, 1))
                else -> FAILURE
            }
        } catch (error: SshKeyException) {
            FAILURE
        }
    }

    private fun identitiesAnswer(): ByteArray {
        val identities = identities()
        val writer = SshWriter().byte(IDENTITIES_ANSWER).uint32(identities.size.toLong())
        identities.forEach { writer.string(it.publicBlob).text(it.title) }
        return writer.toByteArray()
    }

    private suspend fun sign(reader: SshReader): ByteArray {
        val blob = reader.string()
        val data = reader.string()
        val flags = reader.uint32()
        val identity = identities().firstOrNull { it.publicBlob.contentEquals(blob) } ?: return FAILURE
        if (!approvals.ask(SshSignApproval(identity.title, identity.fingerprint, userOf(data)))) return FAILURE
        val server = servers().firstOrNull { it.first == identity.itemId }?.second ?: return FAILURE
        val privateKey = server.privateKey?.takeUnless { it.isWiped } ?: return FAILURE
        val signature = privateKey.read { OpenSshKeyParser.parse(it) }.use { key -> key.sign(crypto, data, flags) } ?: return FAILURE
        return SshWriter().byte(SIGN_RESPONSE).string(signature).toByteArray()
    }

    private fun servers() = (session.state.value as? VaultState.Unlocked)?.items.orEmpty()
        .mapNotNull { item -> (item.payload as? Server)?.let { item.id to it } }

    private fun fingerprint(blob: ByteArray): String = "SHA256:" + Base64.Default.encode(crypto.sha256(blob)).trimEnd('=')

    private fun userOf(data: ByteArray): String? = try {
        val reader = SshReader(data)
        reader.string()
        if (reader.byte() == USERAUTH_REQUEST) reader.text().take(MAX_USER_LENGTH).filter { !it.isISOControl() } else null
    } catch (error: SshKeyException) {
        null
    }

    companion object {
        const val FAILURE_CODE = 5
        private const val REQUEST_IDENTITIES = 11
        private const val IDENTITIES_ANSWER = 12
        private const val SIGN_REQUEST = 13
        private const val SIGN_RESPONSE = 14
        private const val USERAUTH_REQUEST = 50
        private const val MAX_USER_LENGTH = 64
        val FAILURE = byteArrayOf(FAILURE_CODE.toByte())
    }
}
