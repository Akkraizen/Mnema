package dev.akkraizen.mnema.core.graph.audit

fun interface AuditRule {
    fun check(context: AuditContext): List<AuditFinding>
}
