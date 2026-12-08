package dev.akkraizen.mnema.core.rotation

import dev.akkraizen.mnema.core.common.TimeProvider
import dev.akkraizen.mnema.core.crypto.RecordId
import dev.akkraizen.mnema.core.graph.AccountGraph
import dev.akkraizen.mnema.core.graph.GraphStorage
import dev.akkraizen.mnema.core.model.EmailAddress
import dev.akkraizen.mnema.core.model.Item
import dev.akkraizen.mnema.core.model.ItemId
import dev.akkraizen.mnema.core.model.ItemStatus
import dev.akkraizen.mnema.core.model.Login
import dev.akkraizen.mnema.core.vault.VaultSession
import dev.akkraizen.mnema.core.vault.VaultState
import kotlinx.coroutines.flow.first

class AccountDeletionEngine(
    private val session: VaultSession,
    documents: WorkflowDocuments,
    private val graph: GraphStorage,
    private val time: TimeProvider,
) {
    private val store = WorkflowStore(documents)

    suspend fun deletions(): List<AccountDeletion> =
        store.ofType<WorkflowDocument.AccountDeletionRecord>().map { (id, record) -> record.toDeletion(id) }.sortedByDescending { it.updatedAtMillis }

    suspend fun start(itemId: ItemId): AccountDeletion {
        val items = items()
        val item = items.firstOrNull { it.id == itemId } ?: throw RotationException.InvalidAccount()
        if (item.payload !is Login && item.payload !is EmailAddress) throw RotationException.InvalidAccount()
        deletions().firstOrNull { it.itemId == itemId }?.let { return it }
        val current = graph.graph.first().restrictedTo(items.map { it.id }.toSet())
        val now = time.nowMillis()
        val record = WorkflowDocument.AccountDeletionRecord(
            itemId = itemId.value,
            steps = plan(current, itemId),
            startedAtMillis = now,
            updatedAtMillis = now,
        )
        return record.toDeletion(store.save(null, record))
    }

    suspend fun setDone(id: RecordId, step: Int, done: Boolean): AccountDeletion {
        val record = record(id)
        if (step !in record.steps.indices) throw RotationException.NotFound()
        val updated = record.copy(
            steps = record.steps.mapIndexed { index, it -> if (index == step) it.copy(done = done) else it },
            updatedAtMillis = time.nowMillis(),
        )
        store.save(id, updated)
        return updated.toDeletion(id)
    }

    suspend fun finish(id: RecordId) {
        val deletion = record(id).toDeletion(id)
        if (!deletion.ready) throw RotationException.WrongStep()
        val item = items().firstOrNull { it.id == deletion.itemId }
        if (item != null) {
            session.updateItem(item.id, item.payload, status = ItemStatus.CLOSED)
            val current = graph.graph.first()
            graph.save(current.withEdges(current.edges.filterNot { it.from == item.id || it.to == item.id }))
        }
        store.delete(id)
    }

    suspend fun cancel(id: RecordId) {
        record(id)
        store.delete(id)
    }

    private fun plan(graph: AccountGraph, itemId: ItemId): List<WorkflowDocument.DeletionStepRecord> {
        val dependents = graph.incoming(itemId).map { it.from }.distinct()
        val channels = graph.outgoing(itemId).filter { it.type.recoveryChannel }.map { it.to }.distinct()
        return dependents.map { WorkflowDocument.DeletionStepRecord(DeletionStepKind.MOVE_DEPENDENT, it.value) } +
            channels.map { WorkflowDocument.DeletionStepRecord(DeletionStepKind.DETACH_CHANNEL, it.value) } +
            WorkflowDocument.DeletionStepRecord(DeletionStepKind.DELETE_ON_SITE)
    }

    private suspend fun record(id: RecordId): WorkflowDocument.AccountDeletionRecord =
        store.ofType<WorkflowDocument.AccountDeletionRecord>()[id] ?: throw RotationException.NotFound()

    private fun items(): List<Item> = (session.state.value as? VaultState.Unlocked)?.items.orEmpty()

    private fun WorkflowDocument.AccountDeletionRecord.toDeletion(id: RecordId) = AccountDeletion(
        id = id,
        itemId = ItemId.parse(itemId),
        steps = steps.map { step -> DeletionStep(step.kind, step.itemId?.let(ItemId::parse), step.done) },
        startedAtMillis = startedAtMillis,
        updatedAtMillis = updatedAtMillis,
    )
}
