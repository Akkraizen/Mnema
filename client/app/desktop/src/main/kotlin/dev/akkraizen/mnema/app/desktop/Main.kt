package dev.akkraizen.mnema.app.desktop

import dev.akkraizen.mnema.app.shell.DemoVault
import dev.akkraizen.mnema.app.shell.bootstrap
import dev.akkraizen.mnema.app.shell.mnemaModules
import dev.akkraizen.mnema.core.browser.BrowserService
import dev.akkraizen.mnema.core.ssh.SshAgent
import dev.akkraizen.mnema.core.ssh.SshAgentSettings
import dev.akkraizen.mnema.core.ssh.SshApprovals
import dev.akkraizen.mnema.core.update.Updates
import dev.akkraizen.mnema.core.vault.AppearanceSettings
import dev.akkraizen.mnema.core.vault.TraySettings
import dev.akkraizen.mnema.core.vault.VaultSession
import androidx.compose.ui.window.application
import kotlinx.coroutines.runBlocking
import org.koin.core.Koin
import org.koin.core.context.startKoin
import java.io.File

fun main(args: Array<String>) {
    val dataDirectory = DataDirectory.resolve()
    if (BrowserHostLaunch.isRequested(args)) return BrowserHostLaunch.run(File(dataDirectory, BrowserBridge.SOCKET_NAME))
    val koin = startKoin { modules(mnemaModules(desktopModule(dataDirectory))) }.koin
    koin.bootstrap()
    val app = desktopDependencies(koin, demo = System.getenv(DEMO_VARIABLE) == "true")
    prepare(app)
    startBackgroundServices(koin, dataDirectory)
    application { MnemaDesktop(app) }
}

private fun desktopDependencies(koin: Koin, demo: Boolean) = DesktopDependencies(
    session = koin.get<VaultSession>(),
    browser = koin.get<BrowserService>(),
    sshApprovals = koin.get<SshApprovals>(),
    traySettings = koin.get<TraySettings>(),
    appearanceSettings = koin.get<AppearanceSettings>(),
    updates = koin.get<Updates>(),
    demo = demo,
)

private fun prepare(app: DesktopDependencies) = runBlocking {
    if (app.demo) DemoVault.seedIfAbsent(app.session, System.currentTimeMillis())
    app.traySettings.load()
    app.appearanceSettings.load()
}

private fun startBackgroundServices(koin: Koin, dataDirectory: File) {
    BrowserBridge.start(koin.get<BrowserService>(), File(dataDirectory, BrowserBridge.SOCKET_NAME))
    SshAgentBridge.start(koin.get<SshAgent>(), koin.get<SshAgentSettings>(), dataDirectory)
    DesktopUpdates.startChecking(koin.get<Updates>())
}

private const val DEMO_VARIABLE = "MNEMA_DEMO"
