package dev.akkraizen.mnema.core.rotation

import dev.akkraizen.mnema.core.model.ItemTags
import dev.akkraizen.mnema.core.model.PasswordRotation

class PasswordRotationPolicies(documents: WorkflowDocuments) {
    private val store = WorkflowStore(documents)

    suspend fun byTag(): Map<String, Int> = merged(store.ofType<WorkflowDocument.RotationPolicyRecord>().values)

    suspend fun set(tag: String, days: Int?) {
        val normalized = ItemTags.normalize(listOf(tag)).singleOrNull() ?: throw RotationException.InvalidAccount()
        if (days != null && days !in PasswordRotation.DAYS) throw RotationException.InvalidAccount()
        val records = store.ofType<WorkflowDocument.RotationPolicyRecord>().entries.sortedBy { it.key.toString() }
        val kept = merged(records.map { it.value }).filterKeys { !it.equals(normalized, ignoreCase = true) }
        val policies = (kept + listOfNotNull(days?.let { normalized to it })).toList()
            .sortedBy { it.first.lowercase() }
            .map { (name, period) -> WorkflowDocument.TagRotationRecord(name, period) }
        val primary = records.firstOrNull()?.key
        records.drop(1).forEach { store.delete(it.key) }
        when {
            policies.isNotEmpty() -> store.save(primary, WorkflowDocument.RotationPolicyRecord(policies))
            primary != null -> store.delete(primary)
        }
    }

    private fun merged(records: Collection<WorkflowDocument.RotationPolicyRecord>): Map<String, Int> {
        val result = LinkedHashMap<String, Int>()
        records.flatMap { it.policies }.forEach { policy ->
            val existing = result.keys.firstOrNull { it.equals(policy.tag, ignoreCase = true) }
            if (existing == null) result[policy.tag] = policy.days else result[existing] = minOf(result.getValue(existing), policy.days)
        }
        return result
    }
}
