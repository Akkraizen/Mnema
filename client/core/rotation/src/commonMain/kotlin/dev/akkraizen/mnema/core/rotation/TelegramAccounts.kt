package dev.akkraizen.mnema.core.rotation

import dev.akkraizen.mnema.core.common.SecretBytes
import dev.akkraizen.mnema.core.common.SecretChars
import dev.akkraizen.mnema.core.crypto.Crypto
import dev.akkraizen.mnema.core.model.ItemId

class TelegramAccounts(
    documents: WorkflowDocuments,
    private val gateway: TelegramGateway,
    private val crypto: Crypto,
) {
    private val store = WorkflowStore(documents)

    val isSupported: Boolean
        get() = gateway.isSupported

    suspend fun isConfigured(): Boolean = store.ofType<WorkflowDocument.TelegramApi>().isNotEmpty()

    suspend fun configure(apiId: Int, apiHash: SecretChars) {
        require(apiId > 0) { "api_id must be positive" }
        val existing = store.ofType<WorkflowDocument.TelegramApi>().keys.firstOrNull()
        val hash = apiHash.encodeToUtf8().use { bytes -> bytes.read { it.copyOf() } }
        try {
            store.save(existing, WorkflowDocument.TelegramApi(apiId, hash))
        } finally {
            hash.fill(0)
        }
    }

    suspend fun sessionAccounts(): List<ItemId> = store.ofType<WorkflowDocument.TelegramSession>().values.map { ItemId.parse(it.accountId) }

    suspend fun connect(accountId: ItemId): TelegramConnection {
        if (!gateway.isSupported) throw TelegramException.Unsupported()
        val api = store.ofType<WorkflowDocument.TelegramApi>().values.firstOrNull() ?: throw TelegramException.NotConfigured()
        val session = sessionDocument(accountId)?.second
        val data = if (session == null) {
            TelegramSessionData(SecretBytes.takeOwnership(crypto.randomBytes(DATABASE_KEY_SIZE)), SecretBytes.copyOf(ByteArray(0)))
        } else {
            TelegramSessionData(SecretBytes.copyOf(session.databaseKey), SecretBytes.copyOf(session.files))
        }
        return TelegramApiCredentials(api.apiId, SecretBytes.copyOf(api.apiHash)).use { credentials -> gateway.open(credentials, data) }
    }

    suspend fun disconnect(accountId: ItemId, connection: TelegramConnection) {
        val (key, files) = connection.close().use { data -> data.databaseKey.read { it.copyOf() } to data.files.read { it.copyOf() } }
        try {
            store.save(sessionDocument(accountId)?.first, WorkflowDocument.TelegramSession(accountId.value, key, files))
        } finally {
            key.fill(0)
            files.fill(0)
        }
    }

    suspend fun forget(accountId: ItemId) {
        sessionDocument(accountId)?.first?.let { store.delete(it) }
    }

    private suspend fun sessionDocument(accountId: ItemId) =
        store.ofType<WorkflowDocument.TelegramSession>().entries.firstOrNull { it.value.accountId == accountId.value }?.toPair()

    companion object {
        const val DATABASE_KEY_SIZE = 32
    }
}
