package dev.akkraizen.mnema.ui.palette

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.akkraizen.mnema.presentation.items.CommandMatch
import dev.akkraizen.mnema.ui.resources.*
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.resources.vectorResource

internal class PaletteEntry(
    val key: String,
    val title: String,
    val subtitle: String = "",
    val leading: @Composable () -> Unit,
    val hint: String = "",
    val keywords: List<String> = emptyList(),
    val run: () -> Unit,
)

@Composable
internal fun CommandPaletteContent(
    entries: List<PaletteEntry>,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    maxListHeight: Dp = 380.dp,
    header: (@Composable () -> Unit)? = null,
) {
    var query by remember { mutableStateOf("") }
    var highlighted by remember { mutableIntStateOf(0) }
    val focus = remember { FocusRequester() }
    val list = rememberLazyListState()
    val results = remember(query, entries) { CommandMatch.rank(query, entries) { listOf(it.title, it.subtitle) + it.keywords }.take(MAX_RESULTS) }
    LaunchedEffect(results) { highlighted = 0 }
    LaunchedEffect(highlighted) { if (results.isNotEmpty()) list.animateScrollToItem(highlighted.coerceIn(results.indices)) }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    val run: (PaletteEntry) -> Unit = { entry ->
        onDismiss()
        entry.run()
    }
    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shadowElevation = 12.dp,
        modifier = modifier.onPreviewKeyEvent { event ->
            if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
            when (event.key) {
                Key.DirectionDown -> {
                    if (results.isNotEmpty()) highlighted = (highlighted + 1) % results.size
                    true
                }
                Key.DirectionUp -> {
                    if (results.isNotEmpty()) highlighted = (highlighted - 1 + results.size) % results.size
                    true
                }
                Key.Enter, Key.NumPadEnter -> {
                    results.getOrNull(highlighted)?.let(run)
                    true
                }
                Key.Escape -> {
                    onDismiss()
                    true
                }
                else -> false
            }
        },
    ) {
        Column {
            header?.invoke()
            TextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text(stringResource(Res.string.palette_placeholder)) },
                leadingIcon = { Icon(vectorResource(Res.drawable.ic_search), contentDescription = null) },
                singleLine = true,
                colors = TextFieldDefaults.colors(
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                ),
                modifier = Modifier.fillMaxWidth().padding(4.dp).focusRequester(focus),
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            if (results.isEmpty()) {
                Text(
                    stringResource(Res.string.nothing_found),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(20.dp),
                )
            } else {
                LazyColumn(state = list, modifier = Modifier.heightIn(max = maxListHeight).padding(vertical = 6.dp)) {
                    itemsIndexed(results, key = { _, entry -> entry.key }) { index, entry ->
                        PaletteRow(entry, highlighted = index == highlighted, onClick = { run(entry) })
                    }
                }
            }
        }
    }
}

@Composable
private fun PaletteRow(entry: PaletteEntry, highlighted: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp)
            .clip(MaterialTheme.shapes.large)
            .background(if (highlighted) colors.secondaryContainer else Color.Transparent)
            .clickable(onClick = onClick)
            .semantics { selected = highlighted }
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(Modifier.size(36.dp), contentAlignment = Alignment.Center) { entry.leading() }
        Column(Modifier.weight(1f)) {
            Text(entry.title, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (entry.subtitle.isNotBlank()) {
                Text(entry.subtitle, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        if (entry.hint.isNotEmpty()) {
            Surface(shape = CircleShape, color = colors.surfaceContainerHighest) {
                Text(entry.hint, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant, modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp))
            }
        }
    }
}

@Composable
internal fun PaletteIcon(icon: org.jetbrains.compose.resources.DrawableResource) {
    Box(Modifier.size(36.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHighest), contentAlignment = Alignment.Center) {
        Icon(vectorResource(icon), contentDescription = null, modifier = Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private const val MAX_RESULTS = 40
