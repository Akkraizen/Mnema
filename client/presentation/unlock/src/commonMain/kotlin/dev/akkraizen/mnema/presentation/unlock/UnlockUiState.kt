package dev.akkraizen.mnema.presentation.unlock

data class UnlockUiState(
    val stage: UnlockStage = UnlockStage.LOADING,
    val busy: Boolean = false,
    val error: UnlockError? = null,
    val deviceUnlockEnabled: Boolean = false,
    val recoveryKey: String? = null,
) {
    override fun toString(): String = "UnlockUiState(stage=$stage, busy=$busy, error=$error, deviceUnlockEnabled=$deviceUnlockEnabled)"

    companion object {
        const val MINIMUM_PASSWORD_LENGTH = 8
    }
}
