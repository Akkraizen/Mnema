package dev.akkraizen.mnema.core.graph.audit

object WeakPasswordRule : AuditRule {
    const val MINIMUM_BITS = 50.0

    override fun check(context: AuditContext): List<AuditFinding> = context.passwords.mapNotNull { entry ->
        val bits = entry.password.read(PasswordStrength::estimateBits)
        if (bits < MINIMUM_BITS) AuditFinding(AuditRuleId.WEAK_PASSWORD, listOf(entry.item.id), bits.toInt()) else null
    }
}
