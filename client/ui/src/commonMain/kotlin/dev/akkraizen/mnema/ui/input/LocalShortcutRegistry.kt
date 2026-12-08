package dev.akkraizen.mnema.ui.input

import androidx.compose.runtime.staticCompositionLocalOf

internal val LocalShortcutRegistry = staticCompositionLocalOf { ShortcutRegistry() }
