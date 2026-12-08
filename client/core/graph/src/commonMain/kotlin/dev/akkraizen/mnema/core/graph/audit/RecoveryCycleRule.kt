package dev.akkraizen.mnema.core.graph.audit

import dev.akkraizen.mnema.core.graph.GraphAnalysis

object RecoveryCycleRule : AuditRule {
    override fun check(context: AuditContext): List<AuditFinding> =
        GraphAnalysis.recoveryCycles(context.graph).map { AuditFinding(AuditRuleId.RECOVERY_CYCLE, it, it.size) }
}
