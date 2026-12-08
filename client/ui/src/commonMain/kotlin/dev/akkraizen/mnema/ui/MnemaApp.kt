package dev.akkraizen.mnema.ui

import androidx.compose.material3.MaterialTheme
import dev.akkraizen.mnema.ui.transfer.RestoreScreen
import dev.akkraizen.mnema.presentation.transfer.TransferViewModel
import dev.akkraizen.mnema.ui.sync.JoinScreen
import dev.akkraizen.mnema.presentation.sync.SyncViewModel
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.animation.AnimatedContent
import androidx.compose.material3.LoadingIndicator
import dev.akkraizen.mnema.ui.motion.gateTransition
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.runtime.CompositionLocalProvider
import dev.akkraizen.mnema.ui.input.LocalShortcutRegistry
import dev.akkraizen.mnema.ui.input.ShortcutRegistry
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import dev.akkraizen.mnema.presentation.unlock.UnlockIntent
import dev.akkraizen.mnema.presentation.unlock.UnlockStage
import dev.akkraizen.mnema.presentation.unlock.UnlockViewModel
import dev.akkraizen.mnema.ui.components.PlatformBackHandler
import dev.akkraizen.mnema.ui.components.RecoveryKeyScreen
import dev.akkraizen.mnema.ui.main.MainScreen
import dev.akkraizen.mnema.ui.theme.MnemaTheme
import dev.akkraizen.mnema.presentation.settings.AppearanceViewModel
import dev.akkraizen.mnema.ui.unlock.CreateVaultScreen
import dev.akkraizen.mnema.ui.unlock.RecoverScreen
import dev.akkraizen.mnema.ui.unlock.UnlockScreen
import dev.akkraizen.mnema.presentation.settings.SetupIntent
import dev.akkraizen.mnema.presentation.settings.SetupViewModel
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun MnemaApp(titleBar: @Composable () -> Unit = {}, shortcuts: ShortcutRegistry = remember { ShortcutRegistry() }) {
    val appearanceModel = koinViewModel<AppearanceViewModel>()
    val appearance by appearanceModel.state.collectAsState()
    CompositionLocalProvider(LocalShortcutRegistry provides shortcuts) {
        MnemaTheme(appearance.appearance) {
            val unlock = koinViewModel<UnlockViewModel>()
            Surface(Modifier.fillMaxSize().reportingActivity { unlock.onIntent(UnlockIntent.UserActivity) }.onKeyEvent(shortcuts::handle)) {
                Column(Modifier.fillMaxSize()) {
                    titleBar()
                    GateContent(unlock)
                }
            }
        }
    }
}

@Composable
private fun Modifier.reportingActivity(onActivity: () -> Unit): Modifier {
    val activity by rememberUpdatedState(onActivity)
    return pointerInput(Unit) {
        awaitPointerEventScope {
            while (true) {
                awaitPointerEvent(PointerEventPass.Initial)
                activity()
            }
        }
    }.onPreviewKeyEvent {
        activity()
        false
    }
}

@Composable
private fun GateContent(unlock: UnlockViewModel) {
    val motion = MaterialTheme.motionScheme
    val state by unlock.state.collectAsState()
    var joining by remember { mutableStateOf(false) }
    var restoring by remember { mutableStateOf(false) }
    val gate = Gate.of(state.stage, joining = joining, restoring = restoring)
    AnimatedContent(targetState = gate, transitionSpec = { gateTransition(motion) }, modifier = Modifier.fillMaxSize(), label = "gate") { current ->
        Box(Modifier.fillMaxSize()) {
            when (current) {
                Gate.LOADING -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { LoadingIndicator() }
                Gate.RESTORE -> RestoreGate(onBack = { restoring = false })
                Gate.JOIN -> JoinGate(onBack = { joining = false })
                Gate.CREATE -> CreateVaultScreen(state, unlock::onIntent, onJoin = { joining = true }, onRestore = { restoring = true })
                Gate.UNLOCK -> UnlockScreen(state, unlock::onIntent)
                Gate.RECOVER -> RecoverScreen(state, unlock::onIntent)
                Gate.RECOVERY_KEY -> RecoveryKeyGate(state.recoveryKey.orEmpty(), onSaved = { unlock.onIntent(UnlockIntent.RecoveryKeySaved) })
                Gate.MAIN -> MainScreen()
            }
        }
    }
}

@Composable
private fun RestoreGate(onBack: () -> Unit) {
    val transfer = koinViewModel<TransferViewModel>()
    val state by transfer.state.collectAsState()
    PlatformBackHandler(enabled = true, onBack = onBack)
    RestoreScreen(state, transfer::onIntent, onBack = onBack)
}

@Composable
private fun JoinGate(onBack: () -> Unit) {
    val sync = koinViewModel<SyncViewModel>()
    val state by sync.state.collectAsState()
    PlatformBackHandler(enabled = true, onBack = onBack)
    JoinScreen(state, sync::onIntent, onBack = onBack)
}

@Composable
private fun RecoveryKeyGate(recoveryKey: String, onSaved: () -> Unit) {
    val setup = koinViewModel<SetupViewModel>()
    RecoveryKeyScreen(recoveryKey, onKitSaved = { setup.onIntent(SetupIntent.KitSaved) }, onSaved = onSaved)
}

private enum class Gate {
    LOADING, CREATE, JOIN, RESTORE, UNLOCK, RECOVER, RECOVERY_KEY, MAIN;

    companion object {
        fun of(stage: UnlockStage, joining: Boolean, restoring: Boolean): Gate = when (stage) {
            UnlockStage.LOADING -> LOADING
            UnlockStage.CREATE -> if (restoring) RESTORE else if (joining) JOIN else CREATE
            UnlockStage.UNLOCK -> UNLOCK
            UnlockStage.RECOVER -> RECOVER
            UnlockStage.SHOW_RECOVERY_KEY -> RECOVERY_KEY
            UnlockStage.UNLOCKED -> MAIN
        }
    }
}
