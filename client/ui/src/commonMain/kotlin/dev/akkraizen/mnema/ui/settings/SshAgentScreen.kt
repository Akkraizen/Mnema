package dev.akkraizen.mnema.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import dev.akkraizen.mnema.presentation.settings.SshAgentIntent
import dev.akkraizen.mnema.presentation.settings.SshAgentUiState
import dev.akkraizen.mnema.ui.components.BackButton
import dev.akkraizen.mnema.ui.components.segmentShapes
import dev.akkraizen.mnema.ui.resources.*
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.resources.vectorResource

@Composable
internal fun SshAgentScreen(state: SshAgentUiState, onIntent: (SshAgentIntent) -> Unit, onBack: () -> Unit) {
    LaunchedEffect(Unit) { onIntent(SshAgentIntent.Refresh) }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(Res.string.ssh_agent_title)) },
                navigationIcon = { BackButton(onBack) },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(stringResource(Res.string.ssh_agent_explanation), style = MaterialTheme.typography.bodyMedium)
            ListItem(
                modifier = Modifier.clip(MaterialTheme.shapes.large),
                headlineContent = { Text(stringResource(Res.string.ssh_agent_enable)) },
                trailingContent = { Switch(checked = state.enabled, onCheckedChange = { onIntent(SshAgentIntent.SetEnabled(it)) }) },
            )
            state.address?.let { address ->
                Text(stringResource(Res.string.ssh_agent_address), style = MaterialTheme.typography.labelLarge)
                SelectionContainer { Text(address, fontFamily = FontFamily.Monospace) }
                Text(stringResource(Res.string.ssh_agent_how_to), style = MaterialTheme.typography.bodySmall)
            }
            Text(stringResource(Res.string.ssh_agent_keys), style = MaterialTheme.typography.labelLarge)
            if (state.keys.isEmpty()) Text(stringResource(Res.string.ssh_agent_no_keys), style = MaterialTheme.typography.bodyMedium)
            state.keys.forEachIndexed { index, key ->
                ListItem(
                    modifier = Modifier.clip(segmentShapes(index, state.keys.size).shape),
                    leadingContent = { Icon(vectorResource(Res.drawable.ic_key_vertical), contentDescription = null) },
                    headlineContent = { Text(key.title) },
                    supportingContent = { Text(key.fingerprint, fontFamily = FontFamily.Monospace) },
                )
            }
        }
    }
}
