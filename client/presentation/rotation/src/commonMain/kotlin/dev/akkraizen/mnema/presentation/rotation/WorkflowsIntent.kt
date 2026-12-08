package dev.akkraizen.mnema.presentation.rotation

import dev.akkraizen.mnema.core.crypto.RecordId
import dev.akkraizen.mnema.core.model.ItemId

sealed interface WorkflowsIntent {
    data object Refresh : WorkflowsIntent

    class StartPasswordChange(val itemId: ItemId) : WorkflowsIntent

    class RevealPending(val id: RecordId) : WorkflowsIntent

    class HidePending(val id: RecordId) : WorkflowsIntent

    class CopyPending(val id: RecordId) : WorkflowsIntent

    class ConfirmChanged(val id: RecordId) : WorkflowsIntent

    class CancelChange(val id: RecordId) : WorkflowsIntent

    class StartCompromise(val itemId: ItemId) : WorkflowsIntent

    class SetStepDone(val id: RecordId, val itemId: ItemId, val done: Boolean) : WorkflowsIntent

    class CloseCompromise(val id: RecordId) : WorkflowsIntent

    class StartDeletion(val itemId: ItemId) : WorkflowsIntent

    class SetDeletionStepDone(val id: RecordId, val step: Int, val done: Boolean) : WorkflowsIntent

    class FinishDeletion(val id: RecordId) : WorkflowsIntent

    class CancelDeletion(val id: RecordId) : WorkflowsIntent

    data object DismissError : WorkflowsIntent
}
