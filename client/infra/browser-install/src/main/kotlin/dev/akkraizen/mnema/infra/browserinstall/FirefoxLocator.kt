package dev.akkraizen.mnema.infra.browserinstall

import dev.akkraizen.mnema.core.browser.FirefoxEdition
import dev.akkraizen.mnema.core.browser.FirefoxInstallation
import java.nio.file.Files
import java.nio.file.Path

class FirefoxLocator(
    private val registry: WindowsRegistry,
    private val knownLocations: List<FirefoxInstallation> = emptyList(),
    private val exists: (Path) -> Boolean = Files::isRegularFile,
) {
    fun locate(): List<FirefoxInstallation> {
        val found = registered() + appPaths() + knownLocations
        return found
            .filter { exists(Path.of(it.executable)) }
            .distinctBy { it.executable.lowercase() }
            .sortedBy { it.edition.ordinal }
    }

    private fun appPaths(): List<FirefoxInstallation> = RegistryHive.entries.mapNotNull { hive ->
        registry.readString(hive, ZEN_APP_PATH)?.trim('"')?.let { FirefoxInstallation(FirefoxEdition.ZEN, it) }
    }

    private fun registered(): List<FirefoxInstallation> = RegistryHive.entries.flatMap { hive ->
        VENDOR_KEYS.flatMap { base ->
            registry.subkeys(hive, base).flatMap { product -> installations(hive, "$base\\$product", product) }
        }
    }

    private fun installations(hive: RegistryHive, productKey: String, product: String): List<FirefoxInstallation> =
        registry.subkeys(hive, productKey).mapNotNull { version ->
            val edition = editionOf(product, version) ?: return@mapNotNull null
            val executable = registry.readString(hive, "$productKey\\$version\\Main", PATH_TO_EXE) ?: return@mapNotNull null
            FirefoxInstallation(edition, executable)
        }

    internal fun editionOf(product: String, version: String): FirefoxEdition? {
        val name = product.lowercase()
        return when {
            "zen" in name || "twilight" in name -> FirefoxEdition.ZEN
            "developer edition" in name -> FirefoxEdition.DEVELOPER
            "nightly" in name -> FirefoxEdition.NIGHTLY
            name == "mozilla firefox esr" -> FirefoxEdition.ESR
            name == "mozilla firefox" -> if ("esr" in version.lowercase()) FirefoxEdition.ESR else FirefoxEdition.RELEASE
            else -> null
        }
    }

    companion object {
        private const val PATH_TO_EXE = "PathToExe"
        private const val ZEN_APP_PATH = "SOFTWARE\\Microsoft\\Windows\\CurrentVersion\\App Paths\\zen.exe"
        private val VENDOR_KEYS = listOf(
            "SOFTWARE\\Mozilla",
            "SOFTWARE\\WOW6432Node\\Mozilla",
            "SOFTWARE\\Zen OSS Team",
            "SOFTWARE\\zen",
        )

        fun knownLocations(programDirectories: List<Path>): List<FirefoxInstallation> = programDirectories.flatMap { root ->
            listOf(
                FirefoxInstallation(FirefoxEdition.DEVELOPER, windowsPath(root, "Firefox Developer Edition", "firefox.exe")),
                FirefoxInstallation(FirefoxEdition.NIGHTLY, windowsPath(root, "Firefox Nightly", "firefox.exe")),
                FirefoxInstallation(FirefoxEdition.ZEN, windowsPath(root, "Zen Browser", "zen.exe")),
                FirefoxInstallation(FirefoxEdition.ZEN, windowsPath(root, "Zen Twilight", "zen.exe")),
                FirefoxInstallation(FirefoxEdition.RELEASE, windowsPath(root, "Mozilla Firefox", "firefox.exe")),
            )
        }

        private fun windowsPath(root: Path, vararg names: String): String =
            (listOf(root.toString().trimEnd('\\', '/')) + names).joinToString("\\")
    }
}
