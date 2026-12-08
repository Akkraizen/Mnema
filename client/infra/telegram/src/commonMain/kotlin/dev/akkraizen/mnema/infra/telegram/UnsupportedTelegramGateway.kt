package dev.akkraizen.mnema.infra.telegram

import dev.akkraizen.mnema.core.rotation.TelegramApiCredentials
import dev.akkraizen.mnema.core.rotation.TelegramConnection
import dev.akkraizen.mnema.core.rotation.TelegramException
import dev.akkraizen.mnema.core.rotation.TelegramGateway
import dev.akkraizen.mnema.core.rotation.TelegramSessionData

object UnsupportedTelegramGateway : TelegramGateway {
    override val isSupported: Boolean = false

    override suspend fun open(credentials: TelegramApiCredentials, session: TelegramSessionData): TelegramConnection =
        throw TelegramException.Unsupported()
}
