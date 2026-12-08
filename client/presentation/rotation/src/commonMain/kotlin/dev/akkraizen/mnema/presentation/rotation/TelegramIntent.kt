package dev.akkraizen.mnema.presentation.rotation

import dev.akkraizen.mnema.core.common.SecretChars
import dev.akkraizen.mnema.core.model.ItemId

sealed interface TelegramIntent {
    class Search(val query: String) : TelegramIntent

    class SearchChoices(val query: String) : TelegramIntent

    class Select(val accountId: ItemId?) : TelegramIntent

    class ConfigureApi(val apiId: String, val apiHash: SecretChars) : TelegramIntent

    class Connect(val masterPassword: SecretChars) : TelegramIntent

    class SubmitPhone(val phone: String) : TelegramIntent

    class SubmitLoginCode(val code: String) : TelegramIntent

    class SubmitTelegramPassword(val password: SecretChars) : TelegramIntent

    data object CheckNumber : TelegramIntent

    data object ReleasePrevious : TelegramIntent

    data object LoadSessions : TelegramIntent

    class TerminateSession(val id: Long) : TelegramIntent

    data object Disconnect : TelegramIntent

    data object DismissError : TelegramIntent
}
