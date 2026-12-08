package dev.akkraizen.mnema.core.graph

import kotlinx.coroutines.flow.Flow

interface GraphStorage {
    val graph: Flow<AccountGraph>

    suspend fun save(graph: AccountGraph)
}
