package dev.akkraizen.mnema.ui.browser

import androidx.compose.ui.draw.clip
import dev.akkraizen.mnema.ui.components.BackButton
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.akkraizen.mnema.core.common.CalendarDate
import dev.akkraizen.mnema.presentation.browser.BrowserIntent
import dev.akkraizen.mnema.presentation.browser.BrowserUiState
import dev.akkraizen.mnema.ui.components.segmentShapes
import dev.akkraizen.mnema.ui.resources.*
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun BrowsersScreen(state: BrowserUiState, onIntent: (BrowserIntent) -> Unit, onBack: () -> Unit) {
    LaunchedEffect(Unit) { onIntent(BrowserIntent.RefreshInstall) }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(Res.string.browser_title)) },
                navigationIcon = { BackButton(onBack) },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(stringResource(Res.string.browser_explanation), style = MaterialTheme.typography.bodyMedium)
            ExtensionInstallSection(state.install, onIntent)
            Text(stringResource(Res.string.browser_clients_title), style = MaterialTheme.typography.titleMedium)
            if (state.clients.isEmpty()) Text(stringResource(Res.string.browser_none))
            state.clients.forEachIndexed { index, client ->
                ListItem(
                    modifier = Modifier.clip(segmentShapes(index, state.clients.size).shape),
                    headlineContent = { Text(client.name) },
                    supportingContent = {
                        Column {
                            Text(stringResource(Res.string.browser_last_seen, CalendarDate.fromEpochMillisUtc(client.lastSeenAtMillis).formatDayMonthYear()))
                            val version = client.extensionVersion
                            val bundled = state.install.setup.bundledVersion
                            when {
                                version != null && bundled != null && client.id in state.outdatedClientIds -> Text(
                                    stringResource(Res.string.browser_client_outdated, version, bundled),
                                    color = MaterialTheme.colorScheme.error,
                                )
                                version != null -> Text(stringResource(Res.string.browser_client_version, version))
                            }
                        }
                    },
                    trailingContent = { TextButton(onClick = { onIntent(BrowserIntent.Revoke(client.id)) }) { Text(stringResource(Res.string.sync_revoke)) } },
                )
            }
        }
    }
}
