package dev.akkraizen.mnema.infra.keystore.windows

import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertFalse

class JnaWindowsHelloTest {
    @Test
    fun `windows hello is reported unavailable outside windows`() = runTest {
        if (System.getProperty("os.name").lowercase().startsWith("windows")) return@runTest
        assertFalse(JnaWindowsHello().isAvailable())
    }
}
