package dev.akkraizen.mnema.app.desktop

import dev.akkraizen.mnema.core.browser.BrowserExtensionInstaller
import dev.akkraizen.mnema.infra.browserinstall.ExtensionBundle
import dev.akkraizen.mnema.infra.browserinstall.FirefoxLocator
import dev.akkraizen.mnema.infra.browserinstall.JnaWindowsRegistry
import dev.akkraizen.mnema.infra.browserinstall.NativeHostRegistration
import dev.akkraizen.mnema.infra.browserinstall.WindowsBrowserExtensionInstaller
import java.io.File
import java.nio.file.Path

internal object BrowserExtensionSetup {
    fun installer(dataDirectory: File): BrowserExtensionInstaller {
        val registry = JnaWindowsRegistry()
        val localData = LocalData.directory()
        val socket = File(dataDirectory, BrowserBridge.SOCKET_NAME)
        return WindowsBrowserExtensionInstaller(
            registration = NativeHostRegistration(registry, localData.resolve("browser-host"), BrowserHostLaunch.command(socket)),
            locator = FirefoxLocator(registry, FirefoxLocator.knownLocations(programDirectories())),
            bundle = ExtensionBundle { BrowserExtensionSetup::class.java.getResourceAsStream(ExtensionBundle.RESOURCE) },
            extensionDirectory = localData.resolve("browser-extension"),
        )
    }

    private fun programDirectories(): List<Path> {
        val system = listOf("ProgramFiles", "ProgramFiles(x86)", "ProgramW6432").mapNotNull { System.getenv(it) }.map { Path.of(it) }
        val user = System.getenv("LOCALAPPDATA")?.let { listOf(Path.of(it), Path.of(it, "Programs")) }.orEmpty()
        return (system + user).distinct()
    }
}
