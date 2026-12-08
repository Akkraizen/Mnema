package dev.akkraizen.mnema.core.graph.audit

object NoRecoveryPathRule : AuditRule {
    override fun check(context: AuditContext): List<AuditFinding> =
        context.logins
            .filter { (item, login) -> login.recoveryHints.isEmpty() && context.graph.outgoing(item.id).isEmpty() }
            .map { (item, _) -> AuditFinding(AuditRuleId.NO_RECOVERY_PATH, listOf(item.id)) }
}
