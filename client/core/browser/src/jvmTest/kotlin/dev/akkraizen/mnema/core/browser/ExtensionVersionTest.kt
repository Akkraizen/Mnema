package dev.akkraizen.mnema.core.browser

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ExtensionVersionTest {
    @Test
    fun `versions are up to four dotted numbers`() {
        assertTrue(ExtensionVersion.isValid("1"))
        assertTrue(ExtensionVersion.isValid("0.1.0"))
        assertTrue(ExtensionVersion.isValid("1.2.3.4"))
        assertFalse(ExtensionVersion.isValid("1.2.3.4.5"))
        assertFalse(ExtensionVersion.isValid("1.0-beta"))
        assertFalse(ExtensionVersion.isValid(""))
        assertFalse(ExtensionVersion.isValid("1|2"))
    }

    @Test
    fun `an older installed version is detected part by part`() {
        assertTrue(ExtensionVersion.isOlder("0.1.0", "0.2.0"))
        assertTrue(ExtensionVersion.isOlder("0.9", "0.10"))
        assertTrue(ExtensionVersion.isOlder("1.0", "1.0.1"))
        assertFalse(ExtensionVersion.isOlder("1.0.0", "1.0"))
        assertFalse(ExtensionVersion.isOlder("2.0", "1.9.9"))
        assertFalse(ExtensionVersion.isOlder("garbage", "1.0"))
    }
}
