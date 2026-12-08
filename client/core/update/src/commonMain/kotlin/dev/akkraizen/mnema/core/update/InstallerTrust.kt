package dev.akkraizen.mnema.core.update

fun interface InstallerTrust {
    fun accepts(installer: UpdateFile): Boolean
}
