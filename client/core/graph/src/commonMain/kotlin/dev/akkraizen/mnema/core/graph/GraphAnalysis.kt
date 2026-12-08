package dev.akkraizen.mnema.core.graph

import dev.akkraizen.mnema.core.model.ItemId

object GraphAnalysis {
    fun blastRadius(graph: AccountGraph, lost: ItemId): Set<ItemId> = blastRadius(graph, setOf(lost)) - lost

    fun blastRadius(graph: AccountGraph, lost: Set<ItemId>): Set<ItemId> {
        val down = lost.toMutableSet()
        val candidates = graph.edges.map { it.from }.toSet()
        var changed = true
        while (changed) {
            changed = false
            for (node in candidates) {
                if (node in down) continue
                val outgoing = graph.outgoing(node)
                val access = outgoing.filter { !it.type.recoveryChannel }
                val channels = outgoing.filter { it.type.recoveryChannel }
                val losesAccess = access.any { it.to in down }
                val losesRecovery = channels.isNotEmpty() && channels.all { it.to in down }
                if (losesAccess || losesRecovery) {
                    down += node
                    changed = true
                }
            }
        }
        return down
    }

    fun exposure(graph: AccountGraph, compromised: ItemId): List<ItemId> {
        val distance = linkedMapOf(compromised to 0)
        val queue = ArrayDeque(listOf(compromised))
        while (queue.isNotEmpty()) {
            val node = queue.removeFirst()
            for (edge in graph.incoming(node)) {
                if (edge.from in distance) continue
                distance[edge.from] = distance.getValue(node) + 1
                queue.addLast(edge.from)
            }
        }
        val exposed = distance.keys - compromised
        return listOf(compromised) + exposed.sortedWith(
            compareBy<ItemId> { distance.getValue(it) }
                .thenByDescending { node -> graph.incoming(node).count { it.from in exposed } }
                .thenBy { it.value },
        )
    }

    fun recoveryCycles(graph: AccountGraph): List<List<ItemId>> {
        val nodes = graph.nodes().toList()
        val index = HashMap<ItemId, Int>()
        val lowLink = HashMap<ItemId, Int>()
        val onStack = HashSet<ItemId>()
        val stack = ArrayDeque<ItemId>()
        val components = mutableListOf<List<ItemId>>()
        var counter = 0

        fun visit(node: ItemId) {
            index[node] = counter
            lowLink[node] = counter
            counter++
            stack.addLast(node)
            onStack += node
            for (edge in graph.outgoing(node)) {
                val next = edge.to
                if (next !in index) {
                    visit(next)
                    lowLink[node] = minOf(lowLink.getValue(node), lowLink.getValue(next))
                } else if (next in onStack) {
                    lowLink[node] = minOf(lowLink.getValue(node), index.getValue(next))
                }
            }
            if (lowLink[node] == index[node]) {
                val component = mutableListOf<ItemId>()
                do {
                    val member = stack.removeLast()
                    onStack -= member
                    component += member
                } while (member != node)
                if (component.size > 1) components += component.sortedBy { it.value }
            }
        }

        nodes.forEach { if (it !in index) visit(it) }
        return components.sortedBy { it.first().value }
    }

    fun singlePointsOfFailure(graph: AccountGraph, minimumDependents: Int = 1): List<Pair<ItemId, Set<ItemId>>> =
        graph.nodes()
            .map { it to blastRadius(graph, it) }
            .filter { it.second.size >= minimumDependents }
            .sortedWith(compareByDescending<Pair<ItemId, Set<ItemId>>> { it.second.size }.thenBy { it.first.value })
}
