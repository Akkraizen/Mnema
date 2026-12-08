package dev.akkraizen.mnema.ui.items

import dev.akkraizen.mnema.ui.components.asHeading
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.akkraizen.mnema.presentation.settings.SetupChecklist
import dev.akkraizen.mnema.presentation.settings.SetupStep
import dev.akkraizen.mnema.ui.components.segmentShapes
import dev.akkraizen.mnema.ui.components.segmentedItemColors
import dev.akkraizen.mnema.ui.resources.*
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.resources.vectorResource

@Composable
internal fun SetupChecklistCard(checklist: SetupChecklist, onStep: (SetupStep) -> Unit, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    if (!checklist.visible) return
    val total = SetupStep.entries.size
    val doneCount = total - checklist.remaining.size
    Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainer, modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Column(Modifier.padding(vertical = 16.dp)) {
            Row(Modifier.padding(start = 20.dp, end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(stringResource(Res.string.setup_title), style = MaterialTheme.typography.titleMediumEmphasized, modifier = Modifier.asHeading())
                    Text(stringResource(Res.string.setup_progress, doneCount, total), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = onDismiss) {
                    Icon(vectorResource(Res.drawable.ic_close), contentDescription = stringResource(Res.string.setup_dismiss))
                }
            }
            LinearWavyProgressIndicator(progress = { doneCount.toFloat() / total }, modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp))
            Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                checklist.remaining.forEachIndexed { index, step ->
                    SegmentedListItem(
                        onClick = { onStep(step) },
                        shapes = segmentShapes(index, checklist.remaining.size),
                        colors = segmentedItemColors(),
                        leadingContent = { Icon(vectorResource(step.icon), contentDescription = null) },
                        supportingContent = { Text(stringResource(step.hint)) },
                        trailingContent = { Icon(vectorResource(Res.drawable.ic_chevron_right), contentDescription = null) },
                    ) { Text(stringResource(step.title)) }
                }
            }
        }
    }
}

private val SetupStep.title: StringResource
    get() = when (this) {
        SetupStep.EMERGENCY_KIT -> Res.string.setup_kit
        SetupStep.BACKUPS -> Res.string.setup_backups
        SetupStep.BROWSER -> Res.string.setup_browser
        SetupStep.SYNC -> Res.string.setup_sync
    }

private val SetupStep.hint: StringResource
    get() = when (this) {
        SetupStep.EMERGENCY_KIT -> Res.string.setup_kit_hint
        SetupStep.BACKUPS -> Res.string.setup_backups_hint
        SetupStep.BROWSER -> Res.string.setup_browser_hint
        SetupStep.SYNC -> Res.string.setup_sync_hint
    }

private val SetupStep.icon: DrawableResource
    get() = when (this) {
        SetupStep.EMERGENCY_KIT -> Res.drawable.ic_key_vertical
        SetupStep.BACKUPS -> Res.drawable.ic_download
        SetupStep.BROWSER -> Res.drawable.ic_public
        SetupStep.SYNC -> Res.drawable.ic_cloud_sync
    }
