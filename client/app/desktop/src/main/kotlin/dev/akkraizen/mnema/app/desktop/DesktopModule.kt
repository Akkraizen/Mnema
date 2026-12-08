package dev.akkraizen.mnema.app.desktop

import dev.akkraizen.mnema.app.shell.jvmPlatformModule
import dev.akkraizen.mnema.core.browser.BrowserExtensionInstaller
import dev.akkraizen.mnema.core.browser.BrowserThemeSource
import dev.akkraizen.mnema.core.vault.AppearanceSettings
import dev.akkraizen.mnema.core.vault.AttachmentStore
import dev.akkraizen.mnema.core.vault.BackupFolder
import dev.akkraizen.mnema.core.vault.Clipboard
import dev.akkraizen.mnema.core.vault.DeviceKeyStore
import dev.akkraizen.mnema.infra.clipboard.AwtClipboard
import dev.akkraizen.mnema.infra.database.FileAttachmentStore
import dev.akkraizen.mnema.infra.database.FileBackupFolder
import dev.akkraizen.mnema.infra.database.createJvmVaultDatabase
import dev.akkraizen.mnema.infra.keystore.windows.JnaWindowsHello
import dev.akkraizen.mnema.infra.keystore.windows.WindowsHelloKeyStore
import dev.akkraizen.mnema.ui.theme.BrowserThemes
import dev.akkraizen.mnema.core.update.Updates
import dev.akkraizen.mnema.core.vault.VaultSession
import kotlinx.coroutines.runBlocking
import org.koin.core.module.Module
import org.koin.dsl.module
import java.io.File
import kotlin.system.exitProcess

internal fun desktopModule(dataDirectory: File): Module = module {
    includes(jvmPlatformModule)
    single { createJvmVaultDatabase(File(dataDirectory, "vault.db")) }
    single<BackupFolder> { FileBackupFolder(File(dataDirectory, "backups")) }
    single<AttachmentStore> { FileAttachmentStore(File(dataDirectory, "attachments")) }
    single { SshAgentBridge.endpoint(dataDirectory) }
    single<Clipboard> { AwtClipboard() }
    single<BrowserThemeSource> { BrowserThemeSource { BrowserThemes.of(get<AppearanceSettings>().load()) } }
    single<Updates> {
        val session = get<VaultSession>()
        DesktopUpdates.create(get(), get(), get()) {
            runBlocking { session.lock() }
            exitProcess(0)
        }
    }
    if (HostOs.isWindows) {
        single<DeviceKeyStore> { WindowsHelloKeyStore(get(), JnaWindowsHello()) }
        single<BrowserExtensionInstaller> { BrowserExtensionSetup.installer(dataDirectory) }
    }
}
