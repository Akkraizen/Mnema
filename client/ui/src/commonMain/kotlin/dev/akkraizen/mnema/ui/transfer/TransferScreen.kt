package dev.akkraizen.mnema.ui.transfer

import dev.akkraizen.mnema.ui.components.asHeading
import dev.akkraizen.mnema.ui.components.CardPadding
import dev.akkraizen.mnema.ui.components.BackButton
import dev.akkraizen.mnema.ui.components.segmentShapes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import dev.akkraizen.mnema.core.common.CalendarDate
import dev.akkraizen.mnema.core.vault.BackupStatus
import dev.akkraizen.mnema.core.vault.ScheduledBackups
import dev.akkraizen.mnema.core.vault.ImportFormat
import dev.akkraizen.mnema.core.vault.VaultBackup
import dev.akkraizen.mnema.presentation.transfer.BackupsIntent
import dev.akkraizen.mnema.presentation.transfer.TransferIntent
import dev.akkraizen.mnema.presentation.transfer.TransferUiState
import dev.akkraizen.mnema.ui.resources.*
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.resources.vectorResource

@Composable
internal fun TransferScreen(
    state: TransferUiState,
    onIntent: (TransferIntent) -> Unit,
    backups: BackupStatus,
    onBackups: (BackupsIntent) -> Unit,
    onBack: () -> Unit,
) {
    var format by remember { mutableStateOf(ImportFormat.CSV) }
    val open = rememberFileOpener { content -> onIntent(TransferIntent.Import(format, content)) }
    val save = rememberFileSaver { saved -> onIntent(TransferIntent.ExportFinished(saved)) }
    val importTitles = importChoices.associate { it.format to stringResource(it.dialogTitle) }
    val exportTitle = stringResource(Res.string.file_dialog_export)
    LaunchedEffect(state.pendingExport) {
        state.pendingExport?.let { save(FileDialogRequest(exportTitle, setOf(VaultBackup.FILE_EXTENSION)), it.fileName, it.content) }
    }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(Res.string.transfer_title)) },
                navigationIcon = { BackButton(onBack) },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(CardPadding), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(Res.string.transfer_import_title), style = MaterialTheme.typography.titleMedium, modifier = Modifier.asHeading())
                    Text(stringResource(Res.string.transfer_import_explanation), style = MaterialTheme.typography.bodySmall)
                    Column(
                        modifier = Modifier.padding(top = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
                    ) {
                        importChoices.forEachIndexed { index, choice ->
                            ImportChoiceRow(choice, index, importChoices.size, enabled = !state.busy) {
                                format = choice.format
                                open(FileDialogRequest(importTitles.getValue(choice.format), choice.extensions))
                            }
                        }
                    }
                }
            }
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(CardPadding), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(Res.string.transfer_export_title), style = MaterialTheme.typography.titleMedium, modifier = Modifier.asHeading())
                    Text(stringResource(Res.string.transfer_export_explanation), style = MaterialTheme.typography.bodySmall)
                    Button(onClick = { onIntent(TransferIntent.Export) }, enabled = !state.busy, elevation = null) { Text(stringResource(Res.string.transfer_export)) }
                }
            }
            BackupsCard(backups, onBackups)
            state.imported?.let { Text(stringResource(Res.string.transfer_imported, it, state.skipped)) }
            if (state.exported) Text(stringResource(Res.string.transfer_exported))
            state.error?.let { Text(stringResource(it.message), color = MaterialTheme.colorScheme.error) }
        }
    }
}

private class ImportChoice(
    val format: ImportFormat,
    val badge: String,
    val title: StringResource,
    val hint: StringResource,
    val dialogTitle: StringResource,
    val extensions: Set<String>,
)

private val importChoices = listOf(
    ImportChoice(ImportFormat.BITWARDEN_JSON, "JSON", Res.string.transfer_bitwarden, Res.string.transfer_bitwarden_hint, Res.string.file_dialog_import_bitwarden, setOf("json")),
    ImportChoice(ImportFormat.KEEPASS_XML, "XML", Res.string.transfer_keepass, Res.string.transfer_keepass_hint, Res.string.file_dialog_import_keepass, setOf("xml")),
    ImportChoice(ImportFormat.CSV, "CSV", Res.string.transfer_csv, Res.string.transfer_csv_hint, Res.string.file_dialog_import_csv, setOf("csv")),
    ImportChoice(ImportFormat.GOOGLE_AUTHENTICATOR, "GA", Res.string.transfer_google, Res.string.transfer_google_hint, Res.string.file_dialog_import_google, setOf("txt")),
    ImportChoice(ImportFormat.AEGIS_JSON, "AEG", Res.string.transfer_aegis, Res.string.transfer_aegis_hint, Res.string.file_dialog_import_aegis, setOf("json")),
    ImportChoice(ImportFormat.TWOFAS_JSON, "2FAS", Res.string.transfer_twofas, Res.string.transfer_twofas_hint, Res.string.file_dialog_import_twofas, setOf("2fas", "json")),
)

@Composable
private fun ImportChoiceRow(choice: ImportChoice, index: Int, count: Int, enabled: Boolean, onClick: () -> Unit) {
    SegmentedListItem(
        onClick = onClick,
        enabled = enabled,
        shapes = segmentShapes(index, count),
        colors = ListItemDefaults.segmentedColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
        leadingContent = { FormatBadge(choice.badge) },
        supportingContent = { Text(stringResource(choice.hint)) },
        trailingContent = { Icon(vectorResource(Res.drawable.ic_chevron_right), contentDescription = null) },
    ) { Text(stringResource(choice.title)) }
}

@Composable
private fun FormatBadge(label: String) {
    Box(
        modifier = Modifier
            .size(FormatBadgeSize)
            .clip(MaterialTheme.shapes.medium)
            .background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onPrimaryContainer, maxLines = 1)
    }
}

private val FormatBadgeSize = 44.dp

@Composable
private fun BackupsCard(status: BackupStatus, onIntent: (BackupsIntent) -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(CardPadding), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(stringResource(Res.string.backups_title), style = MaterialTheme.typography.titleMedium, modifier = Modifier.asHeading())
                    Text(stringResource(Res.string.backups_explanation, ScheduledBackups.DEFAULT_KEEP), style = MaterialTheme.typography.bodySmall)
                }
                Switch(checked = status.enabled, onCheckedChange = { onIntent(BackupsIntent.SetEnabled(it)) })
            }
            val last = status.lastBackupAtMillis
            Text(
                if (last == null) stringResource(Res.string.backups_none) else stringResource(Res.string.backups_last, CalendarDate.fromEpochMillisUtc(last).formatDayMonthYear(), status.copies),
                style = MaterialTheme.typography.bodyMedium,
            )
            SelectionContainer { Text(status.location, style = MaterialTheme.typography.bodySmall) }
            if (status.failed) Text(stringResource(Res.string.backups_failed), color = MaterialTheme.colorScheme.error)
            if (status.suspended) Text(stringResource(Res.string.backups_suspended), color = MaterialTheme.colorScheme.primary)
            val verified = status.lastVerifiedAtMillis
            Text(
                if (verified == null) stringResource(Res.string.backups_never_verified) else stringResource(Res.string.backups_verified, CalendarDate.fromEpochMillisUtc(verified).formatDayMonthYear()),
                style = MaterialTheme.typography.bodySmall,
            )
            if (status.verificationFailed) Text(stringResource(Res.string.backups_verification_failed), color = MaterialTheme.colorScheme.error)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = { onIntent(BackupsIntent.BackUpNow) }, enabled = !status.suspended) { Text(stringResource(Res.string.backups_now)) }
                TextButton(onClick = { onIntent(BackupsIntent.VerifyNow) }, enabled = !status.verifying && status.copies > 0) { Text(stringResource(Res.string.backups_verify_now)) }
            }
        }
    }
}
