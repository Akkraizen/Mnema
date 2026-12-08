package dev.akkraizen.mnema.app.shell

import dev.akkraizen.mnema.core.crypto.RecordId
import dev.akkraizen.mnema.core.model.ItemId
import dev.akkraizen.mnema.core.rotation.TravelSync
import dev.akkraizen.mnema.core.sync.SyncEngine
import kotlinx.coroutines.flow.Flow

class SyncTravelSync(private val engine: SyncEngine) : TravelSync {
    override val completedSyncs: Flow<Long> = engine.completedSyncs

    override suspend fun connected(): Boolean = engine.isConnected()

    override suspend fun sync(): Boolean = engine.syncNow()

    override suspend fun resync(): Boolean = engine.resync()

    override suspend fun pending(): Set<ItemId> = engine.pendingIds().map { ItemId.parse(it.toString()) }.toSet()

    override suspend fun forget(ids: Collection<ItemId>) = engine.forget(ids.map { RecordId.parse(it.value) })
}
