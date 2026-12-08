package dev.akkraizen.mnema.infra.browserinstall

import dev.akkraizen.mnema.core.browser.BrowserExtensionInstaller
import dev.akkraizen.mnema.core.browser.ExtensionInstallException
import dev.akkraizen.mnema.core.browser.ExtensionInstallFailure
import dev.akkraizen.mnema.core.browser.ExtensionSetup
import dev.akkraizen.mnema.core.browser.FirefoxInstallation
import dev.akkraizen.mnema.core.browser.HostRegistration
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.nio.file.Path

class WindowsBrowserExtensionInstaller(
    private val registration: NativeHostRegistration,
    private val locator: FirefoxLocator,
    private val bundle: ExtensionBundle,
    private val extensionDirectory: Path,
    private val starter: ProcessStarter = ProcessStarter.SYSTEM,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
) : BrowserExtensionInstaller {
    override suspend fun setup(): ExtensionSetup = withContext(dispatcher) {
        ExtensionSetup(supported = true, bundledVersion = bundle.version, host = registration.status(), firefoxes = locator.locate(), signed = bundle.signed)
    }

    override suspend fun registerHost() = withContext(dispatcher) { registration.register() }

    override suspend fun removeHost() = withContext(dispatcher) { registration.remove() }

    override suspend fun installIn(firefox: FirefoxInstallation) = withContext(dispatcher) {
        if (!firefox.edition.acceptsUnsigned && !bundle.signed) throw ExtensionInstallException(ExtensionInstallFailure.FIREFOX_NOT_SUPPORTED)
        if (firefox !in locator.locate()) throw ExtensionInstallException(ExtensionInstallFailure.FIREFOX_NOT_STARTED)
        if (bundle.version == null) throw ExtensionInstallException(ExtensionInstallFailure.NOT_BUNDLED)
        if (registration.status() != HostRegistration.CURRENT) registration.register()
        val xpi = bundle.copyTo(extensionDirectory)
        try {
            starter.start(listOf(firefox.executable, xpi.toString()))
        } catch (error: IOException) {
            throw ExtensionInstallException(ExtensionInstallFailure.FIREFOX_NOT_STARTED, error)
        } catch (error: SecurityException) {
            throw ExtensionInstallException(ExtensionInstallFailure.FIREFOX_NOT_STARTED, error)
        }
    }
}
