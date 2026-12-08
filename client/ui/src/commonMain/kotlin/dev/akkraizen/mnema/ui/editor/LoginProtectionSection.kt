package dev.akkraizen.mnema.ui.editor

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.AssistChip
import androidx.compose.material3.DropdownMenu
import dev.akkraizen.mnema.ui.components.MnemaMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.akkraizen.mnema.core.model.ItemId
import dev.akkraizen.mnema.core.model.RecoveryHintKind
import dev.akkraizen.mnema.core.model.TwoFactorMethod
import dev.akkraizen.mnema.presentation.editor.EditorIntent
import dev.akkraizen.mnema.presentation.editor.EditorUiState
import dev.akkraizen.mnema.presentation.editor.RecoveryCandidate
import dev.akkraizen.mnema.presentation.editor.RecoveryLink
import dev.akkraizen.mnema.ui.components.IconAction
import dev.akkraizen.mnema.ui.components.SecretTextField
import dev.akkraizen.mnema.ui.components.icon
import dev.akkraizen.mnema.ui.components.label
import dev.akkraizen.mnema.ui.graph.label
import dev.akkraizen.mnema.ui.resources.*
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.resources.vectorResource

@Composable
internal fun LoginProtectionSection(state: EditorUiState, onIntent: (EditorIntent) -> Unit) {
    SectionTitle(Res.string.section_sign_in)
    Explanation(Res.string.sign_in_explanation)
    state.signInLinks.forEach { link -> LinkRow(link) { onIntent(EditorIntent.UnlinkSignIn(link.to)) } }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        CandidatePicker(Res.string.sign_in_link_item, state.signInCandidates) { onIntent(EditorIntent.LinkSignIn(it)) }
    }
    SectionTitle(Res.string.section_two_factor)
    TwoFactorChips(state, onIntent)
    SectionTitle(Res.string.section_recovery)
    Explanation(Res.string.recovery_explanation)
    state.recoveryLinks.forEach { link -> LinkRow(link) { onIntent(EditorIntent.UnlinkRecovery(link.to)) } }
    state.recoveryHints.forEachIndexed { index, hint ->
        Row(verticalAlignment = Alignment.CenterVertically) {
            SecretTextField(
                value = hint.text,
                onValueChange = { onIntent(EditorIntent.ChangeRecoveryHint(index, it)) },
                label = stringResource(hint.kind.label),
                modifier = Modifier.weight(1f),
            )
            IconAction(Res.drawable.ic_delete, stringResource(Res.string.recovery_remove), { onIntent(EditorIntent.RemoveRecoveryHint(index)) })
        }
    }
    RecoveryAddRow(state.recoveryCandidates, onIntent)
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
private fun Explanation(text: StringResource) {
    Text(
        stringResource(text),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun TwoFactorChips(state: EditorUiState, onIntent: (EditorIntent) -> Unit) {
    val selected = state.effectiveTwoFactor
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        TwoFactorMethod.entries.forEach { method ->
            val implied = method == TwoFactorMethod.AUTHENTICATOR && state.authenticatorImplied
            FilterChip(
                selected = method in selected,
                onClick = { onIntent(EditorIntent.ToggleTwoFactor(method)) },
                enabled = !implied,
                label = { Text(stringResource(method.label)) },
            )
        }
    }
    if (state.authenticatorImplied) {
        Text(
            stringResource(Res.string.two_factor_authenticator_implied),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun LinkRow(link: RecoveryLink, onRemove: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Icon(vectorResource(link.itemType.icon), contentDescription = stringResource(link.itemType.label))
        Column(Modifier.weight(1f)) {
            Text(link.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                stringResource(link.type.label),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        IconAction(Res.drawable.ic_link_off, stringResource(Res.string.recovery_remove), onRemove)
    }
}

@Composable
private fun CandidatePicker(label: StringResource, candidates: List<RecoveryCandidate>, onPick: (ItemId) -> Unit) {
    var picking by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    val close = {
        picking = false
        query = ""
    }
    Box {
        AssistChip(
            onClick = { picking = true },
            enabled = candidates.isNotEmpty(),
            label = { Text(stringResource(label)) },
            leadingIcon = { Icon(vectorResource(Res.drawable.ic_add_link), contentDescription = null) },
        )
        DropdownMenu(expanded = picking, onDismissRequest = close) {
            CandidateSearchField(query) { query = it }
            val matching = candidates.filter { it.matches(query) }
            if (matching.isEmpty()) {
                Text(
                    stringResource(Res.string.nothing_found),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                )
            }
            matching.forEach { candidate ->
                MnemaMenuItem(
                    text = { Text(candidate.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    leadingIcon = { Icon(vectorResource(candidate.itemType.icon), contentDescription = stringResource(candidate.itemType.label)) },
                    onClick = {
                        close()
                        onPick(candidate.id)
                    },
                )
            }
        }
    }
}

@Composable
private fun CandidateSearchField(query: String, onChange: (String) -> Unit) {
    val focusRequester = remember { FocusRequester() }
    OutlinedTextField(
        value = query,
        onValueChange = onChange,
        placeholder = { Text(stringResource(Res.string.search)) },
        leadingIcon = { Icon(vectorResource(Res.drawable.ic_search), contentDescription = null) },
        singleLine = true,
        modifier = Modifier
            .padding(horizontal = 12.dp, vertical = 4.dp)
            .widthIn(min = 240.dp)
            .focusRequester(focusRequester),
    )
    LaunchedEffect(Unit) { focusRequester.requestFocus() }
}

@Composable
private fun RecoveryAddRow(candidates: List<RecoveryCandidate>, onIntent: (EditorIntent) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        CandidatePicker(Res.string.recovery_link_item, candidates) { onIntent(EditorIntent.LinkRecovery(it)) }
        RecoveryHintKind.entries.forEach { kind ->
            AssistChip(
                onClick = { onIntent(EditorIntent.AddRecoveryHint(kind)) },
                label = { Text(stringResource(kind.label)) },
                leadingIcon = { Icon(vectorResource(Res.drawable.ic_add), contentDescription = null) },
            )
        }
    }
}
