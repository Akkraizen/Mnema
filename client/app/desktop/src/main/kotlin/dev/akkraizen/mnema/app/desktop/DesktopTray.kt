package dev.akkraizen.mnema.app.desktop

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindow
import androidx.compose.ui.window.DialogWindowScope
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.rememberDialogState
import com.sun.jna.WString
import dev.akkraizen.mnema.core.vault.Appearance
import dev.akkraizen.mnema.ui.window.TrayMenu
import dev.akkraizen.mnema.ui.window.TrayMenuPlacement
import dev.akkraizen.mnema.ui.window.TrayMenuSize
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import java.awt.Image
import java.awt.SystemTray
import java.awt.TrayIcon
import java.awt.event.MouseAdapter
import java.awt.event.MouseEvent

internal class TrayNotifier {
    var icon: TrayIcon? = null

    fun notify(title: String, text: String) {
        icon?.displayMessage(title, text, TrayIcon.MessageType.INFO)
    }
}

internal class TrayActions(
    val onOpen: () -> Unit,
    val onQuickAccess: () -> Unit,
    val onLock: () -> Unit,
    val onQuit: () -> Unit,
)

@Composable
internal fun DesktopTray(
    image: Image,
    notifier: TrayNotifier,
    appearance: Appearance,
    locked: Boolean,
    actions: TrayActions,
) {
    var menuAnchor by remember { mutableStateOf<IntOffset?>(null) }
    val currentActions by rememberUpdatedState(actions)
    DisposableEffect(image) {
        val icon = TrayIcon(image, "Mnema").apply { isImageAutoSize = true }
        icon.addMouseListener(TrayClicks(
            onPrimary = {
                menuAnchor = null
                currentActions.onOpen()
            },
            onSecondary = { location -> menuAnchor = location },
        ))
        SystemTray.getSystemTray().add(icon)
        notifier.icon = icon
        onDispose {
            notifier.icon = null
            SystemTray.getSystemTray().remove(icon)
        }
    }
    val anchor = menuAnchor ?: return
    key(anchor) {
        TrayMenuWindow(
            anchor = anchor,
            appearance = appearance,
            locked = locked,
            actions = actions,
            onDismiss = { menuAnchor = null },
        )
    }
}

private class TrayClicks(private val onPrimary: () -> Unit, private val onSecondary: (IntOffset) -> Unit) : MouseAdapter() {
    override fun mouseClicked(event: MouseEvent) {
        if (event.button == MouseEvent.BUTTON1) onPrimary()
    }

    override fun mouseReleased(event: MouseEvent) {
        if (event.isPopupTrigger || event.button == MouseEvent.BUTTON3) {
            onSecondary(Screens.pointer() ?: event.locationOnScreen.let { IntOffset(it.x, it.y) })
        }
    }
}

@Composable
private fun TrayMenuWindow(
    anchor: IntOffset,
    appearance: Appearance,
    locked: Boolean,
    actions: TrayActions,
    onDismiss: () -> Unit,
) {
    val size = TrayMenuSize
    val position = remember(anchor) {
        TrayMenuPlacement.place(anchor, Screens.usableAreaAt(anchor), IntSize(size.width.value.toInt(), size.height.value.toInt()))
    }
    DialogWindow(
        onCloseRequest = onDismiss,
        state = rememberDialogState(position = WindowPosition(position.x.dp, position.y.dp), size = size),
        title = "Mnema",
        undecorated = true,
        transparent = true,
        resizable = false,
        focusable = !HostOs.isWindows,
        alwaysOnTop = true,
    ) {
        if (HostOs.isWindows) DismissOnOutsideClick(onDismiss) else DismissOnFocusLoss(onDismiss)
        val dismissThen = { action: () -> Unit ->
            {
                onDismiss()
                action()
            }
        }
        TrayMenu(
            appearance = appearance,
            locked = locked,
            onOpen = dismissThen(actions.onOpen),
            onQuickAccess = dismissThen(actions.onQuickAccess),
            quickAccessHint = GlobalHotkey.LABEL.takeIf { GlobalHotkey.supported },
            onLock = dismissThen(actions.onLock),
            onQuit = dismissThen(actions.onQuit),
        )
    }
}

@Composable
private fun DialogWindowScope.DismissOnOutsideClick(onDismiss: () -> Unit) {
    val dismiss by rememberUpdatedState(onDismiss)
    LaunchedEffect(window) {
        val openedFromOverflow = TrayOverflow.visible()
        while (isActive) {
            delay(WATCH_MILLIS)
            val pointer = Screens.pointer()
            val outside = pointer == null || !window.bounds.contains(pointer.x, pointer.y)
            if ((openedFromOverflow && !TrayOverflow.visible()) || (outside && MouseButtons.pressed())) {
                dismiss()
                break
            }
        }
    }
}

private object TrayOverflow {
    private val classes = listOf("TopLevelWindowForOverflowXamlIsland", "NotifyIconOverflowWindow")

    fun visible(): Boolean = runCatching {
        val api = WindowFrameApi.INSTANCE
        classes.any { name -> api.FindWindowW(WString(name), null)?.let(api::IsWindowVisible) == true }
    }.getOrDefault(false)
}

private object MouseButtons {
    private val buttons = listOf(VK_LBUTTON, VK_RBUTTON, VK_MBUTTON)

    fun pressed(): Boolean = runCatching {
        val api = WindowFrameApi.INSTANCE
        buttons.any { api.GetAsyncKeyState(it).toInt() and PRESSED != 0 }
    }.getOrDefault(false)
}

private const val WATCH_MILLIS = 40L
private const val VK_LBUTTON = 0x01
private const val VK_RBUTTON = 0x02
private const val VK_MBUTTON = 0x04
private const val PRESSED = 0x8000
