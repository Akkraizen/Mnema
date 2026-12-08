package dev.akkraizen.mnema.core.rotation

import dev.akkraizen.mnema.core.common.MnemaException

sealed class TelegramException(message: String) : MnemaException(message) {
    class Unsupported : TelegramException("Telegram tools are not available on this platform")

    class NotConfigured : TelegramException("api_id and api_hash are not set")

    class InvalidCode : TelegramException("Telegram rejected the code")

    class InvalidPassword : TelegramException("Telegram rejected the password")

    class Failed(val code: Int) : TelegramException("Telegram returned error $code")
}
