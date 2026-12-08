package dev.akkraizen.mnema.core.rotation

import dev.akkraizen.mnema.core.common.TimeProvider
import dev.akkraizen.mnema.core.crypto.Crypto
import dev.akkraizen.mnema.core.vault.VaultSession
import dev.akkraizen.mnema.core.vault.VaultState
import kotlinx.coroutines.flow.first

class ReminderSync(
    private val session: VaultSession,
    documents: WorkflowDocuments,
    private val scheduler: ReminderScheduler,
    private val crypto: Crypto,
    private val time: TimeProvider,
) {
    private val store = WorkflowStore(documents)

    suspend fun run() {
        val state = session.state.first() as? VaultState.Unlocked ?: return
        val now = time.nowMillis()
        val desired = ExpiryTracker.entries(state.items, now).flatMap { entry ->
            OFFSETS_DAYS.mapNotNull { days ->
                val due = entry.date.toEpochMillisUtc() + NOTIFY_HOUR_MILLIS - days * MILLIS_PER_DAY
                if (due > now) "${entry.itemId.value}:${entry.date.toEpochMillisUtc()}:$days" to due else null
            }
        }.toMap()
        val indexes = store.ofType<WorkflowDocument.ReminderIndex>()
        val indexId = indexes.keys.firstOrNull()
        val known = indexes.values.firstOrNull()?.reminders.orEmpty().associateBy { it.key }
        val remote = scheduler.list()
        val kept = mutableListOf<WorkflowDocument.ReminderEntry>()
        for ((key, due) in desired) {
            val existing = known[key]
            if (existing != null && existing.reminderId in remote) {
                kept += existing
            } else {
                val id = crypto.randomBytes(ID_BYTES).joinToString("") { (it.toInt() and 0xff).toString(16).padStart(2, '0') }
                scheduler.put(id, due)
                kept += WorkflowDocument.ReminderEntry(key, id, due)
            }
        }
        val keptIds = kept.map { it.reminderId }.toSet()
        remote.filter { it !in keptIds }.forEach { scheduler.delete(it) }
        val index = WorkflowDocument.ReminderIndex(kept.sortedBy { it.key })
        if (indexes.values.firstOrNull() != index) store.save(indexId, index)
    }

    companion object {
        val OFFSETS_DAYS = listOf(7L, 1L)
        private const val MILLIS_PER_DAY = 86_400_000L
        private const val NOTIFY_HOUR_MILLIS = 9L * 60 * 60 * 1000
        private const val ID_BYTES = 16
    }
}
