package dev.akkraizen.mnema.core.model

object PasswordRotation {
    val DAYS = 1..3650

    val PRESETS = listOf(30, 90, 180, 365)

    fun requireValid(days: Int?) {
        require(days == null || days in DAYS) { "A rotation period is between 1 and 3650 days" }
    }

    fun daysOf(payload: ItemPayload): Int? = when (payload) {
        is Login -> payload.rotationDays
        is EmailAddress -> payload.rotationDays
        else -> null
    }

    fun effectiveDays(item: Item, byTag: Map<String, Int>): Int? {
        if (item.payload !is Login && item.payload !is EmailAddress) return null
        daysOf(item.payload)?.let { return it }
        if (byTag.isEmpty()) return null
        val policies = byTag.mapKeys { it.key.lowercase() }
        return item.tags.mapNotNull { policies[it.lowercase()] }.minOrNull()
    }
}
