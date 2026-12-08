package dev.akkraizen.mnema.presentation.settings

data class RotationPolicyUiState(
    val policies: List<TagRotation> = emptyList(),
    val tags: List<String> = emptyList(),
    val busy: Boolean = false,
    val failed: Boolean = false,
)
