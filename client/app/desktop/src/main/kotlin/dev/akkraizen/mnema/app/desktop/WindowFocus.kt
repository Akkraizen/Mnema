package dev.akkraizen.mnema.app.desktop

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.platform.LocalWindowInfo
import kotlinx.coroutines.flow.dropWhile
import kotlinx.coroutines.flow.first

@Composable
internal fun DismissOnFocusLoss(onDismiss: () -> Unit) {
    val windowInfo = LocalWindowInfo.current
    val dismiss by rememberUpdatedState(onDismiss)
    LaunchedEffect(windowInfo) {
        snapshotFlow { windowInfo.isWindowFocused }.dropWhile { focused -> !focused }.first { focused -> !focused }
        dismiss()
    }
}
