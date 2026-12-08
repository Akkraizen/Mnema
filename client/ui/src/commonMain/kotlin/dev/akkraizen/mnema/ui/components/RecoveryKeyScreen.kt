package dev.akkraizen.mnema.ui.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.OutlinedButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import dev.akkraizen.mnema.core.common.CalendarDate
import dev.akkraizen.mnema.core.vault.EmergencyKit
import dev.akkraizen.mnema.core.vault.EmergencyKitText
import dev.akkraizen.mnema.ui.transfer.FileDialogRequest
import dev.akkraizen.mnema.ui.transfer.rememberFileSaver
import kotlinx.coroutines.launch
import kotlin.time.Clock
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import dev.akkraizen.mnema.ui.resources.*
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun RecoveryKeyScreen(recoveryKey: String, serverAddress: String? = null, onKitSaved: () -> Unit = {}, onSaved: () -> Unit) {
    val scope = rememberCoroutineScope()
    var kitSaved by remember { mutableStateOf<Boolean?>(null) }
    val save = rememberFileSaver { saved ->
        kitSaved = saved
        if (saved) onKitSaved()
    }
    CenteredForm(stringResource(Res.string.recovery_key_title), stringResource(Res.string.recovery_key_explanation)) {
        Card(Modifier.fillMaxWidth()) {
            SelectionContainer {
                Text(
                    text = recoveryKey.split('-').chunked(GROUPS_PER_LINE).joinToString("\n") { it.joinToString("-") },
                    style = MaterialTheme.typography.titleMedium,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier.padding(16.dp),
                )
            }
        }
        OutlinedButton(
            onClick = {
                scope.launch {
                    val created = CalendarDate.fromEpochMillisUtc(Clock.System.now().toEpochMilliseconds())
                    val html = EmergencyKit.render(emergencyKitText(), recoveryKey, serverAddress, created).encodeToByteArray()
                    save(FileDialogRequest(getString(Res.string.file_dialog_emergency_kit), setOf("html")), EmergencyKit.FILE_NAME, html)
                }
            },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(stringResource(Res.string.emergency_kit_save))
        }
        kitSaved?.let { saved ->
            Text(
                stringResource(if (saved) Res.string.emergency_kit_saved else Res.string.emergency_kit_not_saved),
                style = MaterialTheme.typography.bodySmall,
                color = if (saved) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error,
            )
        }
        Button(onClick = onSaved, modifier = Modifier.fillMaxWidth(), elevation = null) {
            Text(stringResource(Res.string.recovery_key_saved))
        }
    }
}

private suspend fun emergencyKitText() = EmergencyKitText(
    title = getString(Res.string.emergency_kit_title),
    introduction = getString(Res.string.emergency_kit_introduction),
    createdLabel = getString(Res.string.emergency_kit_created),
    recoveryKeyLabel = getString(Res.string.emergency_kit_recovery_key),
    serverLabel = getString(Res.string.emergency_kit_server),
    serverMissing = getString(Res.string.emergency_kit_server_missing),
    passwordLabel = getString(Res.string.emergency_kit_password),
    stepsTitle = getString(Res.string.emergency_kit_steps_title),
    steps = listOf(
        getString(Res.string.emergency_kit_step_install),
        getString(Res.string.emergency_kit_step_server),
        getString(Res.string.emergency_kit_step_recover),
        getString(Res.string.emergency_kit_step_backup),
        getString(Res.string.emergency_kit_step_new_key),
    ),
    warning = getString(Res.string.emergency_kit_warning),
)

private const val GROUPS_PER_LINE = 4
