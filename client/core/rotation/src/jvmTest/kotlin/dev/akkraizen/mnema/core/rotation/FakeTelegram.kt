package dev.akkraizen.mnema.core.rotation

import dev.akkraizen.mnema.core.common.SecretBytes
import dev.akkraizen.mnema.core.common.SecretChars
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

class FakeTelegram(var phone: String) : TelegramGateway, TelegramConnection {
    var security = TelegramSecurity(hasPassword = true, hasRecoveryEmail = true, selfDestructDays = 365)
    var opened = 0
    var lastSession: ByteArray? = null
    val sessions = mutableListOf(
        ActiveTelegramSession(1, current = true, passwordPending = false, "Mnema 1.0", "Mnema", "", "", "", 0, 0),
        ActiveTelegramSession(2, current = false, passwordPending = false, "Telegram Desktop", "PC", "Windows", "Somewhere", "192.0.2.1", 0, 0),
    )
    private val mutableState = MutableStateFlow(TelegramAuthState.READY)

    override val isSupported: Boolean = true

    override suspend fun open(credentials: TelegramApiCredentials, session: TelegramSessionData): TelegramConnection {
        opened++
        lastSession = session.files.read { it.copyOf() }
        return this
    }

    override val state: StateFlow<TelegramAuthState> = mutableState

    override suspend fun submitPhone(e164: String) = Unit

    override suspend fun submitCode(code: String) = Unit

    override suspend fun submitPassword(password: SecretChars) = Unit

    override suspend fun currentPhone(): String = phone

    override suspend fun security(): TelegramSecurity = security

    override suspend fun activeSessions(): List<ActiveTelegramSession> = sessions.toList()

    override suspend fun terminateSession(id: Long) {
        if (sessions.firstOrNull { it.id == id }?.current != false) throw TelegramException.Failed(400)
        sessions.removeAll { it.id == id }
    }

    override suspend fun close(): TelegramSessionData = TelegramSessionData(SecretBytes.copyOf(ByteArray(32) { 1 }), SecretBytes.copyOf(byteArrayOf(4, 2)))
}
