package dev.akkraizen.mnema.core.rotation

import dev.akkraizen.mnema.core.common.SecretChars
import dev.akkraizen.mnema.infra.crypto.sodium.SodiumCrypto
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class EmailAliasesTest {
    private val crypto = runBlocking { SodiumCrypto.initialize() }

    private class Gateway : EmailAliasGateway {
        val keys = mutableListOf<String>()
        var reply = "abc123@alias.example.test"
        var validKey = "generated-key"

        override suspend fun verify(service: EmailAliasService, apiKey: SecretChars) {
            val key = apiKey.read { it.concatToString() }
            keys += key
            if (key != validKey) throw EmailAliasException.InvalidKey()
        }

        override suspend fun create(service: EmailAliasService, apiKey: SecretChars, domain: String): String {
            keys += "${service.name}:${apiKey.read { it.concatToString() }}:$domain"
            return reply
        }
    }

    @Test
    fun `the key is checked before it is stored and aliases come from the configured service`() = runTest {
        val documents = InMemoryWorkflowDocuments(crypto)
        val gateway = Gateway()
        val aliases = EmailAliases(documents, gateway)
        assertNull(aliases.setup())
        assertFailsWith<EmailAliasException.NotConfigured> { aliases.create() }

        assertFailsWith<EmailAliasException.InvalidKey> { aliases.configure(EmailAliasService.SIMPLE_LOGIN, SecretChars.copyOf("wrong".toCharArray()), "") }
        assertNull(aliases.setup())
        assertFailsWith<IllegalArgumentException> { aliases.configure(EmailAliasService.ADDY, SecretChars.copyOf("generated-key".toCharArray()), "not a domain") }

        aliases.configure(EmailAliasService.ADDY, SecretChars.copyOf("generated-key".toCharArray()), " AnonAddy.ME ")
        assertEquals(EmailAliasSetup(EmailAliasService.ADDY, "anonaddy.me"), aliases.setup())
        assertEquals("abc123@alias.example.test", aliases.create())
        assertEquals("ADDY:generated-key:anonaddy.me", gateway.keys.last())

        aliases.configure(EmailAliasService.SIMPLE_LOGIN, SecretChars.copyOf("generated-key".toCharArray()), "ignored.example")
        assertEquals(EmailAliasSetup(EmailAliasService.SIMPLE_LOGIN, ""), aliases.setup())
        assertEquals(1, documents.all().size)

        gateway.reply = "not an address"
        assertFailsWith<EmailAliasException.Refused> { aliases.create() }
        aliases.remove()
        assertNull(aliases.setup())
    }
}
