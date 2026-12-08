package dev.akkraizen.mnema.ui.items

import dev.akkraizen.mnema.ui.components.MnemaDialog
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.akkraizen.mnema.core.common.CalendarDate
import dev.akkraizen.mnema.presentation.items.TrashIntent
import dev.akkraizen.mnema.presentation.items.TrashUiState
import dev.akkraizen.mnema.presentation.items.TrashEntry
import dev.akkraizen.mnema.ui.components.BackButton
import dev.akkraizen.mnema.ui.components.IconAction
import dev.akkraizen.mnema.ui.components.PlatformBackHandler
import dev.akkraizen.mnema.ui.input.KeyboardShortcut
import dev.akkraizen.mnema.ui.input.Shortcut
import dev.akkraizen.mnema.ui.components.icon
import dev.akkraizen.mnema.ui.components.label
import dev.akkraizen.mnema.ui.components.SearchField
import dev.akkraizen.mnema.ui.resources.*
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.resources.vectorResource

@Composable
internal fun TrashScreen(state: TrashUiState, onIntent: (TrashIntent) -> Unit, onBack: () -> Unit) {
    var confirmEmpty by remember { mutableStateOf(false) }
    var confirmPurge by remember { mutableStateOf(false) }
    KeyboardShortcut(Shortcut.BACK, enabled = state.selecting) { onIntent(TrashIntent.ClearSelection) }
    PlatformBackHandler(enabled = state.selecting) { onIntent(TrashIntent.ClearSelection) }
    Scaffold(
        topBar = {
            if (state.selecting) {
                TrashSelectionBar(state, onIntent, onPurge = { confirmPurge = true })
            } else {
                TopAppBar(
                    title = { Text(stringResource(Res.string.trash_title)) },
                    navigationIcon = { BackButton(onBack) },
                    actions = {
                        if (state.total > 0) {
                            TextButton(onClick = { confirmEmpty = true }, enabled = !state.busy) { Text(stringResource(Res.string.trash_empty)) }
                        }
                    },
                )
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(stringResource(Res.string.trash_explanation), style = MaterialTheme.typography.bodyMedium)
            if (state.failed) Text(stringResource(Res.string.message_failed), color = MaterialTheme.colorScheme.error)
            if (state.total == 0) {
                Text(stringResource(Res.string.trash_none))
            } else {
                SearchField(state.query, onChange = { onIntent(TrashIntent.Search(it)) })
                if (state.entries.isEmpty()) Text(stringResource(Res.string.nothing_found))
            }
            state.entries.forEach { entry -> TrashRow(entry, state, onIntent) }
        }
    }
    if (confirmEmpty) {
        PurgeConfirmation(
            title = Res.string.trash_empty_confirm_title,
            count = state.total,
            action = Res.string.trash_empty,
            onConfirm = { onIntent(TrashIntent.Empty) },
            onDismiss = { confirmEmpty = false },
        )
    }
    if (confirmPurge) {
        PurgeConfirmation(
            title = Res.string.trash_purge_selected_title,
            count = state.selected.size,
            action = Res.string.trash_purge,
            onConfirm = { onIntent(TrashIntent.PurgeSelected) },
            onDismiss = { confirmPurge = false },
        )
    }
}

@Composable
private fun PurgeConfirmation(title: StringResource, count: Int, action: StringResource, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    MnemaDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(title)) },
        text = { Text(stringResource(Res.string.trash_empty_confirm_text, count)) },
        confirmButton = {
            TextButton(onClick = {
                onDismiss()
                onConfirm()
            }) { Text(stringResource(action)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(Res.string.cancel)) } },
    )
}

@Composable
private fun TrashSelectionBar(state: TrashUiState, onIntent: (TrashIntent) -> Unit, onPurge: () -> Unit) {
    TopAppBar(
        title = { Text(stringResource(Res.string.selected_count, state.selected.size)) },
        navigationIcon = { IconAction(Res.drawable.ic_close, stringResource(Res.string.selection_clear), { onIntent(TrashIntent.ClearSelection) }) },
        actions = {
            if (state.selected.size < state.entries.size) IconAction(Res.drawable.ic_check_circle, stringResource(Res.string.select_all), { onIntent(TrashIntent.SelectAll) })
            TextButton(onClick = { onIntent(TrashIntent.RestoreSelected) }, enabled = !state.busy) { Text(stringResource(Res.string.trash_restore)) }
            IconAction(Res.drawable.ic_delete, stringResource(Res.string.trash_purge), onPurge, enabled = !state.busy)
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TrashRow(entry: TrashEntry, state: TrashUiState, onIntent: (TrashIntent) -> Unit) {
    val selected = entry.id in state.selected
    val toggle = { onIntent(TrashIntent.ToggleSelected(entry.id)) }
    ListItem(
        modifier = Modifier.clip(MaterialTheme.shapes.medium).combinedClickable(
            onClick = { if (state.selecting) toggle() },
            onLongClick = toggle,
            onLongClickLabel = stringResource(Res.string.select),
        ),
        colors = if (selected) ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.secondaryContainer) else ListItemDefaults.colors(),
        leadingContent = { SelectionMark(entry, selected, onToggle = toggle) },
        headlineContent = { Text(entry.title) },
        supportingContent = { Text(entryDates(entry)) },
        trailingContent = if (state.selecting) null else ({ TrashRowActions(entry, state.busy, onIntent) }),
    )
}

@Composable
private fun SelectionMark(entry: TrashEntry, selected: Boolean, onToggle: () -> Unit) {
    val selectLabel = stringResource(Res.string.select_item, entry.title)
    Box(
        Modifier
            .size(40.dp)
            .clip(CircleShape)
            .toggleable(value = selected, role = Role.Checkbox, onValueChange = { onToggle() })
            .semantics { contentDescription = selectLabel },
        contentAlignment = Alignment.Center,
    ) {
        if (selected) {
            Box(Modifier.size(32.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary), contentAlignment = Alignment.Center) {
                Icon(vectorResource(Res.drawable.ic_check), contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary)
            }
        } else {
            Icon(vectorResource(entry.type.icon), contentDescription = stringResource(entry.type.label))
        }
    }
}

@Composable
private fun entryDates(entry: TrashEntry): String = stringResource(
    Res.string.trash_entry_dates,
    CalendarDate.fromEpochMillisUtc(entry.deletedAtMillis).formatDayMonthYear(),
    CalendarDate.fromEpochMillisUtc(entry.purgedAtMillis).formatDayMonthYear(),
)

@Composable
private fun TrashRowActions(entry: TrashEntry, busy: Boolean, onIntent: (TrashIntent) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        TextButton(onClick = { onIntent(TrashIntent.Restore(entry.id)) }, enabled = !busy) {
            Text(stringResource(Res.string.trash_restore))
        }
        IconButton(onClick = { onIntent(TrashIntent.Purge(entry.id)) }, enabled = !busy) {
            Icon(vectorResource(Res.drawable.ic_delete), contentDescription = stringResource(Res.string.trash_purge))
        }
    }
}
