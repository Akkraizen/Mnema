package dev.akkraizen.mnema.core.sync

import dev.akkraizen.mnema.core.common.SecretBytes

internal class SyncCredentials(val authKey: SecretBytes, val token: String?) : AutoCloseable {
    fun encode(): ByteArray {
        val tokenBytes = token?.encodeToByteArray() ?: ByteArray(0)
        return authKey.read { key -> key + tokenBytes }
    }

    fun withToken(token: String?): SyncCredentials = SyncCredentials(authKey.copy(), token)

    fun sameKey(other: SecretBytes): Boolean = authKey.read { mine -> other.read { theirs -> mine.contentEquals(theirs) } }

    override fun close() = authKey.wipe()

    override fun toString(): String = "SyncCredentials(***)"

    companion object {
        const val AUTH_KEY_SIZE = 32

        fun decode(bytes: ByteArray): SyncCredentials? {
            if (bytes.size < AUTH_KEY_SIZE) return null
            val key = SecretBytes.copyOf(bytes.copyOfRange(0, AUTH_KEY_SIZE))
            val token = bytes.copyOfRange(AUTH_KEY_SIZE, bytes.size).takeIf { it.isNotEmpty() }?.decodeToString()
            bytes.fill(0)
            return SyncCredentials(key, token)
        }
    }
}
