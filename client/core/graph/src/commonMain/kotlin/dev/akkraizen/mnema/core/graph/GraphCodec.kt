package dev.akkraizen.mnema.core.graph

import dev.akkraizen.mnema.core.model.ItemId
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.cbor.Cbor

object GraphCodec {
    const val CURRENT_VERSION = 2
    private const val FIRST_VERSION = 1

    private val cbor = Cbor {}
    private val versionReader = Cbor { ignoreUnknownKeys = true }

    fun encode(graph: AccountGraph): ByteArray = cbor.encodeToByteArray(
        GraphDocument.serializer(),
        GraphDocument(CURRENT_VERSION, graph.edges.toDocuments(), graph.dismissed.toDocuments()),
    )

    fun decode(bytes: ByteArray): AccountGraph {
        val version = decodeOrThrow(bytes) { versionReader.decodeFromByteArray(VersionDocument.serializer(), it) }.version
        return when (version) {
            FIRST_VERSION -> decodeOrThrow(bytes) { cbor.decodeFromByteArray(GraphDocumentV1.serializer(), it).let { document -> AccountGraph(document.edges.toEdges()) } }
            CURRENT_VERSION -> decodeOrThrow(bytes) { cbor.decodeFromByteArray(GraphDocument.serializer(), it).let { document -> AccountGraph(document.edges.toEdges(), document.dismissed.toEdges()) } }
            else -> throw MalformedGraphException("unsupported graph version $version")
        }
    }

    private fun Collection<GraphEdge>.toDocuments(): List<EdgeDocument> =
        sortedWith(compareBy({ it.from.value }, { it.to.value }, { it.type })).map { EdgeDocument(it.from.value, it.to.value, it.type) }

    private fun List<EdgeDocument>.toEdges(): List<GraphEdge> = map { GraphEdge(ItemId.parse(it.from), ItemId.parse(it.to), it.type) }

    private inline fun <T> decodeOrThrow(bytes: ByteArray, block: (ByteArray) -> T): T = try {
        block(bytes)
    } catch (error: SerializationException) {
        throw MalformedGraphException("the graph is not a valid document")
    } catch (error: IllegalArgumentException) {
        throw MalformedGraphException("the graph holds an invalid value")
    } catch (error: IndexOutOfBoundsException) {
        throw MalformedGraphException("the graph is truncated")
    } catch (error: IllegalStateException) {
        throw MalformedGraphException("the graph is not a valid document")
    }

    @Serializable
    private class VersionDocument(val version: Int)

    @Serializable
    private class GraphDocumentV1(val version: Int, val edges: List<EdgeDocument>)

    @Serializable
    private class GraphDocument(val version: Int, val edges: List<EdgeDocument>, val dismissed: List<EdgeDocument>)

    @Serializable
    private class EdgeDocument(val from: String, val to: String, val type: EdgeType)
}
