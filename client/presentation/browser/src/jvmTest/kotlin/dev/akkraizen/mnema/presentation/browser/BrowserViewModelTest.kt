package dev.akkraizen.mnema.presentation.browser

import dev.akkraizen.mnema.core.browser.BrowserExtensionInstaller
import dev.akkraizen.mnema.core.browser.BrowserRequest
import dev.akkraizen.mnema.core.browser.BrowserResponse
import dev.akkraizen.mnema.core.browser.BrowserService
import dev.akkraizen.mnema.core.browser.ExtensionInstallException
import dev.akkraizen.mnema.core.browser.ExtensionInstallFailure
import dev.akkraizen.mnema.core.browser.ExtensionSetup
import dev.akkraizen.mnema.core.browser.FirefoxEdition
import dev.akkraizen.mnema.core.browser.FirefoxInstallation
import dev.akkraizen.mnema.core.browser.HostRegistration
import dev.akkraizen.mnema.core.browser.SettingsBrowserClientStore
import dev.akkraizen.mnema.core.common.SecretChars
import dev.akkraizen.mnema.core.generator.TotpGenerator
import dev.akkraizen.mnema.core.testing.FakeTimeProvider
import dev.akkraizen.mnema.core.testing.InMemorySettingsStore
import dev.akkraizen.mnema.core.testing.InMemoryVaultStore
import dev.akkraizen.mnema.core.testing.SingleDispatcherProvider
import dev.akkraizen.mnema.core.vault.VaultSession
import dev.akkraizen.mnema.infra.crypto.sodium.SodiumCrypto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull

class BrowserViewModelTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private val crypto = runBlocking { SodiumCrypto.initialize() }
    private val developer = FirefoxInstallation(FirefoxEdition.DEVELOPER, "C:\\Dev\\firefox.exe")

    private class FakeInstaller(var bundled: String?, val developer: FirefoxInstallation) : BrowserExtensionInstaller {
        var host = HostRegistration.MISSING
        var failure: ExtensionInstallFailure? = null
        val installed = mutableListOf<FirefoxInstallation>()

        override suspend fun setup() = ExtensionSetup(supported = true, bundledVersion = bundled, host = host, firefoxes = listOf(developer))

        override suspend fun registerHost() {
            failure?.let { throw ExtensionInstallException(it) }
            host = HostRegistration.CURRENT
        }

        override suspend fun removeHost() {
            host = HostRegistration.MISSING
        }

        override suspend fun installIn(firefox: FirefoxInstallation) {
            failure?.let { throw ExtensionInstallException(it) }
            host = HostRegistration.CURRENT
            installed += firefox
        }
    }

    @BeforeTest
    fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private suspend fun service(backgroundScope: kotlinx.coroutines.CoroutineScope): BrowserService {
        val time = FakeTimeProvider(nowMillis = 1_700_000_000_000)
        val session = VaultSession(InMemoryVaultStore(), crypto, SingleDispatcherProvider(dispatcher), time, backgroundScope)
        session.create(SecretChars.copyOf("master password".toCharArray()))
        return BrowserService(session, SettingsBrowserClientStore(InMemorySettingsStore()), crypto, TotpGenerator(crypto), time)
    }

    @Test
    fun `installing opens Firefox and a browser with an older extension is marked outdated`() = runTest(dispatcher) {
        val service = service(backgroundScope)
        val pending = assertIs<BrowserResponse.PairPending>(service.handle(BrowserRequest.Pair("Firefox")))
        service.approve(pending.requestId)
        val token = assertIs<BrowserResponse.PairApproved>(service.handle(BrowserRequest.PairStatus(pending.requestId))).token
        service.handle(BrowserRequest.Status(token, "0.1.0"))
        val installer = FakeInstaller(bundled = "0.2.0", developer = developer)
        val model = BrowserViewModel(service, installer)

        assertEquals(HostRegistration.MISSING, model.state.value.install.setup.host)
        assertEquals(setOf(model.state.value.clients.single().id), model.state.value.outdatedClientIds)

        model.onIntent(BrowserIntent.InstallIn(developer))

        assertEquals(listOf(developer), installer.installed)
        assertEquals(developer, model.state.value.install.openedIn)
        assertEquals(HostRegistration.CURRENT, model.state.value.install.setup.host)
        assertFalse(model.state.value.install.busy)

        service.handle(BrowserRequest.Status(token, "0.2.0"))
        assertEquals(emptySet(), model.state.value.outdatedClientIds)
    }

    @Test
    fun `a failed step is shown and can be dismissed`() = runTest(dispatcher) {
        val installer = FakeInstaller(bundled = "0.2.0", developer = developer).apply { failure = ExtensionInstallFailure.WRITE_FAILED }
        val model = BrowserViewModel(service(backgroundScope), installer)

        model.onIntent(BrowserIntent.RegisterHost)

        assertEquals(ExtensionInstallFailure.WRITE_FAILED, model.state.value.install.failure)
        assertNull(model.state.value.install.openedIn)
        model.onIntent(BrowserIntent.DismissInstallMessage)
        assertNull(model.state.value.install.failure)
    }

    @Test
    fun `without an installer the setup is unsupported`() = runTest(dispatcher) {
        val model = BrowserViewModel(service(backgroundScope))
        assertFalse(model.state.value.install.setup.supported)
    }
}
