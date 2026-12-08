package dev.akkraizen.mnema.app.desktop

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.FrameWindowScope
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowState
import androidx.compose.ui.window.rememberWindowState
import dev.akkraizen.mnema.app.shell.DemoVault
import dev.akkraizen.mnema.core.vault.VaultSession
import dev.akkraizen.mnema.ui.MnemaApp
import dev.akkraizen.mnema.ui.input.ShortcutRegistry
import dev.akkraizen.mnema.ui.window.CaptionArea
import dev.akkraizen.mnema.ui.window.MnemaTitleBar
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import java.awt.Dimension

@Composable
internal fun MainWindow(app: DesktopDependencies, visible: Boolean, onOpen: () -> Unit, onClose: () -> Unit) {
    val shortcuts = remember { ShortcutRegistry() }
    val windowState = rememberWindowState(width = 1280.dp, height = 800.dp)
    val demoPassword = DemoVault.PASSWORD.takeIf { app.demo }
    Window(
        onCloseRequest = onClose,
        onKeyEvent = shortcuts::handle,
        visible = visible,
        title = if (demoPassword != null && !WindowsFrame.supported) "Mnema · $demoPassword" else "Mnema",
        state = windowState,
    ) {
        val caption = remember { CaptionArea() }
        OpenOnExternalRequests(app, onOpen)
        BringToFrontWhenShown(visible, windowState)
        ReportMinimizing(windowState, app.session)
        NativeDecoration(caption, captureProtected = !app.demo)
        if (WindowsFrame.supported) {
            MnemaApp(titleBar = { MnemaTitleBar(windowState, caption, onClose = onClose, demoPassword = demoPassword) }, shortcuts = shortcuts)
        } else {
            MnemaApp(shortcuts = shortcuts)
        }
    }
}

@Composable
private fun OpenOnExternalRequests(app: DesktopDependencies, onOpen: () -> Unit) {
    val open by rememberUpdatedState(onOpen)
    LaunchedEffect(app) {
        merge(
            app.browser.showRequests.map { },
            app.sshApprovals.pending.filterNotNull().map { },
            app.browser.passkeyApprovals.pending.filterNotNull().map { },
        ).collect { open() }
    }
}

@Composable
private fun FrameWindowScope.BringToFrontWhenShown(visible: Boolean, windowState: WindowState) {
    LaunchedEffect(visible) {
        if (visible) {
            windowState.isMinimized = false
            window.toFront()
            window.requestFocus()
        }
    }
}

@Composable
private fun ReportMinimizing(windowState: WindowState, session: VaultSession) {
    LaunchedEffect(windowState) {
        snapshotFlow { windowState.isMinimized }.drop(1).collect { minimized ->
            if (minimized) session.onBackground() else session.onForeground()
        }
    }
}

@Composable
private fun FrameWindowScope.NativeDecoration(caption: CaptionArea, captureProtected: Boolean) {
    DisposableEffect(window) {
        window.minimumSize = Dimension(MIN_WIDTH, MIN_HEIGHT)
        window.iconImages = AppIcons.variants
        val decoration = NativeWindowDecoration(window, caption, captureProtected)
        decoration.attach()
        onDispose { decoration.detach() }
    }
}

private const val MIN_WIDTH = 420
private const val MIN_HEIGHT = 560
