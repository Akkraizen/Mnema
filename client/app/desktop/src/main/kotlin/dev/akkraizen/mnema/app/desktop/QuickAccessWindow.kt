package dev.akkraizen.mnema.app.desktop

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.rememberWindowState
import dev.akkraizen.mnema.ui.palette.QuickAccess

@Composable
internal fun QuickAccessWindow(captureProtected: Boolean, onClose: () -> Unit, onOpenApp: () -> Unit) {
    val position = remember { centeredOnPointerScreen() }
    Window(
        onCloseRequest = onClose,
        state = rememberWindowState(position = position, size = SIZE),
        title = "Mnema",
        undecorated = true,
        transparent = true,
        resizable = false,
        alwaysOnTop = true,
    ) {
        LaunchedEffect(window) {
            if (captureProtected) CaptureProtection.apply(window)
            window.toFront()
            window.requestFocus()
        }
        DismissOnFocusLoss(onClose)
        Box(Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.TopCenter) {
            QuickAccess(onClose = onClose, onOpenApp = onOpenApp)
        }
    }
}

private fun centeredOnPointerScreen(): WindowPosition {
    val screen = Screens.boundsAt(Screens.pointer())
    val x = screen.left + (screen.width - SIZE.width.value) / 2
    val y = screen.top + screen.height * TOP_FRACTION
    return WindowPosition(x.dp, y.dp)
}

private val SIZE = DpSize(600.dp, 460.dp)
private const val TOP_FRACTION = 0.18
