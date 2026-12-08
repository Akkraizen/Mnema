package dev.akkraizen.mnema.core.rotation

import dev.akkraizen.mnema.core.crypto.Crypto
import dev.akkraizen.mnema.core.crypto.RecordId

class InMemoryWorkflowDocuments(private val crypto: Crypto) : WorkflowDocuments {
    val documents = linkedMapOf<RecordId, ByteArray>()

    override suspend fun all(): Map<RecordId, ByteArray> = documents.mapValues { it.value.copyOf() }

    override suspend fun save(id: RecordId?, content: ByteArray): RecordId {
        val target = id ?: RecordId.random(crypto)
        documents[target] = content.copyOf()
        return target
    }

    override suspend fun delete(id: RecordId) {
        documents.remove(id)
    }
}
