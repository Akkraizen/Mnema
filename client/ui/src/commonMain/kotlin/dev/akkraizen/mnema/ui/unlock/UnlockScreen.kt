package dev.akkraizen.mnema.ui.unlock

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import org.jetbrains.compose.resources.vectorResource
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import dev.akkraizen.mnema.presentation.unlock.UnlockIntent
import dev.akkraizen.mnema.presentation.unlock.UnlockUiState
import dev.akkraizen.mnema.ui.components.CenteredForm
import dev.akkraizen.mnema.ui.components.ProgressButton
import dev.akkraizen.mnema.ui.components.SecretTextField
import dev.akkraizen.mnema.ui.motion.shake
import dev.akkraizen.mnema.ui.components.toSecretChars
import dev.akkraizen.mnema.ui.resources.*
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun UnlockScreen(state: UnlockUiState, onIntent: (UnlockIntent) -> Unit) {
    var password by remember { mutableStateOf("") }
    val submit = {
        if (password.isNotEmpty()) onIntent(UnlockIntent.Unlock(password.toSecretChars()))
        password = ""
    }
    var failures by remember { mutableStateOf(0) }
    LaunchedEffect(state.busy, state.error) {
        if (!state.busy && state.error != null) failures++
    }
    val capsLock = capsLockOn()
    CenteredForm(stringResource(Res.string.unlock_title), brand = true) {
        if (state.deviceUnlockEnabled) {
            DeviceUnlockButton(enabled = !state.busy, onClick = { onIntent(UnlockIntent.UnlockWithDevice) })
            PasswordDivider()
        }
        SecretTextField(
            value = password,
            onValueChange = { password = it },
            label = stringResource(Res.string.master_password),
            modifier = Modifier.fillMaxWidth().shake(failures),
            error = unlockErrorText(state.error),
            imeAction = ImeAction.Done,
            onDone = submit,
        )
        AnimatedVisibility(capsLock) { CapsLockWarning() }
        ProgressButton(
            text = stringResource(Res.string.unlock_action),
            busy = state.busy,
            enabled = password.isNotEmpty(),
            onClick = submit,
            modifier = Modifier.fillMaxWidth(),
        )
        TextButton(onClick = { onIntent(UnlockIntent.StartRecovery) }, enabled = !state.busy) {
            Text(stringResource(Res.string.forgot_password))
        }
    }
}

@Composable
private fun DeviceUnlockButton(enabled: Boolean, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shapes = ButtonDefaults.shapes(),
        contentPadding = ButtonDefaults.contentPaddingFor(ButtonDefaults.MediumContainerHeight),
        modifier = Modifier.fillMaxWidth().heightIn(min = ButtonDefaults.MediumContainerHeight),
    ) {
        Icon(vectorResource(Res.drawable.ic_fingerprint), contentDescription = null, modifier = Modifier.size(ButtonDefaults.MediumIconSize))
        Spacer(Modifier.size(ButtonDefaults.IconSpacing))
        Text(stringResource(Res.string.unlock_with_device), style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
private fun PasswordDivider() {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        HorizontalDivider(Modifier.weight(1f), color = MaterialTheme.colorScheme.outlineVariant)
        Text(stringResource(Res.string.unlock_or_password), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        HorizontalDivider(Modifier.weight(1f), color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@Composable
private fun CapsLockWarning() {
    Row(
        Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(vectorResource(Res.drawable.ic_warning), contentDescription = null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(18.dp))
        Text(stringResource(Res.string.caps_lock_on), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.tertiary)
    }
}
