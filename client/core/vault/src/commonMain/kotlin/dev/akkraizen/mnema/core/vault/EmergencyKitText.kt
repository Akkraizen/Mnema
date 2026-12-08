package dev.akkraizen.mnema.core.vault

data class EmergencyKitText(
    val title: String,
    val introduction: String,
    val createdLabel: String,
    val recoveryKeyLabel: String,
    val serverLabel: String,
    val serverMissing: String,
    val passwordLabel: String,
    val stepsTitle: String,
    val steps: List<String>,
    val warning: String,
)
