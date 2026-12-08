package dev.akkraizen.mnema.ui.unlock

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
import dev.akkraizen.mnema.presentation.unlock.UnlockIntent
import dev.akkraizen.mnema.presentation.unlock.UnlockUiState
import dev.akkraizen.mnema.ui.components.CenteredForm
import dev.akkraizen.mnema.ui.components.PlatformBackHandler
import dev.akkraizen.mnema.ui.components.ProgressButton
import dev.akkraizen.mnema.ui.components.SecretTextField
import dev.akkraizen.mnema.ui.components.toSecretChars
import dev.akkraizen.mnema.ui.resources.*
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun RecoverScreen(state: UnlockUiState, onIntent: (UnlockIntent) -> Unit) {
    var recoveryKey by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmation by remember { mutableStateOf("") }
    val submit = {
        onIntent(UnlockIntent.Recover(recoveryKey.toSecretChars(), password.toSecretChars(), confirmation.toSecretChars()))
        password = ""
        confirmation = ""
    }
    PlatformBackHandler(enabled = true) { onIntent(UnlockIntent.CancelRecovery) }
    CenteredForm(stringResource(Res.string.recover_title), stringResource(Res.string.recover_explanation)) {
        SecretTextField(recoveryKey, { recoveryKey = it }, stringResource(Res.string.recovery_key), Modifier.fillMaxWidth())
        SecretTextField(password, { password = it }, stringResource(Res.string.new_password), Modifier.fillMaxWidth())
        SecretTextField(
            value = confirmation,
            onValueChange = { confirmation = it },
            label = stringResource(Res.string.confirm_password),
            modifier = Modifier.fillMaxWidth(),
            error = unlockErrorText(state.error),
            imeAction = ImeAction.Done,
            onDone = submit,
        )
        ProgressButton(
            text = stringResource(Res.string.recover_action),
            busy = state.busy,
            enabled = recoveryKey.isNotBlank() && password.isNotEmpty(),
            onClick = submit,
            modifier = Modifier.fillMaxWidth(),
        )
        TextButton(onClick = { onIntent(UnlockIntent.CancelRecovery) }, enabled = !state.busy) {
            Text(stringResource(Res.string.back))
        }
    }
}
