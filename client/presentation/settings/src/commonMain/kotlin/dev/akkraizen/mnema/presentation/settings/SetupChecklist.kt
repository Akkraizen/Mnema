package dev.akkraizen.mnema.presentation.settings

data class SetupChecklist(val done: Set<SetupStep>, val dismissed: Boolean = false) {
    val remaining: List<SetupStep>
        get() = SetupStep.entries.filterNot { it in done }

    val visible: Boolean
        get() = !dismissed && remaining.isNotEmpty()

    companion object {
        fun of(setup: SetupUiState, backupsEnabled: Boolean, browserPaired: Boolean, syncConnected: Boolean): SetupChecklist {
            val done = buildSet {
                if (setup.kitSaved) add(SetupStep.EMERGENCY_KIT)
                if (backupsEnabled) add(SetupStep.BACKUPS)
                if (browserPaired) add(SetupStep.BROWSER)
                if (syncConnected) add(SetupStep.SYNC)
            }
            return SetupChecklist(done, dismissed = setup.dismissed || !setup.loaded)
        }
    }
}
