package dev.akkraizen.mnema.ui.palette

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import dev.akkraizen.mnema.core.model.ItemId
import dev.akkraizen.mnema.core.model.ItemType
import dev.akkraizen.mnema.presentation.items.ItemSummary
import dev.akkraizen.mnema.presentation.items.ItemsIntent
import dev.akkraizen.mnema.ui.components.SiteMonogram
import dev.akkraizen.mnema.ui.components.TypeBadge
import dev.akkraizen.mnema.ui.resources.*
import org.jetbrains.compose.resources.stringResource

internal class PaletteAction(val key: String, val icon: org.jetbrains.compose.resources.DrawableResource, val title: String, val hint: String = "", val run: () -> Unit)

@Composable
internal fun itemEntries(items: List<ItemSummary>, copyFirst: Boolean, onOpen: ((ItemId) -> Unit)?, onIntent: (ItemsIntent) -> Unit): List<PaletteEntry> {
    val open = stringResource(Res.string.palette_open)
    val copyPassword = stringResource(Res.string.palette_copy_password)
    val copyUsername = stringResource(Res.string.palette_copy_username)
    return items.flatMap { item ->
        val leading: @Composable () -> Unit = {
            if (item.type == ItemType.LOGIN && item.domain != null) SiteMonogram(item.domain!!, diameter = 36.dp) else TypeBadge(item.type, diameter = 36.dp)
        }
        val keywords = listOfNotNull(item.domain) + item.tags
        val secretBearing = item.type == ItemType.LOGIN || item.type == ItemType.EMAIL
        val password = PaletteEntry("p:${item.id.value}", item.title, item.subtitle, leading, copyPassword, keywords) { onIntent(ItemsIntent.CopyPassword(item.id)) }
        val username = PaletteEntry("u:${item.id.value}", item.title, item.subtitle, leading, copyUsername, keywords) { onIntent(ItemsIntent.CopyUsername(item.id)) }
        val opening = onOpen?.let { PaletteEntry("o:${item.id.value}", item.title, item.subtitle, leading, open, keywords) { it(item.id) } }
        when {
            !secretBearing -> listOfNotNull(opening)
            copyFirst -> listOfNotNull(password, username.takeIf { item.subtitle.isNotBlank() }, opening)
            else -> listOfNotNull(opening, password)
        }
    }
}

internal fun actionEntries(actions: List<PaletteAction>): List<PaletteEntry> =
    actions.map { action -> PaletteEntry("a:${action.key}", action.title, leading = { PaletteIcon(action.icon) }, hint = action.hint, run = action.run) }

@Composable
internal fun CommandPaletteDialog(entries: List<PaletteEntry>, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().clickable(interactionSource = null, indication = null, onClick = onDismiss).padding(horizontal = 24.dp, vertical = 72.dp), contentAlignment = Alignment.TopCenter) {
            CommandPaletteContent(entries, onDismiss, Modifier.widthIn(max = 600.dp).fillMaxWidth())
        }
    }
}
