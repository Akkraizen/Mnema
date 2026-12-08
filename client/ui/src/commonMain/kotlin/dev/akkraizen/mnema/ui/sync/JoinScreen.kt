package dev.akkraizen.mnema.ui.sync

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import dev.akkraizen.mnema.core.sync.SyncStatus
import dev.akkraizen.mnema.presentation.sync.SyncIntent
import dev.akkraizen.mnema.presentation.sync.SyncUiState
import dev.akkraizen.mnema.ui.components.CenteredForm
import dev.akkraizen.mnema.ui.components.SecretTextField
import dev.akkraizen.mnema.ui.components.toSecretChars
import dev.akkraizen.mnema.ui.resources.*
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun JoinScreen(state: SyncUiState, onIntent: (SyncIntent) -> Unit, onBack: () -> Unit) {
    var password by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    CenteredForm(stringResource(Res.string.join_title), stringResource(Res.string.join_explanation)) {
        ServerFields(state, onIntent)
        SecretTextField(password, { password = it }, stringResource(Res.string.master_password), Modifier.fillMaxWidth())
        SecondFactorCodeField(code, { code = it }, stringResource(Res.string.sync_second_factor_code_optional))
        if (state.status == SyncStatus.AwaitingApproval) {
            Text(stringResource(Res.string.join_awaiting), style = MaterialTheme.typography.bodyMedium)
        }
        state.error?.let { Text(stringResource(it.message), color = MaterialTheme.colorScheme.error) }
        Button(
            onClick = {
                onIntent(SyncIntent.Join(password.toSecretChars(), code))
                password = ""
                code = ""
            },
            enabled = !state.busy && password.isNotEmpty(),
            modifier = Modifier.fillMaxWidth(),
            elevation = null,
        ) { Text(stringResource(Res.string.sync_connect)) }
        TextButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text(stringResource(Res.string.join_back)) }
    }
}
