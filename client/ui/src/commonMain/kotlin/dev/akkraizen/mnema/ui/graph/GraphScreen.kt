package dev.akkraizen.mnema.ui.graph

import dev.akkraizen.mnema.ui.components.MnemaDialog
import dev.akkraizen.mnema.ui.components.asHeading
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import dev.akkraizen.mnema.ui.input.wheelHorizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.akkraizen.mnema.core.graph.EdgeType
import dev.akkraizen.mnema.core.graph.GraphEdge
import dev.akkraizen.mnema.core.model.ItemId
import dev.akkraizen.mnema.presentation.graph.GraphConnection
import dev.akkraizen.mnema.presentation.graph.GraphIntent
import dev.akkraizen.mnema.presentation.graph.GraphLink
import dev.akkraizen.mnema.presentation.graph.GraphNode
import dev.akkraizen.mnema.presentation.graph.GraphUiState
import dev.akkraizen.mnema.ui.components.segmentShapes
import dev.akkraizen.mnema.ui.components.BackButton
import dev.akkraizen.mnema.ui.components.CardPadding
import dev.akkraizen.mnema.ui.components.IconAction
import dev.akkraizen.mnema.ui.components.SearchField
import dev.akkraizen.mnema.ui.components.TypeBadge
import dev.akkraizen.mnema.ui.components.TypeTag
import dev.akkraizen.mnema.ui.components.label
import dev.akkraizen.mnema.ui.components.segmentedItemColors
import dev.akkraizen.mnema.ui.motion.appear
import dev.akkraizen.mnema.ui.motion.fadeThrough
import dev.akkraizen.mnema.ui.resources.*
import dev.akkraizen.mnema.ui.settings.choiceColors
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.resources.vectorResource

private enum class GraphMode { LIST, GRAPH }

@Composable
internal fun GraphScreen(state: GraphUiState, onIntent: (GraphIntent) -> Unit, onBack: () -> Unit) {
    val selected = state.selected
    var mode by rememberSaveable { mutableStateOf(GraphMode.LIST) }
    val motion = MaterialTheme.motionScheme
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (selected == null) stringResource(Res.string.graph_title) else "") },
                navigationIcon = { BackButton { if (selected != null) onIntent(GraphIntent.Select(null)) else onBack() } },
            )
        },
    ) { padding ->
        AnimatedContent(
            targetState = selected?.id,
            transitionSpec = { fadeThrough(motion) },
            modifier = Modifier.fillMaxSize().padding(padding),
            label = "graphPage",
        ) { id ->
            Column(
                modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (state.failed) Text(stringResource(Res.string.graph_failed), color = MaterialTheme.colorScheme.error)
                val node = id?.let { current -> state.nodes.firstOrNull { it.id == current } }
                if (node == null) Overview(state, mode, { mode = it }, onIntent) else NodeDetails(state, node, onIntent)
            }
        }
    }
}

@Composable
private fun ColumnScope.Overview(state: GraphUiState, mode: GraphMode, onMode: (GraphMode) -> Unit, onIntent: (GraphIntent) -> Unit) {
    Text(stringResource(Res.string.graph_overview_hint), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.appear(0))
    Stats(state, Modifier.appear(1))
    ModeChoices(mode, onMode, Modifier.appear(1))
    if (state.suggestions.isNotEmpty()) Suggestions(state.suggestions, onIntent, Modifier.appear(2))
    val motion = MaterialTheme.motionScheme
    AnimatedContent(mode, transitionSpec = { fadeThrough(motion) }, label = "graphMode") { shown ->
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            when (shown) {
                GraphMode.LIST -> OverviewList(state, onIntent)
                GraphMode.GRAPH -> OverviewGraph(state, onIntent)
            }
        }
    }
}

@Composable
private fun Stats(state: GraphUiState, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        StatTile(state.edgeCount, stringResource(Res.string.graph_stat_links), colors.primaryContainer, colors.onPrimaryContainer, Modifier.weight(1f))
        val weak = state.weakPoints.size
        StatTile(weak, stringResource(Res.string.graph_stat_weak), if (weak > 0) colors.errorContainer else colors.surfaceContainer, if (weak > 0) colors.onErrorContainer else colors.onSurface, Modifier.weight(1f))
        val cycles = state.cycles.size
        StatTile(cycles, stringResource(Res.string.graph_stat_cycles), if (cycles > 0) colors.errorContainer else colors.surfaceContainer, if (cycles > 0) colors.onErrorContainer else colors.onSurface, Modifier.weight(1f))
    }
}

@Composable
private fun StatTile(value: Int, label: String, container: Color, content: Color, modifier: Modifier = Modifier) {
    Surface(modifier, shape = MaterialTheme.shapes.large, color = container, contentColor = content) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Text(value.toString(), style = MaterialTheme.typography.headlineMediumEmphasized)
            Text(label, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun ModeChoices(mode: GraphMode, onMode: (GraphMode) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)) {
        listOf(GraphMode.LIST to (Res.drawable.ic_format_list_bulleted to Res.string.graph_mode_list), GraphMode.GRAPH to (Res.drawable.ic_hub to Res.string.graph_mode_graph))
            .forEachIndexed { index, (option, visuals) ->
                ToggleButton(
                    checked = mode == option,
                    onCheckedChange = { onMode(option) },
                    shapes = if (index == 0) ButtonGroupDefaults.connectedLeadingButtonShapes() else ButtonGroupDefaults.connectedTrailingButtonShapes(),
                    colors = choiceColors(),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(vectorResource(visuals.first), contentDescription = null, modifier = Modifier.padding(end = 6.dp).size(18.dp))
                    Text(stringResource(visuals.second), maxLines = 1)
                }
            }
    }
}

@Composable
private fun SectionHeader(title: String, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.primary, action: (@Composable () -> Unit)? = null) {
    Row(modifier.fillMaxWidth().padding(start = 8.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.titleSmall, color = color, modifier = Modifier.asHeading().weight(1f))
        action?.invoke()
    }
}

@Composable
private fun Group(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap), content = content)
}

@Composable
private fun Suggestions(suggestions: List<GraphConnection>, onIntent: (GraphIntent) -> Unit, modifier: Modifier = Modifier) {
    Surface(modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.padding(CardPadding), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.size(40.dp).background(MaterialTheme.colorScheme.tertiaryContainer, CircleShape), contentAlignment = Alignment.Center) {
                    Icon(vectorResource(Res.drawable.ic_wand_stars), contentDescription = null, tint = MaterialTheme.colorScheme.onTertiaryContainer)
                }
                Column(Modifier.weight(1f)) {
                    Text("${stringResource(Res.string.graph_suggestions)} · ${suggestions.size}", style = MaterialTheme.typography.titleMediumEmphasized, modifier = Modifier.asHeading())
                    Text(stringResource(Res.string.graph_suggestions_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Group {
                suggestions.forEachIndexed { index, suggestion ->
                    ConnectionRow(
                        connection = suggestion,
                        index = index,
                        count = suggestions.size,
                        container = MaterialTheme.colorScheme.surfaceContainerLowest,
                        onClick = { onIntent(GraphIntent.AcceptSuggestion(suggestion.edge)) },
                    ) {
                        IconAction(Res.drawable.ic_close, stringResource(Res.string.graph_dismiss), { onIntent(GraphIntent.DismissSuggestion(suggestion.edge)) })
                        IconAction(Res.drawable.ic_check, stringResource(Res.string.graph_accept), { onIntent(GraphIntent.AcceptSuggestion(suggestion.edge)) }, tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }
            if (suggestions.size > 1) {
                Button(
                    onClick = { onIntent(GraphIntent.AcceptAllSuggestions) },
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier.align(Alignment.End),
                    elevation = null,
                ) {
                    Icon(vectorResource(Res.drawable.ic_check), contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
                    Spacer(Modifier.size(ButtonDefaults.IconSpacing))
                    Text(stringResource(Res.string.graph_accept_all))
                }
            }
        }
    }
}

@Composable
private fun ConnectionRow(
    connection: GraphConnection,
    index: Int,
    count: Int,
    container: Color,
    onClick: () -> Unit,
    actions: @Composable () -> Unit,
) {
    SegmentedListItem(
        onClick = onClick,
        shapes = segmentShapes(index, count),
        colors = ListItemDefaults.segmentedColors(containerColor = container),
        leadingContent = { TypeBadge(connection.from.type, diameter = 40.dp) },
        overlineContent = { EdgeLabel(connection.edge.type) },
        supportingContent = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(vectorResource(Res.drawable.ic_arrow_forward), contentDescription = null, modifier = Modifier.size(16.dp))
                TypeBadge(connection.to.type, diameter = 20.dp)
                Text(connection.to.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        },
        trailingContent = { Row(verticalAlignment = Alignment.CenterVertically) { actions() } },
    ) {
        Text(connection.from.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun EdgeLabel(type: EdgeType) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Icon(vectorResource(type.icon), contentDescription = null, tint = type.color(), modifier = Modifier.size(14.dp))
        Text(stringResource(type.label), color = type.color())
    }
}

@Composable
private fun OverviewList(state: GraphUiState, onIntent: (GraphIntent) -> Unit) {
    val colors = MaterialTheme.colorScheme
    if (state.weakPoints.isNotEmpty()) {
        SectionHeader(stringResource(Res.string.graph_weak_points), color = colors.error)
        Group {
            state.weakPoints.forEachIndexed { index, point ->
                NodeRow(
                    node = point.node,
                    supporting = stringResource(Res.string.graph_weak_point_dependents, point.dependents.size),
                    index = index,
                    count = state.weakPoints.size,
                    onClick = { onIntent(GraphIntent.Select(point.node.id)) },
                    trailing = { CountPill(point.dependents.size, colors.errorContainer, colors.onErrorContainer) },
                )
            }
        }
    }
    if (state.cycles.isNotEmpty()) {
        SectionHeader(stringResource(Res.string.graph_cycles), color = colors.error)
        Group {
            state.cycles.forEachIndexed { index, cycle ->
                SegmentedListItem(
                    onClick = { cycle.firstOrNull()?.let { onIntent(GraphIntent.Select(it.id)) } },
                    shapes = segmentShapes(index, state.cycles.size),
                    colors = segmentedItemColors(),
                    leadingContent = { Icon(vectorResource(Res.drawable.ic_sync), contentDescription = null, tint = colors.error) },
                ) {
                    CycleChain(cycle)
                }
            }
        }
    }
    SectionHeader(stringResource(Res.string.graph_all_items))
    SearchField(state.query, onChange = { onIntent(GraphIntent.Search(it)) })
    val counts = state.connections.flatMap { listOf(it.from.id, it.to.id) }.groupingBy { it }.eachCount()
    val ordered = state.shownNodes.sortedWith(compareByDescending<GraphNode> { counts[it.id] ?: 0 }.thenBy { it.title })
    if (ordered.isEmpty()) Text(stringResource(Res.string.nothing_found))
    Group {
        ordered.forEachIndexed { index, node ->
            NodeRow(
                node = node,
                supporting = stringResource(Res.string.graph_links_count, stringResource(node.type.label), counts[node.id] ?: 0),
                index = index,
                count = ordered.size,
                onClick = { onIntent(GraphIntent.Select(node.id)) },
                trailing = { Icon(vectorResource(Res.drawable.ic_chevron_right), contentDescription = null) },
            )
        }
    }
}

@Composable
private fun CycleChain(cycle: List<GraphNode>) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        (cycle + cycle.take(1)).forEachIndexed { index, node ->
            if (index > 0) Icon(vectorResource(Res.drawable.ic_arrow_forward), contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TypeBadge(node.type, diameter = 24.dp)
                Text(node.title, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
private fun CountPill(value: Int, container: Color, content: Color) {
    Box(Modifier.heightIn(min = 28.dp).background(container, CircleShape).padding(horizontal = 10.dp, vertical = 4.dp), contentAlignment = Alignment.Center) {
        Text(value.toString(), style = MaterialTheme.typography.labelLarge, color = content)
    }
}

@Composable
private fun NodeRow(node: GraphNode, supporting: String, index: Int, count: Int, onClick: () -> Unit, overline: (@Composable () -> Unit)? = null, trailing: @Composable () -> Unit) {
    SegmentedListItem(
        onClick = onClick,
        shapes = segmentShapes(index, count),
        colors = segmentedItemColors(),
        leadingContent = { TypeBadge(node.type, diameter = 40.dp) },
        overlineContent = overline,
        supportingContent = { Text(supporting, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        trailingContent = trailing,
    ) {
        Text(node.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun OverviewGraph(state: GraphUiState, onIntent: (GraphIntent) -> Unit) {
    val linked = state.connections.flatMap { listOf(it.from.id, it.to.id) }.toSet()
    val nodes = state.nodes.filter { it.id in linked }
    if (nodes.isEmpty()) {
        Text(stringResource(Res.string.graph_empty), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(8.dp))
        return
    }
    GraphPanel(state, nodes, state.connections, focus = null, height = 560.dp, onIntent = onIntent)
}

@Composable
private fun GraphPanel(
    state: GraphUiState,
    nodes: List<GraphNode>,
    connections: List<GraphConnection>,
    focus: ItemId?,
    height: Dp,
    onIntent: (GraphIntent) -> Unit,
    reach: Set<ItemId>? = null,
) {
    val viewport = remember { GraphViewport() }
    val weak = state.weakPoints.map { it.node.id }.toSet()
    val cycleEdges = cycleEdges(state.cycles, connections)
    Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column {
            Box(Modifier.fillMaxWidth().height(height)) {
                GraphCanvas(
                    nodes = nodes,
                    connections = connections,
                    weak = weak,
                    cycleEdges = cycleEdges,
                    focus = focus,
                    onSelect = { onIntent(GraphIntent.Select(it)) },
                    viewport = viewport,
                    modifier = Modifier.fillMaxSize(),
                    reach = reach,
                )
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    modifier = Modifier.align(Alignment.TopEnd).padding(12.dp),
                ) {
                    Row {
                        IconAction(Res.drawable.ic_remove, stringResource(Res.string.graph_zoom_out), { viewport.zoomBy(1 / ZOOM_STEP) })
                        IconAction(Res.drawable.ic_center_focus_strong, stringResource(Res.string.graph_zoom_reset), viewport::reset)
                        IconAction(Res.drawable.ic_add, stringResource(Res.string.graph_zoom_in), { viewport.zoomBy(ZOOM_STEP) })
                    }
                }
            }
            EdgeLegend(
                types = connections.map { it.edge.type }.toSet(),
                showWeak = nodes.any { it.id in weak },
                showCycle = cycleEdges.isNotEmpty(),
                modifier = Modifier.fillMaxWidth().padding(horizontal = CardPadding, vertical = 14.dp),
            )
        }
    }
}

private fun cycleEdges(cycles: List<List<GraphNode>>, connections: List<GraphConnection>): Set<GraphEdge> {
    val pairs = cycles.flatMap { cycle -> cycle.indices.map { cycle[it].id to cycle[(it + 1) % cycle.size].id } }.toSet()
    return connections.map { it.edge }.filter { it.type.recoveryChannel && (it.from to it.to) in pairs }.toSet()
}

@Composable
private fun ColumnScope.NodeDetails(state: GraphUiState, node: GraphNode, onIntent: (GraphIntent) -> Unit) {
    var adding by remember { mutableStateOf(false) }
    NodeHeader(node, Modifier.appear(0))
    NodeNeighbourhood(state, node, onIntent, Modifier.appear(1))
    val suggestions = state.suggestions.filter { it.from.id == node.id || it.to.id == node.id }
    if (suggestions.isNotEmpty()) Suggestions(suggestions, onIntent, Modifier.appear(2))
    SectionHeader(stringResource(Res.string.graph_links), Modifier.appear(2)) { AddLinkButton(onClick = { adding = true }) }
    LinkGroup(state.outgoing, empty = Res.string.graph_no_links, onIntent = onIntent, modifier = Modifier.appear(2)) { link ->
        IconAction(Res.drawable.ic_link_off, stringResource(Res.string.graph_remove), { onIntent(GraphIntent.Unlink(link.edge)) })
    }
    SectionHeader(stringResource(Res.string.graph_incoming), Modifier.appear(3))
    LinkGroup(state.incoming, empty = Res.string.graph_no_links, onIntent = onIntent, modifier = Modifier.appear(3)) {
        Icon(vectorResource(Res.drawable.ic_chevron_right), contentDescription = null)
    }
    BlastRadius(state.blastRadius, onIntent, Modifier.appear(4))
    if (adding) AddLinkDialog(state.nodes.filter { it.id != node.id }, onDismiss = { adding = false }) { type, target ->
        adding = false
        onIntent(GraphIntent.Link(type, target.id))
    }
}

@Composable
private fun NodeHeader(node: GraphNode, modifier: Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        TypeBadge(node.type, diameter = 64.dp)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(node.title, style = MaterialTheme.typography.headlineSmallEmphasized)
            TypeTag(node.type)
        }
    }
}

@Composable
private fun NodeNeighbourhood(state: GraphUiState, node: GraphNode, onIntent: (GraphIntent) -> Unit, modifier: Modifier) {
    val neighbours = (state.outgoing + state.incoming).map { it.other.id }.toSet() + node.id
    val local = state.connections.filter { it.from.id in neighbours && it.to.id in neighbours && (it.from.id == node.id || it.to.id == node.id) }
    var showReach by remember(node.id) { mutableStateOf(false) }
    val reach = state.blastRadius.map { it.id }.toSet() + node.id
    val reachConnections = state.connections.filter { it.from.id in reach && it.to.id in reach }
    if (local.isEmpty() && reachConnections.isEmpty()) return
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (state.blastRadius.isNotEmpty()) ReachToggle(showReach, state.blastRadius.size, onChange = { showReach = it })
        if (showReach) {
            GraphPanel(state, state.nodes.filter { it.id in reach }, reachConnections, focus = node.id, height = 420.dp, onIntent = onIntent, reach = reach)
        } else if (local.isNotEmpty()) {
            GraphPanel(state, state.nodes.filter { it.id in neighbours }, local, focus = node.id, height = 360.dp, onIntent = onIntent)
        }
    }
}

@Composable
private fun ReachToggle(showReach: Boolean, reachSize: Int, onChange: (Boolean) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)) {
        ToggleButton(
            checked = !showReach,
            onCheckedChange = { onChange(false) },
            shapes = ButtonGroupDefaults.connectedLeadingButtonShapes(),
        ) { Text(stringResource(Res.string.graph_view_neighbours)) }
        ToggleButton(
            checked = showReach,
            onCheckedChange = { onChange(true) },
            shapes = ButtonGroupDefaults.connectedTrailingButtonShapes(),
            colors = ToggleButtonDefaults.toggleButtonColors(checkedContainerColor = colors.error, checkedContentColor = colors.onError),
        ) { Text(stringResource(Res.string.graph_view_reach, reachSize)) }
    }
}

@Composable
private fun AddLinkButton(onClick: () -> Unit) {
    FilledTonalButton(onClick = onClick, shapes = ButtonDefaults.shapes(), elevation = null) {
        Icon(vectorResource(Res.drawable.ic_add_link), contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
        Spacer(Modifier.size(ButtonDefaults.IconSpacing))
        Text(stringResource(Res.string.graph_add_link))
    }
}

@Composable
private fun BlastRadius(nodes: List<GraphNode>, onIntent: (GraphIntent) -> Unit, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    SectionHeader(stringResource(Res.string.graph_blast_radius), modifier, color = if (nodes.isEmpty()) colors.primary else colors.error)
    if (nodes.isEmpty()) {
        EmptyNote(Res.string.graph_blast_none, modifier)
        return
    }
    Group(modifier) {
        nodes.forEachIndexed { index, other ->
            NodeRow(other, stringResource(other.type.label), index, nodes.size, { onIntent(GraphIntent.Select(other.id)) }) {
                Icon(vectorResource(Res.drawable.ic_chevron_right), contentDescription = null)
            }
        }
    }
}

@Composable
private fun LinkGroup(
    links: List<GraphLink>,
    empty: StringResource,
    onIntent: (GraphIntent) -> Unit,
    modifier: Modifier = Modifier,
    trailing: @Composable (GraphLink) -> Unit,
) {
    if (links.isEmpty()) {
        EmptyNote(empty, modifier)
        return
    }
    Group(modifier) {
        links.forEachIndexed { index, link ->
            NodeRow(
                node = link.other,
                supporting = stringResource(link.other.type.label),
                index = index,
                count = links.size,
                onClick = { onIntent(GraphIntent.Select(link.other.id)) },
                overline = { EdgeLabel(link.type) },
                trailing = { trailing(link) },
            )
        }
    }
}

@Composable
private fun EmptyNote(text: StringResource, modifier: Modifier = Modifier) {
    Surface(modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Text(stringResource(text), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(16.dp))
    }
}

@Composable
private fun AddLinkDialog(candidates: List<GraphNode>, onDismiss: () -> Unit, onAdd: (EdgeType, GraphNode) -> Unit) {
    var type by remember { mutableStateOf(EdgeType.RECOVERS_WITH) }
    var query by remember { mutableStateOf("") }
    val shown = candidates.filter { it.matches(query) }
    MnemaDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(vectorResource(Res.drawable.ic_add_link), contentDescription = null) },
        title = { Text(stringResource(Res.string.graph_add_link)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(Res.string.graph_link_type), style = MaterialTheme.typography.labelLarge)
                Row(Modifier.wheelHorizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    EdgeType.entries.forEach { option ->
                        FilterChip(
                            selected = type == option,
                            onClick = { type = option },
                            label = { Text(stringResource(option.label)) },
                            leadingIcon = { Icon(vectorResource(option.icon), contentDescription = null, modifier = Modifier.size(FilterChipDefaults.IconSize)) },
                        )
                    }
                }
                Text(stringResource(Res.string.graph_link_target), style = MaterialTheme.typography.labelLarge)
                SearchField(query, onChange = { query = it })
                if (shown.isEmpty()) Text(stringResource(Res.string.nothing_found))
                Column(Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
                    shown.forEachIndexed { index, candidate ->
                        NodeRow(candidate, stringResource(candidate.type.label), index, shown.size, { onAdd(type, candidate) }) {
                            Icon(vectorResource(Res.drawable.ic_add), contentDescription = null)
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(Res.string.cancel)) } },
    )
}

private const val ZOOM_STEP = 1.25f
