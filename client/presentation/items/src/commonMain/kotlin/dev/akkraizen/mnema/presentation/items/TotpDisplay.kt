package dev.akkraizen.mnema.presentation.items

data class TotpDisplay(
    val code: String?,
    val secondsRemaining: Int,
    val periodSeconds: Int,
)
