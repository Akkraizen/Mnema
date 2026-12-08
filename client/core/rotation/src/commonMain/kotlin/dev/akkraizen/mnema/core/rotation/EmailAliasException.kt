package dev.akkraizen.mnema.core.rotation

import dev.akkraizen.mnema.core.common.MnemaException

sealed class EmailAliasException(message: String) : MnemaException(message) {
    class NotConfigured : EmailAliasException("no alias service is configured")

    class InvalidKey : EmailAliasException("the alias service refused the API key")

    class Refused : EmailAliasException("the alias service refused to create an alias")

    class Unavailable : EmailAliasException("the alias service could not be reached")
}
