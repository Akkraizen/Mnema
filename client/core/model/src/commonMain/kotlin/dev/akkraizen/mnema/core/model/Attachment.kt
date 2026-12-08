package dev.akkraizen.mnema.core.model

import kotlinx.serialization.Serializable

@Serializable
data class Attachment(
    val id: String,
    val name: String,
    val size: Long,
    val key: Secret,
) {
    init {
        require(ID.matches(id)) { "an attachment id is 32 lowercase hex digits" }
        require(name.isNotBlank() && name.length <= MAX_NAME_LENGTH) { "an attachment name is 1 to $MAX_NAME_LENGTH characters" }
        require(size in 0..MAX_SIZE_BYTES) { "an attachment is at most $MAX_SIZE_BYTES bytes" }
    }

    fun wipe() = key.wipe()

    override fun toString(): String = "Attachment($id)"

    companion object {
        const val MAX_SIZE_BYTES = 10L * 1024 * 1024
        const val MAX_NAME_LENGTH = 255
        const val MAX_PER_ITEM = 20
        private val ID = Regex("[0-9a-f]{32}")

        fun cleanName(name: String): String {
            val base = name.substringAfterLast('/').substringAfterLast('\\').filterNot { it.isISOControl() }.trim()
            return base.take(MAX_NAME_LENGTH).ifBlank { "file" }
        }
    }
}
