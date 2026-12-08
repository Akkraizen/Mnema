package dev.akkraizen.mnema.ui.main

import androidx.compose.runtime.Composable
import dev.akkraizen.mnema.core.model.ItemType
import dev.akkraizen.mnema.presentation.items.ItemsUiState
import dev.akkraizen.mnema.presentation.items.ItemsViewModel
import dev.akkraizen.mnema.ui.components.icon
import dev.akkraizen.mnema.ui.components.label
import dev.akkraizen.mnema.ui.items.SideMenuContent
import dev.akkraizen.mnema.ui.palette.CommandPaletteDialog
import dev.akkraizen.mnema.ui.palette.PaletteAction
import dev.akkraizen.mnema.ui.palette.actionEntries
import dev.akkraizen.mnema.ui.palette.itemEntries
import dev.akkraizen.mnema.ui.resources.Res
import dev.akkraizen.mnema.ui.resources.ic_lock
import dev.akkraizen.mnema.ui.resources.lock
import dev.akkraizen.mnema.ui.resources.palette_new_item
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun MainPalette(
    menu: SideMenuContent,
    itemsState: ItemsUiState,
    items: ItemsViewModel,
    controller: MainController,
    onDismiss: () -> Unit,
) {
    val actions = buildList {
        add(newItemAction(ItemType.LOGIN, "new-login", "Ctrl+N", controller))
        add(newItemAction(ItemType.NOTE, "new-note", "", controller))
        (menu.tools + menu.utilities).forEach { entry -> add(PaletteAction(entry.label.key, entry.icon, stringResource(entry.label), run = entry.onClick)) }
        add(PaletteAction("lock", Res.drawable.ic_lock, stringResource(Res.string.lock), "Ctrl+L", controller::lock))
    }
    val entries = actionEntries(actions) + itemEntries(itemsState.items, copyFirst = false, onOpen = controller::openItem, onIntent = items::onIntent)
    CommandPaletteDialog(entries, onDismiss = onDismiss)
}

@Composable
private fun newItemAction(type: ItemType, key: String, shortcut: String, controller: MainController): PaletteAction {
    val title = stringResource(Res.string.palette_new_item, stringResource(type.label))
    return PaletteAction(key, type.icon, title, shortcut) { controller.startNew(type) }
}
