package dev.akkraizen.mnema.presentation.settings

sealed interface RotationPolicyIntent {
    data object Refresh : RotationPolicyIntent

    data class Set(val tag: String, val days: Int) : RotationPolicyIntent

    data class Remove(val tag: String) : RotationPolicyIntent

    data object DismissError : RotationPolicyIntent
}
