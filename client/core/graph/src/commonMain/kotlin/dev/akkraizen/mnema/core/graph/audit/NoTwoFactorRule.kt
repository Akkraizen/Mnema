package dev.akkraizen.mnema.core.graph.audit

object NoTwoFactorRule : AuditRule {
    override fun check(context: AuditContext): List<AuditFinding> = context.logins
        .filter { (_, login) -> login.password != null && login.twoFactorMethods.isEmpty() }
        .map { (item, _) -> AuditFinding(AuditRuleId.NO_TWO_FACTOR, listOf(item.id)) }
}
