package dev.akkraizen.mnema.presentation.editor

import dev.akkraizen.mnema.core.model.RecoveryHintKind

class RecoveryHintDraft(val kind: RecoveryHintKind, val text: String = "") {
    fun withText(value: String): RecoveryHintDraft = RecoveryHintDraft(kind, value)

    override fun equals(other: Any?): Boolean = other is RecoveryHintDraft && kind == other.kind && text == other.text

    override fun hashCode(): Int = 31 * kind.hashCode() + text.hashCode()

    override fun toString(): String = "RecoveryHintDraft($kind, ***)"
}
