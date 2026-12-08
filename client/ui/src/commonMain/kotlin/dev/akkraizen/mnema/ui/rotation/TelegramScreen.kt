package dev.akkraizen.mnema.ui.rotation

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import dev.akkraizen.mnema.core.common.CalendarDate
import dev.akkraizen.mnema.core.model.ItemId
import dev.akkraizen.mnema.core.rotation.ActiveTelegramSession
import dev.akkraizen.mnema.core.rotation.TelegramAuthState
import dev.akkraizen.mnema.core.rotation.TelegramSecurity
import dev.akkraizen.mnema.presentation.rotation.AccountChoice
import dev.akkraizen.mnema.presentation.rotation.TelegramAccountView
import dev.akkraizen.mnema.presentation.rotation.TelegramIntent
import dev.akkraizen.mnema.presentation.rotation.TelegramNumberTerm
import dev.akkraizen.mnema.presentation.rotation.TelegramUiState
import dev.akkraizen.mnema.ui.components.BackButton
import dev.akkraizen.mnema.ui.components.CardPadding
import dev.akkraizen.mnema.ui.components.MnemaDialog
import dev.akkraizen.mnema.ui.components.SecretTextField
import dev.akkraizen.mnema.ui.components.asHeading
import dev.akkraizen.mnema.ui.components.segmentShapes
import dev.akkraizen.mnema.ui.components.toSecretChars
import dev.akkraizen.mnema.ui.resources.*
import org.jetbrains.compose.resources.stringResource
import dev.akkraizen.mnema.ui.components.SearchField

@Composable
internal fun TelegramScreen(state: TelegramUiState, onIntent: (TelegramIntent) -> Unit, onBack: () -> Unit) {
    val selected = state.selected
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(Res.string.telegram_title)) },
                navigationIcon = {
                    BackButton { if (selected != null) onIntent(TelegramIntent.Select(null)) else onBack() }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(stringResource(Res.string.telegram_explanation), style = MaterialTheme.typography.bodyMedium)
            if (!state.telegramSupported) Text(stringResource(Res.string.telegram_unsupported), color = MaterialTheme.colorScheme.error)
            if (selected == null) Overview(state, onIntent) else Details(state, selected, onIntent)
            state.error?.let { Text(stringResource(it.message), color = MaterialTheme.colorScheme.error) }
        }
    }
}

@Composable
private fun Overview(state: TelegramUiState, onIntent: (TelegramIntent) -> Unit) {
    if (state.telegramSupported && !state.telegramConfigured) ApiCard(state, onIntent)
    if (state.accounts.isNotEmpty()) {
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(CardPadding), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(stringResource(Res.string.telegram_accounts), style = MaterialTheme.typography.titleMedium, modifier = Modifier.asHeading())
                SearchField(state.query, onChange = { onIntent(TelegramIntent.Search(it)) }, modifier = Modifier.padding(vertical = 6.dp))
                val shown = state.shownAccounts
                if (shown.isEmpty()) Text(stringResource(Res.string.nothing_found), modifier = Modifier.padding(vertical = 8.dp))
                shown.forEachIndexed { index, account ->
                    ListItem(
                        headlineContent = { Text(account.account) },
                        supportingContent = {
                            Column {
                                account.phone?.let { Text(listOfNotNull(it, account.number).joinToString(" · ")) }
                                TermText(account)
                            }
                        },
                        modifier = Modifier.clip(segmentShapes(index, shown.size).shape).clickable { onIntent(TelegramIntent.Select(account.accountId)) },
                    )
                }
            }
        }
    }
    AddAccountCard(state, onIntent)
}

@Composable
private fun TermText(account: TelegramAccountView) {
    val days = account.daysLeft
    val expires = account.expiresOn
    when (account.term) {
        TelegramNumberTerm.NOT_CHECKED -> Text(stringResource(Res.string.telegram_not_checked), style = MaterialTheme.typography.bodySmall)
        TelegramNumberTerm.NOT_IN_VAULT -> Text(stringResource(Res.string.telegram_number_not_in_vault), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        TelegramNumberTerm.NO_EXPIRY -> Text(stringResource(Res.string.telegram_number_no_expiry), style = MaterialTheme.typography.bodySmall)
        TelegramNumberTerm.RENTED -> if (days != null && expires != null) {
            val text = when {
                days < 0 -> stringResource(Res.string.telegram_rental_overdue, expires.formatDayMonthYear(), -days)
                days == 0L -> stringResource(Res.string.telegram_rental_today, expires.formatDayMonthYear())
                else -> stringResource(Res.string.telegram_rental_left, expires.formatDayMonthYear(), days)
            }
            Text(text, color = if (days <= WARNING_DAYS) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun ApiCard(state: TelegramUiState, onIntent: (TelegramIntent) -> Unit) {
    var apiId by remember { mutableStateOf("") }
    var apiHash by remember { mutableStateOf("") }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(CardPadding), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(Res.string.telegram_api_title), style = MaterialTheme.typography.titleMedium, modifier = Modifier.asHeading())
            Text(stringResource(Res.string.telegram_api_explanation), style = MaterialTheme.typography.bodySmall)
            OutlinedTextField(apiId, { apiId = it }, label = { Text("api_id") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            SecretTextField(apiHash, { apiHash = it }, "api_hash", Modifier.fillMaxWidth())
            Button(onClick = {
                onIntent(TelegramIntent.ConfigureApi(apiId, apiHash.toSecretChars()))
                apiHash = ""
            }, enabled = !state.busy && apiId.isNotBlank() && apiHash.isNotEmpty(), elevation = null) { Text(stringResource(Res.string.save)) }
        }
    }
}

@Composable
private fun AddAccountCard(state: TelegramUiState, onIntent: (TelegramIntent) -> Unit) {
    if (state.newChoices.isEmpty()) return
    val choices = state.shownChoices
    var account by remember { mutableStateOf<ItemId?>(null) }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(CardPadding), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(stringResource(Res.string.telegram_add_title), style = MaterialTheme.typography.titleMedium, modifier = Modifier.asHeading())
            Text(stringResource(Res.string.telegram_add_explanation), style = MaterialTheme.typography.bodySmall)
            SearchField(state.choiceQuery, onChange = { onIntent(TelegramIntent.SearchChoices(it)) }, modifier = Modifier.padding(vertical = 6.dp))
            if (choices.isEmpty()) Text(stringResource(Res.string.nothing_found), modifier = Modifier.padding(vertical = 8.dp))
            choices.forEach { choice -> ChoiceRow(choice, account == choice.id) { account = choice.id } }
            Button(
                onClick = { onIntent(TelegramIntent.Select(account ?: return@Button)) },
                enabled = !state.busy && choices.any { it.id == account },
                elevation = null,
            ) { Text(stringResource(Res.string.telegram_add)) }
        }
    }
}

@Composable
private fun ChoiceRow(choice: AccountChoice, selected: Boolean, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).clickable(onClick = onClick), verticalAlignment = Alignment.CenterVertically) {
        RadioButton(selected, onClick)
        Column {
            Text(choice.title)
            if (choice.detail.isNotBlank()) Text(choice.detail, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun Details(state: TelegramUiState, account: TelegramAccountView, onIntent: (TelegramIntent) -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(CardPadding), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(account.account, style = MaterialTheme.typography.titleMedium, modifier = Modifier.asHeading())
            account.phone?.let { Text(stringResource(Res.string.telegram_current_number, listOfNotNull(it, account.number).joinToString(" · "))) }
            TermText(account)
            account.checkedOn?.let { Text(stringResource(Res.string.telegram_checked_on, it.formatDayMonthYear()), style = MaterialTheme.typography.bodySmall) }
            account.changedOn?.let { Text(stringResource(Res.string.telegram_changed_on, it.formatDayMonthYear()), style = MaterialTheme.typography.bodySmall) }
        }
    }
    account.security?.let { SecurityCard(it) }
    account.previousNumber?.let { PreviousNumberCard(state, it, onIntent) }
    ConnectionCard(state, onIntent)
    if (state.connection == TelegramAuthState.READY) SessionsCard(state, onIntent)
}

@Composable
private fun SecurityCard(security: TelegramSecurity) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(CardPadding), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(stringResource(Res.string.telegram_security_title), style = MaterialTheme.typography.titleSmall, modifier = Modifier.asHeading())
            SecurityLine(stringResource(if (security.hasPassword) Res.string.telegram_cloud_password_set else Res.string.telegram_cloud_password_missing), security.hasPassword)
            val email = when {
                security.hasRecoveryEmail -> Res.string.telegram_recovery_email_set
                security.recoveryEmailPending -> Res.string.telegram_recovery_email_pending
                else -> Res.string.telegram_recovery_email_missing
            }
            SecurityLine(stringResource(email), security.hasRecoveryEmail)
            security.selfDestructDays?.let { Text(stringResource(Res.string.telegram_self_destruct, it)) }
            if (!security.complete) Text(stringResource(Res.string.telegram_security_advice), style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun SecurityLine(text: String, ok: Boolean) {
    Text(text, color = if (ok) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.error)
}

@Composable
private fun PreviousNumberCard(state: TelegramUiState, previous: String, onIntent: (TelegramIntent) -> Unit) {
    var confirming by remember { mutableStateOf(false) }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(CardPadding), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(Res.string.telegram_previous_number, previous))
            Text(stringResource(Res.string.telegram_previous_explanation), style = MaterialTheme.typography.bodySmall)
            OutlinedButton(onClick = { confirming = true }, enabled = !state.busy) { Text(stringResource(Res.string.telegram_release_previous)) }
        }
    }
    if (confirming) {
        MnemaDialog(
            onDismissRequest = { confirming = false },
            title = { Text(stringResource(Res.string.telegram_release_previous)) },
            text = { Text(stringResource(Res.string.telegram_release_text, previous)) },
            confirmButton = {
                Button(onClick = {
                    confirming = false
                    onIntent(TelegramIntent.ReleasePrevious)
                }, elevation = null) { Text(stringResource(Res.string.telegram_release_previous)) }
            },
            dismissButton = { TextButton(onClick = { confirming = false }) { Text(stringResource(Res.string.cancel)) } },
        )
    }
}

@Composable
private fun ConnectionCard(state: TelegramUiState, onIntent: (TelegramIntent) -> Unit) {
    var text by remember(state.connection) { mutableStateOf("") }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(CardPadding), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            when (state.connection) {
                null, TelegramAuthState.CLOSED -> {
                    Text(stringResource(Res.string.telegram_reauth))
                    SecretTextField(text, { text = it }, stringResource(Res.string.master_password), Modifier.fillMaxWidth())
                    Button(onClick = {
                        onIntent(TelegramIntent.Connect(text.toSecretChars()))
                        text = ""
                    }, enabled = !state.busy && text.isNotEmpty() && state.telegramSupported, elevation = null) { Text(stringResource(Res.string.telegram_connect)) }
                }
                TelegramAuthState.STARTING -> Text(stringResource(Res.string.telegram_starting))
                TelegramAuthState.WAIT_PHONE -> Field(stringResource(Res.string.telegram_login_phone), text, { text = it }, state.busy) { onIntent(TelegramIntent.SubmitPhone(text)) }
                TelegramAuthState.WAIT_CODE -> Field(stringResource(Res.string.telegram_login_code), text, { text = it }, state.busy) { onIntent(TelegramIntent.SubmitLoginCode(text)) }
                TelegramAuthState.WAIT_PASSWORD -> {
                    Text(stringResource(Res.string.telegram_login_password))
                    SecretTextField(text, { text = it }, stringResource(Res.string.telegram_cloud_password), Modifier.fillMaxWidth())
                    Button(onClick = {
                        onIntent(TelegramIntent.SubmitTelegramPassword(text.toSecretChars()))
                        text = ""
                    }, enabled = !state.busy && text.isNotEmpty(), elevation = null) { Text(stringResource(Res.string.telegram_continue)) }
                }
                TelegramAuthState.READY -> {
                    Button(onClick = { onIntent(TelegramIntent.CheckNumber) }, enabled = !state.busy, elevation = null) { Text(stringResource(Res.string.telegram_check_number)) }
                }
            }
            if (state.connection != null) OutlinedButton(onClick = { onIntent(TelegramIntent.Disconnect) }, enabled = !state.busy) { Text(stringResource(Res.string.telegram_disconnect)) }
        }
    }
}

@Composable
private fun SessionsCard(state: TelegramUiState, onIntent: (TelegramIntent) -> Unit) {
    var terminating by remember { mutableStateOf<ActiveTelegramSession?>(null) }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(CardPadding), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(Res.string.telegram_sessions_title), style = MaterialTheme.typography.titleSmall, modifier = Modifier.asHeading())
            Text(stringResource(Res.string.telegram_sessions_explanation), style = MaterialTheme.typography.bodySmall)
            state.sessions?.forEachIndexed { index, session ->
                ListItem(
                    modifier = Modifier.clip(segmentShapes(index, state.sessions?.size ?: 0).shape),
                    headlineContent = { Text(listOf(session.application, session.device).filter(String::isNotBlank).joinToString(" · ")) },
                    supportingContent = {
                        Column {
                            Text(listOf(session.platform, session.location, session.ipAddress).filter(String::isNotBlank).joinToString(" · "))
                            Text(
                                if (session.current) stringResource(Res.string.telegram_session_current)
                                else stringResource(Res.string.telegram_session_last_active, CalendarDate.fromEpochMillisUtc(session.lastActiveAtMillis).formatDayMonthYear()),
                                style = MaterialTheme.typography.bodySmall,
                            )
                            if (session.passwordPending) Text(stringResource(Res.string.telegram_session_password_pending), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                        }
                    },
                    trailingContent = {
                        if (!session.current) TextButton(onClick = { terminating = session }, enabled = !state.busy) { Text(stringResource(Res.string.telegram_session_terminate)) }
                    },
                )
            }
            OutlinedButton(onClick = { onIntent(TelegramIntent.LoadSessions) }, enabled = !state.busy) {
                Text(stringResource(if (state.sessions == null) Res.string.telegram_sessions_show else Res.string.telegram_sessions_refresh))
            }
        }
    }
    terminating?.let { session ->
        MnemaDialog(
            onDismissRequest = { terminating = null },
            title = { Text(stringResource(Res.string.telegram_session_terminate_title)) },
            text = { Text(stringResource(Res.string.telegram_session_terminate_text, listOf(session.application, session.device, session.location).filter(String::isNotBlank).joinToString(", "))) },
            confirmButton = {
                Button(onClick = {
                    terminating = null
                    onIntent(TelegramIntent.TerminateSession(session.id))
                }, elevation = null) { Text(stringResource(Res.string.telegram_session_terminate)) }
            },
            dismissButton = { TextButton(onClick = { terminating = null }) { Text(stringResource(Res.string.cancel)) } },
        )
    }
}

@Composable
private fun Field(label: String, value: String, onValue: (String) -> Unit, busy: Boolean, onSubmit: () -> Unit) {
    OutlinedTextField(value, onValue, label = { Text(label) }, singleLine = true, modifier = Modifier.fillMaxWidth())
    Button(onClick = onSubmit, enabled = !busy && value.isNotBlank(), elevation = null) { Text(stringResource(Res.string.telegram_continue)) }
}

private const val WARNING_DAYS = 7L
