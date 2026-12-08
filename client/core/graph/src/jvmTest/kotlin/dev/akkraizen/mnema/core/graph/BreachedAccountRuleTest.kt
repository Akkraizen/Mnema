package dev.akkraizen.mnema.core.graph

import dev.akkraizen.mnema.core.graph.audit.AccountBreach
import dev.akkraizen.mnema.core.graph.audit.AuditContext
import dev.akkraizen.mnema.core.graph.audit.AuditEngine
import dev.akkraizen.mnema.core.graph.audit.AuditRuleId
import dev.akkraizen.mnema.core.graph.audit.MailboxAddresses
import dev.akkraizen.mnema.core.model.EmailAddress
import dev.akkraizen.mnema.core.model.Item
import dev.akkraizen.mnema.core.model.ItemId
import dev.akkraizen.mnema.core.model.ItemPayload
import dev.akkraizen.mnema.core.model.Login
import kotlin.test.Test
import kotlin.test.assertEquals

class BreachedAccountRuleTest {
    private val now = 1_800_000_000_000L
    private var counter = 0

    private fun item(payload: ItemPayload, deletedAt: Long? = null) =
        Item(ItemId.parse("00000000-0000-4000-8000-${(++counter).toString().padStart(12, '0')}"), payload, now, now, deletedAt)

    @Test
    fun `only mailboxes outside the trash with a valid address are checked, once per address`() {
        val main = item(EmailAddress("Main", " Owner@Example.test "))
        val copy = item(EmailAddress("Copy", "owner@example.test"))
        val trashed = item(EmailAddress("Old", "old@example.test"), deletedAt = now)
        val broken = item(EmailAddress("Broken", "not an address"))
        val login = item(Login("Site", email = "site@example.test"))
        val addresses = MailboxAddresses.of(listOf(main, copy, trashed, broken, login))
        assertEquals(mapOf("owner@example.test" to listOf(main.id, copy.id)), addresses)
    }

    @Test
    fun `a breached mailbox is a high finding listing the newest breaches first`() {
        val main = item(EmailAddress("Main", "owner@example.test"))
        val clean = item(EmailAddress("Clean", "clean@example.test"))
        val context = AuditContext(
            listOf(main, clean),
            AccountGraph.EMPTY,
            now,
            accountBreaches = mapOf(
                main.id to listOf(AccountBreach("Adobe", "Adobe", "2013-10-04"), AccountBreach("Forum", "", "2020-01-01")),
                clean.id to emptyList(),
            ),
        )
        val finding = AuditEngine().run(context).single { it.rule == AuditRuleId.BREACHED_ACCOUNT }
        assertEquals(listOf(main.id), finding.items)
        assertEquals(2, finding.count)
        assertEquals(listOf("Forum", "Adobe"), finding.details)
    }
}
