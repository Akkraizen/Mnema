package dev.akkraizen.mnema.app.desktop

import java.io.File
import java.nio.file.Path

internal object LocalData {
    fun directory(): Path =
        Path.of(System.getenv("LOCALAPPDATA") ?: File(System.getProperty("user.home"), "AppData/Local").path, "Mnema")
}
