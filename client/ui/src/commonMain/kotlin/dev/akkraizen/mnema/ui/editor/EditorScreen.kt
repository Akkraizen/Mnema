package dev.akkraizen.mnema.ui.editor

import dev.akkraizen.mnema.ui.components.MnemaDialog
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.unit.dp
import dev.akkraizen.mnema.core.model.ItemId
import dev.akkraizen.mnema.core.model.ItemType
import dev.akkraizen.mnema.presentation.editor.EditorField
import dev.akkraizen.mnema.presentation.editor.EditorIntent
import dev.akkraizen.mnema.presentation.editor.EditorSection
import dev.akkraizen.mnema.presentation.editor.EditorUiState
import dev.akkraizen.mnema.ui.components.IconAction
import dev.akkraizen.mnema.ui.components.PlatformBackHandler
import dev.akkraizen.mnema.ui.input.KeyboardShortcut
import dev.akkraizen.mnema.ui.input.Shortcut
import dev.akkraizen.mnema.ui.components.label
import dev.akkraizen.mnema.ui.input.wheelHorizontalScroll
import dev.akkraizen.mnema.ui.resources.*
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun EditorScreen(state: EditorUiState, onIntent: (EditorIntent) -> Unit, onDone: (ItemId?) -> Unit) {
    var confirmDiscard by remember { mutableStateOf(false) }
    val titleFocus = remember { FocusRequester() }
    val close = { if (state.dirty && !state.saving) confirmDiscard = true else onDone(null) }
    val save = { onIntent(EditorIntent.Save) }
    LaunchedEffect(state.saved) {
        state.saved?.let(onDone)
    }
    LaunchedEffect(state.editing, state.type) {
        if (state.editing == null && state.valueOf(EditorField.TITLE).isEmpty()) runCatching { titleFocus.requestFocus() }
    }
    PlatformBackHandler(enabled = true) { close() }
    KeyboardShortcut(Shortcut.SAVE, enabled = !state.saving, onTrigger = save)
    Scaffold(topBar = { EditorTopBar(editing = state.editing != null, saving = state.saving, onClose = close, onSave = save) }) { padding ->
        EditorForm(state, onIntent, titleFocus, Modifier.padding(padding))
    }
    if (confirmDiscard) {
        DiscardDialog(
            onDiscard = {
                confirmDiscard = false
                onDone(null)
            },
            onKeep = { confirmDiscard = false },
        )
    }
}

@Composable
private fun EditorTopBar(editing: Boolean, saving: Boolean, onClose: () -> Unit, onSave: () -> Unit) {
    TopAppBar(
        title = { Text(stringResource(if (editing) Res.string.editor_edit else Res.string.editor_new)) },
        navigationIcon = { IconAction(Res.drawable.ic_close, stringResource(Res.string.cancel), onClick = onClose) },
        actions = {
            Button(
                onClick = onSave,
                enabled = !saving,
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier.padding(end = 8.dp),
                elevation = null,
            ) { Text(stringResource(Res.string.save)) }
        },
    )
}

@Composable
private fun EditorForm(state: EditorUiState, onIntent: (EditorIntent) -> Unit, titleFocus: FocusRequester, modifier: Modifier) {
    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        TypeSelector(state, onIntent)
        val sections = state.sections
        sections.forEach { (section, fields) ->
            if (sections.size > 1) SectionTitle(section.title)
            fields.forEach { field ->
                EditorFieldInput(field, state, onIntent, if (field == EditorField.TITLE) titleFocus else null)
            }
            if (section == EditorSection.ACCESS && state.hasRecovery) LoginProtectionSection(state, onIntent)
        }
        Text(
            stringResource(Res.string.required_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp),
        )
        if (state.failed) Text(stringResource(Res.string.error_save_failed), color = MaterialTheme.colorScheme.error)
    }
}

@Composable
private fun SectionTitle(title: StringResource) {
    Text(
        stringResource(title),
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 12.dp),
    )
}

@Composable
private fun DiscardDialog(onDiscard: () -> Unit, onKeep: () -> Unit) {
    MnemaDialog(
        onDismissRequest = onKeep,
        title = { Text(stringResource(Res.string.discard_title)) },
        text = { Text(stringResource(Res.string.discard_text)) },
        confirmButton = { TextButton(onClick = onDiscard) { Text(stringResource(Res.string.discard_confirm)) } },
        dismissButton = { TextButton(onClick = onKeep) { Text(stringResource(Res.string.discard_keep)) } },
    )
}

@Composable
private fun TypeSelector(state: EditorUiState, onIntent: (EditorIntent) -> Unit) {
    if (state.editing != null) {
        Text(stringResource(state.type.label), style = MaterialTheme.typography.labelLarge)
        return
    }
    Text(stringResource(Res.string.item_type), style = MaterialTheme.typography.labelLarge)
    Row(Modifier.wheelHorizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ItemType.entries.forEach { type ->
            FilterChip(
                selected = type == state.type,
                onClick = { onIntent(EditorIntent.ChangeType(type)) },
                label = { Text(stringResource(type.label)) },
            )
        }
    }
}

private val EditorSection.title: StringResource
    get() = when (this) {
        EditorSection.GENERAL -> Res.string.section_general
        EditorSection.ACCESS -> Res.string.section_access
        EditorSection.TERMS -> Res.string.section_terms
        EditorSection.ORGANIZE -> Res.string.section_organize
        EditorSection.NOTES -> Res.string.section_notes
    }
