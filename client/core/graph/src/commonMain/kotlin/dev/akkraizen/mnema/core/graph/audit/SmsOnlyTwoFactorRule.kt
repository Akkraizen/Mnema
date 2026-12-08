package dev.akkraizen.mnema.core.graph.audit

object SmsOnlyTwoFactorRule : AuditRule {
    override fun check(context: AuditContext): List<AuditFinding> = context.logins
        .filter { (_, login) -> login.twoFactorMethods.let { methods -> methods.isNotEmpty() && methods.all { it.phoneBound } } }
        .map { (item, _) -> AuditFinding(AuditRuleId.SMS_ONLY_TWO_FACTOR, listOf(item.id)) }
}
