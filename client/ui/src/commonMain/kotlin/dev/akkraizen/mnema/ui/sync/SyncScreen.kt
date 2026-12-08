package dev.akkraizen.mnema.ui.sync

import androidx.compose.ui.draw.clip
import dev.akkraizen.mnema.ui.components.asHeading
import dev.akkraizen.mnema.ui.components.CardPadding
import dev.akkraizen.mnema.ui.components.BackButton
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import dev.akkraizen.mnema.core.sync.RemoteDevice
import dev.akkraizen.mnema.core.sync.SyncStatus
import dev.akkraizen.mnema.presentation.sync.SyncIntent
import dev.akkraizen.mnema.presentation.sync.SyncUiState
import dev.akkraizen.mnema.ui.components.SecretTextField
import dev.akkraizen.mnema.ui.components.segmentShapes
import dev.akkraizen.mnema.ui.components.toSecretChars
import dev.akkraizen.mnema.ui.resources.*
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun SyncScreen(state: SyncUiState, onIntent: (SyncIntent) -> Unit, onBack: () -> Unit) {
    LaunchedEffect(state.connected) {
        if (state.connected) onIntent(SyncIntent.RefreshDevices)
    }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(Res.string.sync_title)) },
                navigationIcon = { BackButton(onBack) },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(stringResource(Res.string.sync_explanation), style = MaterialTheme.typography.bodyMedium)
            if (state.connected) ConnectedCard(state, onIntent) else ConnectForm(state, onIntent)
            state.error?.let { Text(stringResource(it.message), color = MaterialTheme.colorScheme.error) }
        }
    }
}

@Composable
private fun ConnectedCard(state: SyncUiState, onIntent: (SyncIntent) -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(CardPadding), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(state.server, style = MaterialTheme.typography.titleMedium)
            Text(syncStatusText(state.status))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { onIntent(SyncIntent.SyncNow) }, enabled = !state.busy, elevation = null) { Text(stringResource(Res.string.sync_now)) }
                OutlinedButton(onClick = { onIntent(SyncIntent.Disconnect) }, enabled = !state.busy) { Text(stringResource(Res.string.sync_disconnect)) }
            }
        }
    }
    if (state.status == SyncStatus.NeedsSecondFactor) SecondFactorSignInCard(state.busy, onIntent)
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(CardPadding), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(stringResource(Res.string.sync_devices), style = MaterialTheme.typography.titleMedium, modifier = Modifier.asHeading())
            state.devices.forEachIndexed { index, device -> DeviceRow(device, index, state.devices.size, state.busy, onIntent) }
            TextButton(onClick = { onIntent(SyncIntent.RefreshDevices) }, enabled = !state.busy) { Text(stringResource(Res.string.sync_refresh_devices)) }
        }
    }
    if (state.secondFactorEnabled != null) SecondFactorCard(state, onIntent)
}

@Composable
private fun DeviceRow(device: RemoteDevice, index: Int, count: Int, busy: Boolean, onIntent: (SyncIntent) -> Unit) {
    ListItem(
        modifier = Modifier.clip(segmentShapes(index, count).shape),
        headlineContent = { Text(device.name) },
        supportingContent = {
            Text(
                stringResource(
                    when {
                        device.current -> Res.string.sync_device_current
                        device.approved -> Res.string.sync_device_approved
                        else -> Res.string.sync_device_pending
                    },
                ),
            )
        },
        trailingContent = {
            if (!device.current) {
                Row {
                    if (!device.approved) TextButton(onClick = { onIntent(SyncIntent.Approve(device.id)) }, enabled = !busy) { Text(stringResource(Res.string.sync_approve)) }
                    TextButton(onClick = { onIntent(SyncIntent.Revoke(device.id)) }, enabled = !busy) { Text(stringResource(Res.string.sync_revoke)) }
                }
            }
        },
    )
}

@Composable
private fun ConnectForm(state: SyncUiState, onIntent: (SyncIntent) -> Unit) {
    var token by remember { mutableStateOf("") }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(CardPadding), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(Res.string.sync_connect_title), style = MaterialTheme.typography.titleMedium, modifier = Modifier.asHeading())
            Text(stringResource(Res.string.sync_connect_explanation), style = MaterialTheme.typography.bodySmall)
            ServerFields(state, onIntent)
            SecretTextField(token, { token = it }, stringResource(Res.string.sync_setup_token), Modifier.fillMaxWidth())
            Button(
                onClick = {
                    onIntent(SyncIntent.Connect(token.toSecretChars()))
                    token = ""
                },
                enabled = !state.busy && token.isNotEmpty(),
                elevation = null,
            ) { Text(stringResource(Res.string.sync_connect)) }
        }
    }
}

@Composable
internal fun ServerFields(state: SyncUiState, onIntent: (SyncIntent) -> Unit) {
    OutlinedTextField(
        value = state.server,
        onValueChange = { onIntent(SyncIntent.SetServer(it)) },
        label = { Text(stringResource(Res.string.sync_server)) },
        placeholder = { Text("https://") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
        modifier = Modifier.fillMaxWidth(),
    )
    OutlinedTextField(
        value = state.deviceName,
        onValueChange = { onIntent(SyncIntent.SetDeviceName(it)) },
        label = { Text(stringResource(Res.string.sync_device_name)) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
}
