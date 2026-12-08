package dev.akkraizen.mnema.infra.desktopupdate

import dev.akkraizen.mnema.core.update.UpdateFile
import dev.akkraizen.mnema.core.update.UpdateInstaller

class InnoSetupUpdateInstaller(
    private val onQuit: () -> Unit,
    private val starter: (List<String>) -> Unit = { ProcessBuilder(it).start() },
) : UpdateInstaller {
    override fun start(installer: UpdateFile, restartAfterwards: Boolean) {
        val path = (installer as LocalUpdateFile).path.toAbsolutePath().toString()
        starter(listOf(path) + SILENT_ARGUMENTS + if (restartAfterwards) listOf(RELAUNCH_ARGUMENT) else emptyList())
    }

    override fun quitApplication() = onQuit()

    companion object {
        val SILENT_ARGUMENTS = listOf("/VERYSILENT", "/SUPPRESSMSGBOXES", "/NORESTART", "/CLOSEAPPLICATIONS")
        const val RELAUNCH_ARGUMENT = "/relaunch=1"
    }
}
