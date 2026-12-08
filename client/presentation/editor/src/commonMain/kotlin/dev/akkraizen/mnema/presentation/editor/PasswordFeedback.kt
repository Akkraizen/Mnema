package dev.akkraizen.mnema.presentation.editor

data class PasswordFeedback(val strength: PasswordStrengthLevel, val bits: Int, val reused: Boolean)
