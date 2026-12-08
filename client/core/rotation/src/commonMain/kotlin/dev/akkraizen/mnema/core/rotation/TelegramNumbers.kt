package dev.akkraizen.mnema.core.rotation

import dev.akkraizen.mnema.core.common.TimeProvider
import dev.akkraizen.mnema.core.crypto.RecordId
import dev.akkraizen.mnema.core.graph.AccountGraph
import dev.akkraizen.mnema.core.graph.EdgeType
import dev.akkraizen.mnema.core.graph.GraphEdge
import dev.akkraizen.mnema.core.graph.GraphStorage
import dev.akkraizen.mnema.core.model.Item
import dev.akkraizen.mnema.core.model.ItemId
import dev.akkraizen.mnema.core.model.Login
import dev.akkraizen.mnema.core.model.NumberStatus
import dev.akkraizen.mnema.core.model.PhoneNumber
import dev.akkraizen.mnema.core.vault.VaultSession
import dev.akkraizen.mnema.core.vault.VaultState
import kotlinx.coroutines.flow.first

class TelegramNumbers(
    private val session: VaultSession,
    documents: WorkflowDocuments,
    private val graph: GraphStorage,
    private val time: TimeProvider,
) {
    private val store = WorkflowStore(documents)

    suspend fun tracked(): List<TrackedNumber> = records().map { (_, record) -> record.toTracked() }

    suspend fun tracked(accountId: ItemId): TrackedNumber? = recordOf(accountId)?.second?.toTracked()

    suspend fun check(accountId: ItemId, connection: TelegramConnection): TrackedNumber {
        val items = items()
        if (items.firstOrNull { it.id == accountId }?.payload !is Login) throw TelegramAccountException()
        val phone = digits(connection.currentPhone())
        val security = connection.security()
        val existing = recordOf(accountId)
        val previous = existing?.second
        val current = graph.graph.first()
        val match = items.firstOrNull { item -> (item.payload as? PhoneNumber)?.let { it.status != NumberStatus.RELEASED && digits(it.number) == phone } == true }?.id
        val linked = previous?.numberId?.let(ItemId::parse) ?: linkedNumber(current, accountId, items)
        val left = linked?.takeIf { it != match }
        if (match != null) linkAccount(current, accountId, left, match)
        val now = time.nowMillis()
        val changed = previous != null && previous.phone != phone
        val record = WorkflowDocument.TelegramNumberRecord(
            accountId = accountId.value,
            phone = phone,
            numberId = match?.value,
            previousNumberId = left?.value ?: previous?.previousNumberId?.takeIf { it != match?.value },
            checkedAtMillis = now,
            changedAtMillis = if (changed) now else previous?.changedAtMillis,
            security = security,
        )
        store.save(existing?.first, record)
        return record.toTracked()
    }

    suspend fun releasePrevious(accountId: ItemId): TrackedNumber {
        val (id, record) = recordOf(accountId) ?: throw TelegramAccountException()
        val previousId = record.previousNumberId?.let(ItemId::parse) ?: return record.toTracked()
        val number = items().firstOrNull { it.id == previousId }?.payload as? PhoneNumber
        if (number != null) session.updateItem(previousId, number.copy(status = NumberStatus.RELEASED))
        val updated = record.copy(previousNumberId = null)
        store.save(id, updated)
        return updated.toTracked()
    }

    suspend fun forget(accountId: ItemId) {
        recordOf(accountId)?.first?.let { store.delete(it) }
    }

    private fun linkedNumber(current: AccountGraph, accountId: ItemId, items: List<Item>): ItemId? {
        val numbers = items.filter { it.payload is PhoneNumber }.map { it.id }.toSet()
        return current.outgoing(accountId).filter { it.type == EdgeType.USES_NUMBER && it.to in numbers }.map { it.to }.distinct().singleOrNull()
    }

    private suspend fun linkAccount(current: AccountGraph, accountId: ItemId, from: ItemId?, to: ItemId) {
        val moved = current.edges.filter { from != null && it.from == accountId && it.to == from }
        val updated = when {
            moved.isNotEmpty() -> current.withEdges(current.edges - moved.toSet() + moved.map { GraphEdge(accountId, to, it.type) })
            current.edges.none { it.from == accountId && it.to == to } -> current.with(GraphEdge(accountId, to, EdgeType.USES_NUMBER))
            else -> return
        }
        graph.save(updated)
    }

    private suspend fun records(): Map<RecordId, WorkflowDocument.TelegramNumberRecord> = store.ofType()

    private suspend fun recordOf(accountId: ItemId) = records().entries.firstOrNull { it.value.accountId == accountId.value }?.toPair()

    private suspend fun items(): List<Item> = (session.state.first() as? VaultState.Unlocked)?.items.orEmpty()

    private fun digits(phone: String): String = phone.filter { it.isDigit() }

    private fun WorkflowDocument.TelegramNumberRecord.toTracked() = TrackedNumber(
        accountId = ItemId.parse(accountId),
        phone = phone,
        numberId = numberId?.let(ItemId::parse),
        previousNumberId = previousNumberId?.let(ItemId::parse),
        checkedAtMillis = checkedAtMillis,
        changedAtMillis = changedAtMillis,
        security = security,
    )
}
