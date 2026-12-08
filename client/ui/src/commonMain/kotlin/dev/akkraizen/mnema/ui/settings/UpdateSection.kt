package dev.akkraizen.mnema.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import dev.akkraizen.mnema.core.update.UpdateFailure
import dev.akkraizen.mnema.core.update.UpdateState
import dev.akkraizen.mnema.presentation.settings.UpdateIntent
import dev.akkraizen.mnema.presentation.settings.UpdateUiState
import dev.akkraizen.mnema.ui.components.CardPadding
import dev.akkraizen.mnema.ui.components.SectionVerticalPadding
import dev.akkraizen.mnema.ui.components.asHeading
import dev.akkraizen.mnema.ui.resources.*
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.resources.vectorResource

@Composable
internal fun UpdateSection(state: UpdateUiState, onIntent: (UpdateIntent) -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(horizontal = CardPadding, vertical = SectionVerticalPadding),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Icon(vectorResource(Res.drawable.ic_download), contentDescription = null)
            Text(stringResource(Res.string.update_title), style = MaterialTheme.typography.titleMediumEmphasized, modifier = Modifier.asHeading())
        }
        state.currentVersion?.let { Text(stringResource(Res.string.update_current_version, it), style = MaterialTheme.typography.bodyMedium) }
        Text(statusText(state.update), style = MaterialTheme.typography.bodyMedium, color = statusColor(state.update))
        val downloading = state.update as? UpdateState.Downloading
        if (downloading != null) {
            val total = downloading.total
            if (total != null && total > 0) {
                LinearProgressIndicator(progress = { (downloading.received.toFloat() / total).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
            } else {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
        }
        Row(Modifier.align(Alignment.End), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = { onIntent(UpdateIntent.Check) }, enabled = state.canCheck) {
                Text(stringResource(Res.string.update_check))
            }
            if (state.update is UpdateState.Ready) {
                Button(onClick = { onIntent(UpdateIntent.InstallNow) }, enabled = state.canInstall) {
                    Text(stringResource(Res.string.update_install_now))
                }
            }
        }
    }
}

@Composable
private fun statusText(update: UpdateState): String = when (update) {
    UpdateState.Unavailable, UpdateState.Idle -> stringResource(Res.string.update_idle)
    UpdateState.Checking -> stringResource(Res.string.update_checking)
    is UpdateState.UpToDate -> stringResource(Res.string.update_up_to_date)
    is UpdateState.Downloading -> {
        val total = update.total
        if (total != null && total > 0) {
            stringResource(Res.string.update_downloading_progress, update.version, (update.received * 100 / total).toInt().coerceIn(0, 100))
        } else {
            stringResource(Res.string.update_downloading, update.version)
        }
    }
    is UpdateState.Ready -> stringResource(Res.string.update_ready, update.version)
    is UpdateState.Failed -> stringResource(failureText(update.failure))
}

@Composable
private fun statusColor(update: UpdateState) =
    if (update is UpdateState.Failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant

private fun failureText(failure: UpdateFailure): StringResource = when (failure) {
    UpdateFailure.NETWORK -> Res.string.update_failed_network
    UpdateFailure.BAD_SIGNATURE -> Res.string.update_failed_signature
    UpdateFailure.NO_INSTALLER -> Res.string.update_failed_no_installer
    UpdateFailure.BAD_CHECKSUM -> Res.string.update_failed_checksum
    UpdateFailure.UNTRUSTED_PUBLISHER -> Res.string.update_failed_publisher
    UpdateFailure.STORAGE -> Res.string.update_failed_storage
}
