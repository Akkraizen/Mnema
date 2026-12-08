package dev.akkraizen.mnema.ui.settings

import dev.akkraizen.mnema.ui.components.MnemaDialog
import dev.akkraizen.mnema.ui.components.asHeading
import dev.akkraizen.mnema.core.vault.Appearance
import dev.akkraizen.mnema.presentation.settings.AppearanceIntent
import dev.akkraizen.mnema.presentation.settings.TrayIntent
import dev.akkraizen.mnema.presentation.settings.UpdateIntent
import dev.akkraizen.mnema.presentation.settings.UpdateUiState
import dev.akkraizen.mnema.ui.components.segmentShapes
import dev.akkraizen.mnema.ui.components.CardPadding
import dev.akkraizen.mnema.ui.components.bleedHorizontally
import dev.akkraizen.mnema.ui.components.SectionVerticalPadding
import dev.akkraizen.mnema.ui.components.segmentedItemColors
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.ToggleButton
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.vectorResource
import dev.akkraizen.mnema.ui.components.BackButton
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ListItemDefaults
import androidx.compose.ui.graphics.Color
import dev.akkraizen.mnema.ui.motion.appear
import androidx.compose.foundation.clickable
import dev.akkraizen.mnema.ui.input.wheelHorizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.akkraizen.mnema.core.common.SecretChars
import dev.akkraizen.mnema.core.vault.AutoLockSettings
import dev.akkraizen.mnema.core.vault.DeviceUnlockStatus
import dev.akkraizen.mnema.presentation.settings.SettingsDialog
import dev.akkraizen.mnema.presentation.settings.SettingsIntent
import dev.akkraizen.mnema.presentation.settings.SettingsMessage
import dev.akkraizen.mnema.presentation.settings.SettingsUiState
import dev.akkraizen.mnema.ui.components.MessageEffect
import dev.akkraizen.mnema.ui.components.PasswordPromptDialog
import dev.akkraizen.mnema.ui.components.RecoveryKeyScreen
import dev.akkraizen.mnema.ui.components.SecretTextField
import dev.akkraizen.mnema.ui.components.toSecretChars
import dev.akkraizen.mnema.ui.resources.*
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun SettingsScreen(
    state: SettingsUiState,
    onIntent: (SettingsIntent) -> Unit,
    appearance: Appearance,
    onAppearance: (AppearanceIntent) -> Unit,
    closeToTray: Boolean,
    onTray: (TrayIntent) -> Unit,
    onSync: () -> Unit,
    onTransfer: () -> Unit,
    onBrowsers: () -> Unit,
    onEmailAliases: () -> Unit,
    onRotationPolicies: () -> Unit,
    onTravelMode: () -> Unit,
    onSshAgent: (() -> Unit)?,
    onBack: () -> Unit,
    serverAddress: String? = null,
    onKitSaved: () -> Unit = {},
    updates: UpdateUiState? = null,
    onUpdate: (UpdateIntent) -> Unit = {},
) {
    val recoveryKey = state.recoveryKey
    if (recoveryKey != null) {
        RecoveryKeyScreen(recoveryKey, serverAddress, onKitSaved) { onIntent(SettingsIntent.RecoveryKeySaved) }
        return
    }
    val snackbar = remember { SnackbarHostState() }
    val messageText = settingsMessageText(state.message)
    MessageEffect(state.message, messageText.takeIf { state.dialog == null }, snackbar) { onIntent(SettingsIntent.DismissMessage) }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(Res.string.settings)) },
                navigationIcon = { BackButton(onBack) },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            AppearanceSection(appearance, onAppearance, Modifier.appear(0))
            Text(
                stringResource(Res.string.settings_security),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 8.dp).appear(0),
            )
            SettingsGroup(1) {
                SettingsRow(Res.drawable.ic_password, stringResource(Res.string.settings_change_password), 0, 4) {
                    onIntent(SettingsIntent.Open(SettingsDialog.CHANGE_PASSWORD))
                }
                SettingsRow(
                    Res.drawable.ic_key_vertical,
                    stringResource(Res.string.settings_replace_recovery_key),
                    1,
                    4,
                    stringResource(Res.string.settings_replace_recovery_key_explanation),
                ) { onIntent(SettingsIntent.Open(SettingsDialog.REPLACE_RECOVERY_KEY)) }
                SettingsRow(
                    Res.drawable.ic_autorenew,
                    stringResource(Res.string.settings_rotate_vault_key),
                    2,
                    4,
                    stringResource(Res.string.settings_rotate_vault_key_explanation),
                ) { onIntent(SettingsIntent.Open(SettingsDialog.ROTATE_VAULT_KEY)) }
                DeviceUnlockRow(state, onIntent, 3, 4)
            }
            AutoLockSection(state, onIntent, Modifier.appear(2))
            SettingsGroup(3) {
                val count = if (onSshAgent != null) 7 else 6
                SettingsRow(Res.drawable.ic_cloud_sync, stringResource(Res.string.sync_settings_row), 0, count, onClick = onSync)
                SettingsRow(Res.drawable.ic_swap_vert, stringResource(Res.string.transfer_settings_row), 1, count, onClick = onTransfer)
                SettingsRow(Res.drawable.ic_public, stringResource(Res.string.browser_settings_row), 2, count, onClick = onBrowsers)
                SettingsRow(Res.drawable.ic_alternate_email, stringResource(Res.string.alias_settings_row), 3, count, onClick = onEmailAliases)
                SettingsRow(Res.drawable.ic_lock_reset, stringResource(Res.string.rotation_settings_row), 4, count, onClick = onRotationPolicies)
                SettingsRow(Res.drawable.ic_visibility_off, stringResource(Res.string.travel_settings_row), 5, count, onClick = onTravelMode)
                if (onSshAgent != null) SettingsRow(Res.drawable.ic_key_vertical, stringResource(Res.string.ssh_agent_row), 6, count, onClick = onSshAgent)
            }
            if (trayAvailable) {
                Text(
                    stringResource(Res.string.settings_window),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 8.dp).appear(4),
                )
                SettingsGroup(4) { CloseToTrayRow(closeToTray, onTray) }
            }
            if (updates != null && updates.available) UpdateSection(updates, onUpdate, Modifier.appear(5))
            SettingsGroup(6) { SettingsRow(Res.drawable.ic_lock, stringResource(Res.string.lock), 0, 1) { onIntent(SettingsIntent.Lock) } }
        }
    }
    when (state.dialog) {
        null -> Unit
        SettingsDialog.CHANGE_PASSWORD -> ChangePasswordDialog(state, onIntent)
        SettingsDialog.REPLACE_RECOVERY_KEY -> ConfirmWithPassword(state, Res.string.settings_replace_recovery_key, onIntent) {
            SettingsIntent.ReplaceRecoveryKey(it)
        }
        SettingsDialog.ROTATE_VAULT_KEY -> ConfirmWithPassword(state, Res.string.settings_rotate_vault_key, onIntent) {
            SettingsIntent.RotateVaultKey(it)
        }
        SettingsDialog.ENABLE_DEVICE_UNLOCK -> ConfirmWithPassword(state, Res.string.settings_device_unlock, onIntent) {
            SettingsIntent.EnableDeviceUnlock(it)
        }
    }
}

@Composable
private fun SettingsGroup(index: Int, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().appear(index),
        verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
        content = content,
    )
}

@Composable
private fun SettingsRow(icon: DrawableResource, title: String, index: Int, count: Int, supporting: String? = null, onClick: () -> Unit) {
    SegmentedListItem(
        onClick = onClick,
        shapes = segmentShapes(index, count),
        colors = segmentedItemColors(),
        leadingContent = { Icon(vectorResource(icon), contentDescription = null) },
        supportingContent = supporting?.let { { Text(it) } },
        trailingContent = { Icon(vectorResource(Res.drawable.ic_chevron_right), contentDescription = null) },
    ) { Text(title) }
}

@Composable
private fun AutoLockSection(state: SettingsUiState, onIntent: (SettingsIntent) -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(horizontal = CardPadding, vertical = SectionVerticalPadding),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Icon(vectorResource(Res.drawable.ic_lock_clock), contentDescription = null)
            Text(stringResource(Res.string.settings_auto_lock), style = MaterialTheme.typography.titleMediumEmphasized, modifier = Modifier.asHeading())
        }
        Text(stringResource(Res.string.settings_auto_lock_idle), style = MaterialTheme.typography.bodyMedium)
        ConnectedChoices(AutoLockSettings.IDLE_CHOICES_MILLIS, state.autoLock.idleTimeoutMillis) { onIntent(SettingsIntent.SetIdleTimeout(it)) }
        Text(stringResource(Res.string.settings_auto_lock_background), style = MaterialTheme.typography.bodyMedium)
        ConnectedChoices(AutoLockSettings.BACKGROUND_CHOICES_MILLIS, state.autoLock.backgroundTimeoutMillis) { onIntent(SettingsIntent.SetBackgroundTimeout(it)) }
    }
}

@Composable
private fun durationText(millis: Long): String = when {
    millis == 0L -> stringResource(Res.string.duration_immediately)
    millis < 60_000L -> stringResource(Res.string.duration_seconds, (millis / 1000).toInt())
    else -> stringResource(Res.string.duration_minutes, (millis / 60_000).toInt())
}

@Composable
private fun ConnectedChoices(choices: List<Long>, selected: Long, onSelect: (Long) -> Unit) {
    Row(
        Modifier.fillMaxWidth().bleedHorizontally(CardPadding).wheelHorizontalScroll(rememberScrollState()).padding(horizontal = CardPadding),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
    ) {
        choices.forEachIndexed { index, millis ->
            ToggleButton(
                checked = selected == millis,
                onCheckedChange = { onSelect(millis) },
                shapes = when (index) {
                    0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                    choices.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                    else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                },
                colors = choiceColors(),
            ) {
                AnimatedVisibility(selected == millis) {
                    Icon(vectorResource(Res.drawable.ic_check), contentDescription = null, modifier = Modifier.padding(end = 6.dp).size(18.dp))
                }
                Text(durationText(millis))
            }
        }
    }
}

@Composable
private fun DeviceUnlockRow(state: SettingsUiState, onIntent: (SettingsIntent) -> Unit, index: Int, count: Int) {
    val status = when (state.deviceUnlock) {
        DeviceUnlockStatus.UNSUPPORTED -> Res.string.settings_device_unlock_unsupported
        DeviceUnlockStatus.AVAILABLE -> Res.string.settings_device_unlock_available
        DeviceUnlockStatus.ENABLED -> Res.string.settings_device_unlock_enabled
    }
    val enabled = state.deviceUnlock == DeviceUnlockStatus.ENABLED
    val toggle = {
        when (state.deviceUnlock) {
            DeviceUnlockStatus.UNSUPPORTED -> Unit
            DeviceUnlockStatus.AVAILABLE -> onIntent(SettingsIntent.Open(SettingsDialog.ENABLE_DEVICE_UNLOCK))
            DeviceUnlockStatus.ENABLED -> onIntent(SettingsIntent.DisableDeviceUnlock)
        }
    }
    SegmentedListItem(
        onClick = toggle,
        shapes = segmentShapes(index, count),
        colors = segmentedItemColors(),
        enabled = state.deviceUnlock != DeviceUnlockStatus.UNSUPPORTED && !state.busy,
        leadingContent = { Icon(vectorResource(Res.drawable.ic_fingerprint), contentDescription = null) },
        supportingContent = { Text(stringResource(status)) },
        trailingContent = {
            if (state.deviceUnlock != DeviceUnlockStatus.UNSUPPORTED) {
                Switch(
                    checked = enabled,
                    onCheckedChange = { toggle() },
                    enabled = !state.busy,
                    thumbContent = if (enabled) {
                        { Icon(vectorResource(Res.drawable.ic_check), contentDescription = null, modifier = Modifier.size(SwitchDefaults.IconSize)) }
                    } else {
                        null
                    },
                )
            }
        },
    ) { Text(stringResource(Res.string.settings_device_unlock)) }
}

@Composable
private fun CloseToTrayRow(enabled: Boolean, onTray: (TrayIntent) -> Unit) {
    val toggle = { onTray(TrayIntent.SetCloseToTray(!enabled)) }
    SegmentedListItem(
        onClick = toggle,
        shapes = segmentShapes(0, 1),
        colors = segmentedItemColors(),
        leadingContent = { Icon(vectorResource(Res.drawable.ic_select_window), contentDescription = null) },
        supportingContent = { Text(stringResource(if (enabled) Res.string.settings_close_to_tray_on else Res.string.settings_close_to_tray_off)) },
        trailingContent = {
            Switch(
                checked = enabled,
                onCheckedChange = { toggle() },
                thumbContent = if (enabled) {
                    { Icon(vectorResource(Res.drawable.ic_check), contentDescription = null, modifier = Modifier.size(SwitchDefaults.IconSize)) }
                } else {
                    null
                },
            )
        },
    ) { Text(stringResource(Res.string.settings_close_to_tray)) }
}

@Composable
private fun ConfirmWithPassword(
    state: SettingsUiState,
    title: StringResource,
    onIntent: (SettingsIntent) -> Unit,
    intentOf: (SecretChars) -> SettingsIntent,
) {
    PasswordPromptDialog(
        title = stringResource(title),
        text = stringResource(Res.string.settings_password_prompt),
        error = settingsMessageText(state.message),
        busy = state.busy,
        onConfirm = { onIntent(intentOf(it)) },
        onDismiss = { onIntent(SettingsIntent.CloseDialog) },
    )
}

@Composable
private fun ChangePasswordDialog(state: SettingsUiState, onIntent: (SettingsIntent) -> Unit) {
    var current by remember { mutableStateOf("") }
    var new by remember { mutableStateOf("") }
    var confirmation by remember { mutableStateOf("") }
    val submit = {
        onIntent(SettingsIntent.ChangePassword(current.toSecretChars(), new.toSecretChars(), confirmation.toSecretChars()))
        current = ""
        new = ""
        confirmation = ""
    }
    MnemaDialog(
        onDismissRequest = { onIntent(SettingsIntent.CloseDialog) },
        title = { Text(stringResource(Res.string.settings_change_password)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SecretTextField(current, { current = it }, stringResource(Res.string.current_password), Modifier.fillMaxWidth())
                SecretTextField(new, { new = it }, stringResource(Res.string.new_password), Modifier.fillMaxWidth())
                SecretTextField(
                    value = confirmation,
                    onValueChange = { confirmation = it },
                    label = stringResource(Res.string.confirm_password),
                    modifier = Modifier.fillMaxWidth(),
                    error = settingsMessageText(state.message),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = submit, enabled = !state.busy && current.isNotEmpty() && new.isNotEmpty()) { Text(stringResource(Res.string.save)) }
        },
        dismissButton = { TextButton(onClick = { onIntent(SettingsIntent.CloseDialog) }) { Text(stringResource(Res.string.cancel)) } },
    )
}

@Composable
private fun settingsMessageText(message: SettingsMessage?): String? = when (message) {
    null -> null
    SettingsMessage.PASSWORD_CHANGED -> stringResource(Res.string.message_password_changed)
    SettingsMessage.DEVICE_UNLOCK_ENABLED -> stringResource(Res.string.message_device_unlock_enabled)
    SettingsMessage.DEVICE_UNLOCK_DISABLED -> stringResource(Res.string.message_device_unlock_disabled)
    SettingsMessage.WRONG_PASSWORD -> stringResource(Res.string.error_wrong_password)
    SettingsMessage.PASSWORDS_DIFFER -> stringResource(Res.string.error_passwords_differ)
    SettingsMessage.PASSWORD_TOO_SHORT -> stringResource(Res.string.error_password_too_short, SettingsUiState.MINIMUM_PASSWORD_LENGTH)
    SettingsMessage.DEVICE_UNLOCK_FAILED -> stringResource(Res.string.error_device_unlock_failed)
    SettingsMessage.FAILED -> stringResource(Res.string.message_failed)
}
