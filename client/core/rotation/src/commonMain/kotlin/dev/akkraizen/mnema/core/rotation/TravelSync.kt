package dev.akkraizen.mnema.core.rotation

import dev.akkraizen.mnema.core.model.ItemId
import kotlinx.coroutines.flow.Flow

interface TravelSync {
    val completedSyncs: Flow<Long>

    suspend fun connected(): Boolean

    suspend fun sync(): Boolean

    suspend fun resync(): Boolean

    suspend fun pending(): Set<ItemId>

    suspend fun forget(ids: Collection<ItemId>)
}
