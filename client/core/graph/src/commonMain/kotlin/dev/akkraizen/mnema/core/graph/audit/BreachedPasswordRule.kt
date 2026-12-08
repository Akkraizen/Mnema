package dev.akkraizen.mnema.core.graph.audit

object BreachedPasswordRule : AuditRule {
    override fun check(context: AuditContext): List<AuditFinding> =
        context.breaches.filterValues { it > 0 }.map { (id, count) -> AuditFinding(AuditRuleId.BREACHED_PASSWORD, listOf(id), count) }
}
