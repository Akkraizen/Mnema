package dev.akkraizen.mnema.core.rotation

interface TelegramGateway {
    val isSupported: Boolean

    suspend fun open(credentials: TelegramApiCredentials, session: TelegramSessionData): TelegramConnection
}
