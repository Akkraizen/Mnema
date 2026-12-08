package dev.akkraizen.mnema.core.rotation

import dev.akkraizen.mnema.core.crypto.RecordId

internal class WorkflowStore(private val documents: WorkflowDocuments) {
    suspend fun all(): Map<RecordId, WorkflowDocument> = documents.all().mapNotNull { (id, bytes) ->
        val decoded = WorkflowCodec.decode(bytes)
        bytes.fill(0)
        decoded?.let { id to it }
    }.toMap()

    suspend inline fun <reified T : WorkflowDocument> ofType(): Map<RecordId, T> = all().mapNotNull { (id, document) -> (document as? T)?.let { id to it } }.toMap()

    suspend fun save(id: RecordId?, document: WorkflowDocument): RecordId {
        val bytes = WorkflowCodec.encode(document)
        return try {
            documents.save(id, bytes)
        } finally {
            bytes.fill(0)
        }
    }

    suspend fun delete(id: RecordId) = documents.delete(id)
}
