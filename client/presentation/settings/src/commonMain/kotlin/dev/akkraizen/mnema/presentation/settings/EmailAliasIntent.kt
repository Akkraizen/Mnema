package dev.akkraizen.mnema.presentation.settings

import dev.akkraizen.mnema.core.common.SecretChars
import dev.akkraizen.mnema.core.rotation.EmailAliasService

sealed interface EmailAliasIntent {
    class Configure(val service: EmailAliasService, val apiKey: SecretChars, val domain: String) : EmailAliasIntent

    data object Remove : EmailAliasIntent

    data object DismissError : EmailAliasIntent
}
