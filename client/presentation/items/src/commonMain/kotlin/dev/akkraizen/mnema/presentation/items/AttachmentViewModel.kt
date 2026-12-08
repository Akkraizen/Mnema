package dev.akkraizen.mnema.presentation.items

import dev.akkraizen.mnema.core.common.attempt
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.akkraizen.mnema.core.common.SecretBytes
import dev.akkraizen.mnema.core.model.Attachment
import dev.akkraizen.mnema.core.model.ItemId
import dev.akkraizen.mnema.core.vault.AttachmentException
import dev.akkraizen.mnema.core.vault.Attachments
import dev.akkraizen.mnema.core.vault.VaultSession
import dev.akkraizen.mnema.core.vault.VaultState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class AttachmentViewModel(private val session: VaultSession, private val attachments: Attachments) : ViewModel() {
    private val mutableState = MutableStateFlow(AttachmentUiState())

    val state: StateFlow<AttachmentUiState> = mutableState.asStateFlow()

    fun onIntent(intent: AttachmentIntent) {
        session.recordActivity()
        when (intent) {
            is AttachmentIntent.Add -> add(intent)
            is AttachmentIntent.Export -> run {
                val attachment = find(intent.itemId, intent.attachmentId)
                val content = attachments.read(attachment).use { secret -> secret.read { it.copyOf() } }
                mutableState.update { it.copy(export = AttachmentExport(attachment.name, content)) }
                null
            }
            is AttachmentIntent.Exported -> {
                mutableState.value.export?.wipe()
                mutableState.update { it.copy(export = null, message = if (intent.saved) AttachmentMessage.SAVED else null) }
            }
            is AttachmentIntent.Remove -> run {
                attachments.remove(intent.itemId, intent.attachmentId)
                AttachmentMessage.REMOVED
            }
            AttachmentIntent.DismissMessage -> mutableState.update { it.copy(message = null) }
        }
    }

    override fun onCleared() {
        mutableState.value.export?.wipe()
    }

    private fun add(intent: AttachmentIntent.Add) {
        val content = intent.content
        if (content == null || content.size > Attachment.MAX_SIZE_BYTES) {
            content?.fill(0)
            mutableState.update { it.copy(message = AttachmentMessage.TOO_LARGE) }
            return
        }
        run {
            attachments.add(intent.itemId, intent.name, SecretBytes.takeOwnership(content))
            AttachmentMessage.ADDED
        }
    }

    private fun find(itemId: ItemId, attachmentId: String): Attachment {
        val items = (session.state.value as? VaultState.Unlocked)?.items.orEmpty()
        return items.firstOrNull { it.id == itemId }?.attachments?.firstOrNull { it.id == attachmentId } ?: throw AttachmentException.Missing()
    }

    private fun run(block: suspend () -> AttachmentMessage?) {
        if (mutableState.value.busy) return
        mutableState.update { it.copy(busy = true, message = null) }
        viewModelScope.launch {
            val message = attempt { block() }.getOrElse { error ->
                when (error) {
                    is AttachmentException.TooLarge -> AttachmentMessage.TOO_LARGE
                    is AttachmentException.TooMany -> AttachmentMessage.TOO_MANY
                    is AttachmentException.Missing -> AttachmentMessage.MISSING
                    is AttachmentException.Damaged -> AttachmentMessage.DAMAGED
                    else -> AttachmentMessage.FAILED
                }
            }
            mutableState.update { it.copy(busy = false, message = message) }
        }
    }
}
