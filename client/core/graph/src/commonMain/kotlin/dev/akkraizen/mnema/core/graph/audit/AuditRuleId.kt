package dev.akkraizen.mnema.core.graph.audit

enum class AuditRuleId(val severity: AuditSeverity) {
    BREACHED_PASSWORD(AuditSeverity.HIGH),
    BREACHED_ACCOUNT(AuditSeverity.HIGH),
    RECOVERY_CYCLE(AuditSeverity.HIGH),
    WEAK_PASSWORD(AuditSeverity.HIGH),
    STALE_RECOVERY_CHANNEL(AuditSeverity.HIGH),
    TELEGRAM_NO_CLOUD_PASSWORD(AuditSeverity.HIGH),
    TELEGRAM_RENTAL_ENDING(AuditSeverity.HIGH),
    REUSED_PASSWORD(AuditSeverity.MEDIUM),
    SINGLE_POINT_OF_FAILURE(AuditSeverity.MEDIUM),
    SMS_ONLY_TWO_FACTOR(AuditSeverity.MEDIUM),
    STRONGER_TWO_FACTOR_AVAILABLE(AuditSeverity.MEDIUM),
    ROTATION_OVERDUE(AuditSeverity.MEDIUM),
    DORMANT_RECOVERY_ACCOUNT(AuditSeverity.MEDIUM),
    OLD_PASSWORD(AuditSeverity.LOW),
    NO_TWO_FACTOR(AuditSeverity.LOW),
    MISSING_RECOVERY_CODES(AuditSeverity.LOW),
    NO_RECOVERY_PATH(AuditSeverity.LOW),
    DORMANT_ACCOUNT(AuditSeverity.LOW),
}
