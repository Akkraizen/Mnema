package dev.akkraizen.mnema.core.rotation

import dev.akkraizen.mnema.core.common.SecretChars
import dev.akkraizen.mnema.core.common.Utf8

class EmailAliases(documents: WorkflowDocuments, private val gateway: EmailAliasGateway) {
    private val store = WorkflowStore(documents)

    suspend fun setup(): EmailAliasSetup? = account()?.second?.let { EmailAliasSetup(it.service, it.domain) }

    suspend fun configure(service: EmailAliasService, apiKey: SecretChars, domain: String) {
        val cleanDomain = domain.trim().lowercase()
        require(!service.needsDomain || DOMAIN.matches(cleanDomain)) { "the alias domain is not valid" }
        gateway.verify(service, apiKey)
        val key = apiKey.encodeToUtf8().use { bytes -> bytes.read { it.copyOf() } }
        try {
            store.save(account()?.first, WorkflowDocument.EmailAliasAccount(service, key, if (service.needsDomain) cleanDomain else ""))
        } finally {
            key.fill(0)
        }
    }

    suspend fun remove() {
        account()?.first?.let { store.delete(it) }
    }

    suspend fun create(): String {
        val account = account()?.second ?: throw EmailAliasException.NotConfigured()
        try {
            val alias = SecretChars.takeOwnership(Utf8.decode(account.apiKey)).use { key -> gateway.create(account.service, key, account.domain) }
            return alias.trim().takeIf { ADDRESS.matches(it) } ?: throw EmailAliasException.Refused()
        } finally {
            account.apiKey.fill(0)
        }
    }

    private suspend fun account() = store.ofType<WorkflowDocument.EmailAliasAccount>().entries.firstOrNull()?.toPair()

    private companion object {
        val DOMAIN = Regex("[a-z0-9]([a-z0-9-]*[a-z0-9])?(\\.[a-z0-9]([a-z0-9-]*[a-z0-9])?)+")
        val ADDRESS = Regex("[^@\\s]+@[^@\\s]+\\.[^@\\s]+")
    }
}
