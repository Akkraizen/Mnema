package dev.akkraizen.mnema.presentation.graph

import dev.akkraizen.mnema.core.model.ItemId
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

object GraphLayout {
    fun compute(nodes: List<ItemId>, edges: List<Pair<ItemId, ItemId>>, iterations: Int = ITERATIONS): Map<ItemId, LayoutPoint> {
        if (nodes.isEmpty()) return emptyMap()
        if (nodes.size == 1) return mapOf(nodes.single() to LayoutPoint(CENTER.toFloat(), CENTER.toFloat()))
        val index = nodes.withIndex().associate { (i, id) -> id to i }
        val links = edges.mapNotNull { (from, to) -> index[from]?.let { a -> index[to]?.let { b -> a to b } } }.filter { it.first != it.second }
        val count = nodes.size
        val x = DoubleArray(count) { i -> CENTER + RADIUS * cos(2 * PI * i / count) }
        val y = DoubleArray(count) { i -> CENTER + RADIUS * sin(2 * PI * i / count) }
        val ideal = sqrt(1.0 / count) * SPACING
        var temperature = START_TEMPERATURE
        repeat(iterations) {
            val dx = DoubleArray(count)
            val dy = DoubleArray(count)
            for (i in 0 until count) {
                for (j in i + 1 until count) {
                    val ox = x[i] - x[j]
                    val oy = y[i] - y[j]
                    val distance = max(MIN_DISTANCE, sqrt(ox * ox + oy * oy))
                    val force = ideal * ideal / distance
                    dx[i] += ox / distance * force
                    dy[i] += oy / distance * force
                    dx[j] -= ox / distance * force
                    dy[j] -= oy / distance * force
                }
            }
            links.forEach { (a, b) ->
                val ox = x[a] - x[b]
                val oy = y[a] - y[b]
                val distance = max(MIN_DISTANCE, sqrt(ox * ox + oy * oy))
                val force = distance * distance / ideal
                dx[a] -= ox / distance * force
                dy[a] -= oy / distance * force
                dx[b] += ox / distance * force
                dy[b] += oy / distance * force
            }
            for (i in 0 until count) {
                dx[i] += (CENTER - x[i]) * GRAVITY
                dy[i] += (CENTER - y[i]) * GRAVITY
                val length = max(MIN_DISTANCE, sqrt(dx[i] * dx[i] + dy[i] * dy[i]))
                x[i] += dx[i] / length * min(length, temperature)
                y[i] += dy[i] / length * min(length, temperature)
            }
            temperature *= COOLING
        }
        return separated(normalized(nodes, x, y))
    }

    fun around(center: ItemId, others: List<ItemId>): Map<ItemId, LayoutPoint> {
        val ring = others.filter { it != center }
        if (ring.isEmpty()) return mapOf(center to LayoutPoint(CENTER.toFloat(), CENTER.toFloat()))
        val start = -PI / 2 + PI / ring.size
        return mapOf(center to LayoutPoint(CENTER.toFloat(), CENTER.toFloat())) + ring.withIndex().associate { (i, id) ->
            val angle = start + 2 * PI * i / ring.size
            id to LayoutPoint((CENTER + CENTER * cos(angle)).toFloat(), (CENTER + CENTER * sin(angle)).toFloat())
        }
    }

    private fun separated(points: Map<ItemId, LayoutPoint>): Map<ItemId, LayoutPoint> {
        val ids = points.keys.toList()
        val x = DoubleArray(ids.size) { points.getValue(ids[it]).x.toDouble() }
        val y = DoubleArray(ids.size) { points.getValue(ids[it]).y.toDouble() }
        val minimum = min(MIN_SEPARATION, 1.0 / sqrt(ids.size.toDouble()))
        repeat(SEPARATION_PASSES) {
            for (i in ids.indices) {
                for (j in i + 1 until ids.size) {
                    var ox = x[j] - x[i]
                    var oy = y[j] - y[i]
                    var distance = sqrt(ox * ox + oy * oy)
                    if (distance >= minimum) continue
                    if (distance < MIN_DISTANCE) {
                        ox = cos(i + j.toDouble())
                        oy = sin(i + j.toDouble())
                        distance = 1.0
                    }
                    val push = (minimum - min(distance, minimum)) / 2
                    x[i] -= ox / distance * push
                    y[i] -= oy / distance * push
                    x[j] += ox / distance * push
                    y[j] += oy / distance * push
                }
            }
        }
        return normalized(ids, x, y)
    }

    private fun normalized(nodes: List<ItemId>, x: DoubleArray, y: DoubleArray): Map<ItemId, LayoutPoint> {
        val minX = x.min()
        val minY = y.min()
        val span = max(max(x.max() - minX, y.max() - minY), MIN_DISTANCE)
        val offsetX = (1 - (x.max() - minX) / span) / 2
        val offsetY = (1 - (y.max() - minY) / span) / 2
        return nodes.withIndex().associate { (i, id) ->
            id to LayoutPoint(((x[i] - minX) / span + offsetX).toFloat(), ((y[i] - minY) / span + offsetY).toFloat())
        }
    }

    private const val ITERATIONS = 300
    private const val CENTER = 0.5
    private const val RADIUS = 0.4
    private const val SPACING = 0.9
    private const val START_TEMPERATURE = 0.1
    private const val COOLING = 0.985
    private const val GRAVITY = 0.05
    private const val MIN_DISTANCE = 1e-4
    private const val MIN_SEPARATION = 0.3
    private const val SEPARATION_PASSES = 60
}
