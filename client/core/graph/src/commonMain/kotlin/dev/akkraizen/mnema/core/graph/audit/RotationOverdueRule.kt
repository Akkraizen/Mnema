package dev.akkraizen.mnema.core.graph.audit

import dev.akkraizen.mnema.core.model.ItemStatus
import dev.akkraizen.mnema.core.model.PasswordRotation

object RotationOverdueRule : AuditRule {
    override fun check(context: AuditContext): List<AuditFinding> = context.passwords.mapNotNull { entry ->
        if (entry.item.status != ItemStatus.ACTIVE) return@mapNotNull null
        val days = PasswordRotation.effectiveDays(entry.item, context.rotationByTag) ?: return@mapNotNull null
        val age = context.nowMillis - entry.changedAtMillis
        if (age > days * DAY_MILLIS) AuditFinding(AuditRuleId.ROTATION_OVERDUE, listOf(entry.item.id), (age / DAY_MILLIS).toInt()) else null
    }
}

private const val DAY_MILLIS = 24L * 60 * 60 * 1000
