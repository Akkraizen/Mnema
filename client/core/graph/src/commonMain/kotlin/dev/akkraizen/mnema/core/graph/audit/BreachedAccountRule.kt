package dev.akkraizen.mnema.core.graph.audit

object BreachedAccountRule : AuditRule {
    override fun check(context: AuditContext): List<AuditFinding> = context.accountBreaches
        .filterValues { it.isNotEmpty() }
        .map { (id, breaches) ->
            val sorted = breaches.sortedByDescending { it.breachDate }
            AuditFinding(AuditRuleId.BREACHED_ACCOUNT, listOf(id), sorted.size, sorted.map { it.title.ifBlank { it.name } })
        }
}
