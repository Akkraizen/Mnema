package dev.akkraizen.mnema.app.desktop

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.window.ApplicationScope
import androidx.compose.ui.window.isTraySupported
import dev.akkraizen.mnema.core.vault.VaultState
import dev.akkraizen.mnema.ui.window.trayHiddenMessage
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking

@Composable
internal fun ApplicationScope.MnemaDesktop(app: DesktopDependencies) {
    val trayImage = remember { AppIcons.trayImage() }.takeIf { isTraySupported }
    val notifier = remember { TrayNotifier() }
    val appearance by app.appearanceSettings.appearance.collectAsState()
    val vault by app.session.state.collectAsState()
    val closeToTray by app.traySettings.closeToTray.collectAsState()
    val scope = rememberCoroutineScope()
    var visible by remember { mutableStateOf(true) }
    var hiddenNoticeShown by remember { mutableStateOf(false) }
    var quickAccess by remember { mutableStateOf(false) }
    val (hiddenTitle, hiddenText) = trayHiddenMessage()
    QuickAccessHotkey(onPress = { quickAccess = true })

    val quit = {
        runBlocking {
            app.session.lock()
            app.updates.installOnExit()
        }
        exitApplication()
    }
    val open = {
        visible = true
        app.session.onForeground()
    }
    val hideToTray = {
        visible = false
        app.session.onBackground()
        if (!hiddenNoticeShown) {
            notifier.notify(hiddenTitle, hiddenText)
            hiddenNoticeShown = true
        }
    }
    val close = { if (trayImage != null && closeToTray) hideToTray() else quit() }

    if (trayImage != null) {
        DesktopTray(
            image = trayImage,
            notifier = notifier,
            appearance = appearance,
            locked = vault !is VaultState.Unlocked,
            actions = TrayActions(
                onOpen = open,
                onQuickAccess = { quickAccess = true },
                onLock = { scope.launch { app.session.lock() } },
                onQuit = quit,
            ),
        )
    }
    if (quickAccess) {
        QuickAccessWindow(captureProtected = !app.demo, onClose = { quickAccess = false }, onOpenApp = open)
    }
    MainWindow(app, visible = visible, onOpen = open, onClose = close)
}

@Composable
private fun QuickAccessHotkey(onPress: () -> Unit) {
    DisposableEffect(Unit) {
        GlobalHotkey.start(onPress)
        onDispose { GlobalHotkey.stop() }
    }
}
