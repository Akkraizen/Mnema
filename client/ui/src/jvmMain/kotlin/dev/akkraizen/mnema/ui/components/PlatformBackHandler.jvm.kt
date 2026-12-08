package dev.akkraizen.mnema.ui.components

import androidx.compose.runtime.Composable
import dev.akkraizen.mnema.ui.input.KeyboardShortcut
import dev.akkraizen.mnema.ui.input.Shortcut

@Composable
internal actual fun PlatformBackHandler(enabled: Boolean, onBack: () -> Unit) = KeyboardShortcut(Shortcut.BACK, enabled, onBack)
