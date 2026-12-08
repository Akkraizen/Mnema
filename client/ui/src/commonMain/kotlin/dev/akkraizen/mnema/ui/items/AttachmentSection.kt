package dev.akkraizen.mnema.ui.items

import dev.akkraizen.mnema.ui.components.MnemaDialog
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.akkraizen.mnema.core.model.Attachment
import dev.akkraizen.mnema.core.model.ItemId
import dev.akkraizen.mnema.presentation.items.AttachmentEntry
import dev.akkraizen.mnema.presentation.items.AttachmentIntent
import dev.akkraizen.mnema.presentation.items.AttachmentUiState
import dev.akkraizen.mnema.ui.components.segmentShapes
import dev.akkraizen.mnema.ui.components.segmentedItemColors
import dev.akkraizen.mnema.ui.resources.*
import dev.akkraizen.mnema.ui.transfer.FileDialogRequest
import dev.akkraizen.mnema.ui.transfer.rememberFileSaver
import dev.akkraizen.mnema.ui.transfer.rememberNamedFileOpener
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.resources.vectorResource

@Composable
internal fun AttachmentSection(
    itemId: ItemId,
    entries: List<AttachmentEntry>,
    state: AttachmentUiState,
    onIntent: (AttachmentIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    var removing by remember { mutableStateOf<AttachmentEntry?>(null) }
    val pick = rememberNamedFileOpener(Attachment.MAX_SIZE_BYTES) { picked ->
        if (picked != null) onIntent(AttachmentIntent.Add(itemId, picked.name, picked.content))
    }
    val save = rememberFileSaver { saved -> onIntent(AttachmentIntent.Exported(saved)) }
    val attachTitle = stringResource(Res.string.file_dialog_attach)
    val saveTitle = stringResource(Res.string.file_dialog_attachment_save)
    val export = state.export
    LaunchedEffect(export) {
        if (export != null) save(FileDialogRequest(saveTitle), export.name, export.content)
    }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(Res.string.attachments_title), style = MaterialTheme.typography.labelLarge)
        if (entries.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
                entries.forEachIndexed { index, entry ->
                    SegmentedListItem(
                        onClick = { onIntent(AttachmentIntent.Export(itemId, entry.id)) },
                        shapes = segmentShapes(index, entries.size),
                        colors = segmentedItemColors(),
                        enabled = !state.busy,
                        leadingContent = { Icon(vectorResource(Res.drawable.ic_attach_file), contentDescription = null) },
                        supportingContent = { Text(sizeText(entry.size)) },
                        trailingContent = {
                            Row {
                                IconButton(onClick = { onIntent(AttachmentIntent.Export(itemId, entry.id)) }, enabled = !state.busy) {
                                    Icon(vectorResource(Res.drawable.ic_download), contentDescription = stringResource(Res.string.attachments_save))
                                }
                                IconButton(onClick = { removing = entry }, enabled = !state.busy) {
                                    Icon(vectorResource(Res.drawable.ic_close), contentDescription = stringResource(Res.string.attachments_remove))
                                }
                            }
                        },
                    ) { Text(entry.name) }
                }
            }
        }
        OutlinedButton(onClick = { pick(FileDialogRequest(attachTitle)) }, enabled = !state.busy && entries.size < Attachment.MAX_PER_ITEM) {
            Icon(vectorResource(Res.drawable.ic_add), contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
            Spacer(Modifier.size(ButtonDefaults.IconSpacing))
            Text(stringResource(Res.string.attachments_add))
        }
        Text(stringResource(Res.string.attachments_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    removing?.let { entry ->
        MnemaDialog(
            onDismissRequest = { removing = null },
            icon = { Icon(vectorResource(Res.drawable.ic_attach_file), contentDescription = null) },
            title = { Text(stringResource(Res.string.attachments_remove_title)) },
            text = { Text(stringResource(Res.string.attachments_remove_text, entry.name)) },
            confirmButton = {
                Button(
                    onClick = {
                        removing = null
                        onIntent(AttachmentIntent.Remove(itemId, entry.id))
                    },
                    shapes = ButtonDefaults.shapes(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                    elevation = null,
                ) { Text(stringResource(Res.string.delete)) }
            },
            dismissButton = { TextButton(onClick = { removing = null }, shapes = ButtonDefaults.shapes()) { Text(stringResource(Res.string.cancel)) } },
        )
    }
}

@Composable
private fun sizeText(size: Long): String = when {
    size < 1024 -> stringResource(Res.string.attachments_size_bytes, size.toInt())
    size < 1024 * 1024 -> stringResource(Res.string.attachments_size_kilobytes, oneDecimal(size / 1024.0))
    else -> stringResource(Res.string.attachments_size_megabytes, oneDecimal(size / (1024.0 * 1024.0)))
}

private fun oneDecimal(value: Double): String {
    val tenths = kotlin.math.round(value * 10).toLong()
    return "${tenths / 10},${tenths % 10}"
}
