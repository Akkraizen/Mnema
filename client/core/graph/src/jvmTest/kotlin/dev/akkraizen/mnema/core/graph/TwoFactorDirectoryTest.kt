package dev.akkraizen.mnema.core.graph

import dev.akkraizen.mnema.core.graph.audit.AuditContext
import dev.akkraizen.mnema.core.graph.audit.AuditEngine
import dev.akkraizen.mnema.core.graph.audit.AuditRuleId
import dev.akkraizen.mnema.core.graph.audit.TwoFactorDirectory
import dev.akkraizen.mnema.core.graph.audit.TwoFactorDirectorySnapshot
import dev.akkraizen.mnema.core.model.Item
import dev.akkraizen.mnema.core.model.ItemId
import dev.akkraizen.mnema.core.model.Login
import dev.akkraizen.mnema.core.model.TwoFactorMethod
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class TwoFactorDirectoryTest {
    private val directory = TwoFactorDirectory.parse(sequenceOf("example.com=tus", "mail.test=e", "broken", "=t", "nothing.org=xyz"))

    @Test
    fun `sites match by host and parent domain, ignoring scheme, port, path and www`() {
        assertEquals(setOf(TwoFactorMethod.AUTHENTICATOR, TwoFactorMethod.SECURITY_KEY, TwoFactorMethod.SMS), directory.methodsFor("https://www.Example.com:443/login?x=1"))
        assertEquals(setOf(TwoFactorMethod.AUTHENTICATOR, TwoFactorMethod.SECURITY_KEY, TwoFactorMethod.SMS), directory.methodsFor("accounts.example.com"))
        assertEquals(setOf(TwoFactorMethod.EMAIL_CODE), directory.methodsFor("http://user@mail.test/"))
        assertTrue(directory.methodsFor("example.org").isEmpty())
        assertTrue(directory.methodsFor("com").isEmpty())
        assertEquals(2, directory.size)
    }

    @Test
    fun `logins without a device-bound method are reported when their site supports one`() {
        var counter = 0
        fun item(login: Login) = Item(ItemId.parse("00000000-0000-4000-8000-${(++counter).toString().padStart(12, '0')}"), login, 0, 0)
        val plain = item(Login("Example", urls = listOf("https://example.com")))
        val sms = item(Login("Example SMS", urls = listOf("example.com"), smsTwoFactor = true))
        val strong = item(Login("Example key", urls = listOf("example.com"), twoFactor = setOf(TwoFactorMethod.SECURITY_KEY)))
        val mail = item(Login("Mail", urls = listOf("mail.test")))
        val unknown = item(Login("Unknown", urls = listOf("unknown.net")))
        val findings = AuditEngine().run(AuditContext(listOf(plain, sms, strong, mail, unknown), AccountGraph.EMPTY, 0, directory = directory))
            .filter { it.rule == AuditRuleId.STRONGER_TWO_FACTOR_AVAILABLE }
        assertEquals(listOf(listOf(plain.id), listOf(sms.id)), findings.map { it.items })
    }

    @Test
    fun `the bundled snapshot parses every entry`() {
        assertEquals(TwoFactorDirectorySnapshot.entries.count(), TwoFactorDirectory.bundled.size)
    }
}
