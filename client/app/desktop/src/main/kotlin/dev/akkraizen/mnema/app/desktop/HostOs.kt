package dev.akkraizen.mnema.app.desktop

internal object HostOs {
    private val name: String = System.getProperty("os.name").orEmpty().lowercase()

    val isWindows: Boolean = name.startsWith("windows")

    val isMac: Boolean = name.startsWith("mac")
}
