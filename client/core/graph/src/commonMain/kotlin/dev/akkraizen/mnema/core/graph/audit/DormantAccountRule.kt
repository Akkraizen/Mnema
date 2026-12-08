package dev.akkraizen.mnema.core.graph.audit

import dev.akkraizen.mnema.core.model.EmailAddress
import dev.akkraizen.mnema.core.model.Item
import dev.akkraizen.mnema.core.model.ItemStatus
import dev.akkraizen.mnema.core.model.ItemUsage
import dev.akkraizen.mnema.core.model.Login

object DormantAccountRule : AuditRule {
    const val MAXIMUM_IDLE_MILLIS = 365L * DAY_MILLIS

    override fun check(context: AuditContext): List<AuditFinding> = context.items.mapNotNull { item ->
        if (item.status != ItemStatus.ACTIVE) return@mapNotNull null
        val lastActive = lastActive(item) ?: return@mapNotNull null
        val idle = context.nowMillis - lastActive
        if (idle <= MAXIMUM_IDLE_MILLIS) return@mapNotNull null
        val rule = if (context.graph.incoming(item.id).isEmpty()) AuditRuleId.DORMANT_ACCOUNT else AuditRuleId.DORMANT_RECOVERY_ACCOUNT
        AuditFinding(rule, listOf(item.id), (idle / DAY_MILLIS).toInt())
    }

    fun lastActive(item: Item): Long? {
        val changedAt = when (val payload = item.payload) {
            is Login -> payload.passwordChangedAtMillis
            is EmailAddress -> payload.passwordChangedAtMillis
            else -> return null
        }
        return listOfNotNull(ItemUsage.lastUsed(item.payload), changedAt).maxOrNull() ?: item.createdAtMillis
    }
}

private const val DAY_MILLIS = 24L * 60 * 60 * 1000
