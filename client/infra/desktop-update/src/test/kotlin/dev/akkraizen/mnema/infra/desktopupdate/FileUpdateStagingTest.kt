package dev.akkraizen.mnema.infra.desktopupdate

import kotlin.io.path.createTempDirectory
import kotlin.io.path.exists
import kotlin.io.path.writeBytes
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class FileUpdateStagingTest {
    private val directory = createTempDirectory("mnema-staging").resolve("updates")
    private val staging = FileUpdateStaging(directory)

    @Test
    fun `files are created empty, appended, read in chunks and cleared`() {
        val file = staging.create("Mnema-windows-0.2.0.exe")
        file.append(byteArrayOf(1, 2, 3, 4), 3)
        file.append(ByteArray(100_000) { 7 }, 100_000)
        val read = java.io.ByteArrayOutputStream()
        assertNotNull(staging.existing(file.name)).read { chunk, length -> read.write(chunk, 0, length) }
        assertEquals(100_003, read.size())
        assertContentEquals(byteArrayOf(1, 2, 3), read.toByteArray().copyOf(3))

        staging.create(file.name)
        var total = 0
        assertNotNull(staging.existing(file.name)).read { _, length -> total += length }
        assertEquals(0, total)

        staging.clear()
        assertNull(staging.existing(file.name))
        assertFalse(directory.resolve(file.name).exists())
    }

    @Test
    fun `names that leave the folder are refused`() {
        directory.parent.resolve("vault.db").writeBytes(byteArrayOf(1))
        assertFailsWith<IllegalArgumentException> { staging.create("../vault.db") }
        assertFailsWith<IllegalArgumentException> { staging.existing("..\\vault.db") }
        assertFailsWith<IllegalArgumentException> { staging.create("C:evil.exe") }
        staging.clear()
        assertEquals(true, directory.parent.resolve("vault.db").exists())
    }
}
