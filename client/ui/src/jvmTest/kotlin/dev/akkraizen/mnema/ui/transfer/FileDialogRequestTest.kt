package dev.akkraizen.mnema.ui.transfer

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class FileDialogRequestTest {
    @Test
    fun `extensions are normalized without dots and case`() {
        val request = FileDialogRequest("Import", setOf(".CSV", " json ", "", "."))
        assertEquals(setOf("csv", "json"), request.extensions)
    }

    @Test
    fun `default extension comes from the suggested file name`() {
        val request = FileDialogRequest("Save", setOf("mnemabackup"))
        assertEquals("html", request.defaultExtensionFor("mnema-emergency-kit.HTML"))
    }

    @Test
    fun `default extension falls back to the first allowed extension`() {
        val request = FileDialogRequest("Save", setOf("mnemabackup"))
        assertEquals("mnemabackup", request.defaultExtensionFor("backup"))
    }

    @Test
    fun `no default extension when neither the name nor the request has one`() {
        assertNull(FileDialogRequest("Save").defaultExtensionFor("notes"))
    }
}
