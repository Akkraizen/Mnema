package dev.akkraizen.mnema.app.desktop

import dev.akkraizen.mnema.core.browser.BrowserService
import dev.akkraizen.mnema.core.ssh.SshApprovals
import dev.akkraizen.mnema.core.update.Updates
import dev.akkraizen.mnema.core.vault.AppearanceSettings
import dev.akkraizen.mnema.core.vault.TraySettings
import dev.akkraizen.mnema.core.vault.VaultSession

internal class DesktopDependencies(
    val session: VaultSession,
    val browser: BrowserService,
    val sshApprovals: SshApprovals,
    val traySettings: TraySettings,
    val appearanceSettings: AppearanceSettings,
    val updates: Updates,
    val demo: Boolean,
)
