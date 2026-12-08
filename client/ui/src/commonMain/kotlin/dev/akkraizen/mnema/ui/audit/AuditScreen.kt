package dev.akkraizen.mnema.ui.audit

import dev.akkraizen.mnema.ui.components.asHeading
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.contentColorFor
import androidx.compose.ui.Alignment
import org.jetbrains.compose.resources.vectorResource
import dev.akkraizen.mnema.ui.components.CardPadding
import dev.akkraizen.mnema.ui.components.BackButton
import androidx.compose.animation.animateContentSize
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearWavyProgressIndicator
import dev.akkraizen.mnema.ui.motion.appear
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.material3.OutlinedButton
import dev.akkraizen.mnema.presentation.audit.AccountKeyError
import dev.akkraizen.mnema.ui.components.SecretTextField
import dev.akkraizen.mnema.ui.components.toSecretChars
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import dev.akkraizen.mnema.core.graph.audit.AuditRuleId
import dev.akkraizen.mnema.core.graph.audit.AuditSeverity
import dev.akkraizen.mnema.core.model.ItemId
import dev.akkraizen.mnema.presentation.audit.AuditIntent
import dev.akkraizen.mnema.presentation.audit.AuditUiState
import dev.akkraizen.mnema.presentation.audit.BreachStatus
import dev.akkraizen.mnema.presentation.audit.FindingView
import dev.akkraizen.mnema.ui.resources.*
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun AuditScreen(
    state: AuditUiState,
    onIntent: (AuditIntent) -> Unit,
    onOpenItem: (ItemId) -> Unit,
    onChangePassword: (ItemId) -> Unit,
    onDeleteAccount: (ItemId) -> Unit,
    onBack: () -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(Res.string.audit_title)) },
                navigationIcon = { BackButton(onBack) },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            BreachCard(state, onIntent, Modifier.appear(0))
            AccountBreachCard(state, onIntent, Modifier.appear(0))
            if (state.findings.isEmpty()) {
                Text(stringResource(Res.string.audit_no_findings), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.appear(1))
            }
            state.findings.forEachIndexed { index, finding ->
                val action = when (finding.rule) {
                    AuditRuleId.ROTATION_OVERDUE -> FindingAction(Res.string.password_change_start, onChangePassword)
                    AuditRuleId.DORMANT_ACCOUNT, AuditRuleId.DORMANT_RECOVERY_ACCOUNT -> FindingAction(Res.string.deletion_start, onDeleteAccount)
                    else -> null
                }
                FindingCard(finding, onOpenItem, action, Modifier.appear(index + 1))
            }
        }
    }
}

@Composable
private fun BreachCard(state: AuditUiState, onIntent: (AuditIntent) -> Unit, modifier: Modifier = Modifier) {
    val container = MaterialTheme.colorScheme.primaryContainer
    val accent = MaterialTheme.colorScheme.onPrimaryContainer
    Card(
        modifier.fillMaxWidth().animateContentSize(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = container, contentColor = accent),
    ) {
        Column(Modifier.padding(CardPadding), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(Res.string.audit_breach_title), style = MaterialTheme.typography.titleMedium, modifier = Modifier.asHeading())
            Text(stringResource(Res.string.audit_breach_text), style = MaterialTheme.typography.bodySmall)
            when (state.breachStatus) {
                BreachStatus.NOT_CHECKED -> Unit
                BreachStatus.CHECKING -> {
                    Text(stringResource(Res.string.audit_breach_checking))
                    LinearWavyProgressIndicator(Modifier.fillMaxWidth(), color = accent, trackColor = accent.copy(alpha = 0.24f))
                }
                BreachStatus.CHECKED -> Text(stringResource(Res.string.audit_breach_done, state.checkedPasswords, state.breachedCount))
                BreachStatus.FAILED -> Text(stringResource(Res.string.audit_breach_failed), color = MaterialTheme.colorScheme.error)
            }
            Button(
                onClick = { onIntent(AuditIntent.CheckBreaches) },
                enabled = state.breachStatus != BreachStatus.CHECKING,
                shapes = ButtonDefaults.shapes(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = accent,
                    contentColor = container,
                    disabledContainerColor = accent.copy(alpha = 0.12f),
                    disabledContentColor = accent.copy(alpha = 0.38f),
                ),
                elevation = null,
            ) {
                Icon(vectorResource(Res.drawable.ic_travel_explore), contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
                Spacer(Modifier.size(ButtonDefaults.IconSpacing))
                Text(stringResource(Res.string.audit_breach_action))
            }
        }
    }
}

@Composable
private fun AccountBreachCard(state: AuditUiState, onIntent: (AuditIntent) -> Unit, modifier: Modifier = Modifier) {
    val accounts = state.accounts
    var apiKey by rememberSaveable { mutableStateOf("") }
    Card(
        modifier.fillMaxWidth().animateContentSize(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(Modifier.padding(CardPadding), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(Res.string.audit_accounts_title), style = MaterialTheme.typography.titleMedium, modifier = Modifier.asHeading())
            Text(stringResource(Res.string.audit_accounts_text), style = MaterialTheme.typography.bodySmall)
            if (!accounts.configured) {
                SecretTextField(
                    value = apiKey,
                    onValueChange = { apiKey = it },
                    label = stringResource(Res.string.audit_accounts_key),
                    modifier = Modifier.fillMaxWidth(),
                    error = keyErrorText(accounts.keyError),
                )
                Button(
                    onClick = {
                        onIntent(AuditIntent.SaveBreachKey(apiKey.toSecretChars()))
                        apiKey = ""
                    },
                    enabled = !accounts.savingKey && apiKey.isNotBlank(),
                    shapes = ButtonDefaults.shapes(),
                ) { Text(stringResource(Res.string.audit_accounts_save)) }
                return@Column
            }
            when (accounts.status) {
                BreachStatus.NOT_CHECKED -> Unit
                BreachStatus.CHECKING -> {
                    Text(stringResource(Res.string.audit_breach_checking))
                    LinearWavyProgressIndicator(Modifier.fillMaxWidth())
                }
                BreachStatus.CHECKED -> Text(stringResource(Res.string.audit_accounts_done, accounts.checkedAddresses, accounts.breachedAddresses))
                BreachStatus.FAILED -> Text(
                    keyErrorText(accounts.keyError) ?: stringResource(Res.string.audit_accounts_failed),
                    color = MaterialTheme.colorScheme.error,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Button(
                    onClick = { onIntent(AuditIntent.CheckAccounts) },
                    enabled = accounts.status != BreachStatus.CHECKING,
                    shapes = ButtonDefaults.shapes(),
                ) {
                    Icon(vectorResource(Res.drawable.ic_travel_explore), contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
                    Spacer(Modifier.size(ButtonDefaults.IconSpacing))
                    Text(stringResource(Res.string.audit_accounts_action))
                }
                OutlinedButton(onClick = { onIntent(AuditIntent.RemoveBreachKey) }, enabled = accounts.status != BreachStatus.CHECKING) {
                    Text(stringResource(Res.string.audit_accounts_remove))
                }
            }
        }
    }
}

@Composable
private fun keyErrorText(error: AccountKeyError?): String? = when (error) {
    null -> null
    AccountKeyError.REJECTED -> stringResource(Res.string.audit_accounts_key_rejected)
    AccountKeyError.UNAVAILABLE -> stringResource(Res.string.audit_accounts_key_unavailable)
    AccountKeyError.FAILED -> stringResource(Res.string.message_failed)
}

@Composable
private fun FindingCard(finding: FindingView, onOpenItem: (ItemId) -> Unit, action: FindingAction?, modifier: Modifier = Modifier) {
    Card(
        modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(Modifier.padding(CardPadding), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            SeverityBadge(finding.severity)
            Text(stringResource(finding.rule.title), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(finding.rule.description, finding.items.size), style = MaterialTheme.typography.bodyMedium)
            finding.rule.countText?.takeIf { finding.count > 0 }?.let { text ->
                Text(stringResource(text, finding.count), style = MaterialTheme.typography.bodySmall)
            }
            finding.details.takeIf { it.isNotEmpty() }?.let { details ->
                Text(details.joinToString(", "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            finding.items.forEach { (id, title) ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { onOpenItem(id) }, modifier = Modifier.weight(1f, fill = false)) { Text(title) }
                    action?.let { TextButton(onClick = { it.onClick(id) }) { Text(stringResource(it.label)) } }
                }
            }
        }
    }
}

@Composable
private fun SeverityBadge(severity: AuditSeverity) {
    val colors = MaterialTheme.colorScheme
    val dark = colors.surface.luminance() < DARK_LUMINANCE
    val (text, icon, container) = when (severity) {
        AuditSeverity.HIGH -> Triple(Res.string.severity_high, Res.drawable.ic_error, if (dark) colors.errorContainer else colors.error)
        AuditSeverity.MEDIUM -> Triple(Res.string.severity_medium, Res.drawable.ic_warning, if (dark) colors.tertiaryContainer else colors.tertiary)
        AuditSeverity.LOW -> Triple(Res.string.severity_low, Res.drawable.ic_gpp_maybe, if (dark) colors.secondaryContainer else colors.secondary)
    }
    Row(
        Modifier.clip(RoundedCornerShape(50)).background(container).padding(start = 8.dp, end = 10.dp, top = 3.dp, bottom = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(vectorResource(icon), contentDescription = null, modifier = Modifier.size(16.dp), tint = contentColorFor(container))
        Text(stringResource(text), style = MaterialTheme.typography.labelMedium, color = contentColorFor(container))
    }
}

private const val DARK_LUMINANCE = 0.5f

private val AuditRuleId.countText: StringResource?
    get() = when (this) {
        AuditRuleId.ROTATION_OVERDUE, AuditRuleId.OLD_PASSWORD -> Res.string.audit_password_age
        AuditRuleId.DORMANT_ACCOUNT, AuditRuleId.DORMANT_RECOVERY_ACCOUNT -> Res.string.audit_idle_days
        AuditRuleId.TELEGRAM_RENTAL_ENDING -> Res.string.audit_rental_days_left
        AuditRuleId.BREACHED_ACCOUNT -> Res.string.audit_breach_count
        else -> null
    }

private class FindingAction(val label: StringResource, val onClick: (ItemId) -> Unit)

private val AuditRuleId.title: StringResource
    get() = when (this) {
        AuditRuleId.BREACHED_PASSWORD -> Res.string.rule_breached_title
        AuditRuleId.BREACHED_ACCOUNT -> Res.string.rule_breached_account_title
        AuditRuleId.RECOVERY_CYCLE -> Res.string.rule_cycle_title
        AuditRuleId.WEAK_PASSWORD -> Res.string.rule_weak_title
        AuditRuleId.REUSED_PASSWORD -> Res.string.rule_reused_title
        AuditRuleId.SINGLE_POINT_OF_FAILURE -> Res.string.rule_spof_title
        AuditRuleId.SMS_ONLY_TWO_FACTOR -> Res.string.rule_sms_title
        AuditRuleId.OLD_PASSWORD -> Res.string.rule_old_title
        AuditRuleId.NO_TWO_FACTOR -> Res.string.rule_no_2fa_title
        AuditRuleId.MISSING_RECOVERY_CODES -> Res.string.rule_codes_title
        AuditRuleId.STALE_RECOVERY_CHANNEL -> Res.string.rule_stale_channel_title
        AuditRuleId.NO_RECOVERY_PATH -> Res.string.rule_no_recovery_title
        AuditRuleId.STRONGER_TWO_FACTOR_AVAILABLE -> Res.string.rule_stronger_tfa_title
        AuditRuleId.ROTATION_OVERDUE -> Res.string.rule_rotation_title
        AuditRuleId.DORMANT_RECOVERY_ACCOUNT -> Res.string.rule_dormant_recovery_title
        AuditRuleId.DORMANT_ACCOUNT -> Res.string.rule_dormant_title
        AuditRuleId.TELEGRAM_NO_CLOUD_PASSWORD -> Res.string.rule_telegram_password_title
        AuditRuleId.TELEGRAM_RENTAL_ENDING -> Res.string.rule_telegram_rental_title
    }

private val AuditRuleId.description: StringResource
    get() = when (this) {
        AuditRuleId.BREACHED_PASSWORD -> Res.string.rule_breached_text
        AuditRuleId.BREACHED_ACCOUNT -> Res.string.rule_breached_account_text
        AuditRuleId.RECOVERY_CYCLE -> Res.string.rule_cycle_text
        AuditRuleId.WEAK_PASSWORD -> Res.string.rule_weak_text
        AuditRuleId.REUSED_PASSWORD -> Res.string.rule_reused_text
        AuditRuleId.SINGLE_POINT_OF_FAILURE -> Res.string.rule_spof_text
        AuditRuleId.SMS_ONLY_TWO_FACTOR -> Res.string.rule_sms_text
        AuditRuleId.OLD_PASSWORD -> Res.string.rule_old_text
        AuditRuleId.NO_TWO_FACTOR -> Res.string.rule_no_2fa_text
        AuditRuleId.MISSING_RECOVERY_CODES -> Res.string.rule_codes_text
        AuditRuleId.STALE_RECOVERY_CHANNEL -> Res.string.rule_stale_channel_text
        AuditRuleId.NO_RECOVERY_PATH -> Res.string.rule_no_recovery_text
        AuditRuleId.STRONGER_TWO_FACTOR_AVAILABLE -> Res.string.rule_stronger_tfa_text
        AuditRuleId.ROTATION_OVERDUE -> Res.string.rule_rotation_text
        AuditRuleId.DORMANT_RECOVERY_ACCOUNT -> Res.string.rule_dormant_recovery_text
        AuditRuleId.DORMANT_ACCOUNT -> Res.string.rule_dormant_text
        AuditRuleId.TELEGRAM_NO_CLOUD_PASSWORD -> Res.string.rule_telegram_password_text
        AuditRuleId.TELEGRAM_RENTAL_ENDING -> Res.string.rule_telegram_rental_text
    }
