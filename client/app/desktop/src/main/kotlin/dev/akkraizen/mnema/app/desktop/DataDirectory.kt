package dev.akkraizen.mnema.app.desktop

import java.io.File

internal object DataDirectory {
    private const val OVERRIDE_VARIABLE = "MNEMA_DATA_DIR"

    fun resolve(): File {
        System.getenv(OVERRIDE_VARIABLE)?.takeIf { it.isNotBlank() }?.let { return File(it) }
        val home = File(System.getProperty("user.home"))
        return when {
            HostOs.isWindows -> File(System.getenv("APPDATA") ?: home.resolve("AppData/Roaming").path, "Mnema")
            HostOs.isMac -> home.resolve("Library/Application Support/Mnema")
            else -> File(System.getenv("XDG_DATA_HOME") ?: home.resolve(".local/share").path, "mnema")
        }
    }
}
