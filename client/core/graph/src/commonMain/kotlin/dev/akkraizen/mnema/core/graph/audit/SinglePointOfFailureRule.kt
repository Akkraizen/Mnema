package dev.akkraizen.mnema.core.graph.audit

import dev.akkraizen.mnema.core.graph.GraphAnalysis

object SinglePointOfFailureRule : AuditRule {
    const val MINIMUM_DEPENDENTS = 2

    override fun check(context: AuditContext): List<AuditFinding> =
        GraphAnalysis.singlePointsOfFailure(context.graph, MINIMUM_DEPENDENTS).map { (node, dependents) ->
            AuditFinding(AuditRuleId.SINGLE_POINT_OF_FAILURE, listOf(node) + dependents.sortedBy { it.value }, dependents.size)
        }
}
