package dev.akkraizen.mnema.ui.input

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key

internal data class KeyChord(
    val key: Key,
    val primary: Boolean = false,
    val shift: Boolean = false,
    val alt: Boolean = false,
)

internal fun KeyEvent.toChord(): KeyChord =
    KeyChord(key = key, primary = isCtrlPressed || isMetaPressed, shift = isShiftPressed, alt = isAltPressed)
