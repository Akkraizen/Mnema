package dev.akkraizen.mnema.presentation.audit

import dev.akkraizen.mnema.core.graph.audit.AuditRuleId
import dev.akkraizen.mnema.core.graph.audit.AuditSeverity
import dev.akkraizen.mnema.core.model.ItemId

data class FindingView(
    val rule: AuditRuleId,
    val severity: AuditSeverity,
    val items: List<Pair<ItemId, String>>,
    val count: Int,
    val details: List<String> = emptyList(),
)
