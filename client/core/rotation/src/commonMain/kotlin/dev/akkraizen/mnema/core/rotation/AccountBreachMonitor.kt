package dev.akkraizen.mnema.core.rotation

import dev.akkraizen.mnema.core.common.SecretChars
import dev.akkraizen.mnema.core.common.Utf8
import dev.akkraizen.mnema.core.graph.audit.AccountBreach
import dev.akkraizen.mnema.core.graph.audit.BreachCheckUnavailable
import dev.akkraizen.mnema.core.graph.audit.BreachKeyRejected
import dev.akkraizen.mnema.core.graph.audit.BreachedAccounts
import dev.akkraizen.mnema.core.graph.audit.MailboxAddresses
import dev.akkraizen.mnema.core.model.Item
import dev.akkraizen.mnema.core.model.ItemId

class AccountBreachMonitor(documents: WorkflowDocuments, private val accounts: BreachedAccounts) {
    private val store = WorkflowStore(documents)

    suspend fun isConfigured(): Boolean = record() != null

    suspend fun configure(apiKey: SecretChars) {
        if (apiKey.read { chars -> chars.all(Char::isWhitespace) }) throw BreachKeyRejected()
        accounts.verify(apiKey)
        val bytes = apiKey.encodeToUtf8().use { encoded -> encoded.read { it.copyOf() } }
        try {
            store.save(record()?.first, WorkflowDocument.BreachMonitorKey(bytes))
        } finally {
            bytes.fill(0)
        }
    }

    suspend fun remove() {
        store.ofType<WorkflowDocument.BreachMonitorKey>().keys.forEach { store.delete(it) }
    }

    suspend fun check(items: List<Item>): Map<ItemId, List<AccountBreach>> {
        val key = record()?.second ?: throw BreachCheckUnavailable("no API key is set")
        val addresses = MailboxAddresses.of(items)
        val result = mutableMapOf<ItemId, List<AccountBreach>>()
        try {
            SecretChars.takeOwnership(Utf8.decode(key.apiKey)).use { apiKey ->
                for ((address, ids) in addresses) {
                    val breaches = accounts.breaches(apiKey, address)
                    ids.forEach { result[it] = breaches }
                }
            }
        } finally {
            key.apiKey.fill(0)
        }
        return result
    }

    private suspend fun record() = store.ofType<WorkflowDocument.BreachMonitorKey>().entries.minByOrNull { it.key.toString() }?.toPair()
}
