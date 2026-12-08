package dev.akkraizen.mnema.presentation.rotation

import dev.akkraizen.mnema.core.crypto.RecordId
import dev.akkraizen.mnema.core.model.ItemId
import dev.akkraizen.mnema.core.model.ItemType
import dev.akkraizen.mnema.core.rotation.DeletionStepKind
import dev.akkraizen.mnema.core.rotation.PasswordChangeStep

data class WorkflowsUiState(
    val changes: List<PasswordChangeView> = emptyList(),
    val compromises: List<CompromiseView> = emptyList(),
    val deletions: List<DeletionView> = emptyList(),
    val busy: Boolean = false,
    val error: WorkflowsError? = null,
    val copied: Boolean = false,
)

class PasswordChangeView(
    val id: RecordId,
    val itemId: ItemId,
    val title: String,
    val urls: List<String>,
    val step: PasswordChangeStep,
    val pending: String?,
    val pendingLength: Int,
) {
    override fun toString(): String = "PasswordChangeView(id=$id, step=$step, revealed=${pending != null})"
}

data class CompromiseView(
    val id: RecordId,
    val itemId: ItemId,
    val title: String,
    val steps: List<CompromiseStepView>,
) {
    val finished: Boolean
        get() = steps.all { it.done }
}

data class CompromiseStepView(
    val itemId: ItemId,
    val title: String,
    val type: ItemType?,
    val done: Boolean,
    val compromised: Boolean,
    val canChangePassword: Boolean,
    val changing: Boolean,
)

data class DeletionView(
    val id: RecordId,
    val itemId: ItemId,
    val title: String,
    val steps: List<DeletionStepView>,
) {
    val ready: Boolean
        get() = steps.all { it.done }
}

data class DeletionStepView(
    val index: Int,
    val kind: DeletionStepKind,
    val itemId: ItemId?,
    val title: String,
    val type: ItemType?,
    val done: Boolean,
)
