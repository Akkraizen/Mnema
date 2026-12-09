package dev.akkraizen.mnema.core.update

import dev.akkraizen.mnema.core.testing.SingleDispatcherProvider
import dev.akkraizen.mnema.infra.crypto.sodium.SodiumCrypto
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class UpdateServiceTest {
    private val crypto = runBlocking { SodiumCrypto.initialize() }
    private val verifier = ReleaseVerifier(crypto, assertNotNull(ReleaseSigner.parseAllowedSigners(ReleaseFixtures.ALLOWED_SIGNERS)))
    private val installerName = "Mnema-windows-0.2.0.exe"
    private val staging = InMemoryUpdateStaging()
    private val installer = RecordingInstaller()
    private var trusted = true
    private val feed = FakeReleaseFeed(
        mapOf(
            UpdateService.CHECKSUMS to ReleaseFixtures.CHECKSUMS,
            UpdateService.SIGNATURE to ReleaseFixtures.SIGNATURE_SHA512.encodeToByteArray(),
            installerName to ReleaseFixtures.INSTALLER.encodeToByteArray(),
        ),
    )

    private fun TestScope.service(current: String) = UpdateService(
        assertNotNull(AppVersion.parse(current)),
        verifier,
        feed,
        staging,
        installer,
        InstallerTrust { trusted },
        crypto,
        SingleDispatcherProvider(StandardTestDispatcher(testScheduler)),
    )

    @Test
    fun `a newer signed release is downloaded, verified and installed with a restart`() = runTest {
        val service = service("0.1.0")
        service.check()
        assertEquals(UpdateState.Ready("0.2.0"), service.state.value)
        assertEquals(setOf(installerName), staging.files.keys)

        assertTrue(service.installNow())
        assertEquals(listOf(installerName to true), installer.started)
        assertEquals(1, installer.quit)
    }

    @Test
    fun `an update left uninstalled is applied on exit without a restart and is not downloaded twice`() = runTest {
        val service = service("0.1.0")
        service.check()
        service.check()
        assertEquals(1, feed.downloads)
        assertTrue(service.installOnExit())
        assertEquals(listOf(installerName to false), installer.started)
        assertEquals(0, installer.quit)
    }

    @Test
    fun `the current version is up to date and stale downloads are removed`() = runTest {
        staging.files["Mnema-windows-0.1.9.exe"] = byteArrayOf(1)
        val service = service("0.2.0")
        service.check()
        assertEquals(UpdateState.UpToDate("0.2.0"), service.state.value)
        assertTrue(staging.files.isEmpty())
        assertFalse(service.installOnExit())
        assertTrue(installer.started.isEmpty())
    }

    @Test
    fun `a bad signature, a tampered installer and a missing installer are refused`() = runTest {
        feed.files = feed.files + (UpdateService.SIGNATURE to ReleaseFixtures.SIGNATURE_OTHER_NAMESPACE.encodeToByteArray())
        val unsigned = service("0.1.0")
        unsigned.check()
        assertEquals(UpdateState.Failed(UpdateFailure.BAD_SIGNATURE), unsigned.state.value)
        assertEquals(0, feed.downloads)

        feed.files = feed.files + (UpdateService.SIGNATURE to ReleaseFixtures.SIGNATURE_SHA512.encodeToByteArray()) + (installerName to "evil".encodeToByteArray())
        val tampered = service("0.1.0")
        tampered.check()
        assertEquals(UpdateState.Failed(UpdateFailure.BAD_CHECKSUM), tampered.state.value)
        assertTrue(staging.files.isEmpty())
        assertFalse(tampered.installNow())

        feed.files = feed.files - installerName
        val missing = service("0.1.0")
        missing.check()
        assertEquals(UpdateState.Failed(UpdateFailure.NETWORK), missing.state.value)
        assertTrue(installer.started.isEmpty())
    }

    @Test
    fun `a staged installer changed on disk is not started`() = runTest {
        val service = service("0.1.0")
        service.check()
        staging.files[installerName] = "swapped".encodeToByteArray()
        assertFalse(service.installNow())
        assertEquals(UpdateState.Failed(UpdateFailure.BAD_CHECKSUM), service.state.value)
        assertTrue(installer.started.isEmpty())
        assertEquals(0, installer.quit)
    }

    @Test
    fun `an installer from another publisher is neither kept nor started`() = runTest {
        trusted = false
        val service = service("0.1.0")
        service.check()
        assertEquals(UpdateState.Failed(UpdateFailure.UNTRUSTED_PUBLISHER), service.state.value)
        assertTrue(staging.files.isEmpty())
        assertFalse(service.installOnExit())
        assertTrue(installer.started.isEmpty())
    }

    @Test
    fun `a staged installer whose publisher no longer matches is removed instead of started`() = runTest {
        val service = service("0.1.0")
        service.check()
        trusted = false
        assertFalse(service.installNow())
        assertEquals(UpdateState.Failed(UpdateFailure.UNTRUSTED_PUBLISHER), service.state.value)
        assertTrue(staging.files.isEmpty())
        assertTrue(installer.started.isEmpty())
        assertEquals(0, installer.quit)
    }

    @Test
    fun `going offline after a download keeps the update ready`() = runTest {
        val service = service("0.1.0")
        service.check()
        feed.offline = true
        service.check()
        assertEquals(UpdateState.Ready("0.2.0"), service.state.value)
        assertTrue(service.installOnExit())
    }
}
