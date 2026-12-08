package dev.akkraizen.mnema.infra.clipboard

import kotlinx.coroutines.test.runTest
import java.awt.datatransfer.DataFlavor
import java.awt.datatransfer.StringSelection
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import java.awt.datatransfer.Clipboard as SystemClipboard

class AwtClipboardTest {
    private val system = SystemClipboard("test")
    private val clipboard = AwtClipboard { system }

    @Test
    fun `copies text and recognises it afterwards`() = runTest {
        clipboard.copySensitive("пароль-1".toCharArray())
        assertEquals("пароль-1", system.getData(DataFlavor.stringFlavor))
        assertEquals(true, clipboard.holds("пароль-1".toCharArray()))
        assertFalse(clipboard.holds("пароль-2".toCharArray())!!)
    }

    @Test
    fun `clearing leaves an empty clipboard`() = runTest {
        clipboard.copySensitive("secret".toCharArray())
        clipboard.clear()
        assertEquals("", system.getData(DataFlavor.stringFlavor))
    }

    @Test
    fun `content set by someone else is not ours`() = runTest {
        clipboard.copySensitive("secret".toCharArray())
        system.setContents(StringSelection("other"), null)
        assertTrue(clipboard.holds("secret".toCharArray()) == false)
    }
}
