package dev.akkraizen.mnema.core.update

class InstallerRelease(val version: AppVersion, val fileName: String, private val digest: ByteArray) {
    val sha256: ByteArray
        get() = digest.copyOf()

    override fun toString(): String = "InstallerRelease($version)"

    companion object {
        private val WINDOWS_INSTALLER = Regex("""Mnema-windows-(\d{1,9}(?:\.\d{1,9}){0,3})\.exe""")

        fun windowsInstallerName(version: String): String = "Mnema-windows-$version.exe"

        fun windows(checksums: ReleaseChecksums): InstallerRelease? = checksums.names
            .mapNotNull { name -> WINDOWS_INSTALLER.matchEntire(name)?.let { match -> AppVersion.parse(match.groupValues[1])?.let { it to name } } }
            .maxByOrNull { it.first }
            ?.let { (version, name) -> InstallerRelease(version, name, checksums.sha256(name)!!) }
    }
}
