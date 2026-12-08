package dev.akkraizen.mnema.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.akkraizen.mnema.core.rotation.EmailAliasService
import dev.akkraizen.mnema.core.rotation.EmailAliasSetup
import dev.akkraizen.mnema.presentation.settings.EmailAliasIntent
import dev.akkraizen.mnema.presentation.settings.EmailAliasSetupError
import dev.akkraizen.mnema.presentation.settings.EmailAliasUiState
import dev.akkraizen.mnema.ui.components.BackButton
import dev.akkraizen.mnema.ui.components.SecretTextField
import dev.akkraizen.mnema.ui.components.toSecretChars
import dev.akkraizen.mnema.ui.resources.*
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun EmailAliasScreen(state: EmailAliasUiState, onIntent: (EmailAliasIntent) -> Unit, onBack: () -> Unit) {
    var service by remember { mutableStateOf(EmailAliasService.SIMPLE_LOGIN) }
    var apiKey by remember { mutableStateOf("") }
    var domain by remember { mutableStateOf("") }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(Res.string.alias_settings_title)) },
                navigationIcon = { BackButton(onBack) },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(stringResource(Res.string.alias_settings_explanation), style = MaterialTheme.typography.bodyMedium)
            state.setup?.let { CurrentAliasSetup(it, busy = state.busy, onRemove = { onIntent(EmailAliasIntent.Remove) }) }
            ServiceChoice(service, onChoose = { service = it })
            SecretTextField(
                value = apiKey,
                onValueChange = { apiKey = it },
                label = stringResource(Res.string.alias_settings_key),
                modifier = Modifier.fillMaxWidth(),
                error = errorText(state.error),
            )
            if (service.needsDomain) {
                OutlinedTextField(
                    value = domain,
                    onValueChange = { domain = it },
                    label = { Text(stringResource(Res.string.alias_settings_domain)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Button(
                onClick = {
                    onIntent(EmailAliasIntent.Configure(service, apiKey.toSecretChars(), domain))
                    apiKey = ""
                },
                enabled = !state.busy && apiKey.isNotBlank() && (!service.needsDomain || domain.isNotBlank()),
            ) { Text(stringResource(Res.string.alias_settings_save)) }
        }
    }
}

@Composable
private fun CurrentAliasSetup(setup: EmailAliasSetup, busy: Boolean, onRemove: () -> Unit) {
    Text(
        stringResource(Res.string.alias_settings_configured, serviceName(setup.service)) +
            setup.domain.takeIf { it.isNotEmpty() }?.let { " · $it" }.orEmpty(),
        style = MaterialTheme.typography.titleMedium,
    )
    OutlinedButton(onClick = onRemove, enabled = !busy) {
        Text(stringResource(Res.string.alias_settings_remove))
    }
}

@Composable
private fun ServiceChoice(selected: EmailAliasService, onChoose: (EmailAliasService) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        EmailAliasService.entries.forEach { choice ->
            FilterChip(selected = selected == choice, onClick = { onChoose(choice) }, label = { Text(serviceName(choice)) })
        }
    }
}

@Composable
private fun serviceName(service: EmailAliasService): String = when (service) {
    EmailAliasService.SIMPLE_LOGIN -> stringResource(Res.string.alias_service_simple_login)
    EmailAliasService.ADDY -> stringResource(Res.string.alias_service_addy)
}

@Composable
private fun errorText(error: EmailAliasSetupError?): String? = when (error) {
    null -> null
    EmailAliasSetupError.INVALID_KEY -> stringResource(Res.string.alias_error_key)
    EmailAliasSetupError.INVALID_DOMAIN -> stringResource(Res.string.alias_error_domain)
    EmailAliasSetupError.UNAVAILABLE -> stringResource(Res.string.alias_error_unavailable)
    EmailAliasSetupError.FAILED -> stringResource(Res.string.message_failed)
}
