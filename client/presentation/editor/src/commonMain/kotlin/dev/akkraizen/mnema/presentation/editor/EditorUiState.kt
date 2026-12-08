package dev.akkraizen.mnema.presentation.editor

import dev.akkraizen.mnema.core.model.ItemId
import dev.akkraizen.mnema.core.model.ItemType
import dev.akkraizen.mnema.core.model.TwoFactorMethod

data class EditorUiState(
    val editing: ItemId? = null,
    val type: ItemType = ItemType.LOGIN,
    val values: Map<EditorField, String> = emptyMap(),
    val initialValues: Map<EditorField, String> = emptyMap(),
    val errors: Map<EditorField, EditorError> = emptyMap(),
    val focused: EditorField? = null,
    val suggestions: List<EditorSuggestion> = emptyList(),
    val password: PasswordFeedback? = null,
    val saving: Boolean = false,
    val failed: Boolean = false,
    val saved: ItemId? = null,
    val twoFactor: Set<TwoFactorMethod> = emptySet(),
    val initialTwoFactor: Set<TwoFactorMethod> = emptySet(),
    val recoveryLinks: List<RecoveryLink> = emptyList(),
    val initialRecoveryLinks: List<RecoveryLink> = emptyList(),
    val recoveryCandidates: List<RecoveryCandidate> = emptyList(),
    val signInLinks: List<RecoveryLink> = emptyList(),
    val initialSignInLinks: List<RecoveryLink> = emptyList(),
    val signInCandidates: List<RecoveryCandidate> = emptyList(),
    val recoveryHints: List<RecoveryHintDraft> = emptyList(),
    val initialRecoveryHints: List<RecoveryHintDraft> = emptyList(),
    val aliasAvailable: Boolean = false,
    val aliasBusy: Boolean = false,
    val aliasError: AliasError? = null,
) {
    val hasRecovery: Boolean
        get() = type == ItemType.LOGIN

    val authenticatorImplied: Boolean
        get() = type == ItemType.LOGIN && valueOf(EditorField.TOTP_SECRET).isNotBlank()

    val effectiveTwoFactor: Set<TwoFactorMethod>
        get() = if (authenticatorImplied) twoFactor + TwoFactorMethod.AUTHENTICATOR else twoFactor

    val fields: List<EditorField>
        get() = EditorField.forType(type)

    val sections: List<Pair<EditorSection, List<EditorField>>>
        get() {
            val noExpiry = valueOf(EditorField.NO_EXPIRY) == EditorField.TOGGLED
            return EditorField.sectionsFor(type).map { (section, fields) ->
                section to if (noExpiry) fields - EditorField.HIDDEN_WITHOUT_EXPIRY else fields
            }
        }

    val dirty: Boolean
        get() = values.filterValues(String::isNotEmpty) != initialValues.filterValues(String::isNotEmpty) ||
            twoFactor != initialTwoFactor ||
            recoveryLinks.map { it.to }.toSet() != initialRecoveryLinks.map { it.to }.toSet() ||
            signInLinks.map { it.to }.toSet() != initialSignInLinks.map { it.to }.toSet() ||
            recoveryHints.filter { it.text.isNotBlank() } != initialRecoveryHints

    val cardBrand: CardBrand?
        get() = if (type == ItemType.CARD) CardBrand.detect(valueOf(EditorField.CARD_NUMBER)) else null

    val cardChecksumFailed: Boolean
        get() {
            val digits = valueOf(EditorField.CARD_NUMBER)
            return type == ItemType.CARD && digits.length >= CHECKSUM_MIN_LENGTH && !CardBrand.passesLuhn(digits)
        }

    fun valueOf(field: EditorField): String = values[field].orEmpty()

    override fun toString(): String = "EditorUiState(editing=$editing, type=$type, errors=$errors, saving=$saving, saved=$saved)"

    private companion object {
        const val CHECKSUM_MIN_LENGTH = 13
    }
}
