package dev.akkraizen.mnema.core.rotation

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
sealed class WorkflowDocument {
    @Serializable
    @SerialName("telegram_number")
    data class TelegramNumberRecord(
        val accountId: String,
        val phone: String,
        val numberId: String? = null,
        val previousNumberId: String? = null,
        val checkedAtMillis: Long,
        val changedAtMillis: Long? = null,
        val security: TelegramSecurity? = null,
    ) : WorkflowDocument() {
        override fun toString(): String = "TelegramNumberRecord(***)"
    }

    @Serializable
    @SerialName("reminders")
    data class ReminderIndex(val reminders: List<ReminderEntry> = emptyList()) : WorkflowDocument()

    @Serializable
    @SerialName("telegram_api")
    class TelegramApi(val apiId: Int, val apiHash: ByteArray) : WorkflowDocument() {
        override fun toString(): String = "TelegramApi(***)"
    }

    @Serializable
    @SerialName("email_alias_account")
    class EmailAliasAccount(val service: EmailAliasService, val apiKey: ByteArray, val domain: String = "") : WorkflowDocument() {
        override fun toString(): String = "EmailAliasAccount(service=$service)"
    }

    @Serializable
    @SerialName("breach_monitor_key")
    class BreachMonitorKey(val apiKey: ByteArray) : WorkflowDocument() {
        override fun toString(): String = "BreachMonitorKey(***)"
    }

    @Serializable
    @SerialName("telegram_session")
    class TelegramSession(
        val accountId: String,
        val databaseKey: ByteArray,
        val files: ByteArray,
    ) : WorkflowDocument() {
        override fun toString(): String = "TelegramSession(***)"
    }

    @Serializable
    @SerialName("password_change")
    class PasswordChangeRecord(
        val itemId: String,
        val pendingPassword: ByteArray,
        val step: PasswordChangeStep = PasswordChangeStep.PENDING,
        val startedAtMillis: Long,
        val updatedAtMillis: Long,
    ) : WorkflowDocument() {
        fun copy(step: PasswordChangeStep, updatedAtMillis: Long) = PasswordChangeRecord(itemId, pendingPassword, step, startedAtMillis, updatedAtMillis)

        override fun toString(): String = "PasswordChangeRecord(step=$step)"
    }

    @Serializable
    @SerialName("compromise")
    data class CompromiseRecord(
        val itemId: String,
        val steps: List<CompromiseStepRecord>,
        val startedAtMillis: Long,
        val updatedAtMillis: Long,
    ) : WorkflowDocument()

    @Serializable
    data class CompromiseStepRecord(val itemId: String, val done: Boolean = false)

    @Serializable
    @SerialName("account_deletion")
    data class AccountDeletionRecord(
        val itemId: String,
        val steps: List<DeletionStepRecord>,
        val startedAtMillis: Long,
        val updatedAtMillis: Long,
    ) : WorkflowDocument()

    @Serializable
    data class DeletionStepRecord(val kind: DeletionStepKind, val itemId: String? = null, val done: Boolean = false)

    @Serializable
    @SerialName("rotation_policies")
    data class RotationPolicyRecord(val policies: List<TagRotationRecord> = emptyList()) : WorkflowDocument()

    @Serializable
    data class TagRotationRecord(val tag: String, val days: Int)

    @Serializable
    data class ReminderEntry(val key: String, val reminderId: String, val dueAtMillis: Long)

    @Serializable
    @SerialName("travel_tags")
    data class TravelTagsRecord(val tags: List<String>) : WorkflowDocument() {
        override fun toString(): String = "TravelTagsRecord(***)"
    }
}
