package dev.akkraizen.mnema.app.shell

import dev.akkraizen.mnema.core.crypto.Crypto
import dev.akkraizen.mnema.core.crypto.RecordId
import dev.akkraizen.mnema.core.crypto.RecordKind
import dev.akkraizen.mnema.core.rotation.WorkflowDocuments
import dev.akkraizen.mnema.core.vault.VaultSession

class VaultWorkflowDocuments(private val session: VaultSession, private val crypto: Crypto) : WorkflowDocuments {
    override suspend fun all(): Map<RecordId, ByteArray> =
        session.documentIds(RecordKind.WORKFLOW).mapNotNull { id -> session.readDocument(id)?.let { id to it } }.toMap()

    override suspend fun save(id: RecordId?, content: ByteArray): RecordId {
        val target = id ?: RecordId.random(crypto)
        session.writeDocument(RecordKind.WORKFLOW, target, content)
        return target
    }

    override suspend fun delete(id: RecordId) = session.deleteDocument(id)
}
