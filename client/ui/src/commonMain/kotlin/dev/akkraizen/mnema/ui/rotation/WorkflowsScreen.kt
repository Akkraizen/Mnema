package dev.akkraizen.mnema.ui.rotation

import androidx.compose.ui.draw.clip
import dev.akkraizen.mnema.ui.components.asHeading
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.DisableSelection
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import dev.akkraizen.mnema.core.model.ItemId
import dev.akkraizen.mnema.core.rotation.DeletionStepKind
import dev.akkraizen.mnema.core.rotation.PasswordChangeStep
import dev.akkraizen.mnema.presentation.rotation.CompromiseStepView
import dev.akkraizen.mnema.presentation.rotation.CompromiseView
import dev.akkraizen.mnema.presentation.rotation.DeletionStepView
import dev.akkraizen.mnema.presentation.rotation.DeletionView
import dev.akkraizen.mnema.presentation.rotation.PasswordChangeView
import dev.akkraizen.mnema.presentation.rotation.WorkflowsError
import dev.akkraizen.mnema.presentation.rotation.WorkflowsIntent
import dev.akkraizen.mnema.presentation.rotation.WorkflowsUiState
import dev.akkraizen.mnema.ui.components.BackButton
import dev.akkraizen.mnema.ui.components.CardPadding
import dev.akkraizen.mnema.ui.components.segmentShapes
import dev.akkraizen.mnema.ui.resources.*
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource

private const val MASK = "•"

@Composable
internal fun WorkflowsScreen(state: WorkflowsUiState, onIntent: (WorkflowsIntent) -> Unit, onOpen: (ItemId) -> Unit, onBack: () -> Unit) {
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(Unit) { onIntent(WorkflowsIntent.Refresh) }
    LaunchedEffect(state.error, state.copied) {
        val error = state.error
        val message = when {
            error != null -> getString(error.message)
            state.copied -> getString(Res.string.message_copied)
            else -> null
        } ?: return@LaunchedEffect
        snackbar.showSnackbar(message)
        onIntent(WorkflowsIntent.DismissError)
    }
    Scaffold(
        topBar = { TopAppBar(title = { Text(stringResource(Res.string.workflows_title)) }, navigationIcon = { BackButton(onBack) }) },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (state.changes.isEmpty() && state.compromises.isEmpty() && state.deletions.isEmpty()) {
                Text(stringResource(Res.string.workflows_empty), style = MaterialTheme.typography.bodyMedium)
            }
            state.changes.forEach { PasswordChangeCard(it, state.busy, onIntent, onOpen) }
            state.compromises.forEach { CompromiseCard(it, state.busy, onIntent, onOpen) }
            state.deletions.forEach { DeletionCard(it, state.busy, onIntent, onOpen) }
        }
    }
}

@Composable
private fun PasswordChangeCard(change: PasswordChangeView, busy: Boolean, onIntent: (WorkflowsIntent) -> Unit, onOpen: (ItemId) -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(CardPadding), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(Res.string.password_change_title, change.title), style = MaterialTheme.typography.titleMedium, modifier = Modifier.asHeading())
            Text(
                stringResource(if (change.step == PasswordChangeStep.PENDING) Res.string.password_change_pending else Res.string.password_change_interrupted),
                style = MaterialTheme.typography.bodyMedium,
            )
            change.urls.firstOrNull()?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
            DisableSelection {
                Text(change.pending ?: MASK.repeat(change.pendingLength.coerceIn(6, 16)), fontFamily = FontFamily.Monospace)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = { onIntent(if (change.pending == null) WorkflowsIntent.RevealPending(change.id) else WorkflowsIntent.HidePending(change.id)) }) {
                    Text(stringResource(if (change.pending == null) Res.string.show else Res.string.hide))
                }
                TextButton(onClick = { onIntent(WorkflowsIntent.CopyPending(change.id)) }) { Text(stringResource(Res.string.copy)) }
                TextButton(onClick = { onOpen(change.itemId) }) { Text(stringResource(Res.string.workflows_open_item)) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { onIntent(WorkflowsIntent.ConfirmChanged(change.id)) }, enabled = !busy, elevation = null) {
                    Text(stringResource(if (change.step == PasswordChangeStep.PENDING) Res.string.password_change_confirm else Res.string.password_change_finish))
                }
                if (change.step == PasswordChangeStep.PENDING) {
                    OutlinedButton(onClick = { onIntent(WorkflowsIntent.CancelChange(change.id)) }, enabled = !busy) { Text(stringResource(Res.string.cancel)) }
                }
            }
        }
    }
}

@Composable
private fun CompromiseCard(compromise: CompromiseView, busy: Boolean, onIntent: (WorkflowsIntent) -> Unit, onOpen: (ItemId) -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(CardPadding), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(stringResource(Res.string.compromise_title, compromise.title), style = MaterialTheme.typography.titleMedium, modifier = Modifier.asHeading())
            Text(stringResource(Res.string.compromise_explanation), style = MaterialTheme.typography.bodySmall)
            compromise.steps.forEachIndexed { index, step -> CompromiseStepRow(compromise, step, index, busy, onIntent, onOpen) }
            if (compromise.finished) {
                Button(onClick = { onIntent(WorkflowsIntent.CloseCompromise(compromise.id)) }, enabled = !busy, elevation = null) {
                    Text(stringResource(Res.string.compromise_close))
                }
            } else {
                TextButton(onClick = { onIntent(WorkflowsIntent.CloseCompromise(compromise.id)) }, enabled = !busy) { Text(stringResource(Res.string.compromise_abandon)) }
            }
        }
    }
}

@Composable
private fun CompromiseStepRow(
    compromise: CompromiseView,
    step: CompromiseStepView,
    index: Int,
    busy: Boolean,
    onIntent: (WorkflowsIntent) -> Unit,
    onOpen: (ItemId) -> Unit,
) {
    ListItem(
        modifier = Modifier.clip(segmentShapes(index, compromise.steps.size).shape),
        leadingContent = {
            Checkbox(checked = step.done, onCheckedChange = { onIntent(WorkflowsIntent.SetStepDone(compromise.id, step.itemId, it)) }, enabled = !busy)
        },
        headlineContent = { Text("${index + 1}. ${step.title}") },
        supportingContent = {
            Text(stringResource(if (step.compromised) Res.string.compromise_step_secure else Res.string.compromise_step_exposed))
        },
        trailingContent = {
            Row {
                if (step.canChangePassword && !step.changing && !step.done) {
                    TextButton(onClick = { onIntent(WorkflowsIntent.StartPasswordChange(step.itemId)) }, enabled = !busy) {
                        Text(stringResource(Res.string.password_change_start))
                    }
                }
                TextButton(onClick = { onOpen(step.itemId) }) { Text(stringResource(Res.string.workflows_open_item)) }
            }
        },
    )
}

@Composable
private fun DeletionCard(deletion: DeletionView, busy: Boolean, onIntent: (WorkflowsIntent) -> Unit, onOpen: (ItemId) -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(CardPadding), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(stringResource(Res.string.deletion_title, deletion.title), style = MaterialTheme.typography.titleMedium, modifier = Modifier.asHeading())
            Text(stringResource(Res.string.deletion_explanation), style = MaterialTheme.typography.bodySmall)
            deletion.steps.forEachIndexed { position, step ->
                ListItem(
                    modifier = Modifier.clip(segmentShapes(position, deletion.steps.size).shape),
                    leadingContent = {
                        Checkbox(checked = step.done, onCheckedChange = { onIntent(WorkflowsIntent.SetDeletionStepDone(deletion.id, step.index, it)) }, enabled = !busy)
                    },
                    headlineContent = { Text("${step.index + 1}. " + deletionStepTitle(step, deletion.title)) },
                    supportingContent = { Text(stringResource(step.kind.explanation)) },
                    trailingContent = {
                        step.itemId?.let { id -> TextButton(onClick = { onOpen(id) }) { Text(stringResource(Res.string.workflows_open_item)) } }
                    },
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { onIntent(WorkflowsIntent.FinishDeletion(deletion.id)) }, enabled = !busy && deletion.ready, elevation = null) {
                    Text(stringResource(Res.string.deletion_finish))
                }
                TextButton(onClick = { onIntent(WorkflowsIntent.CancelDeletion(deletion.id)) }, enabled = !busy) { Text(stringResource(Res.string.deletion_cancel)) }
            }
        }
    }
}

@Composable
private fun deletionStepTitle(step: DeletionStepView, account: String): String = when (step.kind) {
    DeletionStepKind.MOVE_DEPENDENT -> stringResource(Res.string.deletion_step_move, step.title)
    DeletionStepKind.DETACH_CHANNEL -> stringResource(Res.string.deletion_step_detach, step.title)
    DeletionStepKind.DELETE_ON_SITE -> stringResource(Res.string.deletion_step_delete, account)
}

private val DeletionStepKind.explanation
    get() = when (this) {
        DeletionStepKind.MOVE_DEPENDENT -> Res.string.deletion_step_move_text
        DeletionStepKind.DETACH_CHANNEL -> Res.string.deletion_step_detach_text
        DeletionStepKind.DELETE_ON_SITE -> Res.string.deletion_step_delete_text
    }

private val WorkflowsError.message
    get() = when (this) {
        WorkflowsError.NOT_A_LOGIN -> Res.string.workflows_error_not_login
        WorkflowsError.ALREADY_RUNNING -> Res.string.workflows_error_running
        WorkflowsError.FAILED -> Res.string.workflows_error_failed
    }
