package dev.akkraizen.mnema.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import dev.akkraizen.mnema.core.common.SecretChars
import dev.akkraizen.mnema.ui.resources.*
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun PasswordPromptDialog(
    title: String,
    text: String,
    error: String?,
    busy: Boolean,
    onConfirm: (SecretChars) -> Unit,
    onDismiss: () -> Unit,
    onDevice: (() -> Unit)? = null,
) {
    var password by remember { mutableStateOf("") }
    val submit = {
        if (password.isNotEmpty()) onConfirm(password.toSecretChars())
        password = ""
    }
    MnemaDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(text)
                SecretTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = stringResource(Res.string.master_password),
                    modifier = Modifier.fillMaxWidth(),
                    error = error,
                    imeAction = ImeAction.Done,
                    onDone = submit,
                )
                if (onDevice != null) {
                    TextButton(onClick = onDevice, enabled = !busy) { Text(stringResource(Res.string.reauthentication_device)) }
                }
            }
        },
        confirmButton = { TextButton(onClick = submit, enabled = !busy && password.isNotEmpty()) { Text(stringResource(Res.string.confirm)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(Res.string.cancel)) } },
    )
}
