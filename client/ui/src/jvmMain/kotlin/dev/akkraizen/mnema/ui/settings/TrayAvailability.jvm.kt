package dev.akkraizen.mnema.ui.settings

import androidx.compose.ui.window.isTraySupported

internal actual val trayAvailable: Boolean
    get() = isTraySupported
