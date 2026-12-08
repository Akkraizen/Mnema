package dev.akkraizen.mnema.infra.desktopupdate

import java.nio.file.Path

fun interface AuthenticodeReader {
    fun validThumbprint(file: Path): String?
}
