package dev.akkraizen.mnema.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.akkraizen.mnema.core.rotation.TravelFailure
import dev.akkraizen.mnema.presentation.settings.TravelModeIntent
import dev.akkraizen.mnema.presentation.settings.TravelModeUiState
import dev.akkraizen.mnema.ui.components.BackButton
import dev.akkraizen.mnema.ui.components.CardPadding
import dev.akkraizen.mnema.ui.components.MnemaDialog
import dev.akkraizen.mnema.ui.components.asHeading
import dev.akkraizen.mnema.ui.resources.*
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TravelModeScreen(state: TravelModeUiState, onIntent: (TravelModeIntent) -> Unit, onBack: () -> Unit) {
    var confirming by remember { mutableStateOf(false) }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(Res.string.travel_title)) },
                navigationIcon = { BackButton(onBack) },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(stringResource(Res.string.travel_explanation), style = MaterialTheme.typography.bodyMedium)
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(CardPadding), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (state.enabled) {
                        Text(stringResource(Res.string.travel_on), style = MaterialTheme.typography.titleMedium, modifier = Modifier.asHeading())
                        Text(stringResource(Res.string.travel_hidden, state.hidden))
                        Button(onClick = { onIntent(TravelModeIntent.Disable) }, enabled = !state.busy, elevation = null) { Text(stringResource(Res.string.travel_disable)) }
                    } else {
                        Text(stringResource(Res.string.travel_off), style = MaterialTheme.typography.titleMedium, modifier = Modifier.asHeading())
                        Text(stringResource(Res.string.travel_matching, state.matching))
                        Button(
                            onClick = { confirming = true },
                            enabled = !state.busy && state.selectedTags.isNotEmpty(),
                            elevation = null,
                        ) { Text(stringResource(Res.string.travel_enable)) }
                    }
                    state.failure?.let { Text(stringResource(it.text), color = MaterialTheme.colorScheme.error) }
                    if (state.failed) Text(stringResource(Res.string.travel_failed), color = MaterialTheme.colorScheme.error)
                }
            }
            Text(stringResource(Res.string.travel_tags), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.asHeading())
            if (state.availableTags.isEmpty()) Text(stringResource(Res.string.travel_no_tags), style = MaterialTheme.typography.bodySmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                state.availableTags.forEach { tag ->
                    val selected = state.selectedTags.any { it.equals(tag, ignoreCase = true) }
                    FilterChip(selected = selected, onClick = { onIntent(TravelModeIntent.ToggleTag(tag)) }, label = { Text(tag) }, enabled = !state.busy)
                }
            }
        }
    }
    if (confirming) {
        MnemaDialog(
            onDismissRequest = { confirming = false },
            title = { Text(stringResource(Res.string.travel_enable)) },
            text = { Text(stringResource(Res.string.travel_confirm, state.matching)) },
            confirmButton = {
                Button(onClick = {
                    confirming = false
                    onIntent(TravelModeIntent.Enable)
                }, elevation = null) { Text(stringResource(Res.string.travel_enable)) }
            },
            dismissButton = { TextButton(onClick = { confirming = false }) { Text(stringResource(Res.string.cancel)) } },
        )
    }
}

private val TravelFailure.text: StringResource
    get() = when (this) {
        TravelFailure.NOT_CONNECTED -> Res.string.travel_not_connected
        TravelFailure.NO_TAGS -> Res.string.travel_no_selection
        TravelFailure.SYNC_FAILED -> Res.string.travel_sync_failed
    }
