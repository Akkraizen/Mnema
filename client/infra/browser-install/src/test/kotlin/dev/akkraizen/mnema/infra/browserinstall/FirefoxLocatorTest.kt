package dev.akkraizen.mnema.infra.browserinstall

import dev.akkraizen.mnema.core.browser.FirefoxEdition
import dev.akkraizen.mnema.core.browser.FirefoxInstallation
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals

class FirefoxLocatorTest {
    private val registry = FakeRegistry()

    private fun installed(hive: RegistryHive, product: String, version: String, executable: String) =
        registry.put(hive, "SOFTWARE\\Mozilla\\$product\\$version\\Main", "PathToExe", executable)

    @Test
    fun `editions come from the product names Firefox registers`() {
        installed(RegistryHive.LOCAL_MACHINE, "Mozilla Firefox", "133.0 (x64 en-US)", "C:\\Firefox\\firefox.exe")
        installed(RegistryHive.LOCAL_MACHINE, "Firefox Developer Edition", "134.0b5 (x64 en-US)", "C:\\Dev\\firefox.exe")
        installed(RegistryHive.CURRENT_USER, "Nightly", "135.0a1 (x64 en-US)", "C:\\Nightly\\firefox.exe")
        registry.put(RegistryHive.LOCAL_MACHINE, "SOFTWARE\\WOW6432Node\\Mozilla\\Mozilla Firefox\\128.5.0esr (x86 en-US)\\Main", "PathToExe", "C:\\Esr\\firefox.exe")
        installed(RegistryHive.LOCAL_MACHINE, "Mozilla Thunderbird", "128.0 (x64 en-US)", "C:\\Thunderbird\\thunderbird.exe")

        val found = FirefoxLocator(registry, exists = { true }).locate()

        assertEquals(
            listOf(
                FirefoxInstallation(FirefoxEdition.DEVELOPER, "C:\\Dev\\firefox.exe"),
                FirefoxInstallation(FirefoxEdition.NIGHTLY, "C:\\Nightly\\firefox.exe"),
                FirefoxInstallation(FirefoxEdition.ESR, "C:\\Esr\\firefox.exe"),
                FirefoxInstallation(FirefoxEdition.RELEASE, "C:\\Firefox\\firefox.exe"),
            ),
            found,
        )
    }

    @Test
    fun `missing executables are dropped and known folders fill the gaps without duplicates`() {
        installed(RegistryHive.LOCAL_MACHINE, "Firefox Developer Edition", "134.0b5 (x64 en-US)", "C:\\Program Files\\Firefox Developer Edition\\firefox.exe")
        installed(RegistryHive.LOCAL_MACHINE, "Nightly", "135.0a1 (x64 en-US)", "C:\\Removed\\firefox.exe")
        val known = FirefoxLocator.knownLocations(listOf(Path.of("C:\\Program Files")))
        val existing = setOf(
            Path.of("C:\\Program Files\\Firefox Developer Edition\\firefox.exe"),
            Path.of("C:\\Program Files\\Firefox Nightly\\firefox.exe"),
        )

        val found = FirefoxLocator(registry, known) { it in existing }.locate()

        assertEquals(
            listOf(
                FirefoxInstallation(FirefoxEdition.DEVELOPER, "C:\\Program Files\\Firefox Developer Edition\\firefox.exe"),
                FirefoxInstallation(FirefoxEdition.NIGHTLY, "C:\\Program Files\\Firefox Nightly\\firefox.exe"),
            ),
            found,
        )
    }

    @Test
    fun `Zen is found through App Paths, its own registry keys and its install folders, and comes first`() {
        installed(RegistryHive.LOCAL_MACHINE, "Mozilla Firefox", "133.0 (x64 en-US)", "C:\\Firefox\\firefox.exe")
        registry.put(RegistryHive.CURRENT_USER, "SOFTWARE\\Microsoft\\Windows\\CurrentVersion\\App Paths\\zen.exe", WindowsRegistry.DEFAULT_VALUE, "\"C:\\Users\\owner\\AppData\\Local\\Zen Browser\\zen.exe\"")
        registry.put(RegistryHive.LOCAL_MACHINE, "SOFTWARE\\Zen OSS Team\\Zen Twilight\\1.23t (x64 en-US)\\Main", "PathToExe", "C:\\Twilight\\zen.exe")
        val known = FirefoxLocator.knownLocations(listOf(Path.of("C:\\Program Files")))

        val found = FirefoxLocator(registry, known) { it != Path.of("C:\\Program Files\\Zen Twilight\\zen.exe") }.locate()

        assertEquals(
            listOf(
                FirefoxInstallation(FirefoxEdition.ZEN, "C:\\Twilight\\zen.exe"),
                FirefoxInstallation(FirefoxEdition.ZEN, "C:\\Users\\owner\\AppData\\Local\\Zen Browser\\zen.exe"),
                FirefoxInstallation(FirefoxEdition.ZEN, "C:\\Program Files\\Zen Browser\\zen.exe"),
            ),
            found.filter { it.edition == FirefoxEdition.ZEN },
        )
        assertEquals(FirefoxEdition.ZEN, found.first().edition)
        assertEquals(
            listOf("C:\\Firefox\\firefox.exe", "C:\\Program Files\\Mozilla Firefox\\firefox.exe"),
            found.filter { it.edition == FirefoxEdition.RELEASE }.map { it.executable },
        )
    }
}
