package dev.akkraizen.mnema.ui.main

import androidx.compose.runtime.Composable
import dev.akkraizen.mnema.presentation.audit.AuditViewModel
import dev.akkraizen.mnema.presentation.browser.BrowserViewModel
import dev.akkraizen.mnema.presentation.editor.EditorViewModel
import dev.akkraizen.mnema.presentation.editor.GeneratorViewModel
import dev.akkraizen.mnema.presentation.graph.GraphViewModel
import dev.akkraizen.mnema.presentation.items.AttachmentViewModel
import dev.akkraizen.mnema.presentation.items.ItemsViewModel
import dev.akkraizen.mnema.presentation.items.TrashViewModel
import dev.akkraizen.mnema.presentation.rotation.ExpiryViewModel
import dev.akkraizen.mnema.presentation.rotation.TelegramViewModel
import dev.akkraizen.mnema.presentation.rotation.WorkflowsViewModel
import dev.akkraizen.mnema.presentation.settings.AppearanceViewModel
import dev.akkraizen.mnema.presentation.settings.EmailAliasViewModel
import dev.akkraizen.mnema.presentation.settings.RotationPolicyViewModel
import dev.akkraizen.mnema.presentation.settings.TravelModeViewModel
import dev.akkraizen.mnema.presentation.settings.SettingsViewModel
import dev.akkraizen.mnema.presentation.settings.SetupViewModel
import dev.akkraizen.mnema.presentation.settings.SshAgentViewModel
import dev.akkraizen.mnema.presentation.settings.TrayViewModel
import dev.akkraizen.mnema.presentation.settings.UpdateViewModel
import dev.akkraizen.mnema.presentation.sync.SyncViewModel
import dev.akkraizen.mnema.presentation.transfer.BackupsViewModel
import dev.akkraizen.mnema.presentation.transfer.TransferViewModel
import org.koin.compose.viewmodel.koinViewModel

internal class MainViewModels(
    val items: ItemsViewModel,
    val editor: EditorViewModel,
    val generator: GeneratorViewModel,
    val settings: SettingsViewModel,
    val appearance: AppearanceViewModel,
    val setup: SetupViewModel,
    val tray: TrayViewModel,
    val graph: GraphViewModel,
    val audit: AuditViewModel,
    val sync: SyncViewModel,
    val expiry: ExpiryViewModel,
    val telegram: TelegramViewModel,
    val workflows: WorkflowsViewModel,
    val transfer: TransferViewModel,
    val backups: BackupsViewModel,
    val trash: TrashViewModel,
    val attachments: AttachmentViewModel,
    val browser: BrowserViewModel,
    val emailAliases: EmailAliasViewModel,
    val sshAgent: SshAgentViewModel,
    val rotationPolicies: RotationPolicyViewModel,
    val travelMode: TravelModeViewModel,
    val updates: UpdateViewModel,
)

@Composable
internal fun mainViewModels(): MainViewModels = MainViewModels(
    items = koinViewModel(),
    editor = koinViewModel(),
    generator = koinViewModel(),
    settings = koinViewModel(),
    appearance = koinViewModel(),
    setup = koinViewModel(),
    tray = koinViewModel(),
    graph = koinViewModel(),
    audit = koinViewModel(),
    sync = koinViewModel(),
    expiry = koinViewModel(),
    telegram = koinViewModel(),
    workflows = koinViewModel(),
    transfer = koinViewModel(),
    backups = koinViewModel(),
    trash = koinViewModel(),
    attachments = koinViewModel(),
    browser = koinViewModel(),
    emailAliases = koinViewModel(),
    sshAgent = koinViewModel(),
    rotationPolicies = koinViewModel(),
    travelMode = koinViewModel(),
    updates = koinViewModel(),
)
