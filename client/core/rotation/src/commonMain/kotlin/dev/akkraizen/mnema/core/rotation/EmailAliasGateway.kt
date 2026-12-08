package dev.akkraizen.mnema.core.rotation

import dev.akkraizen.mnema.core.common.SecretChars

interface EmailAliasGateway {
    suspend fun verify(service: EmailAliasService, apiKey: SecretChars)

    suspend fun create(service: EmailAliasService, apiKey: SecretChars, domain: String): String
}
