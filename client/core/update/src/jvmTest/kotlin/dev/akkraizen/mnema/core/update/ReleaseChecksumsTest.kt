package dev.akkraizen.mnema.core.update

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ReleaseChecksumsTest {
    private val zero = "0".repeat(64)
    private val one = "1".repeat(64)

    @Test
    fun `text and binary sha256sum lines are read and junk is skipped`() {
        val checksums = ReleaseChecksums.parse("$zero  Mnema-windows-0.3.0.exe\r\n$one *mnema-sbom.json\nnot a line\n${"a".repeat(63)}  short.txt\n")
        assertEquals(setOf("Mnema-windows-0.3.0.exe", "mnema-sbom.json"), checksums.names)
        assertTrue(assertNotNull(checksums.sha256("mnema-sbom.json")).all { it == 0x11.toByte() })
        assertNull(checksums.sha256("short.txt"))
    }

    @Test
    fun `the newest Windows installer is chosen and other files are ignored`() {
        val checksums = ReleaseChecksums.parse("$zero  Mnema-windows-0.9.0.exe\n$one  Mnema-windows-0.10.0.exe\n$zero  Mnema-windows-1.0.exe.sig\n$zero  Mnema-windows-latest.exe\n")
        val release = assertNotNull(InstallerRelease.windows(checksums))
        assertEquals("0.10.0", release.version.toString())
        assertEquals("Mnema-windows-0.10.0.exe", release.fileName)
        assertNull(InstallerRelease.windows(ReleaseChecksums.parse("$zero  mnema-sbom.json\n")))
    }

    @Test
    fun `versions compare numerically with missing parts as zero`() {
        fun v(text: String) = assertNotNull(AppVersion.parse(text))
        assertTrue(v("0.10.0") > v("0.9.9"))
        assertEquals(v("1.0"), v("1.0.0"))
        assertTrue(v("1.0.0.1") > v("1.0"))
        assertNull(AppVersion.parse("1.0-SNAPSHOT"))
        assertNull(AppVersion.parse("1.2.3.4.5"))
        assertNull(AppVersion.parse(""))
    }
}
