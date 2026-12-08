package dev.akkraizen.mnema.core.graph.audit

import dev.akkraizen.mnema.core.graph.EdgeType
import dev.akkraizen.mnema.core.model.RecoveryCodes

object MissingRecoveryCodesRule : AuditRule {
    override fun check(context: AuditContext): List<AuditFinding> {
        val codeItems = context.items.filter { it.payload is RecoveryCodes }.map { it.id }.toSet()
        return context.logins
            .filter { (item, login) ->
                login.twoFactorMethods.any { it.deviceBound } &&
                    context.graph.outgoing(item.id).none { it.type == EdgeType.RECOVERS_WITH && it.to in codeItems }
            }
            .map { (item, _) -> AuditFinding(AuditRuleId.MISSING_RECOVERY_CODES, listOf(item.id)) }
    }
}
