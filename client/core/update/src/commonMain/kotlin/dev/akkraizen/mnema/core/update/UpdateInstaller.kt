package dev.akkraizen.mnema.core.update

interface UpdateInstaller {
    fun start(installer: UpdateFile, restartAfterwards: Boolean)

    fun quitApplication()
}
