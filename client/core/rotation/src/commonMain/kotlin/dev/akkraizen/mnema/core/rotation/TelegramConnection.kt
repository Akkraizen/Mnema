package dev.akkraizen.mnema.core.rotation

import dev.akkraizen.mnema.core.common.SecretChars
import kotlinx.coroutines.flow.StateFlow

interface TelegramConnection {
    val state: StateFlow<TelegramAuthState>

    suspend fun submitPhone(e164: String)

    suspend fun submitCode(code: String)

    suspend fun submitPassword(password: SecretChars)

    suspend fun currentPhone(): String

    suspend fun security(): TelegramSecurity

    suspend fun activeSessions(): List<ActiveTelegramSession>

    suspend fun terminateSession(id: Long)

    suspend fun close(): TelegramSessionData
}
