package dev.akkraizen.mnema.ui.graph

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import dev.akkraizen.mnema.core.graph.EdgeType
import dev.akkraizen.mnema.core.graph.GraphEdge
import dev.akkraizen.mnema.core.model.ItemId
import dev.akkraizen.mnema.presentation.graph.GraphConnection
import dev.akkraizen.mnema.presentation.graph.GraphLayout
import dev.akkraizen.mnema.presentation.graph.GraphNode
import dev.akkraizen.mnema.ui.components.TypeBadge
import dev.akkraizen.mnema.ui.input.verticalWheelDelta
import dev.akkraizen.mnema.ui.resources.Res
import dev.akkraizen.mnema.ui.resources.graph_legend_cycle
import dev.akkraizen.mnema.ui.resources.graph_legend_weak
import org.jetbrains.compose.resources.stringResource
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

internal class GraphViewport {
    var scale by mutableFloatStateOf(1f)
    var pan by mutableStateOf(Offset.Zero)
    var animated by mutableStateOf(true)
        private set

    fun zoomBy(factor: Float) {
        scale = (scale * factor).coerceIn(MIN_SCALE, MAX_SCALE)
        animated = true
    }

    fun zoomAround(factor: Float, anchor: Offset) {
        val target = (scale * factor).coerceIn(MIN_SCALE, MAX_SCALE)
        pan = anchor - (anchor - pan) * (target / scale)
        scale = target
        animated = false
    }

    fun panBy(delta: Offset) {
        pan += delta
        animated = false
    }

    fun reset() {
        scale = 1f
        pan = Offset.Zero
        animated = true
    }

    private companion object {
        const val MIN_SCALE = 0.5f
        const val MAX_SCALE = 3f
    }
}

@Composable
internal fun GraphCanvas(
    nodes: List<GraphNode>,
    connections: List<GraphConnection>,
    weak: Set<ItemId>,
    cycleEdges: Set<GraphEdge>,
    focus: ItemId?,
    onSelect: (ItemId) -> Unit,
    viewport: GraphViewport,
    modifier: Modifier = Modifier,
    reach: Set<ItemId>? = null,
) {
    val ids = nodes.map { it.id }
    val layout = remember(ids, connections, focus) {
        if (focus != null) GraphLayout.around(focus, ids) else GraphLayout.compute(ids, connections.map { it.edge.from to it.edge.to })
    }
    val animatedScale by animateFloatAsState(viewport.scale, MaterialTheme.motionScheme.defaultSpatialSpec(), label = "graphScale")
    val scale = if (viewport.animated) animatedScale else viewport.scale
    val edgeColors = EdgeType.entries.associateWith { it.color() }
    val cycleColor = MaterialTheme.colorScheme.error
    val density = LocalDensity.current
    BoxWithConstraints(
        modifier
            .clipToBounds()
            .pointerInput(viewport) {
                detectTransformGestures { centroid, pan, zoom, _ ->
                    if (zoom != 1f) viewport.zoomAround(zoom, centroid - center())
                    viewport.panBy(pan)
                }
            }
            .pointerInput(viewport) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        if (event.type != PointerEventType.Scroll) continue
                        val delta = event.verticalWheelDelta()
                        val position = event.changes.firstOrNull()?.position ?: continue
                        event.changes.forEach { it.consume() }
                        if (delta != 0f) viewport.zoomAround(WHEEL_ZOOM.pow(-delta), position - center())
                    }
                }
            },
    ) {
        val side = with(density) { (NodeLabelWidth / 2 + 8.dp).toPx() }
        val top = with(density) { ((BadgeSize + 8.dp) / 2 + 12.dp).toPx() }
        val bottom = with(density) { ((BadgeSize + 8.dp) / 2 + 48.dp).toPx() }
        val viewWidth = with(density) { maxWidth.toPx() }
        val viewHeight = with(density) { maxHeight.toPx() }
        val spanX = (viewWidth - 2 * side).coerceAtLeast(1f)
        val spanY = (viewHeight - top - bottom).coerceAtLeast(1f)
        val needX = with(density) { (NodeLabelWidth + NodeGap).toPx() }
        val needY = with(density) { (NodeHeight + NodeGap).toPx() }
        val spread = remember(layout, spanX, spanY, needX, needY) { spreadFactor(layout.values, spanX, spanY, needX, needY, MAX_SPREAD) }
        val width = 2 * side + spanX * spread
        val height = top + bottom + spanY * spread
        val fit = minOf(1f, viewWidth / width, viewHeight / height).coerceAtLeast(MIN_FIT)
        val zoom = scale * fit
        val zoomed = Density(density.density * zoom, density.fontScale)
        fun place(id: ItemId): Offset? = layout[id]?.let { Offset(side + it.x * spanX * spread, top + it.y * spanY * spread) * zoom }
        Box(
            Modifier.requiredSize(with(density) { (width * zoom).toDp() }, with(density) { (height * zoom).toDp() }).graphicsLayer {
                translationX = viewport.pan.x
                translationY = viewport.pan.y
            },
        ) {
            CompositionLocalProvider(LocalDensity provides zoomed) {
                GraphContent(nodes, connections, cycleEdges, cycleColor, edgeColors, weak, focus, reach, onSelect, ::place)
            }
        }
    }
}

@Composable
private fun GraphContent(
    nodes: List<GraphNode>,
    connections: List<GraphConnection>,
    cycleEdges: Set<GraphEdge>,
    cycleColor: Color,
    edgeColors: Map<EdgeType, Color>,
    weak: Set<ItemId>,
    focus: ItemId?,
    reach: Set<ItemId>?,
    onSelect: (ItemId) -> Unit,
    place: (ItemId) -> Offset?,
) {
    val density = LocalDensity.current
    Box(Modifier.fillMaxSize()) {
        Canvas(Modifier.fillMaxSize()) {
            val radius = BadgeSize.toPx() / 2 + 4.dp.toPx()
            connections.forEach { connection ->
                val from = place(connection.edge.from) ?: return@forEach
                val to = place(connection.edge.to) ?: return@forEach
                val inCycle = connection.edge in cycleEdges
                val color = if (inCycle) cycleColor else edgeColors.getValue(connection.edge.type)
                val involved = when {
                    reach != null -> connection.edge.from in reach && connection.edge.to in reach
                    else -> focus == null || connection.edge.from == focus || connection.edge.to == focus
                }
                arrow(from, to, radius, color.copy(alpha = if (involved) 1f else DIMMED), if (inCycle) 3.dp.toPx() else 2.dp.toPx())
            }
        }
        nodes.forEach { node ->
            val center = place(node.id) ?: return@forEach
            val labelWidth = NodeLabelWidth
            val offset = with(density) { IntOffset((center.x - labelWidth.toPx() / 2).roundToInt(), (center.y - (BadgeSize + 8.dp).toPx() / 2).roundToInt()) }
            NodeMarker(
                node = node,
                weak = node.id in weak,
                focused = node.id == focus,
                dimmed = if (reach != null) node.id !in reach else focus != null && node.id != focus && connections.none { (it.edge.from == focus && it.edge.to == node.id) || (it.edge.to == focus && it.edge.from == node.id) },
                onClick = { onSelect(node.id) },
                modifier = Modifier.offset { offset }.width(labelWidth),
            )
        }
    }
}

@Composable
private fun NodeMarker(node: GraphNode, weak: Boolean, focused: Boolean, dimmed: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier.graphicsLayer { alpha = if (dimmed) DIMMED else 1f },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        val ring = when {
            focused -> colors.primary
            weak -> colors.error
            else -> Color.Transparent
        }
        Box(
            Modifier
                .size(BadgeSize + 8.dp)
                .border(2.5.dp, ring, CircleShape)
                .padding(4.dp)
                .clip(CircleShape)
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            TypeBadge(node.type, diameter = BadgeSize)
        }
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = colors.surfaceContainerHighest.copy(alpha = LABEL_ALPHA),
            contentColor = colors.onSurface,
            onClick = onClick,
        ) {
            Text(
                node.title,
                style = MaterialTheme.typography.labelSmall,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            )
        }
    }
}

private fun DrawScope.arrow(from: Offset, to: Offset, radius: Float, color: Color, width: Float) {
    val distance = hypot(to.x - from.x, to.y - from.y)
    if (distance <= radius * 2) return
    val angle = atan2(to.y - from.y, to.x - from.x)
    val start = Offset(from.x + cos(angle) * radius, from.y + sin(angle) * radius)
    val end = Offset(to.x - cos(angle) * radius, to.y - sin(angle) * radius)
    drawLine(color, start, end, strokeWidth = width, cap = StrokeCap.Round)
    val head = width * HEAD_FACTOR
    val path = Path().apply {
        moveTo(end.x, end.y)
        lineTo(end.x - cos(angle - HEAD_ANGLE) * head, end.y - sin(angle - HEAD_ANGLE) * head)
        lineTo(end.x - cos(angle + HEAD_ANGLE) * head, end.y - sin(angle + HEAD_ANGLE) * head)
        close()
    }
    drawPath(path, color)
    drawPath(path, color, style = Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round))
}

@Composable
internal fun EdgeLegend(types: Set<EdgeType>, showWeak: Boolean, showCycle: Boolean, modifier: Modifier = Modifier) {
    FlowRow(
        modifier,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        EdgeType.entries.filter { it in types }.forEach { type -> LegendEntry(type.color(), stringResource(type.label), line = true) }
        if (showCycle) LegendEntry(MaterialTheme.colorScheme.error, stringResource(Res.string.graph_legend_cycle), line = true)
        if (showWeak) LegendEntry(MaterialTheme.colorScheme.error, stringResource(Res.string.graph_legend_weak), line = false)
    }
}

@Composable
private fun LegendEntry(color: Color, text: String, line: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        if (line) {
            Box(Modifier.size(width = 18.dp, height = 3.dp).background(color, RoundedCornerShape(2.dp)))
        } else {
            Box(Modifier.size(12.dp).border(2.dp, color, CircleShape))
        }
        Text(text, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private fun PointerInputScope.center(): Offset = Offset(size.width / 2f, size.height / 2f)

private val BadgeSize = 40.dp
private const val WHEEL_ZOOM = 1.15f
private val NodeLabelWidth = 112.dp
private val NodeHeight = 84.dp
private val NodeGap = 28.dp
private const val MAX_SPREAD = 5f
private const val MIN_FIT = 0.6f
private const val DIMMED = 0.3f
private const val LABEL_ALPHA = 0.9f
private const val HEAD_FACTOR = 4.5f
private const val HEAD_ANGLE = 0.45f
