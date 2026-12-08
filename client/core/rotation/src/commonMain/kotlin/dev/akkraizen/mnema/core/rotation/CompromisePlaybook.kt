package dev.akkraizen.mnema.core.rotation

import dev.akkraizen.mnema.core.common.TimeProvider
import dev.akkraizen.mnema.core.crypto.RecordId
import dev.akkraizen.mnema.core.graph.GraphAnalysis
import dev.akkraizen.mnema.core.graph.GraphStorage
import dev.akkraizen.mnema.core.model.ItemId
import dev.akkraizen.mnema.core.vault.VaultSession
import dev.akkraizen.mnema.core.vault.VaultState
import kotlinx.coroutines.flow.first

class CompromisePlaybook(
    private val session: VaultSession,
    documents: WorkflowDocuments,
    private val graph: GraphStorage,
    private val time: TimeProvider,
) {
    private val store = WorkflowStore(documents)

    suspend fun playbooks(): List<Compromise> =
        store.ofType<WorkflowDocument.CompromiseRecord>().map { (id, record) -> record.toCompromise(id) }.sortedByDescending { it.updatedAtMillis }

    suspend fun playbook(id: RecordId): Compromise = playbooks().firstOrNull { it.id == id } ?: throw RotationException.NotFound()

    suspend fun start(itemId: ItemId): Compromise {
        val existing = existingItems()
        if (itemId !in existing) throw RotationException.InvalidAccount()
        playbooks().firstOrNull { it.itemId == itemId && !it.finished }?.let { return it }
        val order = GraphAnalysis.exposure(graph.graph.first().restrictedTo(existing), itemId)
        val now = time.nowMillis()
        val record = WorkflowDocument.CompromiseRecord(
            itemId = itemId.value,
            steps = order.map { WorkflowDocument.CompromiseStepRecord(it.value) },
            startedAtMillis = now,
            updatedAtMillis = now,
        )
        return record.toCompromise(store.save(null, record))
    }

    suspend fun setDone(id: RecordId, itemId: ItemId, done: Boolean): Compromise {
        val record = record(id)
        if (record.steps.none { it.itemId == itemId.value }) throw RotationException.NotFound()
        val updated = record.copy(
            steps = record.steps.map { if (it.itemId == itemId.value) it.copy(done = done) else it },
            updatedAtMillis = time.nowMillis(),
        )
        store.save(id, updated)
        return updated.toCompromise(id)
    }

    suspend fun close(id: RecordId) {
        record(id)
        store.delete(id)
    }

    private suspend fun record(id: RecordId): WorkflowDocument.CompromiseRecord =
        store.ofType<WorkflowDocument.CompromiseRecord>()[id] ?: throw RotationException.NotFound()

    private fun existingItems(): Set<ItemId> = (session.state.value as? VaultState.Unlocked)?.items?.map { it.id }?.toSet().orEmpty()

    private fun WorkflowDocument.CompromiseRecord.toCompromise(id: RecordId) = Compromise(
        id = id,
        itemId = ItemId.parse(itemId),
        steps = steps.map { CompromiseStep(ItemId.parse(it.itemId), it.done) },
        startedAtMillis = startedAtMillis,
        updatedAtMillis = updatedAtMillis,
    )
}
