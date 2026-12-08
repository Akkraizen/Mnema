package dev.akkraizen.mnema.core.rotation

import dev.akkraizen.mnema.core.common.TimeProvider
import dev.akkraizen.mnema.core.common.Utf8
import dev.akkraizen.mnema.core.crypto.RecordId
import dev.akkraizen.mnema.core.model.EmailAddress
import dev.akkraizen.mnema.core.model.ItemId
import dev.akkraizen.mnema.core.model.Login
import dev.akkraizen.mnema.core.model.Secret
import dev.akkraizen.mnema.core.vault.AutofillFields
import dev.akkraizen.mnema.core.vault.VaultSession
import dev.akkraizen.mnema.core.vault.VaultState

class PasswordChangeEngine(
    private val session: VaultSession,
    documents: WorkflowDocuments,
    private val time: TimeProvider,
) {
    private val store = WorkflowStore(documents)

    suspend fun changes(): List<PasswordChange> =
        store.ofType<WorkflowDocument.PasswordChangeRecord>().map { (id, record) -> record.toChange(id) }.sortedByDescending { it.updatedAtMillis }

    suspend fun changeFor(itemId: ItemId): PasswordChange? = changes().firstOrNull { it.itemId == itemId }

    suspend fun start(itemId: ItemId, pending: Secret): PasswordChange {
        val payload = item(itemId)?.payload
        if (payload !is Login && payload !is EmailAddress) throw RotationException.InvalidAccount()
        if (pending.isEmpty) throw RotationException.InvalidAccount()
        if (changeFor(itemId) != null) throw RotationException.AlreadyRunning()
        val now = time.nowMillis()
        val bytes = pending.read { Utf8.encode(it) }
        val record = WorkflowDocument.PasswordChangeRecord(itemId.value, bytes, startedAtMillis = now, updatedAtMillis = now)
        return try {
            record.toChange(store.save(null, record))
        } finally {
            bytes.fill(0)
        }
    }

    suspend fun confirmChanged(id: RecordId): PasswordChange {
        val record = record(id)
        val changed = if (record.step == PasswordChangeStep.PENDING) {
            record.copy(PasswordChangeStep.CHANGED_ON_SITE, time.nowMillis()).also { store.save(id, it) }
        } else {
            record
        }
        val change = changed.toChange(id)
        commit(change)
        return change
    }

    suspend fun cancel(id: RecordId) {
        val record = record(id)
        if (record.step != PasswordChangeStep.PENDING) throw RotationException.WrongStep()
        store.delete(id)
    }

    private suspend fun commit(change: PasswordChange) {
        val current = item(change.itemId)
        if (current != null) {
            val updated = AutofillFields.withPassword(current.payload, change.pendingPassword.copy(), time.nowMillis()) ?: throw RotationException.InvalidAccount()
            session.updateItem(change.itemId, updated)
        }
        store.delete(change.id)
    }

    private suspend fun record(id: RecordId): WorkflowDocument.PasswordChangeRecord =
        store.ofType<WorkflowDocument.PasswordChangeRecord>()[id] ?: throw RotationException.NotFound()

    private fun item(id: ItemId) = (session.state.value as? VaultState.Unlocked)?.items?.firstOrNull { it.id == id }

    private fun WorkflowDocument.PasswordChangeRecord.toChange(id: RecordId) = PasswordChange(
        id = id,
        itemId = ItemId.parse(itemId),
        pendingPassword = Secret.takeOwnership(Utf8.decode(pendingPassword)),
        step = step,
        startedAtMillis = startedAtMillis,
        updatedAtMillis = updatedAtMillis,
    )
}
