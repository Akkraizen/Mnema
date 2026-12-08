package dev.akkraizen.mnema.ui.main

import dev.akkraizen.mnema.presentation.items.ItemTab
import dev.akkraizen.mnema.presentation.items.ItemsUiState
import dev.akkraizen.mnema.ui.items.MenuDestination
import dev.akkraizen.mnema.ui.items.SideMenuContent
import dev.akkraizen.mnema.ui.items.current
import dev.akkraizen.mnema.ui.resources.Res
import dev.akkraizen.mnema.ui.resources.audit
import dev.akkraizen.mnema.ui.resources.expiry_title
import dev.akkraizen.mnema.ui.resources.generator
import dev.akkraizen.mnema.ui.resources.graph
import dev.akkraizen.mnema.ui.resources.ic_call
import dev.akkraizen.mnema.ui.resources.ic_delete
import dev.akkraizen.mnema.ui.resources.ic_event_busy
import dev.akkraizen.mnema.ui.resources.ic_hub
import dev.akkraizen.mnema.ui.resources.ic_lock
import dev.akkraizen.mnema.ui.resources.ic_lock_reset
import dev.akkraizen.mnema.ui.resources.ic_password
import dev.akkraizen.mnema.ui.resources.ic_settings
import dev.akkraizen.mnema.ui.resources.ic_shield
import dev.akkraizen.mnema.ui.resources.lock
import dev.akkraizen.mnema.ui.resources.settings
import dev.akkraizen.mnema.ui.resources.telegram_menu
import dev.akkraizen.mnema.ui.resources.trash_title
import dev.akkraizen.mnema.ui.resources.workflows_menu
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource

internal fun mainMenu(itemsState: ItemsUiState, sections: List<ItemTab>, controller: MainController): SideMenuContent {
    val tool = controller.navigator.current.tool
    fun entry(target: Destination, icon: DrawableResource, label: StringResource, open: () -> Unit = { controller.open(target) }) =
        MenuDestination(icon, label, open, selected = tool == target)
    return SideMenuContent(
        sections = sections,
        selectedKey = if (tool == null) sections.current(itemsState.tab).key else null,
        onSelect = controller::selectTab,
        tools = listOf(
            entry(Destination.AUDIT, Res.drawable.ic_shield, Res.string.audit),
            entry(Destination.GRAPH, Res.drawable.ic_hub, Res.string.graph) { controller.showGraph(null) },
            entry(Destination.EXPIRY, Res.drawable.ic_event_busy, Res.string.expiry_title),
            entry(Destination.TELEGRAM, Res.drawable.ic_call, Res.string.telegram_menu),
            entry(Destination.WORKFLOWS, Res.drawable.ic_lock_reset, Res.string.workflows_menu),
        ),
        utilities = listOf(
            entry(Destination.GENERATOR, Res.drawable.ic_password, Res.string.generator),
            entry(Destination.TRASH, Res.drawable.ic_delete, Res.string.trash_title),
            entry(Destination.SETTINGS, Res.drawable.ic_settings, Res.string.settings, controller::openSettings),
        ),
        lock = MenuDestination(Res.drawable.ic_lock, Res.string.lock, controller::lock),
    )
}
