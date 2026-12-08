package dev.akkraizen.mnema.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SuggestionChip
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import dev.akkraizen.mnema.core.model.PasswordRotation
import dev.akkraizen.mnema.presentation.settings.RotationPolicyIntent
import dev.akkraizen.mnema.presentation.settings.RotationPolicyUiState
import dev.akkraizen.mnema.ui.components.BackButton
import dev.akkraizen.mnema.ui.components.segmentShapes
import dev.akkraizen.mnema.ui.input.wheelHorizontalScroll
import dev.akkraizen.mnema.ui.resources.*
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun RotationPolicyScreen(state: RotationPolicyUiState, onIntent: (RotationPolicyIntent) -> Unit, onBack: () -> Unit) {
    var tag by remember { mutableStateOf("") }
    var days by remember { mutableStateOf("") }
    LaunchedEffect(Unit) { onIntent(RotationPolicyIntent.Refresh) }
    val period = days.toIntOrNull()?.takeIf { it in PasswordRotation.DAYS }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(Res.string.rotation_settings_title)) },
                navigationIcon = { BackButton(onBack) },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(stringResource(Res.string.rotation_settings_explanation), style = MaterialTheme.typography.bodyMedium)
            if (state.policies.isEmpty()) {
                Text(stringResource(Res.string.rotation_settings_empty), style = MaterialTheme.typography.bodySmall)
            }
            state.policies.forEachIndexed { index, policy ->
                ListItem(
                    modifier = Modifier.clip(segmentShapes(index, state.policies.size).shape),
                    headlineContent = { Text(policy.tag) },
                    supportingContent = { Text(stringResource(Res.string.rotation_every_days, policy.days)) },
                    trailingContent = {
                        TextButton(onClick = { onIntent(RotationPolicyIntent.Remove(policy.tag)) }, enabled = !state.busy) {
                            Text(stringResource(Res.string.rotation_settings_remove))
                        }
                    },
                )
            }
            OutlinedTextField(
                value = tag,
                onValueChange = { tag = it },
                label = { Text(stringResource(Res.string.rotation_settings_tag)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            val matching = state.tags.filter { it.contains(tag.trim(), ignoreCase = true) && !it.equals(tag.trim(), ignoreCase = true) }.take(TAG_SUGGESTIONS)
            if (matching.isNotEmpty()) {
                Row(Modifier.wheelHorizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    matching.forEach { suggestion -> SuggestionChip(onClick = { tag = suggestion }, label = { Text(suggestion) }) }
                }
            }
            OutlinedTextField(
                value = days,
                onValueChange = { text -> days = text.filter(Char::isDigit).take(MAX_DAY_DIGITS) },
                label = { Text(stringResource(Res.string.field_rotation_days)) },
                supportingText = { Text(stringResource(Res.string.rotation_hint)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth(),
            )
            Row(Modifier.wheelHorizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PasswordRotation.PRESETS.forEach { preset ->
                    FilterChip(
                        selected = days == preset.toString(),
                        onClick = { days = preset.toString() },
                        label = { Text(stringResource(Res.string.rotation_every_days, preset)) },
                    )
                }
            }
            if (state.failed) Text(stringResource(Res.string.message_failed), color = MaterialTheme.colorScheme.error)
            Button(
                onClick = {
                    onIntent(RotationPolicyIntent.Set(tag.trim(), period ?: return@Button))
                    tag = ""
                    days = ""
                },
                enabled = !state.busy && tag.isNotBlank() && period != null,
            ) { Text(stringResource(Res.string.rotation_settings_save)) }
        }
    }
}

private const val TAG_SUGGESTIONS = 8
private const val MAX_DAY_DIGITS = 4
