package dev.akkraizen.mnema.ui.palette

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp
import dev.akkraizen.mnema.core.vault.VaultSession
import dev.akkraizen.mnema.core.vault.VaultState
import dev.akkraizen.mnema.presentation.items.ItemsIntent
import dev.akkraizen.mnema.presentation.items.ItemsMessage
import dev.akkraizen.mnema.presentation.items.ItemsViewModel
import dev.akkraizen.mnema.presentation.settings.AppearanceViewModel
import dev.akkraizen.mnema.ui.components.BrandMark
import dev.akkraizen.mnema.ui.resources.*
import dev.akkraizen.mnema.ui.theme.MnemaTheme
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun QuickAccess(onClose: () -> Unit, onOpenApp: () -> Unit) {
    val appearanceModel = koinViewModel<AppearanceViewModel>()
    val appearance by appearanceModel.state.collectAsState()
    val session = koinInject<VaultSession>()
    val vault by session.state.collectAsState()
    MnemaTheme(appearance.appearance) {
        if (vault is VaultState.Unlocked) {
            UnlockedQuickAccess(onClose)
        } else {
            LockedQuickAccess(onClose, onOpenApp)
        }
    }
}

@Composable
private fun UnlockedQuickAccess(onClose: () -> Unit) {
    val items = koinViewModel<ItemsViewModel>()
    val state by items.state.collectAsState()
    LaunchedEffect(state.message) {
        if (state.message == ItemsMessage.COPIED) {
            items.onIntent(ItemsIntent.DismissMessage)
            onClose()
        }
    }
    val entries = itemEntries(state.items, copyFirst = true, onOpen = null, onIntent = items::onIntent)
    CommandPaletteContent(
        entries,
        onDismiss = {},
        maxListHeight = 320.dp,
        modifier = Modifier.fillMaxWidth().onPreviewKeyEvent { event ->
            val escape = event.type == KeyEventType.KeyDown && event.key == Key.Escape
            if (escape) onClose()
            escape
        },
        header = {
            Row(Modifier.padding(start = 16.dp, top = 12.dp, end = 16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BrandMark(diameter = 20.dp)
                Text(stringResource(Res.string.quick_access_title), style = MaterialTheme.typography.labelLargeEmphasized)
            }
        },
    )
}

@Composable
private fun LockedQuickAccess(onClose: () -> Unit, onOpenApp: () -> Unit) {
    Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainerHigh, shadowElevation = 12.dp, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                BrandMark(diameter = 28.dp)
                Text(stringResource(Res.string.quick_access_locked), style = MaterialTheme.typography.titleMedium)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                TextButton(onClick = onClose, shapes = ButtonDefaults.shapes()) { Text(stringResource(Res.string.cancel)) }
                Button(onClick = {
                    onClose()
                    onOpenApp()
                }, shapes = ButtonDefaults.shapes(), elevation = null) { Text(stringResource(Res.string.tray_open)) }
            }
        }
    }
}
