package dev.akkraizen.mnema.core.graph.audit

class AuditEngine(private val rules: List<AuditRule> = DEFAULT_RULES) {
    fun run(context: AuditContext): List<AuditFinding> =
        rules.flatMap { it.check(context) }.sortedWith(compareBy({ it.severity }, { it.rule }))

    companion object {
        val DEFAULT_RULES: List<AuditRule> = listOf(
            BreachedPasswordRule,
            BreachedAccountRule,
            RecoveryCycleRule,
            WeakPasswordRule,
            StaleRecoveryChannelRule,
            TelegramRentedNumberRule,
            ReusedPasswordRule,
            SinglePointOfFailureRule,
            SmsOnlyTwoFactorRule,
            RotationOverdueRule,
            DormantAccountRule,
            OldPasswordRule,
            NoTwoFactorRule,
            StrongerTwoFactorAvailableRule,
            MissingRecoveryCodesRule,
            NoRecoveryPathRule,
        )
    }
}
