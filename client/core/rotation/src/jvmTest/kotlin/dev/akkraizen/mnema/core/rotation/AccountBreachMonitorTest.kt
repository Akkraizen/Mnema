package dev.akkraizen.mnema.core.rotation

import dev.akkraizen.mnema.core.common.SecretChars
import dev.akkraizen.mnema.core.graph.audit.AccountBreach
import dev.akkraizen.mnema.core.graph.audit.BreachCheckUnavailable
import dev.akkraizen.mnema.core.graph.audit.BreachKeyRejected
import dev.akkraizen.mnema.core.graph.audit.BreachedAccounts
import dev.akkraizen.mnema.core.model.EmailAddress
import dev.akkraizen.mnema.core.model.Item
import dev.akkraizen.mnema.core.model.ItemId
import dev.akkraizen.mnema.infra.crypto.sodium.SodiumCrypto
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AccountBreachMonitorTest {
    private val crypto = runBlocking { SodiumCrypto.initialize() }
    private val asked = mutableListOf<Pair<String, String>>()
    private val service = object : BreachedAccounts {
        override suspend fun verify(apiKey: SecretChars) {
            if (apiKey.read { it.concatToString() } != "good-key") throw BreachKeyRejected()
        }

        override suspend fun breaches(apiKey: SecretChars, address: String): List<AccountBreach> {
            asked += apiKey.read { it.concatToString() } to address
            return if (address == "owner@example.test") listOf(AccountBreach("Adobe", "Adobe", "2013-10-04")) else emptyList()
        }
    }

    private fun mailbox(n: Int, address: String) =
        Item(ItemId.parse("00000000-0000-4000-8000-${n.toString().padStart(12, '0')}"), EmailAddress("Mail $n", address), 0, 0)

    @Test
    fun `the key is verified, kept encrypted in a workflow document and used for every address`() = runTest {
        val documents = InMemoryWorkflowDocuments(crypto)
        val monitor = AccountBreachMonitor(documents, service)
        assertFalse(monitor.isConfigured())
        assertFailsWith<BreachCheckUnavailable> { monitor.check(listOf(mailbox(1, "owner@example.test"))) }
        assertFailsWith<BreachKeyRejected> { monitor.configure(SecretChars.copyOf("bad-key".toCharArray())) }
        assertFailsWith<BreachKeyRejected> { monitor.configure(SecretChars.copyOf("  ".toCharArray())) }
        assertTrue(documents.documents.isEmpty())

        monitor.configure(SecretChars.copyOf("good-key".toCharArray()))
        monitor.configure(SecretChars.copyOf("good-key".toCharArray()))
        assertTrue(monitor.isConfigured())
        assertEquals(1, documents.documents.size)
        assertEquals("BreachMonitorKey(***)", WorkflowCodec.decode(documents.documents.values.single()).toString())

        val main = mailbox(1, "owner@example.test")
        val other = mailbox(2, "other@example.test")
        val result = monitor.check(listOf(main, other))
        assertEquals(listOf("Adobe"), result.getValue(main.id).map { it.name })
        assertEquals(emptyList(), result.getValue(other.id))
        assertEquals(listOf("good-key" to "other@example.test", "good-key" to "owner@example.test"), asked)

        monitor.remove()
        assertFalse(monitor.isConfigured())
        assertTrue(documents.documents.isEmpty())
    }
}
