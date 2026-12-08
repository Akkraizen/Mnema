package dev.akkraizen.mnema.app.desktop

import dev.akkraizen.mnema.core.common.DispatcherProvider
import dev.akkraizen.mnema.core.crypto.Crypto
import dev.akkraizen.mnema.core.update.AppVersion
import dev.akkraizen.mnema.core.update.ReleaseSigner
import dev.akkraizen.mnema.core.update.ReleaseVerifier
import dev.akkraizen.mnema.core.update.UpdateService
import dev.akkraizen.mnema.core.update.Updates
import dev.akkraizen.mnema.infra.desktopupdate.AuthenticodeInstallerTrust
import dev.akkraizen.mnema.infra.desktopupdate.FileUpdateStaging
import dev.akkraizen.mnema.infra.desktopupdate.GitHubReleaseFeed
import dev.akkraizen.mnema.infra.desktopupdate.InnoSetupUpdateInstaller
import io.ktor.client.HttpClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.nio.file.Files
import java.nio.file.Path
import java.util.Properties

internal object DesktopUpdates {
    private const val CONFIGURATION_RESOURCE = "/update/release.properties"
    private const val APP_PATH_PROPERTY = "jpackage.app-path"
    private const val APP_VERSION_PROPERTY = "jpackage.app-version"
    private const val UNINSTALLER = "unins000.exe"
    private const val FIRST_CHECK_DELAY_MILLIS = 60_000L
    private const val CHECK_INTERVAL_MILLIS = 6 * 60 * 60 * 1000L

    fun create(client: HttpClient, crypto: Crypto, dispatchers: DispatcherProvider, onQuit: () -> Unit): Updates {
        if (!HostOs.isWindows) return Updates.NONE
        val executable = System.getProperty(APP_PATH_PROPERTY)?.takeIf { it.isNotBlank() }?.let { Path.of(it) } ?: return Updates.NONE
        if (!Files.isRegularFile(executable.resolveSibling(UNINSTALLER))) return Updates.NONE
        val version = System.getProperty(APP_VERSION_PROPERTY)?.let(AppVersion::parse) ?: return Updates.NONE
        val configuration = configuration() ?: return Updates.NONE
        val repository = configuration.getProperty("repository")?.trim()?.takeIf(GitHubReleaseFeed::isRepository) ?: return Updates.NONE
        val signer = configuration.getProperty("signer")?.let(ReleaseSigner::parseAllowedSigners) ?: return Updates.NONE
        return UpdateService(
            current = version,
            verifier = ReleaseVerifier(crypto, signer),
            feed = GitHubReleaseFeed(client, repository),
            staging = FileUpdateStaging(LocalData.directory().resolve("updates")),
            installer = InnoSetupUpdateInstaller(onQuit),
            trust = AuthenticodeInstallerTrust(executable),
            crypto = crypto,
            dispatchers = dispatchers,
        )
    }

    fun startChecking(updates: Updates) {
        if (updates === Updates.NONE) return
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            delay(FIRST_CHECK_DELAY_MILLIS)
            while (isActive) {
                updates.check()
                delay(CHECK_INTERVAL_MILLIS)
            }
        }
    }

    private fun configuration(): Properties? {
        val stream = DesktopUpdates::class.java.getResourceAsStream(CONFIGURATION_RESOURCE) ?: return null
        return stream.use { input -> Properties().apply { load(input.reader(Charsets.UTF_8)) } }
    }
}
