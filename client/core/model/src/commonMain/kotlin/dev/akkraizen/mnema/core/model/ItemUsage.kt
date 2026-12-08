package dev.akkraizen.mnema.core.model

object ItemUsage {
    private const val DAY_MILLIS = 86_400_000L

    fun lastUsed(payload: ItemPayload): Long? = when (payload) {
        is Login -> payload.lastUsedAtMillis
        is EmailAddress -> payload.lastUsedAtMillis
        else -> null
    }

    fun markedUsed(payload: ItemPayload, nowMillis: Long): ItemPayload? {
        if (payload !is Login && payload !is EmailAddress) return null
        val previous = lastUsed(payload)
        if (previous != null && previous.floorDiv(DAY_MILLIS) >= nowMillis.floorDiv(DAY_MILLIS)) return null
        return when (payload) {
            is Login -> payload.copy(lastUsedAtMillis = nowMillis)
            is EmailAddress -> payload.copy(lastUsedAtMillis = nowMillis)
            else -> null
        }
    }
}
