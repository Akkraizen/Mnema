package dev.akkraizen.mnema.ui.items

import dev.akkraizen.mnema.core.common.CalendarDate
import dev.akkraizen.mnema.core.graph.audit.AuditRuleId
import dev.akkraizen.mnema.core.model.ItemId
import dev.akkraizen.mnema.core.rotation.ExpiryEntry
import dev.akkraizen.mnema.core.rotation.ExpiryKind
import dev.akkraizen.mnema.presentation.audit.FindingView
import dev.akkraizen.mnema.presentation.items.ItemFilterKind
import kotlin.test.Test
import kotlin.test.assertEquals

class SecuritySummaryTest {
    @Test
    fun `chips collect the items of each rule and the entries expiring within a month`() {
        val weak = ItemId.parse("00000000-0000-4000-8000-00000000000a")
        val reused = ItemId.parse("00000000-0000-4000-8000-00000000000b")
        val findings = listOf(
            FindingView(AuditRuleId.WEAK_PASSWORD, AuditRuleId.WEAK_PASSWORD.severity, listOf(weak to "A"), 0),
            FindingView(AuditRuleId.REUSED_PASSWORD, AuditRuleId.REUSED_PASSWORD.severity, listOf(weak to "A", reused to "B"), 0),
            FindingView(AuditRuleId.OLD_PASSWORD, AuditRuleId.OLD_PASSWORD.severity, listOf(reused to "B"), 0),
        )
        val kind = ExpiryKind.entries.first()
        val expiry = listOf(
            ExpiryEntry(ItemId.parse("00000000-0000-4000-8000-00000000000c"), "Soon", kind, CalendarDate(2026, 12, 20), daysLeft = 14),
            ExpiryEntry(ItemId.parse("00000000-0000-4000-8000-00000000000d"), "Later", kind, CalendarDate(2027, 6, 1), daysLeft = 177),
        )
        val chips = SecuritySummary.of(findings, expiry)
        assertEquals(listOf(ItemFilterKind.WEAK, ItemFilterKind.REUSED, ItemFilterKind.EXPIRING), chips.map { it.kind })
        assertEquals(setOf(weak, reused), chips[1].ids)
        assertEquals(setOf(ItemId.parse("00000000-0000-4000-8000-00000000000c")), chips[2].ids)
    }
}
