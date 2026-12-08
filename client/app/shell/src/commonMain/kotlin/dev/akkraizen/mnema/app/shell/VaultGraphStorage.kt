package dev.akkraizen.mnema.app.shell

import dev.akkraizen.mnema.core.crypto.RecordKind
import dev.akkraizen.mnema.core.graph.AccountGraph
import dev.akkraizen.mnema.core.graph.GraphCodec
import dev.akkraizen.mnema.core.graph.GraphStorage
import dev.akkraizen.mnema.core.graph.MalformedGraphException
import dev.akkraizen.mnema.core.vault.VaultException
import dev.akkraizen.mnema.core.vault.VaultSession
import dev.akkraizen.mnema.core.vault.VaultState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

class VaultGraphStorage(private val session: VaultSession) : GraphStorage {
    override val graph: Flow<AccountGraph> = combine(session.state, session.documentRevision) { state, _ -> state }
        .map { state -> if (state is VaultState.Unlocked) load(state) else AccountGraph.EMPTY }
        .distinctUntilChanged()

    override suspend fun save(graph: AccountGraph) {
        session.writeDocument(RecordKind.GRAPH, session.graphDocumentId(), GraphCodec.encode(graph))
    }

    private suspend fun load(state: VaultState.Unlocked): AccountGraph = try {
        val bytes = session.readDocument(session.graphDocumentId())
        if (bytes == null) AccountGraph.EMPTY else GraphCodec.decode(bytes).restrictedTo(state.items.map { it.id }.toSet())
    } catch (error: VaultException.NotUnlocked) {
        AccountGraph.EMPTY
    } catch (error: MalformedGraphException) {
        AccountGraph.EMPTY
    }
}
