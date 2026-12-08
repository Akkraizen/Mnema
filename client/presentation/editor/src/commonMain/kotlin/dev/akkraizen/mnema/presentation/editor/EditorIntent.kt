package dev.akkraizen.mnema.presentation.editor

import dev.akkraizen.mnema.core.model.ItemId
import dev.akkraizen.mnema.core.model.ItemType
import dev.akkraizen.mnema.core.model.RecoveryHintKind
import dev.akkraizen.mnema.core.model.TwoFactorMethod

sealed interface EditorIntent {
    data class StartNew(val type: ItemType) : EditorIntent

    data class StartEditing(val id: ItemId) : EditorIntent

    data class ChangeType(val type: ItemType) : EditorIntent

    class Change(val field: EditorField, val value: String) : EditorIntent

    data class Focus(val field: EditorField?) : EditorIntent

    class PickSuggestion(val field: EditorField, val suggestion: EditorSuggestion) : EditorIntent

    data class ExtendDate(val field: EditorField, val months: Int) : EditorIntent

    data class PickDate(val field: EditorField, val epochMillisUtc: Long) : EditorIntent

    data class ToggleTwoFactor(val method: TwoFactorMethod) : EditorIntent

    data class LinkRecovery(val to: ItemId) : EditorIntent

    data class UnlinkRecovery(val to: ItemId) : EditorIntent

    data class LinkSignIn(val to: ItemId) : EditorIntent

    data class UnlinkSignIn(val to: ItemId) : EditorIntent

    data class AddRecoveryHint(val kind: RecoveryHintKind) : EditorIntent

    class ChangeRecoveryHint(val index: Int, val text: String) : EditorIntent

    data class RemoveRecoveryHint(val index: Int) : EditorIntent

    data object GeneratePassword : EditorIntent

    data object GenerateAlias : EditorIntent

    data object Save : EditorIntent

    data object Finish : EditorIntent
}
