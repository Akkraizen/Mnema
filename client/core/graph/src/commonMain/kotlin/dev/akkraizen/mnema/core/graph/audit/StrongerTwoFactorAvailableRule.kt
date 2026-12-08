package dev.akkraizen.mnema.core.graph.audit

import dev.akkraizen.mnema.core.model.TwoFactorMethod

object StrongerTwoFactorAvailableRule : AuditRule {
    private val STRONG = setOf(TwoFactorMethod.AUTHENTICATOR, TwoFactorMethod.SECURITY_KEY)

    override fun check(context: AuditContext): List<AuditFinding> = context.logins
        .filter { (_, login) ->
            login.twoFactorMethods.none(TwoFactorMethod::deviceBound) &&
                login.urls.any { url -> context.directory.methodsFor(url).any(STRONG::contains) }
        }
        .map { (item, _) -> AuditFinding(AuditRuleId.STRONGER_TWO_FACTOR_AVAILABLE, listOf(item.id)) }
}
