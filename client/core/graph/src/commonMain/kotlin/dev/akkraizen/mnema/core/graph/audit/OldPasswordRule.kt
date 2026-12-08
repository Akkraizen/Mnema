package dev.akkraizen.mnema.core.graph.audit

import dev.akkraizen.mnema.core.model.PasswordRotation

object OldPasswordRule : AuditRule {
    const val MAXIMUM_AGE_MILLIS = 365L * DAY_MILLIS

    override fun check(context: AuditContext): List<AuditFinding> = context.passwords.mapNotNull { entry ->
        if (PasswordRotation.effectiveDays(entry.item, context.rotationByTag) != null) return@mapNotNull null
        val age = context.nowMillis - entry.changedAtMillis
        if (age > MAXIMUM_AGE_MILLIS) AuditFinding(AuditRuleId.OLD_PASSWORD, listOf(entry.item.id), (age / DAY_MILLIS).toInt()) else null
    }
}

private const val DAY_MILLIS = 24L * 60 * 60 * 1000
