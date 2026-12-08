package dev.akkraizen.mnema.infra.browserinstall

import dev.akkraizen.mnema.core.browser.ExtensionInstallException
import dev.akkraizen.mnema.core.browser.ExtensionInstallFailure
import dev.akkraizen.mnema.core.browser.FirefoxEdition
import dev.akkraizen.mnema.core.browser.FirefoxInstallation
import dev.akkraizen.mnema.core.browser.HostRegistration
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.file.Files
import java.nio.file.Path
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

class WindowsBrowserExtensionInstallerTest {
    private val root = createTempDirectory("mnema-install")
    private val registry = FakeRegistry()
    private val developer = FirefoxInstallation(FirefoxEdition.DEVELOPER, "C:\\Dev\\firefox.exe")
    private val release = FirefoxInstallation(FirefoxEdition.RELEASE, "C:\\Firefox\\firefox.exe")
    private val started = mutableListOf<List<String>>()

    private val zen = FirefoxInstallation(FirefoxEdition.ZEN, "C:\\Zen Browser\\zen.exe")

    private fun xpi(manifest: String, signature: String? = null): ByteArray = ByteArrayOutputStream().also { bytes ->
        ZipOutputStream(bytes).use { zip ->
            zip.putNextEntry(ZipEntry("background.js"))
            zip.write("void 0;".toByteArray())
            zip.putNextEntry(ZipEntry("manifest.json"))
            zip.write(manifest.toByteArray())
            if (signature != null) {
                zip.putNextEntry(ZipEntry(signature))
                zip.write(byteArrayOf(1, 2, 3))
            }
        }
    }.toByteArray()

    private fun installer(bundle: ExtensionBundle, dispatcher: kotlinx.coroutines.CoroutineDispatcher) = WindowsBrowserExtensionInstaller(
        registration = NativeHostRegistration(registry, root.resolve("host"), HostCommand.Executable(Path.of("C:\\Mnema\\Mnema.exe"))),
        locator = FirefoxLocator(registry, listOf(zen, developer, release), exists = { true }),
        bundle = bundle,
        extensionDirectory = root.resolve("extension"),
        starter = { started += it },
        dispatcher = dispatcher,
    )

    @Test
    fun `installing registers the host, copies the package and opens it in Firefox`() = runTest {
        val bytes = xpi("""{"manifest_version": 3, "version": "1.4.0"}""")
        val installer = installer(ExtensionBundle { ByteArrayInputStream(bytes) }, StandardTestDispatcher(testScheduler))
        val before = installer.setup()
        assertEquals("1.4.0", before.bundledVersion)
        assertEquals(HostRegistration.MISSING, before.host)
        assertEquals(listOf(developer), before.installableFirefoxes)

        installer.installIn(developer)

        val xpi = root.resolve("extension").resolve("mnema-1.4.0.xpi")
        assertEquals(listOf(listOf(developer.executable, xpi.toString())), started)
        assertTrue(Files.readAllBytes(xpi).contentEquals(bytes))
        assertEquals(HostRegistration.CURRENT, installer.setup().host)
    }

    @Test
    fun `a Firefox that requires signatures, an unknown Firefox and a missing package are refused`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val installer = installer(ExtensionBundle { ByteArrayInputStream(xpi("""{"version": "1.0"}""")) }, dispatcher)
        assertEquals(ExtensionInstallFailure.FIREFOX_NOT_SUPPORTED, assertFailsWith<ExtensionInstallException> { installer.installIn(release) }.failure)
        val stranger = FirefoxInstallation(FirefoxEdition.DEVELOPER, "C:\\Temp\\evil.exe")
        assertEquals(ExtensionInstallFailure.FIREFOX_NOT_STARTED, assertFailsWith<ExtensionInstallException> { installer.installIn(stranger) }.failure)

        val empty = installer(ExtensionBundle { null }, dispatcher)
        assertNull(empty.setup().bundledVersion)
        assertEquals(ExtensionInstallFailure.NOT_BUNDLED, assertFailsWith<ExtensionInstallException> { empty.installIn(developer) }.failure)
        assertTrue(started.isEmpty())
    }

    @Test
    fun `a package signed by Mozilla installs into Zen and ordinary Firefox`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val signed = installer(ExtensionBundle { ByteArrayInputStream(xpi("""{"version": "0.2.0"}""", "META-INF/mozilla.rsa")) }, dispatcher)
        val setup = signed.setup()
        assertTrue(setup.signed)
        assertEquals(listOf(zen, developer, release), setup.installableFirefoxes)

        signed.installIn(zen)
        signed.installIn(release)

        assertEquals(listOf(zen.executable, release.executable), started.map { it.first() })
    }

    @Test
    fun `a signature file outside META-INF or without a manifest does not count`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val misplaced = installer(ExtensionBundle { ByteArrayInputStream(xpi("""{"version": "0.2.0"}""", "mozilla.rsa")) }, dispatcher)
        assertEquals(false, misplaced.setup().signed)
        val cose = installer(ExtensionBundle { ByteArrayInputStream(xpi("""{"version": "0.2.0"}""", "META-INF/cose.sig")) }, dispatcher)
        assertEquals(true, cose.setup().signed)
        val broken = installer(ExtensionBundle { ByteArrayInputStream(xpi("""{"name": "no version"}""", "META-INF/mozilla.rsa")) }, dispatcher)
        assertEquals(false, broken.setup().signed)
        assertEquals(ExtensionInstallFailure.NOT_BUNDLED, assertFailsWith<ExtensionInstallException> { broken.installIn(developer) }.failure)
        assertEquals(ExtensionInstallFailure.FIREFOX_NOT_SUPPORTED, assertFailsWith<ExtensionInstallException> { broken.installIn(zen) }.failure)
    }

    @Test
    fun `a newer package replaces the old copy`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        installer(ExtensionBundle { ByteArrayInputStream(xpi("""{"version": "1.0"}""")) }, dispatcher).installIn(developer)
        installer(ExtensionBundle { ByteArrayInputStream(xpi("""{"version": "1.1"}""")) }, dispatcher).installIn(developer)
        val files = Files.list(root.resolve("extension")).use { it.map { path -> path.fileName.toString() }.toList() }
        assertEquals(listOf("mnema-1.1.xpi"), files)
    }
}
