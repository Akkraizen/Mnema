package dev.akkraizen.mnema.core.vault

import dev.akkraizen.mnema.core.model.Item
import dev.akkraizen.mnema.core.model.ItemId
import dev.akkraizen.mnema.core.model.Login
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AssetLinksTest {
    private val fingerprint = "14:6D:E9:83:C5:73:06:50:D8:EE:B9:95:2F:34:FC:64:16:A0:83:42:E6:1D:BE:A8:8A:04:96:B2:3F:CF:44:E5"
    private val statements = """
        [{
          "relation": ["delegate_permission/common.handle_all_urls", "delegate_permission/common.get_login_creds"],
          "target": {"namespace": "android_app", "package_name": "org.example.app", "sha256_cert_fingerprints": ["$fingerprint"]}
        }, {
          "relation": ["delegate_permission/common.get_login_creds"],
          "target": {"namespace": "web", "site": "https://example.org"}
        }]
    """.trimIndent()

    private fun item(n: Int, vararg urls: String) = Item(ItemId.parse("00112233-4455-6677-8899-00000000000$n"), Login("L$n", urls = urls.toList()), 0, 0)

    @Test
    fun `a statement grants logins only to the listed package with a listed certificate`() {
        assertTrue(AssetLinks.allows(statements, "org.example.app", setOf(fingerprint.lowercase().replace(":", ""))))
        assertFalse(AssetLinks.allows(statements, "org.example.other", setOf(fingerprint)))
        assertFalse(AssetLinks.allows(statements, "org.example.app", setOf("00:11")))
        assertFalse(AssetLinks.allows(statements, "org.example.app", emptySet()))
        val linksOnly = statements.replace("\"delegate_permission/common.handle_all_urls\", \"delegate_permission/common.get_login_creds\"", "\"delegate_permission/common.handle_all_urls\"")
        assertFalse(AssetLinks.allows(linksOnly, "org.example.app", setOf(fingerprint)))
        assertFalse(AssetLinks.allows("not json", "org.example.app", setOf(fingerprint)))
        assertFalse(AssetLinks.allows("{\"relation\": []}", "org.example.app", setOf(fingerprint)))
    }

    @Test
    fun `candidate hosts share a label with the package name`() {
        val items = listOf(
            item(1, "https://accounts.example.org/login"),
            item(2, "androidapp://org.example.app"),
            item(3, "https://other.test", "https://example.org"),
            item(4, "https://192.168.0.1"),
        )
        val candidates = AssetLinks.candidateHosts(items, "org.example.app")
        assertEquals(setOf("accounts.example.org", "example.org"), candidates.keys)
        assertEquals(listOf("L3"), candidates.getValue("example.org").map { it.payload.title })
        assertTrue(AssetLinks.candidateHosts(items, "a.b").isEmpty())
    }

    @Test
    fun `digests format as colon separated hex`() {
        assertEquals("0A:FF:10", AssetLinks.format(byteArrayOf(0x0A, 0xFF.toByte(), 0x10)))
    }
}
