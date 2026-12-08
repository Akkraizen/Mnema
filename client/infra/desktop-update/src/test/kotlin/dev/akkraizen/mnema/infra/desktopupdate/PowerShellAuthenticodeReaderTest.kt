package dev.akkraizen.mnema.infra.desktopupdate

import kotlin.io.path.createTempFile
import kotlin.io.path.writeText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class PowerShellAuthenticodeReaderTest {
    @Test
    fun `only a valid signature with a well-formed thumbprint yields a thumbprint`() {
        val thumbprint = "0123456789ABCDEF0123456789ABCDEF01234567"
        assertEquals(thumbprint, PowerShellAuthenticodeReader.parse("Valid|${thumbprint.lowercase()}\r\n"))
        assertNull(PowerShellAuthenticodeReader.parse("NotSigned|"))
        assertNull(PowerShellAuthenticodeReader.parse("HashMismatch|$thumbprint"))
        assertNull(PowerShellAuthenticodeReader.parse("Valid|"))
        assertNull(PowerShellAuthenticodeReader.parse("Valid|not-a-thumbprint"))
        assertNull(PowerShellAuthenticodeReader.parse(""))
    }

    @Test
    fun `an unsigned file has no thumbprint`() {
        val file = createTempFile("mnema-unsigned", ".exe").apply { writeText("not a signed program") }
        assertNull(PowerShellAuthenticodeReader(timeoutSeconds = 5).validThumbprint(file))
    }
}
