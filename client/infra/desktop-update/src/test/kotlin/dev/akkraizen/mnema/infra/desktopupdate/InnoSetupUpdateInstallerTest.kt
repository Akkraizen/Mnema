package dev.akkraizen.mnema.infra.desktopupdate

import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals

class InnoSetupUpdateInstallerTest {
    @Test
    fun `the installer runs silently and asks for a relaunch only when restarting now`() {
        val started = mutableListOf<List<String>>()
        var quits = 0
        val installer = InnoSetupUpdateInstaller(onQuit = { quits++ }, starter = { started += it })
        val file = FileUpdateStaging(createTempDirectory("mnema-installer")).create("Mnema-windows-0.2.0.exe") as LocalUpdateFile

        installer.start(file, restartAfterwards = true)
        installer.start(file, restartAfterwards = false)
        installer.quitApplication()

        val path = file.path.toAbsolutePath().toString()
        assertEquals(listOf(path, "/VERYSILENT", "/SUPPRESSMSGBOXES", "/NORESTART", "/CLOSEAPPLICATIONS", "/relaunch=1"), started[0])
        assertEquals(listOf(path, "/VERYSILENT", "/SUPPRESSMSGBOXES", "/NORESTART", "/CLOSEAPPLICATIONS"), started[1])
        assertEquals(1, quits)
    }
}
