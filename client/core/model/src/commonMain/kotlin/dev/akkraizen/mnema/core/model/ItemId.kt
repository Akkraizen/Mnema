package dev.akkraizen.mnema.core.model

class ItemId private constructor(val value: String) {
    override fun equals(other: Any?): Boolean = other is ItemId && value == other.value

    override fun hashCode(): Int = value.hashCode()

    override fun toString(): String = value

    companion object {
        private val CANONICAL = Regex("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}")

        fun parse(text: String): ItemId {
            val normalized = text.lowercase()
            require(CANONICAL.matches(normalized)) { "An item id must be a canonical UUID" }
            return ItemId(normalized)
        }
    }
}
