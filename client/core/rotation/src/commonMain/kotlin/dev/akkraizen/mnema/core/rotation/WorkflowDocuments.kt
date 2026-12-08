package dev.akkraizen.mnema.core.rotation

import dev.akkraizen.mnema.core.crypto.RecordId

interface WorkflowDocuments {
    suspend fun all(): Map<RecordId, ByteArray>

    suspend fun save(id: RecordId?, content: ByteArray): RecordId

    suspend fun delete(id: RecordId)
}
