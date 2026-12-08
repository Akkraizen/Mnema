package dev.akkraizen.mnema.core.graph.audit

import dev.akkraizen.mnema.core.model.NumberStatus
import dev.akkraizen.mnema.core.model.PhoneNumber

object StaleRecoveryChannelRule : AuditRule {
    override fun check(context: AuditContext): List<AuditFinding> {
        val stale = context.items.filter { item ->
            val number = item.payload as? PhoneNumber ?: return@filter false
            number.status == NumberStatus.RELEASED || (!number.noExpiry && number.expiresAtMillis?.let { it < context.nowMillis } == true)
        }.map { it.id }.toSet()
        if (stale.isEmpty()) return emptyList()
        return context.items.flatMap { item ->
            context.graph.outgoing(item.id)
                .filter { it.type.recoveryChannel && it.to in stale }
                .map { AuditFinding(AuditRuleId.STALE_RECOVERY_CHANNEL, listOf(item.id, it.to)) }
        }.distinct()
    }
}
