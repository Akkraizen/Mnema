package dev.akkraizen.mnema.ui.graph

import dev.akkraizen.mnema.presentation.graph.LayoutPoint
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

internal fun spreadFactor(points: Collection<LayoutPoint>, spanX: Float, spanY: Float, needX: Float, needY: Float, limit: Float): Float {
    val list = points.toList()
    var factor = 1f
    for (i in list.indices) {
        for (j in i + 1 until list.size) {
            val apartX = abs(list[i].x - list[j].x) * spanX
            val apartY = abs(list[i].y - list[j].y) * spanY
            factor = max(factor, min(stretch(needX, apartX), stretch(needY, apartY)))
        }
    }
    return factor.coerceAtMost(limit)
}

private fun stretch(need: Float, apart: Float): Float = if (apart <= 0f) Float.POSITIVE_INFINITY else need / apart
