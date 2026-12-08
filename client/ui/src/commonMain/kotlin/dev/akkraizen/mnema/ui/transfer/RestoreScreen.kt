package dev.akkraizen.mnema.ui.transfer

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import dev.akkraizen.mnema.core.vault.VaultBackup
import dev.akkraizen.mnema.presentation.transfer.TransferIntent
import dev.akkraizen.mnema.presentation.transfer.TransferUiState
import dev.akkraizen.mnema.ui.components.CenteredForm
import dev.akkraizen.mnema.ui.components.SecretTextField
import dev.akkraizen.mnema.ui.components.toSecretChars
import dev.akkraizen.mnema.ui.resources.*
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun RestoreScreen(state: TransferUiState, onIntent: (TransferIntent) -> Unit, onBack: () -> Unit) {
    var content by remember { mutableStateOf<ByteArray?>(null) }
    var password by remember { mutableStateOf("") }
    val open = rememberFileOpener { content = it }
    val dialogTitle = stringResource(Res.string.file_dialog_restore)
    CenteredForm(stringResource(Res.string.restore_title), stringResource(Res.string.restore_explanation)) {
        OutlinedButton(onClick = { open(FileDialogRequest(dialogTitle, setOf(VaultBackup.FILE_EXTENSION))) }, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(if (content == null) Res.string.restore_choose else Res.string.restore_chosen))
        }
        SecretTextField(password, { password = it }, stringResource(Res.string.master_password), Modifier.fillMaxWidth())
        state.error?.let { Text(stringResource(it.message), color = MaterialTheme.colorScheme.error) }
        Button(
            onClick = {
                onIntent(TransferIntent.Restore(content, password.toSecretChars()))
                password = ""
            },
            enabled = !state.busy && content != null && password.isNotEmpty(),
            modifier = Modifier.fillMaxWidth(),
            elevation = null,
        ) { Text(stringResource(Res.string.restore_action)) }
        TextButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text(stringResource(Res.string.join_back)) }
    }
}
