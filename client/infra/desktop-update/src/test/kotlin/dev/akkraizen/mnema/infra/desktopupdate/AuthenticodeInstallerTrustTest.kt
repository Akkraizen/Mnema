package dev.akkraizen.mnema.infra.desktopupdate

import java.nio.file.Path
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AuthenticodeInstallerTrustTest {
    private val directory = createTempDirectory("mnema-trust")
    private val running = directory.resolve("Mnema.exe")
    private val installer = FileUpdateStaging(directory.resolve("updates")).create("Mnema-windows-0.2.0.exe") as LocalUpdateFile

    private fun trust(vararg thumbprints: Pair<Path, String>) = AuthenticodeInstallerTrust(running) { thumbprints.toMap()[it] }

    @Test
    fun `an unsigned running app accepts any installer`() {
        assertTrue(trust().accepts(installer))
        assertTrue(trust(installer.path to OWNER).accepts(installer))
    }

    @Test
    fun `a signed running app accepts only an installer signed with the same certificate`() {
        assertTrue(trust(running to OWNER, installer.path to OWNER.lowercase()).accepts(installer))
        assertFalse(trust(running to OWNER).accepts(installer))
        assertFalse(trust(running to OWNER, installer.path to OTHER).accepts(installer))
    }

    private companion object {
        const val OWNER = "0123456789ABCDEF0123456789ABCDEF01234567"
        const val OTHER = "89ABCDEF0123456789ABCDEF0123456789ABCDEF"
    }
}
