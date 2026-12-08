package dev.akkraizen.mnema.core.graph.audit

import dev.akkraizen.mnema.core.common.SecretChars

interface BreachedAccounts {
    suspend fun verify(apiKey: SecretChars)

    suspend fun breaches(apiKey: SecretChars, address: String): List<AccountBreach>
}
