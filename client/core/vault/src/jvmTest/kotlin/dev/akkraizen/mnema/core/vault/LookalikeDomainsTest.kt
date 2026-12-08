package dev.akkraizen.mnema.core.vault

import dev.akkraizen.mnema.core.model.EmailAddress
import dev.akkraizen.mnema.core.model.Item
import dev.akkraizen.mnema.core.model.ItemId
import dev.akkraizen.mnema.core.model.ItemPayload
import dev.akkraizen.mnema.core.model.Login
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LookalikeDomainsTest {
    private fun item(payload: ItemPayload) = Item(ItemId.parse("00112233-4455-6677-8899-000000000001"), payload, 0, 0)

    @Test
    fun `punycode labels decode as in the published samples`() {
        assertEquals("bücher", Punycode.decodeLabel("bcher-kva"))
        assertEquals("пример", Punycode.decodeLabel("e1afmkfd"))
        assertEquals("他们为什么不说中文", Punycode.decodeLabel("ihqwcrb4cv8a8dqg056pqjye"))
        assertEquals("pаypal.com", Punycode.decodeHost("xn--pypal-4ve.com"))
        assertNull(Punycode.decodeLabel("a!b"))
    }

    @Test
    fun `homoglyphs, punycode, typos and embedded domains look like a saved site`() {
        assertTrue(LookalikeDomains.looksLike("xn--pypal-4ve.com", "paypal.com"))
        assertTrue(LookalikeDomains.looksLike("paypa1.com", "paypal.com"))
        assertTrue(LookalikeDomains.looksLike("rnicrosoft.com", "microsoft.com"))
        assertTrue(LookalikeDomains.looksLike("pay-pal.com", "paypal.com"))
        assertTrue(LookalikeDomains.looksLike("paypall.com", "paypal.com"))
        assertTrue(LookalikeDomains.looksLike("papyal.com", "paypal.com"))
        assertTrue(LookalikeDomains.looksLike("paypal-secure.net", "paypal.com"))
        assertTrue(LookalikeDomains.looksLike("paypal.com.evil.test", "paypal.com"))
        assertTrue(LookalikeDomains.looksLike("examp1e.co.uk", "example.co.uk"))
    }

    @Test
    fun `the saved site, its subdomains and unrelated sites do not`() {
        assertFalse(LookalikeDomains.looksLike("paypal.com", "paypal.com"))
        assertFalse(LookalikeDomains.looksLike("www.paypal.com", "paypal.com"))
        assertFalse(LookalikeDomains.looksLike("login.paypal.com", "paypal.com"))
        assertFalse(LookalikeDomains.looksLike("paypal.de", "paypal.com"))
        assertFalse(LookalikeDomains.looksLike("github.com", "gitlab.com"))
        assertFalse(LookalikeDomains.looksLike("vk.ru", "ok.ru"))
        assertFalse(LookalikeDomains.looksLike("example.org", "sample.org"))
    }

    @Test
    fun `the imitated host comes from saved logins and mailboxes unless the page matches one`() {
        val items = listOf(
            item(Login("PayPal", urls = listOf("https://www.paypal.com/signin"))),
            item(EmailAddress("Mail", "owner@example.test", urls = listOf("https://mail.example.test"))),
            item(Login("App", urls = listOf("androidapp://com.example.app"))),
        )
        assertEquals("paypal.com", LookalikeDomains.imitated(items, "xn--pypal-4ve.com"))
        assertEquals("mail.example.test", LookalikeDomains.imitated(items, "mail.examp1e.test"))
        assertNull(LookalikeDomains.imitated(items, "www.paypal.com"))
        assertNull(LookalikeDomains.imitated(items, "unrelated.test"))
        assertNull(LookalikeDomains.imitated(items, "192.168.0.1"))
    }
}
