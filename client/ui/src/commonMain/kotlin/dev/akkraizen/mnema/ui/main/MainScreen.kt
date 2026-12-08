package dev.akkraizen.mnema.ui.main

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.akkraizen.mnema.presentation.items.ItemTab
import dev.akkraizen.mnema.presentation.items.ItemsIntent
import dev.akkraizen.mnema.presentation.items.ItemsUiState
import dev.akkraizen.mnema.presentation.settings.SetupChecklist
import dev.akkraizen.mnema.presentation.settings.SetupIntent
import dev.akkraizen.mnema.presentation.settings.SshAgentIntent
import dev.akkraizen.mnema.ui.browser.PairingDialog
import dev.akkraizen.mnema.ui.browser.PasskeyApprovalDialog
import dev.akkraizen.mnema.ui.components.PlatformBackHandler
import dev.akkraizen.mnema.ui.components.rememberLatestNonNull
import dev.akkraizen.mnema.ui.input.KeyboardShortcut
import dev.akkraizen.mnema.ui.input.Shortcut
import dev.akkraizen.mnema.ui.items.ClipboardCountdown
import dev.akkraizen.mnema.ui.items.ItemDetailScreen
import dev.akkraizen.mnema.ui.items.ItemListScreen
import dev.akkraizen.mnema.ui.items.ItemsSideMenu
import dev.akkraizen.mnema.ui.items.SecuritySummary
import dev.akkraizen.mnema.ui.items.SetupChecklistCard
import dev.akkraizen.mnema.ui.items.SideMenuContent
import dev.akkraizen.mnema.ui.items.WIDE_LAYOUT_MIN_WIDTH
import dev.akkraizen.mnema.ui.motion.screenTransition
import dev.akkraizen.mnema.ui.settings.SshApprovalDialog

@Composable
internal fun MainScreen() {
    val models = mainViewModels()
    val controller = remember { MainController(models) }
    val navigator = controller.navigator
    val itemsState by models.items.state.collectAsState()
    val destination = navigator.current
    var focusSearch by remember { mutableStateOf(false) }
    var paletteOpen by remember { mutableStateOf(false) }
    var menuExpanded by rememberSaveable { mutableStateOf(true) }
    val motion = MaterialTheme.motionScheme
    val sections = remember(itemsState.items) { ItemTab.of(itemsState.items) }
    val menu = mainMenu(itemsState, sections, controller)

    LaunchedEffect(destination, itemsState.detail == null) {
        if (destination == Destination.DETAIL && itemsState.detail == null) navigator.back()
    }
    PlatformBackHandler(enabled = navigator.stack.canGoBack, onBack = controller::goBack)
    val shortcutsEnabled = destination != Destination.EDITOR
    KeyboardShortcut(Shortcut.FIND, enabled = shortcutsEnabled) {
        if (destination != Destination.LIST) controller.backToList()
        focusSearch = true
    }
    KeyboardShortcut(Shortcut.LOCK, enabled = shortcutsEnabled, onTrigger = controller::lock)
    KeyboardShortcut(Shortcut.PALETTE, enabled = shortcutsEnabled) { paletteOpen = true }
    if (paletteOpen) MainPalette(menu, itemsState, models.items, controller, onDismiss = { paletteOpen = false })

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth >= WIDE_LAYOUT_MIN_WIDTH
        Row(Modifier.fillMaxSize()) {
            if (wide) ItemsSideMenu(menu, expanded = menuExpanded)
            AnimatedContent(
                targetState = destination,
                transitionSpec = { screenTransition(motion, forward = navigator.forward) },
                modifier = Modifier.weight(1f).fillMaxHeight(),
                label = "destination",
            ) { current ->
                when (current) {
                    Destination.LIST -> ListDestination(
                        models = models,
                        controller = controller,
                        itemsState = itemsState,
                        menu = menu,
                        wide = wide,
                        onToggleMenu = { menuExpanded = !menuExpanded },
                        focusSearch = focusSearch,
                        onSearchFocused = { focusSearch = false },
                    )
                    Destination.DETAIL -> DetailDestination(models, controller, itemsState)
                    else -> ToolDestination(current, models, controller)
                }
            }
        }
        ClipboardBanner(itemsState, onClear = { models.items.onIntent(ItemsIntent.ClearClipboard) }, modifier = Modifier.align(Alignment.TopCenter))
    }
    PendingApprovals(models)
}

@Composable
private fun ListDestination(
    models: MainViewModels,
    controller: MainController,
    itemsState: ItemsUiState,
    menu: SideMenuContent,
    wide: Boolean,
    onToggleMenu: () -> Unit,
    focusSearch: Boolean,
    onSearchFocused: () -> Unit,
) {
    val audit by models.audit.state.collectAsState()
    val expiry by models.expiry.state.collectAsState()
    val summary = remember(audit.findings, expiry.entries) { SecuritySummary.of(audit.findings, expiry.entries) }
    val checklist = setupChecklist(models)
    ItemListScreen(
        state = itemsState,
        onIntent = models.items::onIntent,
        menu = menu,
        wide = wide,
        onToggleMenu = onToggleMenu,
        focusSearch = focusSearch,
        onSearchFocused = onSearchFocused,
        summary = summary,
        header = {
            SetupChecklistCard(
                checklist,
                onStep = controller::openSetupStep,
                onDismiss = { models.setup.onIntent(SetupIntent.Dismiss) },
                modifier = Modifier.padding(bottom = 8.dp),
            )
        },
        onOpen = controller::openItem,
        onAdd = controller::startNew,
    )
}

@Composable
private fun setupChecklist(models: MainViewModels): SetupChecklist {
    val setup by models.setup.state.collectAsState()
    val backups by models.backups.state.collectAsState()
    val browser by models.browser.state.collectAsState()
    val sync by models.sync.state.collectAsState()
    return SetupChecklist.of(setup, backups.enabled, browser.clients.isNotEmpty(), sync.connected)
}

@Composable
private fun DetailDestination(models: MainViewModels, controller: MainController, itemsState: ItemsUiState) {
    val attachmentState by models.attachments.state.collectAsState()
    ItemDetailScreen(
        state = itemsState,
        onIntent = models.items::onIntent,
        onEdit = controller::edit,
        onLinks = controller::showGraph,
        onChangePassword = controller::startPasswordChange,
        onCompromised = controller::startCompromise,
        onDeleteAccount = controller::startDeletion,
        attachmentState = attachmentState,
        onAttachment = models.attachments::onIntent,
        onBack = controller::goBack,
    )
}

@Composable
private fun ClipboardBanner(itemsState: ItemsUiState, onClear: () -> Unit, modifier: Modifier) {
    AnimatedVisibility(
        visible = itemsState.clipboard != null,
        enter = slideInVertically { -it } + fadeIn(),
        exit = slideOutVertically { -it } + fadeOut(),
        modifier = modifier.padding(top = 12.dp),
    ) {
        rememberLatestNonNull(itemsState.clipboard)?.let { hold -> ClipboardCountdown(hold, onClear = onClear) }
    }
}

@Composable
private fun PendingApprovals(models: MainViewModels) {
    val browserState by models.browser.state.collectAsState()
    val sshAgentState by models.sshAgent.state.collectAsState()
    browserState.pending?.let { PairingDialog(it, models.browser::onIntent) }
    browserState.passkey?.let { PasskeyApprovalDialog(it, models.browser::onIntent) }
    sshAgentState.pending?.let { request ->
        SshApprovalDialog(
            request,
            onApprove = { models.sshAgent.onIntent(SshAgentIntent.Approve) },
            onDeny = { models.sshAgent.onIntent(SshAgentIntent.Deny) },
        )
    }
}
