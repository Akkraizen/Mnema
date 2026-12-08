package dev.akkraizen.mnema.core.graph.audit

import dev.akkraizen.mnema.core.model.ItemId

data class AuditFinding(
    val rule: AuditRuleId,
    val items: List<ItemId>,
    val count: Int = 0,
    val details: List<String> = emptyList(),
) {
    val severity: AuditSeverity
        get() = rule.severity
}
