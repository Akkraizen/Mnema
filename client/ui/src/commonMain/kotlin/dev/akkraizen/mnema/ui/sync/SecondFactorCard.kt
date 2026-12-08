package dev.akkraizen.mnema.ui.sync

import dev.akkraizen.mnema.ui.components.asHeading
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import dev.akkraizen.mnema.presentation.sync.SecondFactorSetup
import dev.akkraizen.mnema.presentation.sync.SyncIntent
import dev.akkraizen.mnema.presentation.sync.SyncUiState
import dev.akkraizen.mnema.ui.components.CardPadding
import dev.akkraizen.mnema.ui.resources.*
import org.jetbrains.compose.resources.stringResource

private const val CODE_LENGTH = 6

@Composable
internal fun SecondFactorCodeField(value: String, onValueChange: (String) -> Unit, label: String) {
    OutlinedTextField(
        value = value,
        onValueChange = { text -> onValueChange(text.filter(Char::isDigit).take(CODE_LENGTH)) },
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
internal fun SecondFactorSignInCard(busy: Boolean, onIntent: (SyncIntent) -> Unit) {
    var code by remember { mutableStateOf("") }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(CardPadding), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(Res.string.sync_status_needs_second_factor), style = MaterialTheme.typography.titleMedium)
            SecondFactorCodeField(code, { code = it }, stringResource(Res.string.sync_second_factor_code))
            Button(
                onClick = {
                    onIntent(SyncIntent.SubmitSecondFactorCode(code))
                    code = ""
                },
                enabled = !busy && code.length == CODE_LENGTH,
                elevation = null,
            ) { Text(stringResource(Res.string.sync_second_factor_sign_in)) }
        }
    }
}

@Composable
internal fun SecondFactorCard(state: SyncUiState, onIntent: (SyncIntent) -> Unit) {
    var code by remember { mutableStateOf("") }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(CardPadding), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(Res.string.sync_second_factor_title), style = MaterialTheme.typography.titleMedium, modifier = Modifier.asHeading())
            val setup = state.secondFactorSetup
            when {
                setup != null -> SetupSteps(setup)
                state.secondFactorEnabled == true -> Text(stringResource(Res.string.sync_second_factor_on), style = MaterialTheme.typography.bodyMedium)
                else -> Text(stringResource(Res.string.sync_second_factor_off), style = MaterialTheme.typography.bodyMedium)
            }
            if (setup != null || state.secondFactorEnabled == true) {
                SecondFactorCodeField(code, { code = it }, stringResource(Res.string.sync_second_factor_code))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                when {
                    setup != null -> {
                        Button(
                            onClick = {
                                onIntent(SyncIntent.ConfirmSecondFactor(code))
                                code = ""
                            },
                            enabled = !state.busy && code.length == CODE_LENGTH,
                            elevation = null,
                        ) { Text(stringResource(Res.string.sync_second_factor_confirm)) }
                        TextButton(onClick = { onIntent(SyncIntent.CancelSecondFactor) }) { Text(stringResource(Res.string.sync_second_factor_cancel)) }
                    }
                    state.secondFactorEnabled == true -> OutlinedButton(
                        onClick = {
                            onIntent(SyncIntent.DisableSecondFactor(code))
                            code = ""
                        },
                        enabled = !state.busy && code.length == CODE_LENGTH,
                    ) { Text(stringResource(Res.string.sync_second_factor_disable)) }
                    else -> Button(onClick = { onIntent(SyncIntent.BeginSecondFactor) }, enabled = !state.busy, elevation = null) {
                        Text(stringResource(Res.string.sync_second_factor_enable))
                    }
                }
            }
        }
    }
}

@Composable
private fun SetupSteps(setup: SecondFactorSetup) {
    Text(stringResource(Res.string.sync_second_factor_setup), style = MaterialTheme.typography.bodyMedium)
    Text(stringResource(Res.string.sync_second_factor_secret), style = MaterialTheme.typography.labelMedium)
    SelectionContainer { Text(setup.secret, fontFamily = FontFamily.Monospace) }
    Text(stringResource(Res.string.sync_second_factor_link), style = MaterialTheme.typography.labelMedium)
    SelectionContainer { Text(setup.uri, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace) }
}
