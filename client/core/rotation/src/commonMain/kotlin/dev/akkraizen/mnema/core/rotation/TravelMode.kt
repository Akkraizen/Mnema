package dev.akkraizen.mnema.core.rotation

import dev.akkraizen.mnema.core.common.MnemaException
import dev.akkraizen.mnema.core.model.Item
import dev.akkraizen.mnema.core.model.ItemId
import dev.akkraizen.mnema.core.model.ItemTags
import dev.akkraizen.mnema.core.vault.Attachments
import dev.akkraizen.mnema.core.vault.ScheduledBackups
import dev.akkraizen.mnema.core.vault.SettingsStore
import dev.akkraizen.mnema.core.vault.VaultException
import dev.akkraizen.mnema.core.vault.VaultSession
import dev.akkraizen.mnema.core.vault.VaultState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class TravelMode(
    private val session: VaultSession,
    documents: WorkflowDocuments,
    private val sync: TravelSync,
    private val attachments: Attachments,
    private val backups: ScheduledBackups,
    private val settings: SettingsStore,
) {
    private val store = WorkflowStore(documents)
    private val mutex = Mutex()
    private val mutableState = MutableStateFlow(TravelState())

    val state: StateFlow<TravelState> = mutableState.asStateFlow()

    fun start(scope: CoroutineScope): Job = scope.launch {
        load()
        sync.completedSyncs.collect { sweepQuietly() }
    }

    suspend fun load() {
        mutableState.value = TravelState(enabled = enabled(), hidden = evicted().size)
    }

    suspend fun tags(): List<String> = ItemTags.normalize(store.ofType<WorkflowDocument.TravelTagsRecord>().values.flatMap { it.tags })

    suspend fun setTags(tags: List<String>) = mutex.withLock {
        val normalized = ItemTags.normalize(tags)
        val records = store.ofType<WorkflowDocument.TravelTagsRecord>().keys.sortedBy { it.toString() }
        records.drop(1).forEach { store.delete(it) }
        val primary = records.firstOrNull()
        when {
            normalized.isNotEmpty() -> store.save(primary, WorkflowDocument.TravelTagsRecord(normalized))
            primary != null -> store.delete(primary)
        }
    }

    suspend fun enable() = mutex.withLock {
        if (enabled()) return@withLock
        val tags = tags()
        if (tags.isEmpty()) throw TravelException(TravelFailure.NO_TAGS)
        if (!sync.connected()) throw TravelException(TravelFailure.NOT_CONNECTED)
        if (!sync.sync()) throw TravelException(TravelFailure.SYNC_FAILED)
        evictMatching(tags, all = true)
        backups.suspendAndPurge()
        settings.write(ENABLED_KEY, true.toString())
        load()
    }

    suspend fun disable() = mutex.withLock {
        if (!enabled()) return@withLock
        sync.forget(evicted().map(ItemId::parse))
        if (!sync.resync()) throw TravelException(TravelFailure.SYNC_FAILED)
        settings.write(ENABLED_KEY, null)
        settings.write(EVICTED_KEY, null)
        backups.resume()
        load()
    }

    suspend fun sweep() = mutex.withLock {
        if (!enabled() || session.state.value !is VaultState.Unlocked) return@withLock
        evictMatching(tags())
        load()
    }

    private suspend fun sweepQuietly() {
        try {
            sweep()
        } catch (error: MnemaException) {
            return
        }
    }

    private suspend fun evictMatching(tags: List<String>, all: Boolean = false) {
        val unlocked = session.state.value as? VaultState.Unlocked ?: throw VaultException.NotUnlocked()
        val wanted = tags.map { it.lowercase() }.toSet()
        val matching = (unlocked.items + unlocked.trash).filter { item -> item.tags.any { it.lowercase() in wanted } }
        val pending = sync.pending()
        val evictable = matching.filter { it.id !in pending }
        if (all && evictable.size < matching.size) throw TravelException(TravelFailure.SYNC_FAILED)
        if (evictable.isNotEmpty()) {
            val ids = evictable.map(Item::id)
            settings.write(EVICTED_KEY, (evicted() + ids.map(ItemId::value)).sorted().joinToString(","))
            attachments.evict(evictable.flatMap { item -> item.attachments.map { it.id } })
            session.evict(ids)
        }
    }

    private suspend fun enabled(): Boolean = settings.read(ENABLED_KEY)?.toBooleanStrictOrNull() ?: false

    private suspend fun evicted(): Set<String> = settings.read(EVICTED_KEY).orEmpty().split(',').filter { it.isNotEmpty() }.toSet()

    companion object {
        const val ENABLED_KEY = "travel.enabled"
        const val EVICTED_KEY = "travel.evicted"
    }
}
