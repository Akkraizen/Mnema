package dev.akkraizen.mnema.core.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class ItemStatus(private val words: Set<String>) {
    @SerialName("active")
    ACTIVE(setOf("active", "valid", "активна", "активен", "активно", "действительна", "действителен", "действительно", "действует")),

    @SerialName("archived")
    ARCHIVED(setOf("archived", "archive", "архив", "в архиве", "архивная", "архивный", "не используется")),

    @SerialName("closed")
    CLOSED(setOf("closed", "deleted", "invalid", "закрыта", "закрыт", "закрыто", "удалена", "удалён", "удален", "недействительна", "недействителен", "не действует", "заблокирована", "заблокирован")),
    ;

    companion object {
        fun parse(text: String): ItemStatus? {
            val key = text.trim().lowercase().split(WHITESPACE).filter(String::isNotEmpty).joinToString(" ")
            if (key.isEmpty()) return null
            return entries.firstOrNull { key == it.name.lowercase() || key in it.words }
        }

        private val WHITESPACE = Regex("\\s+")
    }
}
