package dev.akkraizen.mnema.ui.main

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import dev.akkraizen.mnema.presentation.settings.SetupIntent
import dev.akkraizen.mnema.ui.audit.AuditScreen
import dev.akkraizen.mnema.ui.browser.BrowsersScreen
import dev.akkraizen.mnema.ui.editor.EditorScreen
import dev.akkraizen.mnema.ui.editor.GeneratorScreen
import dev.akkraizen.mnema.ui.graph.GraphScreen
import dev.akkraizen.mnema.ui.items.TrashScreen
import dev.akkraizen.mnema.ui.rotation.ExpiryScreen
import dev.akkraizen.mnema.ui.rotation.TelegramScreen
import dev.akkraizen.mnema.ui.rotation.WorkflowsScreen
import dev.akkraizen.mnema.ui.settings.RotationPolicyScreen
import dev.akkraizen.mnema.ui.settings.TravelModeScreen
import dev.akkraizen.mnema.ui.settings.EmailAliasScreen
import dev.akkraizen.mnema.ui.settings.SettingsScreen
import dev.akkraizen.mnema.ui.settings.SshAgentScreen
import dev.akkraizen.mnema.ui.sync.SyncScreen
import dev.akkraizen.mnema.ui.transfer.TransferScreen

@Composable
internal fun ToolDestination(destination: Destination, models: MainViewModels, controller: MainController) {
    val back = controller::goBack
    when (destination) {
        Destination.LIST, Destination.DETAIL -> {}
        Destination.EDITOR -> {
            val state by models.editor.state.collectAsState()
            EditorScreen(state = state, onIntent = models.editor::onIntent, onDone = controller::finishEditing)
        }
        Destination.GENERATOR -> {
            val state by models.generator.state.collectAsState()
            GeneratorScreen(state, models.generator::onIntent, onBack = back)
        }
        Destination.GRAPH -> {
            val state by models.graph.state.collectAsState()
            GraphScreen(state, models.graph::onIntent, onBack = back)
        }
        Destination.AUDIT -> {
            val state by models.audit.state.collectAsState()
            AuditScreen(
                state = state,
                onIntent = models.audit::onIntent,
                onOpenItem = controller::openItem,
                onChangePassword = controller::startPasswordChange,
                onDeleteAccount = controller::startDeletion,
                onBack = back,
            )
        }
        Destination.SETTINGS -> SettingsDestination(models, controller)
        Destination.BROWSERS -> {
            val state by models.browser.state.collectAsState()
            BrowsersScreen(state, models.browser::onIntent, onBack = back)
        }
        Destination.SSH_AGENT -> {
            val state by models.sshAgent.state.collectAsState()
            SshAgentScreen(state, models.sshAgent::onIntent, onBack = back)
        }
        Destination.TRAVEL_MODE -> {
            val state by models.travelMode.state.collectAsState()
            TravelModeScreen(state, models.travelMode::onIntent, onBack = back)
        }
        Destination.ROTATION_POLICIES -> {
            val state by models.rotationPolicies.state.collectAsState()
            RotationPolicyScreen(state, models.rotationPolicies::onIntent, onBack = back)
        }
        Destination.EMAIL_ALIASES -> {
            val state by models.emailAliases.state.collectAsState()
            EmailAliasScreen(state, models.emailAliases::onIntent, onBack = back)
        }
        Destination.TRANSFER -> {
            val transferState by models.transfer.state.collectAsState()
            val backupStatus by models.backups.state.collectAsState()
            TransferScreen(transferState, models.transfer::onIntent, backupStatus, models.backups::onIntent, onBack = back)
        }
        Destination.EXPIRY -> {
            val state by models.expiry.state.collectAsState()
            ExpiryScreen(state = state, onIntent = models.expiry::onIntent, onOpen = controller::openItem, onBack = back)
        }
        Destination.TELEGRAM -> {
            val state by models.telegram.state.collectAsState()
            TelegramScreen(state, models.telegram::onIntent, onBack = back)
        }
        Destination.WORKFLOWS -> {
            val state by models.workflows.state.collectAsState()
            WorkflowsScreen(state, models.workflows::onIntent, onOpen = controller::openItem, onBack = back)
        }
        Destination.SYNC -> {
            val state by models.sync.state.collectAsState()
            SyncScreen(state, models.sync::onIntent, onBack = back)
        }
        Destination.TRASH -> {
            val state by models.trash.state.collectAsState()
            TrashScreen(state, models.trash::onIntent, onBack = back)
        }
    }
}

@Composable
private fun SettingsDestination(models: MainViewModels, controller: MainController) {
    val settingsState by models.settings.state.collectAsState()
    val syncState by models.sync.state.collectAsState()
    val appearanceState by models.appearance.state.collectAsState()
    val closeToTray by models.tray.closeToTray.collectAsState()
    val sshAgentState by models.sshAgent.state.collectAsState()
    val updateState by models.updates.state.collectAsState()
    SettingsScreen(
        settingsState,
        models.settings::onIntent,
        appearanceState.appearance,
        models.appearance::onIntent,
        closeToTray,
        models.tray::onIntent,
        onSync = { controller.open(Destination.SYNC) },
        onTransfer = { controller.open(Destination.TRANSFER) },
        onBrowsers = { controller.open(Destination.BROWSERS) },
        onEmailAliases = { controller.open(Destination.EMAIL_ALIASES) },
        onRotationPolicies = { controller.open(Destination.ROTATION_POLICIES) },
        onTravelMode = { controller.open(Destination.TRAVEL_MODE) },
        onSshAgent = if (sshAgentState.available) ({ controller.open(Destination.SSH_AGENT) }) else null,
        onBack = controller::goBack,
        serverAddress = syncState.server.takeIf { syncState.connected },
        onKitSaved = { models.setup.onIntent(SetupIntent.KitSaved) },
        updates = updateState,
        onUpdate = models.updates::onIntent,
    )
}
