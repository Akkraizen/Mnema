package dev.akkraizen.mnema.core.graph.audit

import dev.akkraizen.mnema.core.model.Item
import dev.akkraizen.mnema.core.model.Secret

object ReusedPasswordRule : AuditRule {
    override fun check(context: AuditContext): List<AuditFinding> {
        val withPasswords = context.passwords.map { it.item to it.password }
        val groups = mutableListOf<MutableList<Pair<Item, Secret>>>()
        for (entry in withPasswords) {
            val group = groups.firstOrNull { it.first().second == entry.second }
            if (group == null) groups += mutableListOf(entry) else group += entry
        }
        return groups.filter { it.size > 1 }.map { group ->
            AuditFinding(AuditRuleId.REUSED_PASSWORD, group.map { it.first.id }, group.size)
        }
    }
}
