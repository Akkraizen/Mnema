package dev.akkraizen.mnema.app.browserhost

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.PipedInputStream
import java.io.PipedOutputStream
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertTrue

class BrowserHostTest {
    @Test
    fun `bytes pass both ways unchanged`() {
        val fromBrowser = ByteArrayInputStream(byteArrayOf(3, 0, 0, 0, 1, 2, 3))
        val toApp = ByteArrayOutputStream()
        val appWriter = PipedOutputStream()
        val fromApp = PipedInputStream(appWriter)
        val toBrowser = ByteArrayOutputStream()
        var browserClosed = false
        val worker = Thread { relay(fromBrowser, toApp, fromApp, toBrowser) { browserClosed = true } }.apply { start() }
        appWriter.write(byteArrayOf(1, 0, 0, 0, 9))
        appWriter.close()
        worker.join(5_000)
        Thread.sleep(100)
        assertContentEquals(byteArrayOf(3, 0, 0, 0, 1, 2, 3), toApp.toByteArray())
        assertContentEquals(byteArrayOf(1, 0, 0, 0, 9), toBrowser.toByteArray())
        assertTrue(browserClosed)
    }
}
