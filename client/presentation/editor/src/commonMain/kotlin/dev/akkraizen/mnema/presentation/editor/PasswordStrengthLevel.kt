package dev.akkraizen.mnema.presentation.editor

import dev.akkraizen.mnema.core.graph.audit.WeakPasswordRule

enum class PasswordStrengthLevel(val fraction: Float) {
    WEAK(0.25f),
    FAIR(0.5f),
    STRONG(0.75f),
    VERY_STRONG(1f),
    ;

    companion object {
        private const val STRONG_BITS = 70.0
        private const val VERY_STRONG_BITS = 100.0

        fun of(bits: Double): PasswordStrengthLevel = when {
            bits < WeakPasswordRule.MINIMUM_BITS -> WEAK
            bits < STRONG_BITS -> FAIR
            bits < VERY_STRONG_BITS -> STRONG
            else -> VERY_STRONG
        }
    }
}
