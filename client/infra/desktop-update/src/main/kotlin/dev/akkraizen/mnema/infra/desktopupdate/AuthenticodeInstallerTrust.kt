package dev.akkraizen.mnema.infra.desktopupdate

import dev.akkraizen.mnema.core.update.InstallerTrust
import dev.akkraizen.mnema.core.update.UpdateFile
import java.nio.file.Path

class AuthenticodeInstallerTrust(
    private val runningExecutable: Path,
    private val reader: AuthenticodeReader = PowerShellAuthenticodeReader(),
) : InstallerTrust {
    override fun accepts(installer: UpdateFile): Boolean {
        val pinned = reader.validThumbprint(runningExecutable) ?: return true
        val candidate = reader.validThumbprint((installer as LocalUpdateFile).path) ?: return false
        return candidate.equals(pinned, ignoreCase = true)
    }
}
