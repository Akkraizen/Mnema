package dev.akkraizen.mnema.server.vault.domain

interface SessionRepository {
    suspend fun create(tokenDigest: String, deviceId: String, nowMillis: Long)

    suspend fun deviceFor(tokenDigest: String): String?

    suspend fun revoke(tokenDigest: String)
}
