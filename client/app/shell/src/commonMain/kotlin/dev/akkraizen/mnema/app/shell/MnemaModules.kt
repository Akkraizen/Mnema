package dev.akkraizen.mnema.app.shell

import dev.akkraizen.mnema.presentation.browser.BrowserViewModel
import dev.akkraizen.mnema.presentation.settings.EmailAliasViewModel
import dev.akkraizen.mnema.presentation.settings.RotationPolicyViewModel
import dev.akkraizen.mnema.presentation.settings.TravelModeViewModel
import dev.akkraizen.mnema.presentation.settings.SshAgentViewModel
import dev.akkraizen.mnema.presentation.settings.UpdateViewModel
import dev.akkraizen.mnema.core.update.Updates
import dev.akkraizen.mnema.core.ssh.SshAgent
import dev.akkraizen.mnema.core.ssh.SshAgentEndpoint
import dev.akkraizen.mnema.core.ssh.SshAgentSettings
import dev.akkraizen.mnema.core.ssh.SshApprovals
import dev.akkraizen.mnema.core.rotation.EmailAliasGateway
import dev.akkraizen.mnema.core.rotation.EmailAliases
import dev.akkraizen.mnema.core.rotation.AccountBreachMonitor
import dev.akkraizen.mnema.infra.emailaliases.KtorEmailAliasGateway
import dev.akkraizen.mnema.core.browser.SettingsBrowserClientStore
import dev.akkraizen.mnema.core.browser.BrowserExtensionInstaller
import dev.akkraizen.mnema.core.browser.BrowserService
import dev.akkraizen.mnema.core.browser.PasskeyApprovals
import dev.akkraizen.mnema.core.browser.BrowserThemeSource
import dev.akkraizen.mnema.presentation.items.TrashViewModel
import dev.akkraizen.mnema.presentation.items.AttachmentViewModel
import dev.akkraizen.mnema.presentation.transfer.BackupsViewModel
import dev.akkraizen.mnema.presentation.transfer.TransferViewModel
import dev.akkraizen.mnema.infra.importers.MnemaImporter
import dev.akkraizen.mnema.core.vault.ItemImporter
import dev.akkraizen.mnema.presentation.rotation.TelegramViewModel
import dev.akkraizen.mnema.presentation.rotation.WorkflowsViewModel
import dev.akkraizen.mnema.presentation.rotation.ExpiryViewModel
import dev.akkraizen.mnema.core.rotation.AccountDeletionEngine
import dev.akkraizen.mnema.core.rotation.PasswordRotationPolicies
import dev.akkraizen.mnema.core.rotation.TravelMode
import dev.akkraizen.mnema.core.rotation.TravelSync
import dev.akkraizen.mnema.core.rotation.WorkflowDocuments
import dev.akkraizen.mnema.core.rotation.TelegramGateway
import dev.akkraizen.mnema.core.rotation.TelegramAccounts
import dev.akkraizen.mnema.core.rotation.CompromisePlaybook
import dev.akkraizen.mnema.core.rotation.PasswordChangeEngine
import dev.akkraizen.mnema.core.rotation.TelegramNumbers
import dev.akkraizen.mnema.core.rotation.ReminderSync
import dev.akkraizen.mnema.core.rotation.ReminderScheduler
import dev.akkraizen.mnema.presentation.sync.SyncViewModel
import dev.akkraizen.mnema.infra.sync.client.KtorSyncGateway
import dev.akkraizen.mnema.infra.database.DatabaseSyncStore
import dev.akkraizen.mnema.core.sync.SyncStore
import dev.akkraizen.mnema.core.sync.SyncGateway
import dev.akkraizen.mnema.core.sync.SyncEngine
import dev.akkraizen.mnema.core.common.DispatcherProvider
import dev.akkraizen.mnema.core.generator.PassphraseGenerator
import dev.akkraizen.mnema.core.graph.GraphStorage
import dev.akkraizen.mnema.core.graph.audit.BreachCheck
import dev.akkraizen.mnema.core.graph.audit.BreachedAccounts
import dev.akkraizen.mnema.core.graph.audit.PwnedPasswordsRange
import dev.akkraizen.mnema.core.generator.PasswordGenerator
import dev.akkraizen.mnema.core.generator.TotpGenerator
import dev.akkraizen.mnema.core.vault.AppearanceSettings
import dev.akkraizen.mnema.core.vault.ScheduledBackups
import dev.akkraizen.mnema.core.vault.Attachments
import dev.akkraizen.mnema.core.vault.TraySettings
import dev.akkraizen.mnema.core.vault.AutoLockSettings
import dev.akkraizen.mnema.core.vault.SecretClipboard
import dev.akkraizen.mnema.core.vault.SettingsStore
import dev.akkraizen.mnema.core.vault.VaultSession
import dev.akkraizen.mnema.core.vault.VaultStore
import dev.akkraizen.mnema.infra.breachcheck.KtorBreachedAccounts
import dev.akkraizen.mnema.infra.breachcheck.KtorPwnedPasswordsRange
import dev.akkraizen.mnema.infra.database.DatabaseSettingsStore
import dev.akkraizen.mnema.presentation.audit.AuditViewModel
import dev.akkraizen.mnema.presentation.graph.GraphViewModel
import io.ktor.client.HttpClient
import dev.akkraizen.mnema.infra.database.DatabaseVaultStore
import dev.akkraizen.mnema.presentation.editor.EditorViewModel
import dev.akkraizen.mnema.presentation.editor.GeneratorViewModel
import dev.akkraizen.mnema.presentation.items.ItemsViewModel
import dev.akkraizen.mnema.presentation.settings.AppearanceViewModel
import dev.akkraizen.mnema.presentation.settings.SetupViewModel
import dev.akkraizen.mnema.presentation.settings.TrayViewModel
import dev.akkraizen.mnema.presentation.settings.SettingsViewModel
import dev.akkraizen.mnema.presentation.unlock.UnlockViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.SupervisorJob
import org.koin.core.module.Module
import org.koin.core.module.dsl.viewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.core.qualifier.named
import org.koin.dsl.module

val APP_SCOPE = named("appScope")

val vaultModule = module {
    single<CoroutineScope>(APP_SCOPE) { CoroutineScope(SupervisorJob() + Dispatchers.Default) }
    single { DispatcherProvider.withStorage(Dispatchers.IO) }
    single<VaultStore> { DatabaseVaultStore(get(), get<DispatcherProvider>().storage) }
    single { VaultSession(get(), get(), get(), get(), get(APP_SCOPE), deviceKeyStore = getOrNull()) }
    single { SecretClipboard(get(), get(APP_SCOPE)) }
    single<SettingsStore> { DatabaseSettingsStore(get(), get<DispatcherProvider>().storage) }
    single { AutoLockSettings(get()) }
    single { AppearanceSettings(get()) }
    single { TraySettings(get()) }
    single { ScheduledBackups(get(), get(), get(), get(), attachments = get()) }
    single { PasswordGenerator(get()) }
    single { PassphraseGenerator(get()) }
    single { TotpGenerator(get()) }
    single { HttpClient() }
    single<PwnedPasswordsRange> { KtorPwnedPasswordsRange(get()) }
    single { BreachCheck(get(), get()) }
    single<BreachedAccounts> { KtorBreachedAccounts(get()) }
    single<GraphStorage> { VaultGraphStorage(get()) }
    single { DatabaseSyncStore(get(), get<DispatcherProvider>().storage) }
    single<SyncStore> { get<DatabaseSyncStore>() }
    single<SyncGateway> { KtorSyncGateway(get()) }
    single { SyncEngine(get(), get(), get(), get(), get(), get(), get(), get()) }
    single<WorkflowDocuments> { VaultWorkflowDocuments(get(), get()) }
    single<TelegramGateway> { platformTelegramGateway() }
    single { TelegramAccounts(get(), get(), get()) }
    single { TelegramNumbers(get(), get(), get(), get()) }
    single { PasswordChangeEngine(get(), get(), get()) }
    single { CompromisePlaybook(get(), get(), get(), get()) }
    single { AccountDeletionEngine(get(), get(), get(), get()) }
    single { PasswordRotationPolicies(get()) }
    single<TravelSync> { SyncTravelSync(get()) }
    single { TravelMode(get(), get(), get(), get(), get(), get()) }
    single<ReminderScheduler> { SyncReminderScheduler(get()) }
    single { ReminderSync(get(), get(), get(), get(), get()) }
    single<ItemImporter> { MnemaImporter() }
    single<EmailAliasGateway> { KtorEmailAliasGateway(get()) }
    single { EmailAliases(get(), get()) }
    single { AccountBreachMonitor(get(), get()) }
    single { SshApprovals() }
    single { SshAgentSettings(get()) }
    single { SshAgent(get(), get(), get()) }
    single { Attachments(get(), get(), get(), get(), SyncAttachmentRemote(get())) }
    single { PasskeyApprovals() }
    single { BrowserService(get(), SettingsBrowserClientStore(get()), get(), get(), get(), get(), getOrNull() ?: BrowserThemeSource.NONE) }
}

val viewModelModule = module {
    viewModelOf(::UnlockViewModel)
    viewModelOf(::ItemsViewModel)
    viewModelOf(::EditorViewModel)
    viewModelOf(::GeneratorViewModel)
    viewModelOf(::SettingsViewModel)
    viewModelOf(::AppearanceViewModel)
    viewModelOf(::SetupViewModel)
    viewModelOf(::TrayViewModel)
    viewModelOf(::GraphViewModel)
    viewModelOf(::SyncViewModel)
    viewModelOf(::ExpiryViewModel)
    viewModelOf(::TelegramViewModel)
    viewModelOf(::WorkflowsViewModel)
    viewModelOf(::TransferViewModel)
    viewModelOf(::BackupsViewModel)
    viewModelOf(::TrashViewModel)
    viewModelOf(::AttachmentViewModel)
    viewModel { BrowserViewModel(get(), getOrNull() ?: BrowserExtensionInstaller.NONE) }
    viewModelOf(::EmailAliasViewModel)
    viewModelOf(::RotationPolicyViewModel)
    viewModelOf(::TravelModeViewModel)
    viewModel { SshAgentViewModel(get(), get(), get(), get(), getOrNull() ?: SshAgentEndpoint.NONE) }
    viewModel { UpdateViewModel(getOrNull() ?: Updates.NONE) }
    viewModel { AuditViewModel(get(), get(), get(), get(), get(), get(), get()) }
}

fun mnemaModules(platform: Module): List<Module> = listOf(platform, vaultModule, viewModelModule)
